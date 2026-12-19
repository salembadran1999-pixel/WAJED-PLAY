package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.CategoryOrdering
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.MediaRecency
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.shouldOfferResume

private val BrowserBg = Color(0xFF0D0814)
private val BrowserPanel = Color(0xFF171022)
private val BrowserLine = Color(0xFF422A54)
private val BrowserAccent = Color(0xFFD696FF)
private val BrowserOrange = Color(0xFFFF8A00)
private val BrowserMuted = Color(0xFFBAACC8)
private const val ALL = "__wajed_browser_all__"
private const val FAV = "__wajed_browser_favorite__"

private data class BrowserCategory(val key: String, val name: String, val count: Int)
private fun itemKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

/** Three independent TV-friendly columns on landscape; stacked catalogue on phones. */
@Composable
internal fun WajedCatalogBrowser(
    tab: String, library: List<MediaItem>, epg: List<EpgProgram>, now: Long,
    favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit, onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit, onNotifications: () -> Unit,
    onParental: (() -> Unit)?, history: List<WatchHistoryEntry>
) {
    if (tab == "MOVIES" || tab == "SERIES") {
        WajedVodBrowser(tab, library, history, favorites, favoriteKey, onTab, onSelect,
            onFavorite, onNotifications, onParental)
        return
    }
    val previewSlot = remember(tab) { PreviewSlot() }
    var chosenCategory by remember(tab) { mutableStateOf(ALL) }
    var query by remember(tab) { mutableStateOf("") }
    var selectedKey by remember(tab) { mutableStateOf<String?>(null) }
    var muted by remember(tab) { mutableStateOf(false) }

    val favoriteItems = remember(library, favorites) { library.filter { favoriteKey(it) in favorites } }
    val categories = remember(library, favoriteItems, tab) {
        buildList {
            add(BrowserCategory(ALL, "الجميع", library.size))
            if (tab != "FAVORITES") add(BrowserCategory(FAV, "المفضلة", favoriteItems.size))
            CategoryOrdering.build(library).forEach { add(BrowserCategory(it.key, it.label, it.count)) }
        }
    }
    val filtered = remember(library, chosenCategory, query, favoriteItems) {
        val base = when (chosenCategory) {
            ALL -> library
            FAV -> favoriteItems
            else -> library.filter { it.categoryKey == chosenCategory }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) base else base.filter { it.title.contains(trimmed, true) || it.category.contains(trimmed, true) }
    }
    val selected = filtered.firstOrNull { itemKey(it) == selectedKey }
    val epgMap = remember(epg) { epg.groupBy { it.channelId } }
    val program = selected?.let { item ->
        epgMap[item.epgId].orEmpty().firstOrNull { it.startEpochMs <= now && it.endEpochMs > now }
    }
    LaunchedEffect(categories, chosenCategory) {
        if (categories.none { it.key == chosenCategory }) chosenCategory = ALL
    }
    fun open(item: MediaItem) {
        previewSlot.stop()
        selectedKey = null
        onSelect(item)
    }
    fun selectCategory(key: String) {
        previewSlot.stop()
        selectedKey = null
        chosenCategory = key
    }
    fun switchTab(next: String) {
        previewSlot.stop()
        selectedKey = null
        onTab(next)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(BrowserBg)) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.10f
            val smallHeight = maxHeight < 430.dp
            val detailHeight = (maxHeight * .40f).coerceIn(160.dp, 300.dp)
            Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 7.dp else 9.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogTopBar(tab, query, { value -> query = value; previewSlot.stop(); selectedKey = null },
                    ::switchTab, onNotifications, onParental, wide)
                if (wide) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyColumn(Modifier.weight(.23f).fillMaxHeight().background(BrowserPanel),
                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(categories, key = { it.key }) { category ->
                                CategoryLine(category, category.key == chosenCategory) { selectCategory(category.key) }
                            }
                        }
                        Box(Modifier.weight(.28f).fillMaxHeight()) {
                            CatalogueItems(filtered, selectedKey, favorites, favoriteKey) { item ->
                                if (selectedKey == itemKey(item)) open(item)
                                else { previewSlot.stop(); selectedKey = itemKey(item) }
                            }
                        }
                        CatalogDetails(
                            selected, program, muted, { muted = !muted },
                            selected?.let { favoriteKey(it) in favorites } ?: false,
                            { selected?.let(onFavorite) }, { selected?.let(::open) },
                            previewSlot, Modifier.weight(.49f).fillMaxHeight(), smallHeight
                        )
                    }
                } else {
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(categories, key = { it.key }) { category ->
                            FilterChip(selected = chosenCategory == category.key, onClick = { selectCategory(category.key) },
                                label = { Text("${category.name}  ${category.count}", maxLines = 1) })
                        }
                    }
                    if (selected != null) CatalogDetails(selected, program, muted, { muted = !muted },
                        favoriteKey(selected) in favorites, { onFavorite(selected) }, { open(selected) },
                        previewSlot, Modifier.fillMaxWidth().height(detailHeight), true)
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        CatalogueItems(filtered, selectedKey, favorites, favoriteKey) { item ->
                            if (selectedKey == itemKey(item)) open(item)
                            else { previewSlot.stop(); selectedKey = itemKey(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogTopBar(
    tab: String, query: String, onQuery: (String) -> Unit, onTab: (String) -> Unit,
    onNotifications: () -> Unit, onParental: (() -> Unit)?, wide: Boolean
) {
    val tabs = listOf("HOME" to "الرئيسية", "LIVE" to "مباشر", "MOVIES" to "أفلام", "SERIES" to "المسلسلات",
        "FAVORITES" to "المفضلة", "LATEST" to "الأحدث", "EPG" to "دليل البرامج", "HISTORY" to "المشاهدة")
    val nav: @Composable (Modifier) -> Unit = { modifier ->
        LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            items(tabs, key = { it.first }) { (id, label) ->
                var focused by remember { mutableStateOf(false) }
                TextButton(onClick = { onTab(id) }, modifier = Modifier.onFocusChanged { focused = it.isFocused },
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp),
                    border = if (focused) BorderStroke(2.dp, Color.White) else if (id == tab) BorderStroke(1.dp, BrowserAccent) else null,
                    shape = RoundedCornerShape(7.dp)) {
                    Text(label, color = if (id == tab) BrowserOrange else Color.White, fontSize = 13.sp, fontWeight = if (id == tab) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
    val searchField: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(query, onQuery, modifier, singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, "بحث", tint = BrowserAccent, modifier = Modifier.size(17.dp)) },
            placeholder = { Text("البحث", fontSize = 11.sp, maxLines = 1) },
            shape = RoundedCornerShape(12.dp), textStyle = MaterialTheme.typography.bodySmall,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrowserAccent, unfocusedBorderColor = BrowserLine))
    }
    if (wide) {
        Row(Modifier.fillMaxWidth().heightIn(min = 53.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            nav(Modifier.weight(1f))
            searchField(Modifier.width(155.dp).height(51.dp))
            if (onParental != null) CatalogIcon(Icons.Rounded.Lock, "الرقابة الأبوية", onParental)
            CatalogIcon(Icons.Rounded.NotificationsNone, "الإشعارات", onNotifications)
            CatalogIcon(Icons.Rounded.Settings, "الإعدادات") { onTab("SETTINGS") }
            Image(painterResource(R.drawable.wajed_brand_mark), "WAJED PLAY", Modifier.size(31.dp))
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            nav(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                searchField(Modifier.weight(1f).height(52.dp))
                if (onParental != null) CatalogIcon(Icons.Rounded.Lock, "الرقابة الأبوية", onParental)
                CatalogIcon(Icons.Rounded.NotificationsNone, "الإشعارات", onNotifications)
                CatalogIcon(Icons.Rounded.Settings, "الإعدادات") { onTab("SETTINGS") }
            }
        }
    }
}

@Composable
private fun CatalogIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp).onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.background(Color(0xFF5B2C76), RoundedCornerShape(6.dp)) else Modifier)) {
        Icon(icon, label, tint = BrowserAccent, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun CategoryLine(category: BrowserCategory, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 43.dp).onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(5.dp), border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) Color.White else if (selected) BrowserAccent else BrowserLine),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF352045) else BrowserPanel)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(category.name, Modifier.weight(1f), color = if (selected) BrowserOrange else Color.White,
                fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(category.count.toString(), color = if (selected) BrowserOrange else BrowserMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CatalogueItems(
    items: List<MediaItem>, selected: String?, favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onClick: (MediaItem) -> Unit
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(BrowserPanel), contentAlignment = Alignment.Center) { Text("لا يوجد محتوى", color = BrowserMuted) }
    } else LazyColumn(Modifier.fillMaxSize().background(BrowserPanel), verticalArrangement = Arrangement.spacedBy(2.dp),
        contentPadding = PaddingValues(bottom = 4.dp)) {
        itemsIndexed(items, key = { _, item -> itemKey(item) }) { i, item ->
            var focused by remember { mutableStateOf(false) }
            val active = selected == itemKey(item)
            Card(onClick = { onClick(item) }, modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).onFocusChanged { focused = it.isFocused },
                shape = RoundedCornerShape(5.dp), border = BorderStroke(if (focused) 2.dp else 1.dp,
                    if (focused) Color.White else if (active) BrowserAccent else BrowserLine),
                colors = CardDefaults.cardColors(containerColor = if (active) Color(0xFF352045) else BrowserPanel)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text((i + 1).toString(), color = BrowserMuted, fontSize = 10.sp, modifier = Modifier.widthIn(min = 19.dp))
                    val artwork = item.logoUrl.ifBlank { item.posterUrl }
                    if (artwork.isNotBlank()) AsyncImage(artwork, null, Modifier.size(30.dp), contentScale = ContentScale.Fit)
                    else Icon(if (item.kind == MediaKind.LIVE) Icons.Rounded.LiveTv else if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                        null, tint = BrowserAccent, modifier = Modifier.size(25.dp))
                    Text(item.title, Modifier.weight(1f), color = if (active) BrowserOrange else Color.White,
                        fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (favoriteKey(item) in favorites) Icon(Icons.Rounded.Favorite, "مفضل", tint = BrowserAccent, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun CatalogDetails(
    item: MediaItem?, program: EpgProgram?, muted: Boolean, onMute: () -> Unit,
    favorite: Boolean, onFavorite: () -> Unit, onOpen: () -> Unit,
    slot: PreviewSlot, modifier: Modifier, compact: Boolean
) {
    val live = item?.kind == MediaKind.LIVE
    Column(modifier.clip(RoundedCornerShape(7.dp)).background(Color(0xFF100A18)).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(6.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            when {
                item == null -> Text("اختر عنصرًا من القائمة", color = BrowserMuted, fontSize = 14.sp)
                live && item.streamUrl.isNotBlank() -> StreamPreview(item, muted, slot)
                item.posterUrl.isNotBlank() || item.logoUrl.isNotBlank() ->
                    AsyncImage(item.posterUrl.ifBlank { item.logoUrl }, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else -> Icon(if (item.kind == MediaKind.LIVE) Icons.Rounded.LiveTv else if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                    null, tint = BrowserAccent, modifier = Modifier.size(45.dp))
            }
        }
        if (item != null) {
            Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (compact) 15.sp else 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(program?.title ?: item.category, color = BrowserMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(onClick = onOpen, modifier = Modifier.weight(1f).heightIn(min = 37.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrowserOrange, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp), shape = RoundedCornerShape(8.dp)) {
                    Icon(if (live) Icons.Rounded.Fullscreen else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (live) "ملء الشاشة" else if (item.kind == MediaKind.SERIES) "الحلقات" else "تشغيل", fontSize = 12.sp, maxLines = 1)
                }
                CatalogIcon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة", onFavorite)
                if (live) CatalogIcon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    if (muted) "تشغيل صوت المعاينة" else "كتم صوت المعاينة", onMute)
            }
        }
    }
}

private const val WATCHED = "__wajed_browser_watched__"
private enum class VodSort(val label: String) {
    PROVIDER("ترتيب المصدر"), NEWEST("الأحدث إضافة"), NAME("الاسم")
}

/** Poster catalogue for movies and series, with an independent category rail. */
@Composable
private fun WajedVodBrowser(
    tab: String, library: List<MediaItem>, history: List<WatchHistoryEntry>,
    favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit, onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit, onNotifications: () -> Unit, onParental: (() -> Unit)?
) {
    val movies = tab == "MOVIES"
    var chosenCategory by remember(tab) { mutableStateOf(ALL) }
    var query by remember(tab) { mutableStateOf("") }
    var sort by remember(tab) { mutableStateOf(VodSort.PROVIDER) }
    var sortOpen by remember(tab) { mutableStateOf(false) }
    var actionItem by remember(tab) { mutableStateOf<MediaItem?>(null) }

    val favoriteItems = remember(library, favorites) {
        library.filter { favoriteKey(it) in favorites }
    }
    // Resume movies from the current visible catalogue, not an old stream URL.
    // Series history contains playable episode entries rather than parent IDs.
    val watched = remember(library, history, movies) {
        val itemsByKey = library.associateBy(::itemKey)
        val activeSources = library.map { it.sourceKey }.toSet()
        history.asSequence().sortedByDescending { it.updatedAt }.mapNotNull { entry ->
            val item = entry.item
            if (movies) {
                if (item.kind == MediaKind.MOVIE &&
                    shouldOfferResume(item.kind, entry.positionMs, entry.durationMs)) {
                    itemsByKey[itemKey(item)]?.let { entry.copy(item = it) }
                } else null
            } else if (item.kind == MediaKind.EPISODE && item.sourceKey in activeSources) {
                entry
            } else null
        }.distinctBy { itemKey(it.item) }.toList()
    }
    val watchedByKey = remember(watched) { watched.associateBy { itemKey(it.item) } }
    val categories = remember(library, favoriteItems, watched, movies) {
        buildList {
            add(BrowserCategory(WATCHED, if (movies) "استئناف المشاهدة" else "شوهدت مؤخرًا", watched.size))
            add(BrowserCategory(ALL, "الجميع", library.size))
            add(BrowserCategory(FAV, "المفضلة", favoriteItems.size))
            CategoryOrdering.build(library).forEach { add(BrowserCategory(it.key, it.label, it.count)) }
        }
    }
    val filtered = remember(library, favoriteItems, watched, chosenCategory, query, sort) {
        val base = when (chosenCategory) {
            WATCHED -> watched.map { it.item }
            ALL -> library
            FAV -> favoriteItems
            else -> library.filter { it.categoryKey == chosenCategory }
        }
        val trimmed = query.trim()
        val matching = if (trimmed.isBlank()) base else base.filter {
            it.title.contains(trimmed, ignoreCase = true)
        }
        if (chosenCategory == WATCHED) matching else when (sort) {
            VodSort.PROVIDER -> matching
            VodSort.NEWEST -> MediaRecency.newestFirst(matching)
            VodSort.NAME -> matching.sortedBy { it.title.lowercase() }
        }
    }
    LaunchedEffect(categories, chosenCategory) {
        if (categories.none { it.key == chosenCategory }) chosenCategory = ALL
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(tab, chosenCategory, query, sort, filtered.isNotEmpty()) {
        if (filtered.isNotEmpty()) gridState.scrollToItem(0)
    }
    val section = categories.firstOrNull { it.key == chosenCategory }?.name ?: "الجميع"

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF21102F), BrowserBg, Color(0xFF090610)))
            )
        ) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.10f
            val columns = when {
                wide && maxWidth >= 680.dp -> 5
                wide -> 4
                maxWidth >= 510.dp -> 3
                else -> 2
            }
            val cardGap = if (wide) 9.dp else 8.dp
            val compact = maxHeight < 440.dp
            Column(
                Modifier.fillMaxSize().padding(horizontal = if (wide) 10.dp else 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CatalogTopBar(tab, query, { query = it }, onTab, onNotifications, onParental, wide)
                HorizontalDivider(color = BrowserLine)
                val catalogue: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (chosenCategory != WATCHED) {
                                Box {
                                    var sortFocused by remember { mutableStateOf(false) }
                                    OutlinedButton(
                                        onClick = { sortOpen = true },
                                        modifier = Modifier.onFocusChanged { sortFocused = it.isFocused },
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(if (sortFocused) 2.dp else 1.dp,
                                            if (sortFocused) Color.White else BrowserLine),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrowserMuted)
                                    ) {
                                        Text(sort.label + "  ▾", maxLines = 1, fontSize = 12.sp)
                                    }
                                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                                        VodSort.values().forEach { choice ->
                                            DropdownMenuItem(
                                                text = { Text(choice.label, color = if (sort == choice) BrowserAccent else Color.White) },
                                                onClick = { sort = choice; sortOpen = false }
                                            )
                                        }
                                    }
                                }
                            }
                            Text("$section  (${filtered.size})", modifier = Modifier.weight(1f),
                                color = Color.White, fontWeight = FontWeight.SemiBold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = if (wide) 15.sp else 13.sp)
                        }
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    if (chosenCategory == WATCHED) "لا توجد مشاهدات سابقة"
                                    else if (chosenCategory == FAV) "لا توجد عناصر في المفضلة"
                                    else "لا توجد نتائج",
                                    color = BrowserMuted, fontSize = 14.sp
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(cardGap),
                                verticalArrangement = Arrangement.spacedBy(cardGap),
                                contentPadding = PaddingValues(bottom = 9.dp, start = 2.dp, end = 2.dp, top = 2.dp)
                            ) {
                                gridItems(filtered, key = { itemKey(it) }) { item ->
                                    VodPosterCard(item, watchedByKey[itemKey(item)], favoriteKey(item) in favorites,
                                        compact, { onSelect(item) }, { actionItem = item })
                                }
                            }
                        }
                    }
                }
                if (wide) {
                    Row(Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.weight(.24f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                                .background(BrowserPanel).padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(if (movies) Icons.Rounded.Movie else Icons.Rounded.Tv,
                                    null, tint = BrowserAccent, modifier = Modifier.size(if (compact) 24.dp else 32.dp))
                                Text(if (movies) "تصنيفات الأفلام" else "تصنيفات المسلسلات",
                                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            LazyColumn(Modifier.fillMaxWidth().weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                items(categories, key = { it.key }) { category ->
                                    CategoryLine(category, category.key == chosenCategory) {
                                        chosenCategory = category.key
                                    }
                                }
                            }
                        }
                        catalogue(Modifier.weight(.76f).fillMaxHeight())
                    }
                } else {
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(categories, key = { it.key }) { category ->
                            FilterChip(
                                selected = category.key == chosenCategory,
                                onClick = { chosenCategory = category.key },
                                label = { Text("${category.name}  ${category.count}", maxLines = 1) }
                            )
                        }
                    }
                    catalogue(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        // Long press offers actions without adding separate focus stops to each poster.
        actionItem?.let { item ->
            val favorite = favoriteKey(item) in favorites
            AlertDialog(
                onDismissRequest = { actionItem = null },
                title = { Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onFavorite(item); actionItem = null }
                    ) {
                        Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة")
                    }
                },
                confirmButton = {
                    Button(onClick = { actionItem = null; onSelect(item) }) {
                        Text(if (item.kind == MediaKind.SERIES) "الحلقات" else "تشغيل")
                    }
                },
                dismissButton = { TextButton(onClick = { actionItem = null }) { Text("إغلاق") } }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VodPosterCard(
    item: MediaItem, history: WatchHistoryEntry?, favorite: Boolean, compact: Boolean,
    onClick: () -> Unit, onOptions: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    Column(
        Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .border(if (focused) 2.dp else 1.dp, if (focused) Color(0xFFEAD0FF) else BrowserLine, shape)
            .clip(shape).background(if (focused) Color(0xFF47265D) else BrowserPanel)
            .combinedClickable(onClick = onClick, onLongClick = onOptions,
                onClickLabel = if (item.kind == MediaKind.SERIES) "عرض الحلقات" else "تشغيل",
                onLongClickLabel = "خيارات المفضلة"),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .background(Brush.verticalGradient(listOf(Color(0xFF39214C), Color(0xFF160D21)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (item.kind == MediaKind.SERIES || item.kind == MediaKind.EPISODE) Icons.Rounded.Tv else Icons.Rounded.Movie,
                null, tint = BrowserMuted, modifier = Modifier.size(if (compact) 30.dp else 42.dp))
            val poster = item.posterUrl.ifBlank { item.logoUrl }
            if (poster.isNotBlank()) {
                AsyncImage(poster, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (favorite) {
                Box(Modifier.align(Alignment.TopEnd).padding(5.dp).background(Color(0xD9171022), RoundedCornerShape(6.dp)).padding(5.dp)) {
                    Icon(Icons.Rounded.Favorite, "مفضل", tint = BrowserAccent, modifier = Modifier.size(14.dp))
                }
            }
            if (focused) {
                Box(Modifier.align(Alignment.Center).background(Color(0xD9361549), RoundedCornerShape(18.dp)).padding(8.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
            val progress = if (history != null && history.durationMs > 0L) {
                (history.positionMs.toFloat() / history.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            if (progress > 0f) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Color(0xFF422A54))) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(BrowserOrange))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(if (compact) 35.dp else 43.dp).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center) {
            Text(item.title, color = Color.White, fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
