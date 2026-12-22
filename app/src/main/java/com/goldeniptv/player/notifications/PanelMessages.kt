package com.goldeniptv.player.notifications

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.core.security.CredentialVault
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import org.json.JSONArray
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.PlatformCatalogue
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class PanelNotice(val id: Int, val title: String, val body: String, val image: String, val link: String, val button: String, val popup: Boolean,
    val requestId: Int = 0, val requestFulfilled: Boolean = false, val contentType: String = "",
    val contentName: String = "", val categoryName: String = "")
internal data class PanelTicker(val revision: Long, val messages: List<String>, val speed: Int,
    val visibleSeconds: Int, val gapSeconds: Int, val fontSize: Int, val background: String, val foreground: String)
internal data class PanelUpdate(val version: String, val code: Int, val notes: String, val mandatory: Boolean, val size: Long, val sha: String, val releaseId: Int)

internal data class PanelInterface(
    val live: Boolean = true, val movies: Boolean = true, val series: Boolean = true,
    val requests: Boolean = false, val playlists: Boolean = false, val routing: Boolean = false,
    val contentCounts: Boolean = false
)
internal data class PanelManagedPlaylist(val uid: String, val status: String, val hostId: Int, val data: JSONObject)

internal object PanelMessages {
    private val client = OkHttpClient.Builder().withWajedUserAgent().followRedirects(false).followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val api = BuildConfig.GOLDEN_PANEL_API.substringBeforeLast('/') + "/"
    private fun https(value: String): String = value.takeIf {
        val uri = Uri.parse(it); uri.scheme == "https" && !uri.host.isNullOrBlank()
    }.orEmpty()
    private fun request(context: Context, endpoint: String): Request.Builder {
        val token = CredentialVault(context).readDeviceAuthToken() ?: throw IOException("Device not enrolled")
        check(api.startsWith("https://"))
        return Request.Builder().url(api + endpoint).header("Authorization", "Bearer $token")
    }
    private suspend fun post(context: Context, endpoint: String, json: JSONObject): JSONObject =
        client.newCall(request(context, endpoint).post(json.toString().toRequestBody("application/json".toMediaType())).build())
            .consumeCancellable { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                JSONObject(response.body?.string().orEmpty())
            }

    fun cachedInterface(context: Context): PanelInterface {
        val prefs = context.getSharedPreferences("wajed_interface", Context.MODE_PRIVATE)
        return PanelInterface(prefs.getBoolean("live",true), prefs.getBoolean("movies",true),
            prefs.getBoolean("series",true), prefs.getBoolean("requests",false),
            prefs.getBoolean("playlists",false),prefs.getBoolean("routing",false), prefs.getBoolean("content_counts",false))
    }

    suspend fun refreshInterface(context: Context): PanelInterface {
        check(api.startsWith("https://"))
        val n = client.newCall(Request.Builder().url(api + "app-interface.php").get().build())
            .consumeCancellable { response ->
                if (!response.isSuccessful) throw IOException("Panel unavailable")
                JSONObject(response.body?.string().orEmpty())
            }
        if (!n.optBoolean("ok")) throw IOException("Panel unavailable")
        val icons = n.optJSONObject("icons") ?: throw IOException("Invalid panel settings")
        val result = PanelInterface(icons.optBoolean("show_live",true),icons.optBoolean("show_movies",true),
            icons.optBoolean("show_series",true),n.optBoolean("customer_requests"),n.optBoolean("managed_playlists"),n.optBoolean("smart_routing"), icons.optBoolean("show_content_counts",false))
        context.getSharedPreferences("wajed_interface",Context.MODE_PRIVATE).edit()
            .putBoolean("live",result.live).putBoolean("movies",result.movies).putBoolean("series",result.series)
            .putBoolean("requests",result.requests).putBoolean("playlists",result.playlists).putBoolean("routing",result.routing).putBoolean("content_counts",result.contentCounts).apply()
        return result
    }

