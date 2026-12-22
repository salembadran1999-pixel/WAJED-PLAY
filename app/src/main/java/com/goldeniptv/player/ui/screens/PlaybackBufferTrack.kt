package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.Canvas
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
    const val LIVE_REFERENCE_MS = 15_000L
    fun fraction(position: Long, duration: Long): Float =
        if (duration <= 0L) 0f else (position.coerceIn(0L, duration).toDouble() / duration.toDouble()).toFloat()
}

/** The Material slider keeps seeking, touch, D-pad and accessibility behavior.
 *  The three overlapping, rounded strips are remaining, buffered and played.
 */
@Composable
internal fun PlaybackBufferedTrack(played: Float, loaded: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(Color(0xFF4B4058), cornerRadius = radius)
        if (loaded > 0f) {
            val width = size.width * loaded.coerceIn(0f, 1f)
            drawRoundRect(Color(0xFFB09CBD), size = Size(width, size.height),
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
        Text("15 ث", color = WajedInk.muted, fontSize = 10.sp)
    }
}
