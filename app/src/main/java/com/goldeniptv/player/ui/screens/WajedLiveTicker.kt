package com.goldeniptv.player.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.R
import com.goldeniptv.player.notifications.PanelTicker
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private fun tickerColor(value: String, fallback: Color): Color =
    if (value.matches(Regex("#[0-9a-fA-F]{6}"))) Color(android.graphics.Color.parseColor(value)) else fallback

/** A single measured line, animated in the draw phase (not a per-frame layout or video resize). */
@Composable
internal fun WajedLiveTicker(campaign: PanelTicker, modifier: Modifier = Modifier) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val foreground = remember(campaign.foreground) { tickerColor(campaign.foreground, Color.White) }
    val background = remember(campaign.background) { tickerColor(campaign.background, Color(0xFF241334)) }
    val measure = rememberTextMeasurer()
    val text = remember(campaign.messages) { campaign.messages.joinToString("     •     ") }
    val style = TextStyle(color = foreground, fontSize = campaign.fontSize.sp, textDirection = TextDirection.ContentOrRtl)
    val layout = remember(measure, text, style) {
        measure.measure(AnnotatedString(text), style = style, softWrap = false, maxLines = 1, layoutDirection = LayoutDirection.Rtl)
    }
    val pxSpeed = with(LocalDensity.current) { campaign.speed.dp.toPx() }
    val offset = remember { Animatable(0f) }
    LaunchedEffect(viewport.width, layout.size.width, pxSpeed, campaign.revision, text) {
        if (viewport.width <= 0 || layout.size.width <= 0) return@LaunchedEffect
        val distance = viewport.width + layout.size.width
        val duration = (distance * 1000 / pxSpeed).roundToInt().coerceIn(1000, 900000)
        while (isActive) {
            offset.snapTo(viewport.width.toFloat())
            offset.animateTo(-layout.size.width.toFloat(), tween(durationMillis = duration, easing = LinearEasing))
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth().background(background.copy(alpha = .90f))) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(WajedInk.amber))
            Row(Modifier.fillMaxWidth().height((campaign.fontSize + 12).dp),
                verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.weight(1f).fillMaxHeight().clipToBounds().onSizeChanged { viewport = it }) {
                    if (viewport.width > 0) drawText(layout, topLeft = Offset(offset.value, (size.height - layout.size.height) / 2f))
                }
                Box(Modifier.width(1.dp).height(18.dp).background(WajedInk.amber))
                Image(painterResource(R.drawable.wajed_brand_mark), "WAJED PLAY",
                    Modifier.padding(horizontal = 8.dp).size(34.dp, 22.dp), contentScale = ContentScale.Fit)
            }
        }
    }
}
