package com.goldeniptv.player

import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import android.util.Log
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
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
            runCatching {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }.onFailure { error ->
                Log.w("WAJED_STARTUP", "Notification permission request could not be started", error)
            }
        }

        // Notifications are optional. A Firebase/FCM setup problem must never
        // prevent the player UI from opening.
        runCatching {
            GoldenDeviceRegistrar.registerForActiveProfile(this)
        }.onFailure { error ->
            Log.w("WAJED_STARTUP", "FCM registration initialization failed; app startup will continue", error)
        }
    }

    private val viewModel: GoldenViewModel by viewModels()

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Let Android and Compose adapt the interface to portrait, landscape and TV displays.
        runCatching {
            Cast.getSingletonInstance(applicationContext).initialize(
                CastParams.Builder()
                    .setRemoteToLocalEnabled(true)
                    .setShowSystemOutputSwitcherOnCastButtonClick(true)
                    .build()
            )
        }
        setContent {
            GoldenTheme {
                GoldenApp(viewModel)
            }
        }

        // Run optional permission/FCM setup after the first UI frame is queued.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) initializeGoldenNotifications()
        }
    }

    override fun onStop() {
        viewModel.lockParental()
        super.onStop()
    }
}
