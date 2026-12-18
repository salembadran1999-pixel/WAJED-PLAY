package com.goldeniptv.player.notifications

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.core.security.CredentialVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Best-effort telemetry; never blocks playback or applies a route returned by the API. */
internal object PlaybackReportClient {
    private const val TAG = "WAJED_PLAYBACK_REPORT"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var lastAttemptAt = -1L
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun send(context: Context, hostId: Int, success: Boolean, errorType: String? = null) {
        if (hostId <= 0) return
        val app = context.applicationContext
        val observedAt = SystemClock.elapsedRealtime()
        scope.launch {
            mutex.withLock {
                try {
                    // Ignore old queued evidence; avoid exceeding the API's five-second cooldown.
                    val now = SystemClock.elapsedRealtime()
                    if (now - observedAt > 5_000L) return@withLock
                    if (lastAttemptAt >= 0L && now - lastAttemptAt < 6_000L) return@withLock
                    val token = CredentialVault(app).readDeviceAuthToken() ?: return@withLock
                    if (!token.matches(Regex("^[a-f0-9]{64}$"))) return@withLock
                    val body = JSONObject()
                        .put("host_id", hostId)
                        .put("result", if (success) "success" else "failure")
                        .put("check_type", "playback")
                    if (!success && errorType != null) body.put("error_type", errorType)
                    val request = Request.Builder()
                        .url(BuildConfig.GOLDEN_PANEL_API.substringBeforeLast('/') + "/report-connection.php")
                        .header("Authorization", "Bearer $token")
                        .header("Accept", "application/json")
                        .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    lastAttemptAt = now
                    http.newCall(request).execute().use { response ->
                        Log.d(TAG, "Playback report HTTP " + response.code)
                    }
                } catch (_: Exception) {
                    // Never log tokens, URLs, credentials or response bodies.
                    Log.d(TAG, "Playback report unavailable")
                }
            }
        }
    }
}
