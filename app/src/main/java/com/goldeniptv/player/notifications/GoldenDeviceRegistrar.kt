package com.goldeniptv.player.notifications

import android.content.Context
import android.os.Build
import android.util.Log
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.core.security.CredentialVault
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Registers this Android installation with GOLDEN Host Manager. */
object GoldenDeviceRegistrar {
    private const val TAG = "GOLDEN_DEVICE"
    private const val PREFS_NAME = "golden_fcm_registration"
    private const val KEY_DEVICE_ID = "device_id"

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    /** Called at startup: retries registration if an activated profile is saved. */
    fun registerForActiveProfile(context: Context, refreshedToken: String? = null) {
        val appContext = context.applicationContext
        val activationCode = activeActivationCode(appContext) ?: return
        if (!refreshedToken.isNullOrBlank()) {
            registerToken(appContext, activationCode, refreshedToken)
            return
        }

        val tokenTask = runCatching { FirebaseMessaging.getInstance().token }
            .getOrElse { error ->
                Log.w(TAG, "Firebase Messaging is not available; registration will retry later", error)
                return
            }
        tokenTask
            .addOnSuccessListener { token ->
                if (token.isNotBlank()) {
                    registerToken(appContext, activationCode, token)
                }
            }
            .addOnFailureListener { error ->
                Log.w(TAG, "Unable to obtain FCM token; registration will retry later", error)
            }
    }

    /** Called only after the GOLDEN activation flow has succeeded. */
    fun registerWithActivationCode(context: Context, activationCode: String) {
        val appContext = context.applicationContext
        if (activationCode.isBlank()) return

        val tokenTask = runCatching { FirebaseMessaging.getInstance().token }
            .getOrElse { error ->
                Log.w(TAG, "Firebase Messaging is not available; registration will retry later", error)
                return
            }
        tokenTask
            .addOnSuccessListener { token ->
                if (token.isNotBlank()) {
                    registerToken(appContext, activationCode, token)
                }
            }
            .addOnFailureListener { error ->
                Log.w(TAG, "Unable to obtain FCM token after activation; registration will retry on next launch", error)
            }
    }

    private fun activeActivationCode(context: Context): String? = runCatching {
        val vault = CredentialVault(context)
        val activeId = vault.activeProfileId()
        vault.readProfiles().firstOrNull { it.id == activeId }
            ?.activationCode
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    private fun registerToken(context: Context, activationCode: String, token: String) {
        if (BuildConfig.WAJED_DEVICE_REGISTER_API.isBlank()) return

        ioScope.launch {
            try {
                val appContext = context.applicationContext
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val payload = JSONObject()
                    .put("activation_code", activationCode)
                    .put("fcm_token", token)
                    .put("device_name", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100))
                    .put("device_id", deviceId(appContext))
                    .put("app_version", BuildConfig.VERSION_NAME)

                val request = Request.Builder()
                    .url(BuildConfig.WAJED_DEVICE_REGISTER_API)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val responseText = response.body?.string().orEmpty()
                    val result = runCatching { JSONObject(responseText) }.getOrNull()
                    val registered = response.isSuccessful && result?.optBoolean("ok") == true
                    if (registered) {
                        prefs.edit()
                            .putLong("last_registered_at", System.currentTimeMillis())
                            .apply()
                        Log.i(TAG, "Device registration succeeded")
                    } else {
                        // Do not log the response body: it may contain server details.
                        val errorCode = result?.optString("error").orEmpty().ifBlank { "http_${response.code}" }
                        Log.w(TAG, "Device registration rejected: $errorCode")
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "Device registration failed; it will retry on next app launch or token refresh", error)
            }
        }
    }
}