    suspend fun metadata(context: Context, data: JSONObject) {
        post(context,"device-metadata.php", data)
    }

    fun hasManagedSession(context: Context): Boolean {
        val vault = CredentialVault(context)
        return vault.readDeviceAuthToken() != null &&
            context.getSharedPreferences("golden_fcm_registration", Context.MODE_PRIVATE)
                .getString("registered_profile_id",null) == vault.activeProfileId()
    }

    data class TmdbResult(val index: Int, val status: String, val providers: List<String>, val latestDate: String = "", val manual: Boolean = false, val cacheKey: String = "")
    data class TmdbBatch(val region: String, val algorithm: Int, val items: List<TmdbResult>, val logos: Map<String, String>, val revision: Long = 0L, val catalogueRevision: Long = 0L, val serviceEnabled: Boolean = true, val workerActive: Boolean = false, val backgroundSupported: Boolean = false, val unicodeLower: Boolean = false, val changeSequence: Long = 0L)

    suspend fun tmdbMatch(context: Context, items: List<PlatformCatalogue.TmdbIdentity>, bulk: Boolean = true, keys: List<String> = emptyList(), fast: Boolean = false): TmdbBatch {
        check(items.size <= (if(bulk) 600 else 40) && keys.size <= (if(fast) 4000 else if(bulk) 1000 else 40) && (keys.isEmpty() || items.isEmpty()) && hasManagedSession(context))
        val data = JSONArray()
        for (item in items) {
            data.put(JSONObject().put("title", item.title).put("year", item.year).put("kind",item.kind)
                .put("tmdb_id",item.tmdbId).put("imdb_id",item.imdbId).put("original_title",item.originalTitle))
        }
        val response = post(context, "tmdb-match.php", JSONObject().put("algorithm",7).put("mode",if(keys.isNotEmpty()) (if(fast) "fastKeys" else if(bulk) "keys" else "workKeys") else if(bulk) "sync" else "work").put("items", data).put("keys",JSONArray(keys)))
        if (!response.optBoolean("ok")) throw IOException("TMDB unavailable")
        val results = response.optJSONArray("items") ?: throw IOException("Invalid TMDB response")
        val region = response.optString("region")
        val algorithm = response.optInt("algorithm", 0)
        if (!(region == "ALL" || Regex("[A-Z]{2}").matches(region)) || algorithm != 7) throw IOException("TMDB panel update required")
        val paths = response.optJSONObject("logo_paths") ?: JSONObject()
        val logos = buildMap {
            val names = paths.keys()
            while (names.hasNext()) {
                val name = names.next()
                val path = paths.optString(name)
                if (name.length <= 200 && Regex("""/[A-Za-z0-9_-]{1,128}\.(?:png|jpg|jpeg|webp)""", RegexOption.IGNORE_CASE).matches(path)) put(name, path)
            }
        }
        return TmdbBatch(region, algorithm, (0 until results.length()).mapNotNull { i ->
            val r = results.optJSONObject(i) ?: return@mapNotNull null
            val index = r.optInt("index", -1)
            if (index !in 0 until (if(keys.isNotEmpty()) keys.size else items.size)) return@mapNotNull null
            val providers = r.optJSONArray("providers") ?: JSONArray()
            TmdbResult(index, r.optString("status"), (0 until providers.length()).mapNotNull { j ->
                providers.optString(j).takeIf { it.isNotBlank() }
            }, r.optString("latest_date").takeIf { Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(it) }.orEmpty(), r.optBoolean("manual"), r.optString("cache_key").takeIf { Regex("[a-f0-9]{64}").matches(it) }.orEmpty())
        }, logos, response.optLong("revision",0L), response.optLong("catalogue_revision",0L),response.optBoolean("service_enabled",true), response.optBoolean("worker_active"),response.optBoolean("background_supported"),response.optBoolean("unicode_lower"),response.optLong("change_sequence",0L))
    }

