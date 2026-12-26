package com.goldeniptv.player

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.goldeniptv.player.notifications.GoldenFirebaseService
import android.view.KeyEvent
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import android.util.Log
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import androidx.media3.cast.Cast
import androidx.media3.cast.CastParams
import androidx.media3.common.util.UnstableApi
import com.goldeniptv.player.ui.screens.GoldenApp
import com.goldeniptv.player.ui.theme.GoldenTheme
import com.goldeniptv.player.ui.viewmodel.GoldenViewModel
import com.goldeniptv.player.notifications.GoldenDeviceRegistrar

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.d("GOLDEN_FCM", "Notification permission granted: $granted")
        }

    private fun initializeGoldenNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

    }

    private var lastRegistrationAttempt = 0L
    private val pendingNotice = mutableIntStateOf(0)
    private val pendingWatch = mutableStateOf(false)
    private fun readNotice(intent: Intent?) {
        pendingWatch.value = intent?.getBooleanExtra("watch_now", false) == true
        pendingNotice.intValue = intent?.getStringExtra("notification_id")?.toIntOrNull()?.takeIf { it > 0 } ?: 0
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotice(intent)
    }

    private val viewModel: GoldenViewModel by viewModels()

    private var uiSounds: UiSoundEffects? = null
    private fun canPlayUiSound() = viewModel.uiState.value.selectedItem == null && !isFinishing

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && canPlayUiSound()) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> uiSounds?.play("move")
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> uiSounds?.play("ok")
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> uiSounds?.play("back")
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readNotice(intent)
        GoldenFirebaseService.ensureChannel(this)
        volumeControlStream = AudioManager.STREAM_MUSIC
        // The root keeps controls in safe insets; artwork may draw behind system bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // Render the branded first frame before optional Cast/notification setup.
        setContent {
            GoldenTheme {
                GoldenApp(viewModel, pendingNotice.intValue, pendingWatch.value) { pendingNotice.intValue = 0; pendingWatch.value = false; intent?.removeExtra("notification_id"); intent?.removeExtra("watch_now") }
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    uiSounds = runCatching { UiSoundEffects(this@MainActivity, ::canPlayUiSound) }.getOrNull()
                    if (savedInstanceState == null) uiSounds?.startup()
                    // Storage is required; optional Cast/registration must not delay the first screen.
                    snapshotFlow { viewModel.uiState.value.startupReady }.first { it }
                    withFrameNanos { }
                    runCatching {
                        Cast.getSingletonInstance(applicationContext).initialize(
                            CastParams.Builder()
                                .setRemoteToLocalEnabled(true)
                                .setShowSystemOutputSwitcherOnCastButtonClick(true)
                                .build()
                        )
                    }
                    runCatching { initializeGoldenNotifications() }
                    lastRegistrationAttempt = android.os.SystemClock.elapsedRealtime()
                    withContext(Dispatchers.IO) {
                        runCatching { GoldenDeviceRegistrar.registerForActiveProfile(applicationContext) }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        uiSounds?.resume()
        // Retry registration when a TV returns from standby; do not request the
        // permission again on every resume.
        val now = android.os.SystemClock.elapsedRealtime()
        if (viewModel.uiState.value.startupReady && (lastRegistrationAttempt == 0L || now - lastRegistrationAttempt >= 60_000L)) {
            lastRegistrationAttempt = now
            runCatching { GoldenDeviceRegistrar.registerForActiveProfile(applicationContext) }
        }
    }

    override fun onDestroy() {
        uiSounds?.release()
        uiSounds = null
        super.onDestroy()
    }

    override fun onStop() {
        uiSounds?.pause()
        viewModel.lockParental()
        super.onStop()
    }
}
