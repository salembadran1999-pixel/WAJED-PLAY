package com.goldeniptv.player.ui.screens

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
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF07040D))) {
        val compact = maxHeight < 420.dp
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.radialGradient(
                colors = listOf(Color(0xFF34174E), Color(0xFF11091E), Color(0xFF07040D)),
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
                Modifier.size(if (compact) 100.dp else 146.dp), contentScale = ContentScale.Fit)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("WAJED", fontWeight = FontWeight.Black, color = Color.White,
                    fontSize = if (compact) 23.sp else 30.sp, letterSpacing = 1.sp)
                Text("PLAY", fontWeight = FontWeight.Black, color = Color(0xFFFFA53A),
                    fontSize = if (compact) 23.sp else 30.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(if (compact) 1.dp else 8.dp))
            WajedDotLoader(Modifier.size(if (compact) 40.dp else 52.dp))
            Text(message?.takeIf { it.isNotBlank() } ?: "جارٍ تحميل القنوات والأفلام والمسلسلات…",
                color = Color(0xFFD9C5EA), fontSize = if (compact) 12.sp else 15.sp,
                textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun WajedDotLoader(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "startup-spinner")
    val phase by transition.animateFloat(0f, 12f,
        animationSpec = infiniteRepeatable(tween(1050, easing = LinearEasing)),
        label = "startup-phase")
    Canvas(modifier) {
        val orbit = size.minDimension * .34f
        for (i in 0 until 12) {
            val angle = (2 * PI * i / 12 - PI / 2)
            val trailing = (phase - i + 12f) % 12f
            val strength = (1f - trailing / 12f).coerceIn(.16f, 1f)
            drawCircle(
                color = (if (trailing < 2f) Color(0xFFFFA53A) else Color(0xFFD58CFF)).copy(alpha = strength),
                radius = size.minDimension * (.036f + .041f * strength),
                center = Offset(center.x + cos(angle).toFloat() * orbit, center.y + sin(angle).toFloat() * orbit)
            )
        }
    }
}
