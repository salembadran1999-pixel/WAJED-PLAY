package com.goldeniptv.player.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.goldeniptv.player.ui.theme.WajedInk

internal fun premiumGlass(focused: Boolean, active: Boolean = false): Brush =
    Brush.verticalGradient(listOf(
        if (focused || active) Color(0xD94B2055) else Color(0xBF462440),
        Color(0xDF221129), Color(0xE51B0A25)
    ))

internal fun premiumRim(focused: Boolean, active: Boolean = false): Brush =
    Brush.verticalGradient(listOf(
        if (focused || active) Color(0xFFFFE5A2) else Color(0xD4C192C8),
        if (focused || active) Color(0xFFFFBF38) else Color(0xA77D4D91),
        if (focused || active) Color(0xFFFF32C9) else Color(0xA78F4A9F)
    ))

@Composable
internal fun Modifier.premiumNeon(focused: Boolean, shape: Shape): Modifier {
    val elevation by animateDpAsState(if (focused) 8.dp else 0.dp, tween(150), label = "premium-neon")
    return this.shadow(elevation, shape = shape, clip = false,
        ambientColor = WajedInk.magenta, spotColor = WajedInk.focus)
}
