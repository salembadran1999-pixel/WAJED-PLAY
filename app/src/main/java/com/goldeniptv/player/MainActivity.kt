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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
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

        // If this installation already has an activated GOLDEN profile, retry
        // device registration on app start. The registrar never logs the token.
        GoldenDeviceRegistrar.registerForActiveProfile(this)
    }

    private val viewModel: GoldenViewModel by viewModels()

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Render the branded first frame before optional Cast/notification setup.
        setContent {
            GoldenTheme {
                GoldenApp(viewModel)
                LaunchedEffect(Unit) {
                    withFrameNanos { }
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
                }
            }
        }
    }

    override fun onStop() {
        viewModel.lockParental()
        super.onStop()
    }
}
