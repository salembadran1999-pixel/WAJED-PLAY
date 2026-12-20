package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

private val stage = Brush.verticalGradient(
    0f to Color(0xFF260D39), .54f to WajedInk.canvas, 1f to Color(0xFF10041B)
)
private val restingFace = Brush.verticalGradient(listOf(Color(0xFF29123B), WajedInk.panel))
private val selectedFace = Brush.verticalGradient(listOf(WajedInk.selected, Color(0xFF321644)))
private val focusFace = Brush.verticalGradient(listOf(WajedInk.focusPanel, WajedInk.selected))
private val restingEdge = Brush.verticalGradient(listOf(WajedInk.line, Color(0xFF4D2C60)))
private val selectedEdge = Brush.verticalGradient(listOf(Color(0xFFC17CE1), Color(0xFF89549E)))
private val focusEdge = Brush.verticalGradient(listOf(Color(0xFFFFE59C), WajedInk.focus))

internal fun wajedStageBrush(): Brush = stage

internal fun wajedDepthFace(focused: Boolean = false, selected: Boolean = false): Brush =
    when { focused -> focusFace; selected -> selectedFace; else -> restingFace }

internal fun wajedDepthRim(focused: Boolean = false, selected: Boolean = false): Brush =
    when { focused -> focusEdge; selected -> selectedEdge; else -> restingEdge }

// Keep one crisp focus outline. No highlights over video or posters.
internal fun Modifier.wajedBevel(radius: Dp, focused: Boolean = false): Modifier =
    if (focused) background(Color.White.copy(alpha = .025f), RoundedCornerShape(radius)) else this

@Composable
internal fun Modifier.wajedLift(focused: Boolean, surfaceShape: Shape, compactMotion: Boolean = false): Modifier {
    val lift by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "wajedFocusLift"
    )
    // Resting rows need no graphics layer.
    if (!focused && lift < .001f) return this
    val amount = if (compactMotion) .009f else .016f
    return this.zIndex(if (focused || lift > .02f) 1f else 0f)
        .graphicsLayer {
            scaleX = 1f + amount * lift
            scaleY = 1f + amount * lift
            shadowElevation = (4f * lift).dp.toPx()
            this.shape = surfaceShape
            clip = false
        }
}

@Composable
internal fun WajedRaisedIcon(
    icon: ImageVector, size: Dp, focused: Boolean,
    modifier: Modifier = Modifier, description: String? = null,
    plate: Boolean = true
) {
    val shape = RoundedCornerShape(size * .31f)
    val tint = if (focused) WajedInk.focus else WajedInk.violet
    Box(modifier.size(size).then(
        if (plate) Modifier.background(tint.copy(alpha = if (focused) .17f else .105f), shape)
        else Modifier
    ), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(size * (if (plate) .62f else .78f)), tint = tint)
    }
}
