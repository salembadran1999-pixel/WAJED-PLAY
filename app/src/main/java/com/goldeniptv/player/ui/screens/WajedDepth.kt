package com.goldeniptv.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** Shared violet glass surfaces; no external renderer, blur, or animated background. */
internal fun wajedStageBrush(): Brush = Brush.verticalGradient(
    0f to Color(0xFF27153E), .40f to Color(0xFF10091E), 1f to Color(0xFF080510)
)

internal fun wajedDepthFace(focused: Boolean = false, selected: Boolean = false): Brush =
    when {
        focused -> Brush.verticalGradient(
            0f to Color(0xFF8955B0), .18f to Color(0xFF664080),
            .62f to Color(0xFF382048), 1f to Color(0xFF241030)
        )
        selected -> Brush.verticalGradient(
            0f to Color(0xFF503069), .20f to Color(0xFF3C2154),
            .65f to Color(0xFF251633), 1f to Color(0xFF1B0E26)
        )
        else -> Brush.verticalGradient(
            0f to Color(0xFF39284C), .12f to Color(0xFF291D3A),
            .55f to Color(0xFF1A1228), 1f to Color(0xFF120C1C)
        )
    }

internal fun wajedDepthRim(focused: Boolean = false, selected: Boolean = false): Brush =
    when {
        focused -> Brush.linearGradient(
            listOf(Color.White, Color(0xFFE9A8FF), Color(0xFFB85BFA), Color(0xFFFFAC5C))
        )
        selected -> Brush.linearGradient(
            listOf(Color(0xFFE8B9FF), Color(0xFFA76ED7), Color(0xFF5A3B83))
        )
        else -> Brush.linearGradient(
            listOf(Color(0xFF9C77BB), Color(0xFF5F427D), Color(0xFF2B1C42))
        )
    }

/**
 * Inset bevel: a lit upper surface and a darker lower edge. The outline is
 * drawn over the content but inset, so it doesn't change the hit/focus bounds.
 */
internal fun Modifier.wajedBevel(radius: Dp, focused: Boolean = false): Modifier = drawWithCache {
    val inset = 1.5.dp.toPx()
    val width = 1.dp.toPx()
    val r = (radius.toPx() - inset).coerceAtLeast(0f)
    val bevel = Brush.verticalGradient(
        0f to (if (focused) Color(0xCFFFFFFF) else Color(0x80E8C9FF)),
        .30f to Color.Transparent,
        .68f to Color.Transparent,
        1f to Color(0xB7000000)
    )
    onDrawWithContent {
        drawContent()
        if (size.width > inset * 2 && size.height > inset * 2) {
            drawRoundRect(
                brush = bevel,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width)
            )
        }
    }
}

/**
 * The selected tile gently lifts out of the screen. Only focus state changes
 * animate; idle tiles don't run a timer. The effect never applies to video.
 */
@Composable
internal fun Modifier.wajedLift(focused: Boolean, surfaceShape: Shape, compactMotion: Boolean = false): Modifier {
    val lift by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 100),
        label = "wajedFocusLift"
    )
    // Keep idle rows flat at the GPU layer level; their painted bevel still gives depth.
    if (!focused && lift < .001f) return this
    val amount = if (compactMotion) .028f else .038f
    return this.zIndex(if (focused || lift > .02f) 1f else 0f)
        .graphicsLayer {
            scaleX = 1f + amount * lift
            scaleY = 1f + amount * lift
            rotationX = -1.6f * lift
            rotationY = 2.2f * lift
            cameraDistance = 28.dp.toPx()
            shadowElevation = (7f * lift).dp.toPx()
            this.shape = surfaceShape
            clip = false
        }
}

/** Small raised glyph with violet extrusion and a bright face. */
@Composable
internal fun WajedRaisedIcon(
    icon: ImageVector, size: Dp, focused: Boolean,
    modifier: Modifier = Modifier, description: String? = null,
    plate: Boolean = true
) {
    val shape = RoundedCornerShape(size * .28f)
    val glyph = if (plate) size * .65f else size * .83f
    val depth = if (size >= 40.dp) 3.dp else 1.5.dp
    Box(
        modifier.size(size).then(
            if (plate) Modifier.background(wajedDepthFace(focused, true), shape)
                .border(1.dp, wajedDepthRim(focused, true), shape).wajedBevel(size * .28f, focused)
            else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(glyph).offset(x = depth, y = depth),
            tint = Color(0xFF3D1C65))
        Icon(icon, null, Modifier.size(glyph).offset(x = depth * .5f, y = depth * .5f),
            tint = if (focused) Color(0xFFD479FF) else Color(0xFFA66CF0))
        Icon(icon, description, Modifier.size(glyph),
            tint = if (focused) Color(0xFFFFF4E9) else Color(0xFFF0D9FF))
    }
}
