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
    var enterChannels by remember { mutableIntStateOf(0) }
    val currentIndex = remember(channels, current.id, current.sourceKey) {
        channels.indexOfFirst { sameLiveChannel(it, current) }.coerceAtLeast(0)
    }

    LaunchedEffect(section, tv) {
        if (tv) {
            if (categories.isNotEmpty()) categoryState.scrollToItem(categoryIndex)
            delay(70)
            runCatching {
                if (categories.isEmpty()) closeFocus.requestFocus() else categoryFocus.requestFocus()
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) onClose()
                true
            } else onQuickKey(key)
        }) {
            // Tap outside the rail to close it. This has no focus target on a TV.
            Box(Modifier.fillMaxSize().background(Color(0x33000000))
                .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) })
            val railWidth = if (maxWidth < 580.dp) maxWidth else (maxWidth * 0.70f).coerceAtMost(760.dp)
            Column(
                Modifier.align(Alignment.CenterStart).width(railWidth).fillMaxHeight()
                    .background(Color(0xF00C0818))
                    .border(BorderStroke(1.dp, WajedInk.violet), RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .padding(10.dp).focusGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("البث المباشر", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(current.title, color = WajedInk.amber, fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onClose, modifier = Modifier.focusRequester(closeFocus)) {
                        Text("إغلاق", color = Color.White)
                    }
                    OutlinedButton(onClick = onExit) { Text("خروج", color = Color.White) }
                }
                val previousChannel = previous?.takeUnless { sameLiveChannel(it, current) }
                if (previousChannel != null && section != null) {
                    TextButton(onClick = { onPick(previousChannel, section.category(previousChannel.categoryKey)) },
                        modifier = Modifier.fillMaxWidth()) {
                        Text("آخر قناة: " + previousChannel.title, color = WajedInk.amber,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (section == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = WajedInk.violet, modifier = Modifier.size(30.dp))
                    }
                } else if (categories.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("لا توجد قنوات متاحة", color = Color.White)
                    }
                } else {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(.40f).fillMaxHeight().focusGroup()) {
                            Text("الباقات", color = WajedInk.muted, fontSize = 12.sp, modifier = Modifier.padding(4.dp))
                            LazyColumn(state = categoryState, modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(categories, key = { _, category -> category.key }) { _, category ->
                                    val selected = category.key == categoryKey
                                    QuickMenuRow(selected,
                                        modifier = if (selected) Modifier.focusRequester(categoryFocus) else Modifier,
                                        onClick = { categoryKey = category.key; enterChannels++ }) {
                                        CategoryArtwork(category.label, Modifier.size(32.dp, 27.dp))
                                        Text(category.label, color = Color.White, modifier = Modifier.weight(1f),
                                            fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(category.count.toString(), color = WajedInk.muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        Column(Modifier.weight(.60f).fillMaxHeight().focusGroup()) {
                            Text("القنوات · ${channels.size}", color = WajedInk.muted, fontSize = 12.sp,
                                modifier = Modifier.padding(4.dp))
                            key(categoryKey) {
                                val channelState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex)
                                LaunchedEffect(enterChannels, channels, tv) {
                                    if (tv && enterChannels > 0 && channels.isNotEmpty()) {
                                        channelState.scrollToItem(currentIndex)
                                        delay(70)
                                        runCatching { channelFocus.requestFocus() }
                                    }
                                }
                                LazyColumn(state = channelState, modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    itemsIndexed(channels, key = { index, item -> "${item.sourceKey}:${item.id}:$index" }) { index, item ->
                                        val active = sameLiveChannel(item, current)
                                        QuickMenuRow(active,
                                            modifier = if (index == currentIndex) Modifier.focusRequester(channelFocus) else Modifier,
                                            onClick = { onPick(item, channels) }) {
                                            Text((index + 1).toString(), color = WajedInk.muted, fontSize = 10.sp)
                                            ChannelLogo(item, Modifier.size(38.dp, 30.dp))
                                            Text(item.title, color = if (active) WajedInk.amber else Color.White,
                                                modifier = Modifier.weight(1f), fontSize = 13.sp,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                LiveProgramLines(programs, now, Modifier.fillMaxWidth())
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
        Row(Modifier.fillMaxWidth().heightIn(min = 43.dp).padding(horizontal = 6.dp, vertical = 5.dp),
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
