package com.goldeniptv.player.notifications

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.core.security.CredentialVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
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
    private val lastAttemptAt = mutableMapOf<Int, Long>()
    private val http = OkHttpClient.Builder().withWajedUserAgent()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()


    data class Route(val id: Int, val base: String)

    fun send(context: Context, hostId: Int, success: Boolean, errorType: String? = null, mediaKind: String = "unknown") {
        val app = context.applicationContext
        scope.launch { submit(app, hostId, success, errorType, mediaKind) }
    }

    suspend fun submit(context: Context, hostId: Int, success: Boolean, errorType: String?, mediaKind: String = "unknown"): Route? =
        withContext(Dispatchers.IO) {
            val observed = SystemClock.elapsedRealtime()
            mutex.withLock {
                try {
                    val last = lastAttemptAt[hostId]
                    if (last != null) {
                        val wait = 6000L - (SystemClock.elapsedRealtime() - last)
                        if (wait > 0 && success) return@withLock null
                        if (wait > 0) delay(wait)
                    }
                    if (SystemClock.elapsedRealtime() - observed > 12000L) return@withLock null
                    val token = CredentialVault(context.applicationContext).readDeviceAuthToken()
                        ?: return@withLock null
                    if (!token.matches(Regex("^[a-f0-9]{64}$"))) return@withLock null
                    val body = JSONObject().put("host_id", hostId).put("check_type", "playback")
                        .put("result", if (success) "success" else "failure").put("media_kind", mediaKind)
                    if (!success && errorType != null) body.put("error_type", errorType)
                    val request = Request.Builder()
                        .url(BuildConfig.GOLDEN_PANEL_API.substringBeforeLast('/') + "/report-connection.php")
                        .header("Authorization", "Bearer $token")
                        .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
                    lastAttemptAt[hostId] = SystemClock.elapsedRealtime()
                    http.newCall(request).execute().use { response ->
                        Log.d(TAG, "Playback report HTTP " + response.code)
                        if (success || response.code != 201) return@use null
                        val json = JSONObject(response.body?.string().orEmpty())
                        val routing = json.optJSONObject("host_routing") ?: return@use null
                        if (json.opt("ok") != true || routing.opt("failover") != true ||
                            routing.optString("reason").contains("shadow", true)) return@use null
                        val selected = routing.optJSONObject("selected_host") ?: return@use null
                        val id = selected.optInt("id")
                        if (id <= 0 || id == hostId) return@use null
                        Route(id, selected.getString("base_url"))
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { Log.d(TAG, "Report unavailable"); null }
            }
        }

    suspend fun verifiedUrl(context: Context, current: Int, route: Route, sourceKey: String,
                            stream: String): String? = withContext(Dispatchers.IO) {
        try {
            val vault = CredentialVault(context.applicationContext)
            val profile = vault.readProfiles().firstOrNull { it.id == vault.activeProfileId() }
                ?: return@withContext null
            val base = sourceKey.substringBefore('|')
            if (sourceKey != "$base|${profile.username}" || profile.activationCode.isBlank()) return@withContext null
            val body = JSONObject().put("username", profile.username).put("password", profile.password)
                .put("activation_code", profile.activationCode).put("excluded_host_ids", JSONArray().put(current))
            val req = Request.Builder().url(BuildConfig.GOLDEN_PANEL_API + "?route=resolve")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            http.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val result = JSONObject(response.body?.string().orEmpty())
                LiveRoute.target(result.opt("ok") == true, current, route.id, result.optInt("host_id"),
                    route.base, result.getString("server_url"), base, stream)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
    }
}
