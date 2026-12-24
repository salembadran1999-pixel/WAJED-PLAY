package com.goldeniptv.player.notifications

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import com.goldeniptv.player.BuildConfig
import kotlinx.coroutines.*
import org.json.JSONObject

internal object ExperienceReports {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ticks = mutableMapOf<String, Long>()
    fun send(context: Context, event: String, fields: JSONObject = JSONObject()) {
        val app = context.applicationContext
        val now = SystemClock.elapsedRealtime()
        synchronized(ticks) {
            val last = ticks[event]
            if (last != null && now - last < (if (event == "heartbeat") 55_000L else 5_000L)) return
            ticks[event] = now
        }
        fields.put("event", event).put("version", BuildConfig.VERSION_NAME)
            .put("android", Build.VERSION.SDK_INT)
            .put("tv", app.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK))
            .put("model", (Build.MANUFACTURER + " " + Build.MODEL).take(80))
        scope.launch {
            try { PanelMessages.reportExperience(app, fields) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* older panels or offline sessions: never block UI */ }
        }
    }
}
