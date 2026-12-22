package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

private val LatestMuted = WajedInk.muted
private val LatestAccent = WajedInk.amber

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
    // A large library must not be scanned or deduplicated on the Compose UI thread.
    var shelves by remember(library, query) { mutableStateOf<List<LatestShelf>?>(null) }
    LaunchedEffect(library, query) {
        val term = query.trim()
        if (term.isNotBlank()) delay(120L)
        shelves = withContext(Dispatchers.Default) {
            val recent = library.asSequence().filter {
                (it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES) && it.catalogueTimestampMs > 0L &&
                    (term.isBlank() || it.title.contains(term, true) || it.category.contains(term, true))
            }.distinctBy(::latestKey).toList()
            listOf(
                LatestShelf("أحدث الإضافات", "all", recent),
                LatestShelf("أحدث الأفلام", "movies", recent.filter { it.kind == MediaKind.MOVIE }),
                LatestShelf("أحدث المسلسلات", "series", recent.filter { it.kind == MediaKind.SERIES })
            )
        }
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
            val available = maxWidth - 24.dp
            val widthBySpace = if (wide) available / 3.6f else available / 2.25f
            val widthByHeight = ((maxHeight - 100.dp) * .65f).coerceIn(104.dp, 204.dp)
            val cardWidth = minOf(widthBySpace, widthByHeight).coerceIn(108.dp, 204.dp)
            WajedInitialFocus(rowFocus[0], remote && shelves?.firstOrNull()?.items?.isNotEmpty() == true)
            Column(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogTopBar("LATEST", query, { query = it }, onTab, onNotifications, onParental, wide)
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight().focusRestorer().focusGroup(),
                        state = listState, verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
                        contentPadding = PaddingValues(bottom = 10.dp)
                    ) {
                        if (shelves == null) item {
                            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = LatestAccent)
                            }
                        }
                        itemsIndexed(shelves.orEmpty(), key = { _, shelf -> shelf.id }) { index, shelf ->
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (LocalContentCounts.current) Text(shelf.items.size.toString(), fontSize = 11.sp, color = LatestMuted)
                                    Spacer(Modifier.weight(1f))
                                    Text(shelf.title, fontWeight = FontWeight.Bold, color = WajedInk.text,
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
                if (fresh) Text("جديد", color = WajedInk.text, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(Color(0xFF6247A0), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 5.dp))
                Text(if (item.kind == MediaKind.SERIES) "مسلسل" else "فيلم",
                    color = LatestAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .background(Color(0xCC10091B), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp))
            }
            Column(Modifier.fillMaxWidth().heightIn(min = if (compact) 65.dp else 74.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, color = WajedInk.text, fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold, lineHeight = if (compact) 18.sp else 21.sp)
                Text(item.category, color = LatestMuted, fontSize = 11.sp, lineHeight = 15.sp)
                Text(date, color = LatestMuted, fontSize = 11.sp)
            }
        }
        // A separate favorite control remains usable by touch or D-pad.
        IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
            .size(32.dp).onFocusChanged { favoriteFocused = it.isFocused }
            .background(if (favoriteFocused) WajedInk.focusPanel else Color(0xD0130A1D), RoundedCornerShape(9.dp))
            .border(if (favoriteFocused) 2.dp else 1.dp, wajedDepthRim(favoriteFocused), RoundedCornerShape(9.dp))) {
            Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة",
                tint = if (favorite) LatestAccent else Color.White, modifier = Modifier.size(19.dp))
        }
    }
}
