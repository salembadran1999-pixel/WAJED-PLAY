package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.ui.theme.WajedInk

/** Real player positions only; an unknown duration never becomes fake download progress. */
internal object PlaybackBufferPolicy {
    const val LIVE_REFERENCE_MS = 30_000L
    private val resizeModes = listOf("FIT", "FILL", "ZOOM", "ORIGINAL")
    fun nextResize(current: String): String = resizeModes[(resizeModes.indexOf(current) + 1) % resizeModes.size]
    fun resizeLabel(mode: String): String = when (mode) {
        "FILL" -> "ملء الشاشة"
        "ZOOM" -> "تكبير لملء الشاشة"
        "ORIGINAL" -> "الأبعاد الأصلية"
        else -> "ملاءمة الشاشة"
    }
    fun fraction(position: Long, duration: Long): Float =
        if (duration <= 0L) 0f else (position.coerceIn(0L, duration).toDouble() / duration.toDouble()).toFloat()
}

/** Ignore only a single tiny backward measurement; never hide actual loss or a seek. */
internal class BufferedEndpointFilter {
    private var endpoint = 0L
    private var smallDropPending = false
    fun reset(position: Long = 0L) {
        endpoint = position.coerceAtLeast(0L)
        smallDropPending = false
    }
    fun sample(position: Long, raw: Long, duration: Long): Long {
        if (duration <= 0L) { reset(); return 0L }
        val measured = maxOf(position, raw).coerceIn(0L, duration)
        if (endpoint > duration || measured >= endpoint || endpoint - measured > 2_000L || smallDropPending) {
            endpoint = measured
            smallDropPending = false
        } else {
            smallDropPending = true
        }
        return endpoint
    }
}

@Composable
internal fun PlaybackTimelineThumb(focused: Boolean) {
    Box(Modifier.size(15.dp).background(WajedInk.amber, CircleShape)
        .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0xFFD19D38), CircleShape))
}

/** The Material slider keeps seeking, touch, D-pad and accessibility behavior.
 *  The three overlapping, rounded strips are remaining, buffered and played.
 */
@Composable
internal fun PlaybackBufferedTrack(played: Float, loaded: Float, modifier: Modifier = Modifier) {
    // Short easing reduces visible sample jumps without inventing downloaded data.
    val shown by animateFloatAsState(loaded.coerceIn(0f, 1f), tween(160), label = "buffer")
    Canvas(modifier.fillMaxWidth().height(5.dp)) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(Color(0xFF52485F), cornerRadius = radius)
        if (shown > 0f) {
            val width = size.width * shown
            drawRoundRect(Color(0xFFD8C6E7), size = Size(width, size.height),
                cornerRadius = CornerRadius(minOf(radius.x, width / 2f), radius.y))
        }
        if (played > 0f) {
            val width = size.width * played.coerceIn(0f, 1f)
            drawRoundRect(WajedInk.amber, size = Size(width, size.height),
                cornerRadius = CornerRadius(minOf(radius.x, width / 2f), radius.y))
        }
    }
}

/** A live stream has no fixed movie duration: show buffer ahead in seconds, not a misleading seek bar. */
@Composable
internal fun LiveBufferMeter(bufferedMs: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("مخزون البث: ${bufferedMs.coerceAtLeast(0L) / 1000L} ث", color = WajedInk.muted, fontSize = 10.sp)
        PlaybackBufferedTrack(played = 0f,
            loaded = PlaybackBufferPolicy.fraction(bufferedMs, PlaybackBufferPolicy.LIVE_REFERENCE_MS),
            modifier = Modifier.weight(1f))
        Text("30 ث", color = WajedInk.muted, fontSize = 10.sp)
    }
}
