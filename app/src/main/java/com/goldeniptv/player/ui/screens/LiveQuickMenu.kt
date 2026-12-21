package com.goldeniptv.player.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.data.model.CatalogueSection
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.delay

/** An overlay only: it owns no player, network source, preview or playback lifecycle. */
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
    onQuickKey: (KeyEvent) -> Boolean
) {
    val categories = section?.categories.orEmpty()
    var categoryKey by remember(section, current.categoryKey) {
        mutableStateOf(categories.firstOrNull { it.key == current.categoryKey }?.key ?: categories.firstOrNull()?.key.orEmpty())
    }
    val channels = remember(section, categoryKey) { section?.category(categoryKey).orEmpty() }
    val categoryIndex = categories.indexOfFirst { it.key == categoryKey }.coerceAtLeast(0)
    val categoryState = rememberLazyListState(initialFirstVisibleItemIndex = categoryIndex)
    val categoryFocus = remember { FocusRequester() }
    val channelFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    var showChannels by remember { mutableStateOf(false) }
    val currentIndex = remember(channels, current.id, current.sourceKey) {
        channels.indexOfFirst { sameLiveChannel(it, current) }.coerceAtLeast(0)
    }
    val channelState = key(categoryKey) { rememberLazyListState(initialFirstVisibleItemIndex = currentIndex) }

    LaunchedEffect(section, showChannels, categoryKey, tv) {
        if (tv) {
            if (showChannels && channels.isNotEmpty()) channelState.scrollToItem(currentIndex)
            else if (categories.isNotEmpty()) categoryState.scrollToItem(categoryIndex)
            delay(70)
            runCatching {
                when {
                    showChannels && channels.isNotEmpty() -> channelFocus.requestFocus()
                    categories.isNotEmpty() && !showChannels -> categoryFocus.requestFocus()
                    else -> closeFocus.requestFocus()
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            val eventKey = event.nativeKeyEvent
            if (eventKey.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (eventKey.action == KeyEvent.ACTION_DOWN && eventKey.repeatCount == 0) onClose()
                true
            } else onQuickKey(eventKey)
        }) {
            // No dimming of the video outside the compact rail.
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) })
            val railWidth = if (maxWidth > maxHeight)
                (maxWidth * .36f).coerceIn(200.dp, 340.dp).coerceAtMost(maxWidth)
                else (maxWidth * .76f).coerceAtMost(340.dp)
            val showGuide = maxHeight >= 340.dp
            Column(
                Modifier.align(Alignment.CenterStart).width(railWidth).fillMaxHeight()
                    .background(Color(0xED0C0818))
                    .border(BorderStroke(1.dp, WajedInk.violet), RoundedCornerShape(topEnd = 13.dp, bottomEnd = 13.dp))
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .padding(7.dp).focusGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("البث المباشر", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(current.title, color = WajedInk.amber, fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp).focusRequester(closeFocus)) {
                        Icon(Icons.Rounded.Close, "إغلاق القائمة", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onExit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.ExitToApp, "الرجوع للرئيسية", tint = WajedInk.amber, modifier = Modifier.size(19.dp))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    QuickMenuRow(!showChannels, modifier = Modifier.weight(1f), onClick = { showChannels = false }) {
                        Text("الباقات", color = Color.White, fontSize = 12.sp)
                    }
                    QuickMenuRow(showChannels, modifier = Modifier.weight(1f), onClick = { showChannels = true }) {
                        Text("القنوات · ${channels.size}", color = Color.White, fontSize = 12.sp, maxLines = 1)
                    }
                }
                val previousChannel = previous?.takeUnless { sameLiveChannel(it, current) }
                if (previousChannel != null && section != null) {
                    QuickMenuRow(false, onClick = { onPick(previousChannel, section.category(previousChannel.categoryKey)) }) {
                        Text("آخر قناة: " + previousChannel.title, color = WajedInk.amber, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (section == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = WajedInk.violet, modifier = Modifier.size(26.dp))
                    }
                } else if (categories.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("لا توجد قنوات متاحة", color = Color.White)
                    }
                } else if (!showChannels) {
                    LazyColumn(state = categoryState, modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        itemsIndexed(categories, key = { _, category -> category.key }) { _, category ->
                            val selected = category.key == categoryKey
                            QuickMenuRow(selected,
                                modifier = if (selected) Modifier.focusRequester(categoryFocus) else Modifier,
                                onClick = { categoryKey = category.key; showChannels = true }) {
                                CategoryArtwork(category.label, Modifier.size(30.dp, 24.dp))
                                Text(category.label, color = if (selected) WajedInk.amber else Color.White,
                                    modifier = Modifier.weight(1f), fontSize = 12.sp, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis)
                                Text(category.count.toString(), color = WajedInk.muted, fontSize = 10.sp)
                            }
                        }
                    }
                } else {
                    Text(categories.firstOrNull { it.key == categoryKey }?.label.orEmpty(),
                        color = WajedInk.amber, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LazyColumn(state = channelState, modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        itemsIndexed(channels, key = { index, item -> "${item.sourceKey}:${item.id}:$index" }) { index, item ->
                            val active = sameLiveChannel(item, current)
                            QuickMenuRow(active,
                                modifier = if (index == currentIndex) Modifier.focusRequester(channelFocus) else Modifier,
                                onClick = { onPick(item, channels) }) {
                                Text((index + 1).toString(), color = WajedInk.muted, fontSize = 10.sp)
                                ChannelLogo(item, Modifier.size(33.dp, 26.dp))
                                Text(item.title, color = if (active) WajedInk.amber else Color.White,
                                    modifier = Modifier.weight(1f), fontSize = 12.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (showGuide) LiveProgramLines(programs, now, Modifier.fillMaxWidth())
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
