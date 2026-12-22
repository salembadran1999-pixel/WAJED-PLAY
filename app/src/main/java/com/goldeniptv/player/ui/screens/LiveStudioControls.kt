package com.goldeniptv.player.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk

/** Live-only controls. VOD retains its original timeline and functions. */
@Composable
internal fun LiveStudioControls(
    item: MediaItem, programs: List<EpgProgram>, now: Long,
    playing: Boolean, favorite: Boolean, resolution: String?, bufferedMs: Long = 0L,
    volume: Float, brightness: Float, volumeEnabled: Boolean, brightnessEnabled: Boolean,
    transportFocus: FocusRequester, resizeFocus: FocusRequester, onKey: (KeyEvent) -> Boolean, onInteraction: () -> Unit,
    onBrowse: () -> Unit, onFavorite: () -> Unit, onLock: () -> Unit,
    onAudio: () -> Unit, onQuality: () -> Unit, onSubtitles: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onToggle: () -> Unit, onVolume: (Float) -> Unit, onBrightness: (Float) -> Unit,
    warning: String?, moreOpen: Boolean, onMoreOpen: (Boolean) -> Unit,
    resizeMode: String, onResize: () -> Unit, onMirror: () -> Unit,
    onPip: (() -> Unit)?, castButton: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().onPreviewKeyEvent { onKey(it.nativeKeyEvent) }) {
            val wide = maxWidth > maxHeight
            val short = maxHeight < 320.dp
            val buttonSize = if (short || !wide) 38.dp else 44.dp
            val barHeight = (maxHeight * .40f).coerceAtMost(180.dp)
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xF0100818), Color.Transparent)))
                .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioButton(Icons.Rounded.ArrowBack, "رجوع للقنوات", onBrowse, buttonSize)
                if (wide) StudioButton(Icons.Rounded.List, "الباقات والقنوات", onBrowse, buttonSize)
                Spacer(Modifier.weight(1f))
                if (wide) WajedBrandLockup(compact = true, wordmarkWidth = if (short) 62.dp else 92.dp)
                Spacer(Modifier.weight(1f))
                StudioButton(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    "المفضلة", onFavorite, buttonSize)
                StudioButton(Icons.Rounded.Lock, "قفل التحكم", onLock, buttonSize)
                StudioButton(Icons.Rounded.GraphicEq, "مسار الصوت", onAudio, buttonSize)
                StudioButton(Icons.Rounded.Subtitles, "الترجمة", onSubtitles, buttonSize)
                StudioButton(Icons.Rounded.AspectRatio, "حجم الشاشة: ${PlaybackBufferPolicy.resizeLabel(resizeMode)}",
                    onResize, buttonSize, Modifier.focusRequester(resizeFocus).focusProperties { down = transportFocus })
                Box {
                    StudioButton(Icons.Rounded.MoreVert, "المزيد", { onMoreOpen(true) }, buttonSize)
                    DropdownMenu(expanded = moreOpen, onDismissRequest = { onMoreOpen(false) }) {
                        DropdownMenuItem(text = { Text("جودة الفيديو") }, onClick = { onMoreOpen(false); onQuality() })
                        DropdownMenuItem(text = { Text("عرض على شاشة أخرى") }, onClick = { onMoreOpen(false); onMirror() })
                        onPip?.let { pip -> DropdownMenuItem(text = { Text("صورة داخل صورة") }, onClick = { onMoreOpen(false); pip() }) }
                        castButton()
                    }
                }
            }
            if (brightnessEnabled) StudioLevel(Icons.Rounded.Brightness6, "السطوع", brightness, true, barHeight,
                Modifier.align(Alignment.CenterStart).padding(start = 9.dp)) { onInteraction(); onBrightness(it) }
            StudioLevel(Icons.Rounded.VolumeUp, "الصوت", volume, volumeEnabled, barHeight,
                Modifier.align(Alignment.CenterEnd).padding(end = 9.dp)) { onInteraction(); onVolume(it) }

            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(if (wide) 22.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                StudioButton(Icons.Rounded.SkipPrevious, "القناة السابقة", onPrevious, if (short || !wide) 45.dp else 58.dp, Modifier.focusProperties { up = resizeFocus })
                StudioButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "تشغيل أو إيقاف",
                    { onInteraction(); onToggle() }, if (short || !wide) 56.dp else 72.dp,
                    Modifier.focusRequester(transportFocus).focusProperties { up = resizeFocus }, primary = true)
                StudioButton(Icons.Rounded.SkipNext, "القناة التالية", onNext, if (short || !wide) 45.dp else 58.dp, Modifier.focusProperties { up = resizeFocus })
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0100818))))
                .padding(horizontal = 12.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
              LiveBufferMeter(bufferedMs)
              Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(item, Modifier.size(if (short) 38.dp else 54.dp, if (short) 30.dp else 42.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = if (short) 15.sp else 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LiveProgramLines(programs, now)
                    warning?.let { Text(it, color = WajedInk.amber, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Row(Modifier.background(Color(0xDB20152C), RoundedCornerShape(8.dp)).padding(7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(Color(0xFFFF414F), RoundedCornerShape(5.dp)))
                    Text(if (resolution == null) "LIVE" else "LIVE · $resolution",
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }
        }
    }
}

@Composable
private fun StudioButton(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp,
    modifier: Modifier = Modifier, primary: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (primary) 17.dp else 11.dp)
    IconButton(onClick = onClick, modifier = modifier.size(size).onFocusChanged { focused = it.isFocused }
        .background(if (focused) Color(0xFF593069) else Color(0xAD1B1026), shape)
        .border(if (focused || primary) 2.dp else 1.dp,
            if (focused || primary) WajedInk.amber else Color(0x557C5793), shape)) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(size * .51f))
    }
}

@Composable
private fun StudioLevel(icon: ImageVector, label: String, value: Float, enabled: Boolean, height: Dp,
    modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
    Column(modifier.background(Color(0xB51A1025), RoundedCornerShape(14.dp)).padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(19.dp))
        // Rotate a real Material slider, preserving its keyboard and accessibility semantics.
        Slider(value = value.coerceIn(0f, 1f), onValueChange = onChange, enabled = enabled,
            modifier = Modifier.size(38.dp, height).layout { measurable, constraints ->
                val w = constraints.maxWidth
                val h = constraints.maxHeight
                val placeable = measurable.measure(Constraints.fixed(h, w))
                layout(w, h) { placeable.placeRelative((w - h) / 2, (h - w) / 2) }
            }.rotate(-90f),
            colors = SliderDefaults.colors(thumbColor = WajedInk.amber, activeTrackColor = WajedInk.amber,
                inactiveTrackColor = Color(0xFF65566D)))
        Text("${(value * 100).toInt()}%", color = Color.White, fontSize = 10.sp)
    }
}
