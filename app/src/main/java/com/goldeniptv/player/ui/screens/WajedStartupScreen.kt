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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import com.goldeniptv.player.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val premiumBrush = Brush.verticalGradient(listOf(Color(0xFF1D082F), Color(0xFF13051F), Color(0xFF230735)))
internal fun wajedPremiumBrush(): Brush = premiumBrush

/** The supplied WAJED artwork is kept separate from controls, never a screenshot. */
@Composable
internal fun WajedBrandLockup(compact: Boolean, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 9.dp)) {
            Image(painterResource(R.drawable.wajed_brand_mark), null,
                Modifier.size(width = if (compact) 62.dp else 108.dp, height = if (compact) 38.dp else 67.dp),
                contentScale = ContentScale.Fit)
            Image(painterResource(R.drawable.wajed_wordmark), "WAJED PLAY",
                Modifier.width(if (compact) 144.dp else 234.dp).aspectRatio(4.8f), contentScale = ContentScale.Fit)
        }
    }
}

/** The two screens share the orbit; no fixed delay or simulated progress. */
@Composable
internal fun WajedStartupScreen(message: String?, starting: Boolean = false,
    contentLoading: Boolean = true) {
    BoxWithConstraints(Modifier.fillMaxSize().background(wajedPremiumBrush()), contentAlignment = Alignment.Center) {
        val compact = maxHeight < 420.dp
        val title = when {
            starting -> "جارٍ تشغيل التطبيق…"
            contentLoading -> "جارٍ تحميل المحتوى…"
            else -> message?.takeIf { it.isNotBlank() } ?: "جارٍ الاتصال…"
        }
        val detail = if (!starting && contentLoading)
            message?.takeIf { it.isNotBlank() && it != title } ?: "يتم تجهيز القنوات والأفلام والمسلسلات"
        else null
        if (starting) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 18.dp)) {
                WajedOrbit(Modifier.size(if (compact) 102.dp else 178.dp))
                Image(painterResource(R.drawable.wajed_wordmark), "WAJED PLAY",
                    Modifier.width(if (compact) 190.dp else 300.dp).aspectRatio(4.8f), contentScale = ContentScale.Fit)
                Text(title, color = WajedInk.text, fontSize = if (compact) 16.sp else 21.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        } else {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WajedBrandLockup(compact)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                    color = WajedInk.panel, border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.line)) {
                    Column(Modifier.fillMaxWidth().padding(if (compact) 12.dp else 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
                        WajedOrbit(Modifier.size(if (compact) 78.dp else 112.dp))
                        Text(title, color = WajedInk.text, fontSize = if (compact) 16.sp else 23.sp,
                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        if (detail != null) Text(detail, color = WajedInk.muted,
                            fontSize = if (compact) 12.sp else 15.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun WajedOrbit(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "wajed-orbit")
    val phase = transition.animateFloat(0f, 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "orbit-phase")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // Read animation state during drawing, not composition. No bitmap animation.
            val angle = phase.value
            val outer = size.minDimension * .44f
            val inner = size.minDimension * .34f
            val stroke = size.minDimension * .034f
            val style = Stroke(stroke, cap = StrokeCap.Round)
            fun arc(radius: Float, start: Float, sweep: Float, color: Color) {
                drawArc(color, start, sweep, false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2), style = style)
            }
            drawCircle(WajedInk.line, outer, style = Stroke(stroke))
            drawCircle(WajedInk.line.copy(alpha = .55f), inner, style = Stroke(stroke * .6f))
            arc(outer, angle, 170f, WajedInk.actionViolet)
            arc(outer, angle + 160f, 94f, WajedInk.magenta)
            arc(inner, -angle * .68f, 110f, WajedInk.violet)
            val radians = (angle + 254f) * PI.toFloat() / 180f
            drawCircle(WajedInk.amber, stroke * .85f,
                Offset(center.x + outer * cos(radians), center.y + outer * sin(radians)))
        }
        Image(painterResource(R.drawable.wajed_brand_mark), null,
            Modifier.fillMaxSize(.52f), contentScale = ContentScale.Fit)
    }
}
