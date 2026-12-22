package com.goldeniptv.player.notifications

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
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

/** Native V2 enrollment for each WAJED PLAY installation. */
object GoldenDeviceRegistrar {
    private const val TAG = "GOLDEN_DEVICE"
    private const val PREFS_NAME = "golden_fcm_registration"
    private const val KEY_DEVICE_ID = "device_id"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder().withWajedUserAgent().followRedirects(false).followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private var lastDirectEnrollmentAt=0L
    /** Activation authentication must not depend on Firebase or Google Play services on TVs. */
    @Synchronized
    fun ensurePanelEnrollment(context:Context, force:Boolean=false) {
        val appContext=context.applicationContext
        if(!force && PanelMessages.hasManagedSession(appContext))return
        val code=activeActivationCode(appContext)?:return
        val now=android.os.SystemClock.elapsedRealtime()
        if(lastDirectEnrollmentAt!=0L && now-lastDirectEnrollmentAt<30_000L)return
        lastDirectEnrollmentAt=now
        registerToken(appContext,code,"")
    }

    fun registerForActiveProfile(context: Context, refreshedToken: String? = null) {
        val appContext = context.applicationContext
        val activationCode = activeActivationCode(appContext) ?: return
        if (!refreshedToken.isNullOrBlank()) {
            registerToken(appContext, activationCode, refreshedToken)
        } else {
            requestFcmAndRegister(appContext, activationCode)
        }
    }

    fun registerWithActivationCode(context: Context, activationCode: String) {
        val appContext = context.applicationContext
        if (activationCode.isBlank()) return
        requestFcmAndRegister(appContext, activationCode)
    }

    private fun requestFcmAndRegister(context: Context, activationCode: String) {
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> registerToken(context, activationCode, token.orEmpty()) }
                .addOnFailureListener { error ->
                    Log.w(TAG, "FCM unavailable; enrolling device without push token", error)
                    registerToken(context, activationCode, "")
                }
        } catch (error: Exception) {
            Log.w(TAG, "FCM initialization failed; enrolling device without push token", error)
            registerToken(context, activationCode, "")
        }
    }

    private fun activeActivationCode(context: Context): String? = runCatching {
        val vault = CredentialVault(context)
        val activeId = vault.activeProfileId()
        vault.readProfiles().firstOrNull { it.id == activeId }
            ?.activationCode?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).commit()
        return created
    }

    private fun deviceType(context: Context): String {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (isTv) return "android_tv"
        return if (context.resources.configuration.smallestScreenWidthDp >= 600) "tablet" else "phone"
    }

    private fun registerToken(context: Context, activationCode: String, fcmToken: String) {
        if (BuildConfig.GOLDEN_DEVICE_REGISTER_API.isBlank()) return
        ioScope.launch {
            try {
                val appContext = context.applicationContext
                val vault = CredentialVault(appContext)
                val profileId = vault.activeProfileId()
                val authToken = vault.readDeviceAuthToken()
                val payload = JSONObject()
                    .put("activation_code", activationCode)
                    .put("fcm_token", fcmToken)
                    .put("device_name", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100))
                    .put("device_id", deviceId(appContext))
                    .put("app_version", BuildConfig.VERSION_NAME)
                    .put("manufacturer", Build.MANUFACTURER.orEmpty().take(100))
                    .put("model", Build.MODEL.orEmpty().take(150))
                    .put("device_type", deviceType(appContext))
                    .put("os_version", Build.VERSION.RELEASE.orEmpty().take(50))

                val requestBuilder = Request.Builder()
                    .url(BuildConfig.GOLDEN_DEVICE_REGISTER_API)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Accept", "application/json")
                if (!authToken.isNullOrBlank()) requestBuilder.header("Authorization", "Bearer $authToken")

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    val responseText = response.body?.string().orEmpty()
                    val result = runCatching { JSONObject(responseText) }.getOrNull()
                    val issuedToken = result?.optString("device_token").orEmpty().lowercase()
                    val registered = response.isSuccessful && result?.optBoolean("ok") == true &&
                        issuedToken.matches(Regex("^[a-f0-9]{64}$"))
                    if (registered && vault.activeProfileId() == profileId && activeActivationCode(appContext) == activationCode.trim()) {
                        vault.saveDeviceAuthToken(issuedToken)
                        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                            .putString("registered_profile_id", profileId)
                            .putLong("last_registered_at", System.currentTimeMillis())
                            .putInt("enrollment_version", result?.optInt("enrollment_version", 2) ?: 2)
                            .apply()
                        Log.i(TAG, "Native V2 device enrollment succeeded")
                        // Separate optional metadata endpoint; failure must not undo registration.
                        try {
                            PanelMessages.metadata(appContext, JSONObject()
                                .put("manufacturer",Build.MANUFACTURER.orEmpty().take(100))
                                .put("model",Build.MODEL.orEmpty().take(150))
                                .put("device_type",deviceType(appContext))
                                .put("os_version",Build.VERSION.RELEASE.orEmpty().take(50))
                                .put("app_version",BuildConfig.VERSION_NAME)
                                .put("device_name","${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100)))
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { /* Optional endpoint may be disabled. */ }

                    } else {
                        val errorCode = result?.optString("error").orEmpty().ifBlank { "http_${response.code}" }
                        Log.w(TAG, "Device enrollment rejected: $errorCode")
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "Device enrollment failed; it will retry on next launch or FCM refresh", error)
            }
        }
    }
}
