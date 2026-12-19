package com.goldeniptv.player.ui.screens

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager

/** TV, Android boxes without Leanback, and phones using a keyboard/remote. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WajedRemoteMode(): Boolean {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION ||
        LocalInputModeManager.current.inputMode == InputMode.Keyboard
}

/** Request focus after the destination is placed, never steal touch focus. */
@Composable
internal fun WajedInitialFocus(requester: FocusRequester, enabled: Boolean) {
    LaunchedEffect(requester, enabled) {
        if (enabled) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }
}
