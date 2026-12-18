package com.goldeniptv.player.core.enrollment

import android.content.Context
import android.net.Uri
import com.goldeniptv.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/** The display code is only a support reference, never a login credential. */
object DeviceEnrollment {
    private val endpoint = BuildConfig.WAJED_ENROLLMENT_URL.toHttpUrlOrNull()?.takeIf { it.isHttps }
    val configured: Boolean get() = endpoint != null
    private val http = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .callTimeout(12, TimeUnit.SECONDS).build()

    @Synchronized
    fun installationId(context: Context): String {
        val prefs = context.getSharedPreferences("wajed_enrollment", Context.MODE_PRIVATE)
        return prefs.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("installation_id", it).apply()
        }
    }

    fun supportReference(context: Context) = installationId(context).replace("-", "").take(12).uppercase()
    fun supportLink(code: String) = "https://wa.me/96598565457?text=" +
        Uri.encode("مرحباً، أحتاج إلى تفعيل WAJED PLAY. كود الجهاز: $code")

    data class Ticket(val code: String, val token: String, val expiresAt: Long)
    sealed interface Result {
        data object Pending : Result
        data object Expired : Result
        data class Approved(val username: String, val password: String, val activationCode: String) : Result
    }

    suspend fun start(context: Context): Ticket {
        val response = post("create", JSONObject().put("installation_id", installationId(context)))
        val code = response.getString("code")
        val token = response.getString("poll_token")
        val seconds = response.getLong("expires_in")
        require(code.matches(Regex("[A-Z0-9]{6,12}")) && token.length >= 32 && seconds in 30..900)
        return Ticket(code, token, android.os.SystemClock.elapsedRealtime() + seconds * 1000)
    }

    suspend fun poll(ticket: Ticket): Result {
        if (android.os.SystemClock.elapsedRealtime() >= ticket.expiresAt) return Result.Expired
        val response = post("poll", JSONObject().put("poll_token", ticket.token))
        return when (response.getString("status")) {
            "pending" -> Result.Pending
            "expired", "cancelled" -> Result.Expired
            "approved" -> Result.Approved(response.getString("username"), response.getString("password"),
                response.getString("activation_code")).also {
                require(it.username.isNotBlank() && it.password.isNotBlank() && it.activationCode.isNotBlank())
            }
            else -> error("Unexpected enrollment status")
        }
    }

    private suspend fun post(action: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val url = requireNotNull(endpoint)
        val request = Request.Builder().url(url)
            .header("Accept", "application/json")
            .post(body.put("action", action).toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(request).execute().use {
            require(it.isSuccessful)
            JSONObject(requireNotNull(it.body).string())
        }
    }
}