    data class TmdbChanges(val region:String,val keys:Set<String>,val next:Long,val more:Boolean)
    suspend fun tmdbChanges(context:Context,since:Long):TmdbChanges {
        val response=post(context,"tmdb-match.php",JSONObject().put("algorithm",7).put("mode","changes").put("items",JSONArray()).put("since",since))
        if(!response.optBoolean("ok")||response.optInt("algorithm")!=7)throw IOException("TMDB panel update required")
        val delta=response.optJSONObject("delta")?:throw IOException("Invalid TMDB delta")
        val keys=delta.optJSONArray("keys")?:JSONArray()
        val ids=buildSet { for(i in 0 until keys.length()) keys.optString(i).takeIf{Regex("[a-f0-9]{64}").matches(it)}?.let{add(it)} }
        return TmdbChanges(response.optString("region"),ids,delta.optLong("next",since),delta.optBoolean("more"))
    }

    data class ContentRequest(val id: Int, val title: String, val type: String, val status: String,
        val message: String, val created: String, val hasImage: Boolean = false,
        val addedTitle: String = "", val addedCategory: String = "")

    suspend fun requestContent(context: Context, name: String, type: String, image: Uri): Boolean {
        check(hasManagedSession(context))
        require(name.isNotBlank() && name.length <= 180 && type in listOf("movie","series"))
        val body = withContext(Dispatchers.IO) {
            val mime = context.contentResolver.getType(image)?.takeIf {
                it in setOf("image/jpeg", "image/png", "image/webp")
            } ?: throw IOException("invalid_image")
            val bytes = context.contentResolver.openInputStream(image)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count == -1) break
                    if (out.size() + count > 3 * 1024 * 1024) throw IOException("image_too_large")
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            } ?: throw IOException("invalid_image")
            if (bytes.isEmpty()) throw IOException("invalid_image")
            MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("content_name", name.trim()).addFormDataPart("content_type", type)
                .addFormDataPart("image", "poster", bytes.toRequestBody(mime.toMediaType())).build()
        }
        return client.newCall(request(context, "customer-request-v2.php").post(body).build())
            .consumeCancellable { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                JSONObject(response.body?.string().orEmpty()).optBoolean("ok")
            }
    }

    suspend fun contentRequests(context: Context): List<ContentRequest> {
        check(hasManagedSession(context))
        val data = post(context, "customer-request-list.php", JSONObject())
        if (!data.optBoolean("ok")) throw IOException("Requests unavailable")
        val rows = data.optJSONArray("requests") ?: throw IOException("Invalid requests")
        return (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.let {
                ContentRequest(it.optInt("id"), it.optString("content_name"), it.optString("content_type"),
                    it.optString("status"), it.optString("result_message"), it.optString("created_at"),
                    it.optBoolean("has_image"), it.optString("added_title").takeUnless { it == "null" }.orEmpty(),
                    it.optString("added_category").takeUnless { it == "null" }.orEmpty())
            }
        }
    }

    /** Private request artwork is fetched only with the current device token. */
    suspend fun requestImage(context: Context, id: Int): ByteArray? {
        if (id <= 0 || !hasManagedSession(context)) return null
        return client.newCall(request(context, "customer-request-image.php?id=$id").get().build())
            .consumeCancellable { response ->
                if (!response.isSuccessful) return@consumeCancellable null
                val body = response.body ?: return@consumeCancellable null
                if (body.contentType()?.toString()?.substringBefore(';') !in setOf("image/jpeg","image/png","image/webp"))
                    return@consumeCancellable null
                if (body.contentLength() > 3L * 1024 * 1024) return@consumeCancellable null
                val source = body.source()
                if (source.request(3L * 1024 * 1024 + 1)) return@consumeCancellable null
                source.readByteArray().takeIf { it.isNotEmpty() }
            }
    }

    suspend fun managedPlaylist(context: Context): PanelManagedPlaylist? {
        check(hasManagedSession(context))
        val n = post(context,"device-playlists.php",JSONObject())
        if (!n.optBoolean("ok")) throw IOException("Playlist unavailable")
        val row = n.optJSONObject("candidate_playlist") ?: n.optJSONObject("active_playlist") ?: return null
        val uid = row.optString("playlist_uid")
        val status = row.optString("status")
        if (!uid.matches(Regex("[a-f0-9]{32}")) || status !in setOf("pending","delivered","validated","active")) throw IOException("Invalid playlist")
        var host = n.optJSONObject("selected_host") ?: throw IOException("No host")
        if (status == "validated") {
            val validated = row.optInt("validated_host_id")
            val hosts = n.optJSONArray("hosts") ?: throw IOException("No authorized hosts")
            if (validated <= 0) throw IOException("Missing validated host")
            host = (0 until hosts.length()).mapNotNull { hosts.optJSONObject(it) }.firstOrNull { it.optInt("id") == validated }
                ?: throw IOException("Validated host unavailable")
        }
        val hostId = host.optInt("id")
        val url = host.optString("base_url")
        val user = row.optString("username")
        val pass = row.optString("password")
        if (hostId <= 0 || Uri.parse(url).scheme !in setOf("http","https") || user.isBlank() || pass.isBlank()) throw IOException("Invalid playlist")
        return PanelManagedPlaylist(uid,status,hostId,JSONObject().put("type","xtream").put("url",url).put("username",user).put("password",pass).put("managed",true).put("managed_host_id",hostId))
    }

    suspend fun playlistAction(context: Context, playlist: PanelManagedPlaylist, action: String) {
        check(hasManagedSession(context))
        val data = JSONObject().put("playlist_uid",playlist.uid).put("action",action)
        if (action == "validate") data.put("host_id",playlist.hostId)
        if (!post(context,"playlist-status.php",data).optBoolean("ok")) throw IOException("Playlist status rejected")
    }

    suspend fun ticker(context: Context): PanelTicker? {
        val item = post(context, "live-ticker.php", JSONObject()).optJSONObject("ticker") ?: return null
        val texts = item.optJSONArray("messages") ?: return null
        val messages = (0 until minOf(texts.length(), 10)).map { texts.optString(it).take(500).trim() }.filter { it.isNotEmpty() }
        if (messages.isEmpty()) return null
        return PanelTicker(item.optLong("revision"), messages, item.optInt("speed", 54).coerceIn(20, 120),
            item.optInt("visible_seconds", 45).coerceIn(10, 300), item.optInt("gap_seconds", 30).coerceIn(0, 600),
            item.optInt("font_size", 14).coerceIn(11, 20), item.optString("background", "#241334"),
            item.optString("foreground", "#FFFFFF"))
    }

    suspend fun notices(context: Context, notificationId: Int = 0): List<PanelNotice> {
        val body = JSONObject().apply { if (notificationId > 0) put("notification_id", notificationId) }
        val items = post(context,"notification-inbox.php",body).optJSONArray("notifications") ?: return emptyList()
        return buildList {
            for (i in 0 until minOf(items.length(),30)) {
                val n = items.optJSONObject(i) ?: continue
                val id = n.optInt("id")
                if (id <= 0) continue
                add(PanelNotice(id,n.optString("title"),n.optString("body"),https(n.optString("image_url")),
                    https(n.optString("action_url")),n.optString("button_text").ifBlank { "فتح الرابط" },n.optString("display_mode") == "popup",
                    n.optInt("request_id"), n.optBoolean("request_fulfilled"), n.optString("content_type"),
                    n.optString("content_name").takeUnless { it == "null" }.orEmpty(),
                    n.optString("category_name").takeUnless { it == "null" }.orEmpty()))
            }
        }
    }

    suspend fun report(context: Context, update: PanelUpdate, event: String) {
        post(context,"report-app-update.php",JSONObject().put("release_id",update.releaseId).put("event_type",event).put("app_version",BuildConfig.VERSION_NAME))
    }

    suspend fun update(context: Context): PanelUpdate? {
        if (!BuildConfig.WAJED_DIRECT_UPDATES) return null
        val prefs = context.getSharedPreferences("wajed_update_state", Context.MODE_PRIVATE)
        val previousId = prefs.getInt("pending_id",0)
        val previousCode = prefs.getInt("pending_code",Int.MAX_VALUE)
        if (previousId > 0 && previousCode <= BuildConfig.VERSION_CODE) {
            try {
                val ack = post(context,"report-app-update.php",JSONObject().put("release_id",previousId).put("event_type","installed").put("app_version",BuildConfig.VERSION_NAME))
                if (ack.optBoolean("ok")) prefs.edit().remove("pending_id").remove("pending_code").apply()
            } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        }
        val n = post(context,"check-app-update.php",JSONObject().put("version_code",BuildConfig.VERSION_CODE).put("package_name",context.packageName))
        if (!n.optBoolean("update_available")) return null
        val path = n.optString("download_path")
        val id = Regex("^api/download-app-update\\.php\\?release_id=([1-9][0-9]*)$").matchEntire(path)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val sha = n.optString("sha256").lowercase()
        val size = n.optLong("file_size")
        val code = n.optInt("version_code")
        if (!sha.matches(Regex("[a-f0-9]{64}")) || size !in 1024L..209715200L || code <= BuildConfig.VERSION_CODE) return null
        return PanelUpdate(n.optString("version_name"),code,n.optString("release_notes"),n.optBoolean("mandatory"),size,sha,id)
    }

    suspend fun download(context: Context, update: PanelUpdate): File = withContext(Dispatchers.IO) {
        check(BuildConfig.WAJED_DIRECT_UPDATES)
        val dir = File(context.cacheDir,"wajed-updates").apply { mkdirs() }
        val temp = File.createTempFile("update-", ".apk",dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val downloadClient = client.newBuilder().callTimeout(5,TimeUnit.MINUTES).build()
            downloadClient.newCall(request(context,"download-app-update.php?release_id=${update.releaseId}").get().build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download unavailable")
                val input = response.body?.byteStream() ?: throw IOException("No APK")
                var total = 0L
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > update.size) throw IOException("Unexpected APK size")
                        digest.update(buffer,0,count)
                        output.write(buffer,0,count)
                    }
                }
                if (total != update.size || digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) } != update.sha) throw IOException("APK checksum mismatch")
            }
            @Suppress("DEPRECATION")
            val archive = context.packageManager.getPackageArchiveInfo(temp.absolutePath,0) ?: throw IOException("Invalid APK")
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
            if (archive.packageName != context.packageName || code != update.code.toLong()) throw IOException("APK does not match")
            // Android's installer also independently verifies the signing certificate.
            @Suppress("DEPRECATION")
            val installed = context.packageManager.getPackageInfo(context.packageName,android.content.pm.PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            val downloaded = context.packageManager.getPackageArchiveInfo(temp.absolutePath,android.content.pm.PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            val existingSigners = installed.signatures?.map { it.toCharsString() }?.toSet().orEmpty()
            @Suppress("DEPRECATION")
            val newSigners = downloaded?.signatures?.map { it.toCharsString() }?.toSet().orEmpty()
            if (existingSigners.isEmpty() || existingSigners != newSigners) throw IOException("APK signature mismatch")
            context.getSharedPreferences("wajed_update_state", Context.MODE_PRIVATE).edit()
                .putInt("pending_id",update.releaseId).putInt("pending_code",update.code).apply()
            temp
        } catch (e: Throwable) { temp.delete(); throw e }
    }

    fun install(context: Context, file: File) {
        check(BuildConfig.WAJED_DIRECT_UPDATES)
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val uri = FileProvider.getUriForFile(context,"${context.packageName}.wajedupdates",file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}


