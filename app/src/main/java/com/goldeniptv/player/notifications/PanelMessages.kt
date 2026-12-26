package com.goldeniptv.player.notifications

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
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
    val contentName: String = "", val categoryName: String = "",
    val seasonNumber: Int = 0, val episodeNumber: Int = 0) {
    val watchable: Boolean get() = contentName.isNotBlank() &&
        contentType in setOf("movie", "series", "episode") && (requestId == 0 || requestFulfilled)
}
internal data class PanelTicker(val revision: Long, val messages: List<String>, val speed: Int,
    val visibleSeconds: Int, val gapSeconds: Int, val fontSize: Int, val background: String, val foreground: String)
internal data class PanelUpdate(val version: String, val code: Int, val notes: String, val mandatory: Boolean, val size: Long, val sha: String, val releaseId: Int)

/** Server-authoritative temporary presentation mode. The countdown uses a monotonic clock. */
internal data class PanelServiceStatus(
    val mode: String = "normal", val message: String = "",
    val remainingAtSyncMs: Long = 0L,
    val syncedElapsedMs: Long = SystemClock.elapsedRealtime()
) {
    val active: Boolean get() = mode == "maintenance" || mode == "update"
    fun remainingSeconds(now: Long = SystemClock.elapsedRealtime()): Long =
        ((remainingAtSyncMs - (now - syncedElapsedMs).coerceAtLeast(0L)).coerceAtLeast(0L) + 999L) / 1000L
}

