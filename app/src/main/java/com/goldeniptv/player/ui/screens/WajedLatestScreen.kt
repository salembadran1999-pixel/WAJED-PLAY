package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import kotlinx.coroutines.launch

private val LatestMuted = Color(0xFFD1BEDF)
private val LatestAccent = Color(0xFFFFAA53)

private data class LatestShelf(val title: String, val id: String, val items: List<MediaItem>)

private fun latestKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

/** Three horizontally scrollable, RTL shelves; newest real provider dates first. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WajedLatestScreen(
    library: List<MediaItem>, favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit, onSelect: (MediaItem) -> Unit, onFavorite: (MediaItem) -> Unit,
    onNotifications: () -> Unit, onParental: (() -> Unit)?
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shelves = remember(library, query) {
        val dated = library.asSequence().filter {
            (it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES) && it.catalogueTimestampMs > 0L &&
                (query.isBlank() || it.title.contains(query.trim(), true) || it.category.contains(query.trim(), true))
        }.distinctBy(::latestKey).toList()
        // GoldenViewModel supplies newest-first items; filtering preserves that order.
        val recent = dated
        listOf(
            LatestShelf("أحدث الإضافات", "all", recent),
            LatestShelf("أحدث الأفلام", "movies", recent.filter { it.kind == MediaKind.MOVIE }),
            LatestShelf("أحدث المسلسلات", "series", recent.filter { it.kind == MediaKind.SERIES })
        )
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val railFocus = remember { FocusRequester() }
    val rowFocus = remember { List(3) { FocusRequester() } }
    val remote = WajedRemoteMode()
    val now = remember { System.currentTimeMillis() }
    var lastQuery by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (lastQuery != query) {
            lastQuery = query
            listState.scrollToItem(0)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush())) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.1f
            val compact = maxHeight < 440.dp
            val railWidth = if (maxWidth >= 800.dp) 150.dp else 132.dp
            val available = if (wide) maxWidth - railWidth - 30.dp else maxWidth - 24.dp
            val widthBySpace = if (wide) available / 4.45f else available / 2.55f
            val widthByHeight = ((maxHeight - 115.dp) * .63f).coerceIn(86.dp, 182.dp)
            val cardWidth = minOf(widthBySpace, widthByHeight).coerceIn(88.dp, 182.dp)
            WajedInitialFocus(if (wide) railFocus else rowFocus[0], remote)
            Column(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogTopBar("LATEST", query, { query = it }, onTab, onNotifications, onParental, wide)
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight().focusRestorer().focusGroup(),
                        state = listState, verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
                        contentPadding = PaddingValues(bottom = 10.dp)
                    ) {
                        itemsIndexed(shelves, key = { _, shelf -> shelf.id }) { index, shelf ->
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(shelf.items.size.toString(), fontSize = 11.sp, color = LatestMuted)
                                    Spacer(Modifier.weight(1f))
                                    Text(shelf.title, fontWeight = FontWeight.Bold, color = Color.White,
                                        fontSize = if (compact) 16.sp else 21.sp, textAlign = TextAlign.End)
                                }
                                if (shelf.items.isEmpty()) {
                                    Box(Modifier.fillMaxWidth().height(78.dp).background(wajedDepthFace(), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center) {
                                        Text(if (query.isNotBlank()) "لا توجد نتائج" else "لا توجد إضافات بتاريخ متاح من المصدر",
                                            color = LatestMuted, textAlign = TextAlign.Center, fontSize = 13.sp)
                                    }
                                } else CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth().focusRequester(rowFocus[index]).focusRestorer().focusGroup(),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp)
                                    ) {
                                        itemsIndexed(shelf.items, key = { _, item -> latestKey(item) }) { _, item ->
                                            LatestPoster(item, cardWidth, favoriteKey(item) in favorites, now,
                                                compact, { onSelect(item) }, { onFavorite(item) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (wide) {
                        val activeIndex = listState.firstVisibleItemIndex.coerceIn(0, 2)
                        Column(Modifier.width(railWidth).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                            .background(wajedDepthFace()).border(1.dp, wajedDepthRim(), RoundedCornerShape(12.dp))
                            .padding(6.dp).focusGroup(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            shelves.forEachIndexed { index, shelf ->
                                var focused by remember(shelf.id) { mutableStateOf(false) }
                                val selected = activeIndex == index
                                val modifier = Modifier.fillMaxWidth()
                                    .then(if (index == activeIndex) Modifier.focusRequester(railFocus) else Modifier)
                                    .onFocusChanged { focused = it.isFocused }
                                Card(
                                    onClick = {
                                        scope.launch {
                                            listState.scrollToItem(index)
                                            if (remote && shelf.items.isNotEmpty()) {
                                                withFrameNanos { }
                                                runCatching { rowFocus[index].requestFocus() }
                                            }
                                        }
                                    },
                                    modifier = modifier,
                                    shape = RoundedCornerShape(9.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                    border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused, selected))
                                ) {
                                    Row(Modifier.fillMaxWidth().background(wajedDepthFace(focused, selected))
                                        .wajedBevel(9.dp, focused).padding(horizontal = 6.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                            Text(shelf.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                                color = if (selected) LatestAccent else Color.White,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(shelf.items.size.toString(), fontSize = 10.sp, color = LatestMuted)
                                        }
                                        WajedRaisedIcon(when (index) {
                                            0 -> Icons.Rounded.NewReleases
                                            1 -> Icons.Rounded.Movie
                                            else -> Icons.Rounded.Tv
                                        }, 30.dp, focused)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LatestPoster(
    item: MediaItem, width: Dp, favorite: Boolean, now: Long, compact: Boolean,
    onOpen: () -> Unit, onFavorite: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var favoriteFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val fresh = item.catalogueTimestampMs in (now - 14L * 24L * 60L * 60L * 1000L)..now
    val date = remember(item.catalogueTimestampMs) {
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(item.catalogueTimestampMs))
    }
    Box(Modifier.width(width).wajedLift(focused || favoriteFocused, shape, compactMotion = true)) {
        Column(
            Modifier.fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .clip(shape).background(wajedDepthFace(focused || favoriteFocused))
                .border(if (focused || favoriteFocused) 2.dp else 1.dp, wajedDepthRim(focused || favoriteFocused), shape)
                .wajedBevel(12.dp, focused || favoriteFocused)
                .combinedClickable(onClick = onOpen, onLongClick = onFavorite,
                    onClickLabel = if (item.kind == MediaKind.SERIES) "عرض الحلقات" else "تشغيل",
                    onLongClickLabel = if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة")
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).padding(2.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                .background(wajedDepthFace(selected = true)), contentAlignment = Alignment.Center) {
                val artwork = item.posterUrl.ifBlank { item.logoUrl }
                WajedRaisedIcon(if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                    44.dp, focused)
                if (artwork.isNotBlank()) AsyncImage(artwork, item.title,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (fresh) Text("جديد", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(Color(0xFF982CA7), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 5.dp))
                Text(if (item.kind == MediaKind.SERIES) "مسلسل" else "فيلم",
                    color = LatestAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .background(Color(0xCC10091B), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp))
            }
            Column(Modifier.fillMaxWidth().height(if (compact) 45.dp else 56.dp)
                .padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center) {
                Text(item.title, color = Color.White, fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(date + " • " + item.category, color = LatestMuted, fontSize = 10.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // A separate favorite control remains usable by touch or D-pad.
        IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
            .size(32.dp).onFocusChanged { favoriteFocused = it.isFocused }
            .background(if (favoriteFocused) Color(0xFF6B3886) else Color(0xD0130A1D), RoundedCornerShape(9.dp))
            .border(if (favoriteFocused) 2.dp else 1.dp, wajedDepthRim(favoriteFocused), RoundedCornerShape(9.dp))) {
            Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة",
                tint = if (favorite) LatestAccent else Color.White, modifier = Modifier.size(19.dp))
        }
    }
}
