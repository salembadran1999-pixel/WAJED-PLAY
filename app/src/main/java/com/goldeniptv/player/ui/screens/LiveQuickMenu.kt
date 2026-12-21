package com.goldeniptv.player.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.data.model.CatalogueSection
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.delay

/** Bounds shared by the existing PlayerView and its independent catalogue overlay. */
internal fun livePreviewHeight(width: Dp, height: Dp): Dp {
    val landscape = width > height
    return if (landscape) minOf(width * .53f * 9f / 16f, height * .65f)
    else minOf(width * 9f / 16f, height * .38f)
}

@Composable
internal fun LiveQuickMenu(
    section: CatalogueSection?,
    current: MediaItem,
    previous: MediaItem?,
    programs: List<EpgProgram>,
    now: Long,
    onClose: () -> Unit,
    onExit: () -> Unit,
    onPick: (MediaItem, List<MediaItem>) -> Unit,
    onQuickKey: (KeyEvent) -> Boolean,
    favorite: Boolean,
    onFavorite: () -> Unit,
    failed: Boolean,
    buffering: Boolean,
    onRetry: () -> Unit
) {
    val categories = section?.categories.orEmpty()
    var categoryKey by remember(section, current.categoryKey) {
        mutableStateOf(categories.firstOrNull { it.key == current.categoryKey }?.key ?: categories.firstOrNull()?.key.orEmpty())
    }
    val channels = remember(section, categoryKey) { section?.category(categoryKey).orEmpty() }
    val categoryIndex = categories.indexOfFirst { it.key == categoryKey }.coerceAtLeast(0)
    val categoryState = rememberLazyListState(initialFirstVisibleItemIndex = categoryIndex)
    val channelFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    val currentIndex = remember(channels, current.id, current.sourceKey) {
        channels.indexOfFirst { sameLiveChannel(it, current) }.coerceAtLeast(0)
    }
    val channelState = key(categoryKey) { rememberLazyListState(initialFirstVisibleItemIndex = currentIndex) }

    LaunchedEffect(section, tv) {
        if (tv) {
            if (categories.isNotEmpty()) categoryState.scrollToItem(categoryIndex)
            if (channels.isNotEmpty()) channelState.scrollToItem(currentIndex)
            delay(70)
            runCatching { if (channels.isNotEmpty()) channelFocus.requestFocus() else closeFocus.requestFocus() }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            val k = event.nativeKeyEvent
            if (k.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (k.action == KeyEvent.ACTION_DOWN && k.repeatCount == 0) onClose()
                true
            } else onQuickKey(k)
        }) {
            val wide = maxWidth > maxHeight
            val previewHeight = livePreviewHeight(maxWidth, maxHeight)
            val listModifier = if (wide) Modifier.align(Alignment.CenterStart).fillMaxWidth(.47f).fillMaxHeight()
                else Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((maxHeight - previewHeight).coerceAtLeast(0.dp))
            Column(listModifier.background(Color(0xFF100B1C)).padding(5.dp).focusGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("البث المباشر", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f), maxLines = 1)
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp).focusRequester(closeFocus)) {
                        Icon(Icons.Rounded.Close, "ملء الشاشة", tint = WajedInk.amber, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onExit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.ExitToApp, "الرجوع للرئيسية", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Column(Modifier.weight(22f).fillMaxHeight()) {
                        Text("الباقات · ${categories.size}", color = WajedInk.muted, fontSize = 11.sp,
                            modifier = Modifier.padding(3.dp))
                        LazyColumn(state = categoryState, modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            itemsIndexed(categories, key = { _, c -> c.key }) { _, category ->
                                val selected = category.key == categoryKey
                                QuickMenuRow(selected, onClick = { categoryKey = category.key }) {
                                    Text(category.label, color = if (selected) WajedInk.amber else Color.White,
                                        modifier = Modifier.weight(1f), fontSize = 11.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text(category.count.toString(), color = WajedInk.muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(25f).fillMaxHeight()) {
                        Text("القنوات · ${channels.size}", color = WajedInk.muted, fontSize = 11.sp,
                            modifier = Modifier.padding(3.dp))
                        if (channels.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (section == null) CircularProgressIndicator(color = WajedInk.violet, modifier = Modifier.size(25.dp))
                            else Text("لا توجد قنوات", color = Color.White, fontSize = 12.sp)
                        } else LazyColumn(state = channelState, modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            itemsIndexed(channels, key = { i, item -> "${item.sourceKey}:${item.id}:$i" }) { i, item ->
                                val active = sameLiveChannel(item, current)
                                QuickMenuRow(active, modifier = if (i == currentIndex) Modifier.focusRequester(channelFocus) else Modifier,
                                    onClick = { onPick(item, channels) }) {
                                    Text((i + 1).toString(), color = WajedInk.muted, fontSize = 10.sp)
                                    ChannelLogo(item, Modifier.size(27.dp, 21.dp))
                                    Text(item.title, color = if (active) WajedInk.amber else Color.White,
                                        modifier = Modifier.weight(1f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            // The video occupies the other region: no duplicate decoder or opaque overlay.
            val videoTarget = if (wide) Modifier.align(Alignment.TopEnd).fillMaxWidth(.53f).height(previewHeight)
                else Modifier.align(Alignment.TopCenter).fillMaxWidth().height(previewHeight)
            Box(videoTarget.border(1.dp, WajedInk.violet).clickable(onClickLabel = "ملء الشاشة", onClick = onClose),
                contentAlignment = Alignment.Center) {
                if (buffering && !failed) CircularProgressIndicator(color = WajedInk.amber, modifier = Modifier.size(30.dp))
            }
            if (wide) {
                Column(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.53f)
                    .height((maxHeight - previewHeight).coerceAtLeast(0.dp)).background(Color(0xFF100B1C))
                    .padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(current.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LiveProgramLines(programs, now)
                    if (failed) TextButton(onClick = onRetry) { Text("تعذر تشغيل القناة · إعادة المحاولة") }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onFavorite) { Text(if (favorite) "إزالة المفضلة" else "إضافة للمفضلة", color = WajedInk.amber, fontSize = 11.sp) }
                        previous?.takeUnless { sameLiveChannel(it, current) }?.let { last ->
                            TextButton(onClick = { onPick(last, section?.category(last.categoryKey).orEmpty()) }) {
                                Text("آخر قناة", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (failed) {
                TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.TopCenter)) { Text("إعادة المحاولة") }
            }
        }
    }
}

@Composable
private fun QuickMenuRow(selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = when {
            focused -> Color(0xFF46245D)
            selected -> Color(0xFF32213F)
            else -> Color(0xFF1D172C)
        }),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused || selected) WajedInk.amber else WajedInk.line)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 34.dp).padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
            content = content)
    }
}

@Composable
internal fun LiveProgramLines(programs: List<EpgProgram>, now: Long, modifier: Modifier = Modifier) {
    val (current, next) = remember(programs, now) { currentAndNextProgram(programs, now) }
    if (current != null || next != null) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            current?.let { Text("الآن: ${it.title}", color = WajedInk.amber, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis) }
            next?.let { Text("التالي: ${it.title}", color = Color.White, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
