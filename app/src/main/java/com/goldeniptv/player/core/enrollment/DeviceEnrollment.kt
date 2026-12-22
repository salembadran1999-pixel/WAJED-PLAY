package com.goldeniptv.player.core.enrollment

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.core.security.CredentialVault
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object DeviceEnrollment {
    private val http = OkHttpClient.Builder().withWajedUserAgent().followRedirects(false).followSslRedirects(false)
        .callTimeout(10, TimeUnit.SECONDS).build()
    private fun prefs(context: Context) = context.getSharedPreferences("wajed_remote_v1", Context.MODE_PRIVATE)
    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }

    // Locally administered display identifier. Never use as an authentication credential.
    @Synchronized
    fun supportReference(context: Context): String {
        val store = prefs(context)
        store.getString("address", null)?.let { return it }
        val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" && it.any { c -> c != '0' } }
            ?: UUID.randomUUID().toString()
        val bytes = hash("wajed-play/v1/${context.packageName}/$id").copyOf(6)
        bytes[0] = ((bytes[0].toInt() and 252) or 2).toByte()
        return bytes.hex().uppercase().chunked(2).joinToString(":").also {
            store.edit().putString("address", it).apply()
        }
    }

    private var cachedProof: String? = null
    @Synchronized
    private fun proof(context: Context): String {
        cachedProof?.let { return it }
        val store = prefs(context)
        val vault = CredentialVault(context)
        val saved = store.getString("proof", null)
        val token = if (saved != null) vault.decryptFromStorage(saved) else {
            val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }.hex()
            check(store.edit().putString("proof",vault.encryptForStorage(fresh)).commit())
            fresh
        }
        cachedProof = token
        return token
    }

    fun supportLink(code: String) = "https://wa.me/96598565457?text=" +
        Uri.encode("مرحباً، أحتاج إلى تفعيل WAJED PLAY. عنوان واجد: $code")

    class Reply(val state: String, val check: String, val revision: String, val playlist: JSONObject?)

    suspend fun poll(context: Context): Reply = withContext(Dispatchers.IO) {
        val store = prefs(context)
        val secret = proof(context)
        val checkCode = hash(secret).hex().take(6).uppercase()
        val kind = when {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                (context.resources.configuration.uiMode and 15) == 4 -> "android_tv"
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) -> "tv_box"
            context.resources.configuration.smallestScreenWidthDp >= 600 -> "tablet"
            else -> "phone"
        }
        val ack = store.getString("ack", "").orEmpty()
        val data = JSONObject().put("mac",supportReference(context)).put("kind",kind)
            .put("model","${Build.MANUFACTURER} ${Build.MODEL}".take(60))
            .put("ack",ack).put("result",store.getString("result",""))
        val url = BuildConfig.GOLDEN_PANEL_API.toHttpUrl().resolve("wajed-remote.php")!!
        require(url.isHttps)
        val req = Request.Builder().url(url).header("X-Wajed-Device",secret)
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).consumeCancellable { response ->
            if (!response.isSuccessful) return@consumeCancellable Reply(when(response.code) {
                409 -> "conflict"; 404,503 -> "unavailable"; 429 -> "busy"; else -> "offline"
            },checkCode,"",null)
            val json = JSONObject(response.body?.string().orEmpty())
            val state = json.getString("state")
            require(state == "waiting" || state == "ready")
            if (ack.isNotBlank() && store.getString("ack","") == ack)
                store.edit().remove("ack").remove("result").apply()
            Reply(state,checkCode,json.optString("revision"),json.optJSONObject("playlist"))
        }
    }

    fun receipt(context: Context, revision: String, opened: Boolean) {
        prefs(context).edit().putString("ack",revision)
            .putString("result",if (opened) "opened" else "failed").apply()
    }
}