internal data class HomeExperience(
    val order: List<String> = listOf("LIVE","MOVIES","SERIES","REQUESTS","PLATFORMS"),
    val accent: String = "", val surface: String = "", val background: String = "",
    val icons: Map<String,String> = emptyMap()
) {
    companion object {
        fun parse(raw: JSONObject?): HomeExperience {
            val defaults=HomeExperience()
            val keys=defaults.order
            val a=raw?.optJSONArray("order")
            val order=(0 until (a?.length() ?: 0)).mapNotNull { a?.optString(it)?.takeIf { key -> key in keys } }.distinct()
            fun color(key:String)=raw?.optString(key)?.takeIf { it.matches(Regex("#[0-9a-fA-F]{6}")) }.orEmpty()
            fun url(value:String):String = value.takeIf { it.length <= 500 && runCatching {
                val u=Uri.parse(it); u.scheme=="https" && !u.host.isNullOrBlank() && u.userInfo==null && u.fragment==null
            }.getOrDefault(false) }.orEmpty()
            val icons=raw?.optJSONObject("icons")
            return HomeExperience(order + keys.filterNot { it in order },color("accent"),color("surface"),
                url(raw?.optString("background").orEmpty()),keys.associateWith { url(icons?.optString(it).orEmpty()) })
        }
    }
}
internal data class FollowStatus(val available:Boolean,val following:Boolean)
internal data class PanelInterface(
    val live: Boolean = true, val movies: Boolean = true, val series: Boolean = true,
    val requests: Boolean = false, val playlists: Boolean = false, val routing: Boolean = false,
    val contentCounts: Boolean = false,
    val platforms: Boolean = true,
    val requestsVisible: Boolean = true,
    val serviceStatus: PanelServiceStatus = PanelServiceStatus(),
    val experience: HomeExperience = HomeExperience()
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
        val mode = prefs.getString("service_mode","normal").orEmpty()
        val savedElapsed = prefs.getLong("service_elapsed",0L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val wallDelta = (System.currentTimeMillis() - prefs.getLong("service_wall",0L)).coerceAtLeast(0L)
        val elapsedDelta = nowElapsed - savedElapsed
        // Across a reboot, wall time is an estimate until the next server response.
        val delta = if (elapsedDelta >= 0 && kotlin.math.abs(elapsedDelta - wallDelta) <= 300_000L) elapsedDelta else wallDelta
        val remaining = (prefs.getLong("service_remaining",0L) - delta).coerceAtLeast(0L)
        val status = if (mode in setOf("maintenance","update")) PanelServiceStatus(mode,
            prefs.getString("service_message","").orEmpty().take(240), remaining, nowElapsed)
            else PanelServiceStatus()
        return PanelInterface(prefs.getBoolean("live",true), prefs.getBoolean("movies",true),
            prefs.getBoolean("series",true), prefs.getBoolean("requests",false),
            prefs.getBoolean("playlists",false),prefs.getBoolean("routing",false), prefs.getBoolean("content_counts",false), prefs.getBoolean("platforms",true), prefs.getBoolean("requests_visible",true), status, HomeExperience.parse(runCatching { JSONObject(prefs.getString("experience","{}").orEmpty()) }.getOrNull()))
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
        val service = n.optJSONObject("service_status")
        val mode = service?.optString("mode", "normal") ?: "normal"
        if (mode !in setOf("normal", "maintenance", "update")) throw IOException("Invalid service mode")
        val status = if (mode == "normal") PanelServiceStatus() else {
            val time = service?.optLong("server_time",0L) ?: 0L
            val end = service?.optLong("ends_at",0L) ?: 0L
            if (time <= 0L || end < time || end - time > 604800L) throw IOException("Invalid service deadline")
            PanelServiceStatus(mode, service?.optString("message").orEmpty().take(240),
                (end-time)*1000L, SystemClock.elapsedRealtime())
        }
        val result = PanelInterface(icons.optBoolean("show_live",true),icons.optBoolean("show_movies",true),
            icons.optBoolean("show_series",true),n.optBoolean("customer_requests"),n.optBoolean("managed_playlists"),n.optBoolean("smart_routing"), icons.optBoolean("show_content_counts",false), icons.optBoolean("show_platforms",true), icons.optBoolean("show_requests",true), status, HomeExperience.parse(n.optJSONObject("experience")))
        context.getSharedPreferences("wajed_interface",Context.MODE_PRIVATE).edit()
            .putBoolean("live",result.live).putBoolean("movies",result.movies).putBoolean("series",result.series)
            .putBoolean("requests",result.requests).putBoolean("playlists",result.playlists).putBoolean("routing",result.routing).putBoolean("content_counts",result.contentCounts).putBoolean("platforms",result.platforms).putBoolean("requests_visible",result.requestsVisible)
            .putString("experience", n.optJSONObject("experience")?.toString() ?: "{}")
            .putString("service_mode",status.mode).putString("service_message",status.message)
            .putLong("service_remaining",status.remainingAtSyncMs).putLong("service_elapsed",status.syncedElapsedMs)
            .putLong("service_wall",System.currentTimeMillis()).apply()
        return result
    }

    suspend fun followedSeries(context: Context, library: List<MediaItem>): List<MediaItem> {
        if (!hasManagedSession(context)) return emptyList()
        val result = post(context, "series-follow.php", JSONObject().put("action", "list"))
        if (!result.optBoolean("ok")) throw IOException("Follow unavailable")
        val rows = result.optJSONArray("items") ?: return emptyList()
        val keys = (0 until rows.length()).mapNotNull { i -> rows.optJSONObject(i)?.let { it.optString("source") to it.optString("series_id") } }.toSet()
        return withContext(Dispatchers.Default) {
            val hashes = mutableMapOf<String,String>()
            library.filter { item ->
                if (item.kind != MediaKind.SERIES || !item.sourceKey.contains('|')) false else {
                    val source = item.sourceKey.substringBeforeLast('|').trimEnd('/')
                    val hash = hashes.getOrPut(source) { MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) } }
                    (hash to item.id) in keys
                }
            }
        }
    }

    suspend fun reportExperience(context: Context, data: JSONObject) {
        if (hasManagedSession(context)) post(context, "app-performance.php", data)
    }

    suspend fun seriesFollow(context: Context, series: MediaItem, action: String): FollowStatus {
        if (!hasManagedSession(context) || series.kind != MediaKind.SERIES ||
            !series.id.matches(Regex("[0-9]{1,20}")) || !series.sourceKey.contains('|')) return FollowStatus(false,false)
        val source=series.sourceKey.substringBeforeLast('|').trimEnd('/')
        if (!(source.startsWith("https://") || source.startsWith("http://"))) return FollowStatus(false,false)
        val hash=MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
        val result=post(context,"series-follow.php",JSONObject().put("source",hash).put("series_id",series.id).put("action",action))
        if(!result.optBoolean("ok")) throw IOException("Follow unavailable")
        return FollowStatus(result.optBoolean("available"),result.optBoolean("following"))
    }

    /** Only the provider expiry and an account fingerprint are sent; no login password. */
    suspend fun reportXtreamExpiry(context: Context, key: String, expiry: Long?, managed: Boolean): Boolean {
        if (!hasManagedSession(context)) return false
        val json=JSONObject().put("account_key",key).put("expiry",expiry ?: JSONObject.NULL).put("managed",managed)
        val result=post(context,"xtream-expiry.php",json)
        if (!result.optBoolean("ok")) throw IOException("Expiry report unavailable")
        return result.optBoolean("enabled")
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

    data class PlatformPage(val epoch:String,val next:Long,val more:Boolean,val reset:Boolean,val rows:List<com.goldeniptv.player.data.model.CentralPlatformRow>)
    suspend fun platformIndex(context:Context,epoch:String,since:Long):PlatformPage {
        check(hasManagedSession(context))
        val response=post(context,"platform-index.php",JSONObject().put("epoch",epoch).put("since",since))
        val current=response.optString("epoch");val next=response.optLong("next",-1)
        if(!response.optBoolean("ok")||!Regex("[a-f0-9]{32}").matches(current)||next<0)throw IOException("Invalid central index")
        val data=response.optJSONArray("rows")?:throw IOException("Invalid central index rows")
        if(data.length()>2000)throw IOException("Central index page too large")
        val rows=buildList {
            for(i in 0 until data.length()) {
                val r=data.getJSONObject(i);val id=r.optString("id");val kind=r.optString("kind")
                if(!Regex("[a-f0-9]{64}").matches(id)||kind !in setOf("movie","tv"))throw IOException("Invalid central index identity")
                val active=r.optBoolean("active");val p=r.optJSONArray("providers")?:JSONArray()
                val providers=if(active)(0 until p.length()).map { p.getString(it) }.filter { it in setOf("Shahid","Netflix","WATCH IT","STARZPLAY","Disney+","Yango Play") } else emptyList()
                add(com.goldeniptv.player.data.model.CentralPlatformRow(id,kind,r.optString("title"),r.optInt("year"),r.optInt("tmdb_id"),r.optString("imdb_id"),r.optString("original_title"),providers,r.optLong("added"),active&&r.optBoolean("manual"),r.optString("display_title").take(500),r.optDouble("rating",Double.NaN).takeIf{active&&it.isFinite()&&it in 0.0..10.0}))
            }
        }
        return PlatformPage(current,next,response.optBoolean("more"),response.optBoolean("reset"),rows)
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
                    n.optString("category_name").takeUnless { it == "null" }.orEmpty(), n.optInt("season_number"), n.optInt("episode_number")))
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




