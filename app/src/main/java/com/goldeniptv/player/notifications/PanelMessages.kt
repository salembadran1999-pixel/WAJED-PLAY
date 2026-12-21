package com.goldeniptv.player.notifications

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
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class PanelNotice(val id: Int, val title: String, val body: String, val image: String, val link: String, val button: String, val popup: Boolean)
internal data class PanelTicker(val revision: Long, val messages: List<String>, val speed: Int,
    val visibleSeconds: Int, val gapSeconds: Int, val fontSize: Int, val background: String, val foreground: String)
internal data class PanelUpdate(val version: String, val code: Int, val notes: String, val mandatory: Boolean, val size: Long, val sha: String, val releaseId: Int)

internal object PanelMessages {
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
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

    suspend fun notices(context: Context): List<PanelNotice> {
        val items = post(context,"notification-inbox.php",JSONObject()).optJSONArray("notifications") ?: return emptyList()
        return buildList {
            for (i in 0 until minOf(items.length(),30)) {
                val n = items.optJSONObject(i) ?: continue
                val id = n.optInt("id")
                if (id <= 0) continue
                add(PanelNotice(id,n.optString("title"),n.optString("body"),https(n.optString("image_url")),
                    https(n.optString("action_url")),n.optString("button_text").ifBlank { "فتح الرابط" },n.optString("display_mode") == "popup"))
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
