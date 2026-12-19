package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.goldeniptv.player.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Branded indeterminate startup; it goes away only when the real work completes. */
@Composable
internal fun WajedStartupScreen(message: String?) {
    BoxWithConstraints(Modifier.fillMaxSize().background(WajedInk.canvas)) {
        val compact = maxHeight < 420.dp
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.radialGradient(
                colors = listOf(WajedInk.selected, WajedInk.canvas, WajedInk.canvas),
                center = Offset(size.width * .5f, size.height * .27f),
                radius = maxOf(size.width * .55f, size.height * .65f)
            ))
        }
        Column(
            Modifier.align(Alignment.Center).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 17.dp)
        ) {
            Image(painterResource(R.drawable.wajed_brand_mark), "WAJED PLAY",
                Modifier.size(if (compact) 82.dp else 120.dp), contentScale = ContentScale.Fit)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("WAJED", fontWeight = FontWeight.Black, color = Color.White,
                    fontSize = if (compact) 23.sp else 30.sp, letterSpacing = 1.sp)
                Text("PLAY", fontWeight = FontWeight.Black, color = WajedInk.amber,
                    fontSize = if (compact) 23.sp else 30.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(if (compact) 1.dp else 8.dp))
            WajedDotLoader(Modifier.size(if (compact) 40.dp else 52.dp))
            Text(message?.takeIf { it.isNotBlank() } ?: "جارٍ تحميل القنوات والأفلام والمسلسلات…",
                color = WajedInk.muted, fontSize = if (compact) 12.sp else 15.sp,
                textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun WajedDotLoader(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "startup-spinner")
    val phase by transition.animateFloat(0f, 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "startup-phase")
    Canvas(modifier) {
        val stroke = size.minDimension * .085f
        val diameter = size.minDimension - stroke * 3
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(WajedInk.line, radius = diameter / 2, style = style)
        drawArc(WajedInk.violet, phase, 250f, false, topLeft = topLeft, size = arcSize, style = style)
        drawArc(WajedInk.amber, phase + 250f, 28f, false, topLeft = topLeft, size = arcSize, style = style)
    }
}