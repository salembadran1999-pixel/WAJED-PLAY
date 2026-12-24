package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk
import com.goldeniptv.player.ui.presentation.CatalogArtworkPolicy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.core.settings.ExternalPlayer
import com.goldeniptv.player.core.settings.resolveLiveFormat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.CategoryOrdering
import com.goldeniptv.player.data.model.CatalogueSection
import com.goldeniptv.player.data.model.CatalogueSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.MediaRecency
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.shouldOfferResume

internal val LocalContentCounts = staticCompositionLocalOf { false }

private val BrowserBg = WajedInk.canvas
private val BrowserPanel = WajedInk.panel
private val BrowserLine = WajedInk.line
private val BrowserAccent = WajedInk.violet
private val BrowserOrange = WajedInk.amber
private val BrowserMuted = WajedInk.muted
private const val ALL = "__wajed_browser_all__"
private const val FAV = "__wajed_browser_favorite__"

private data class BrowserCategory(val key: String, val name: String, val count: Int, val logoUrl: String? = null)
private fun itemKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

/** Three independent TV-friendly columns on landscape; stacked catalogue on phones. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WajedCatalogBrowser(
    section: CatalogueSection?, savedFavorites: List<MediaItem>,
    tab: String, library: List<MediaItem>, epg: List<EpgProgram>, now: Long,
    favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit, onSelect: (MediaItem) -> Unit,
    onLiveOpen: (MediaItem, List<MediaItem>) -> Unit, lastLiveItem: MediaItem?,
    onFavorite: (MediaItem) -> Unit, onNotifications: () -> Unit,
    onParental: (() -> Unit)?, history: List<WatchHistoryEntry>
) {
    if (tab == "LATEST") {
        WajedLatestScreen(library, favorites, favoriteKey, onTab, onSelect,
            onFavorite, onNotifications, onParental)
        return
    }
    if (tab == "MOVIES" || tab == "SERIES") {
        WajedVodBrowser(requireNotNull(section), savedFavorites, tab, library, history, favorites, favoriteKey, onTab, onSelect,
            onFavorite, onNotifications, onParental)
        return
    }
    val context = LocalContext.current
    val playbackPreferences = remember(tab) { PlayerPreferences.read(context) }
    val previewSlot = remember(tab) { PreviewSlot() }
    val liveHandoff = LocalLivePlayerHandoff.current
    var chosenCategory by rememberSaveable(tab) { mutableStateOf(ALL) }
    var categoryPickerOpen by rememberSaveable(tab) { mutableStateOf(false) }
    var query by rememberSaveable(tab) { mutableStateOf("") }
    var selectedKey by remember(tab) { mutableStateOf<String?>(null) }
    var muted by rememberSaveable(tab) { mutableStateOf(false) }
    val categoryFocus = remember(tab) { FocusRequester() }
    val contentFocus = remember(tab) { FocusRequester() }
    val categoryState = rememberLazyListState()
    val channelState = rememberLazyListState()
    val remote = WajedRemoteMode()
    var returnToLiveItems by rememberSaveable(tab) { mutableStateOf(false) }
    val initialLiveFocus = remember(tab) { if (returnToLiveItems) contentFocus else categoryFocus }
    WajedInitialFocus(initialLiveFocus, remote)

    val favoriteItems = remember(section, savedFavorites) { section?.favorites(savedFavorites).orEmpty() }
    val providerCategories = remember(section, library) { section?.categories ?: CategoryOrdering.build(library) }
    // At most one existing provider image per named live package. One pass, no
    // image lookup service and no changes to categories or their order.
    var categoryLogos by remember(providerCategories, library, tab) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(providerCategories, library, tab) {
        categoryLogos = withContext(Dispatchers.Default) {
            val expected = providerCategories.mapNotNull { option ->
                CatalogArtworkPolicy.providerArtworkKey(option.label)?.let { option.key to it }
            }.toMap()
            val found = mutableMapOf<String, String>()
            if (expected.isNotEmpty()) {
                for (item in library) {
                    if (found.size == expected.size) break
                    if (item.kind != MediaKind.LIVE) continue
                    val key = item.categoryKey
                    val brand = expected[key] ?: continue
                    if (key in found || (item.logoUrl.isBlank() && item.posterUrl.isBlank())) continue
                    CatalogArtworkPolicy.representativeLogo(brand, item.title, item.logoUrl, item.posterUrl)
                        ?.let { found[key] = it }
                }
            }
            found.toMap()
        }
    }
    val categories = remember(providerCategories, categoryLogos, favoriteItems.size, tab, library.size) {
        buildList {
            add(BrowserCategory(ALL, "الجميع", library.size))
            if (tab != "FAVORITES") add(BrowserCategory(FAV, "المفضلة", favoriteItems.size))
            providerCategories.forEach { add(BrowserCategory(it.key, it.label, it.count, categoryLogos[it.key])) }
        }
    }
    val base = remember(section, library, chosenCategory, favoriteItems) {
        when (chosenCategory) {
            ALL -> library
            FAV -> favoriteItems
            else -> section?.category(chosenCategory) ?: library.filter { it.categoryKey == chosenCategory }
        }
    }
    val searchResult = catalogueQuery(base, query, includeCategory = true)
    val filtering = searchResult == null
    val filtered = searchResult.orEmpty()
    var lastFilter by rememberSaveable(tab) { mutableStateOf(chosenCategory + "|" + query) }
    LaunchedEffect(chosenCategory, query, filtering) {
        val filter = chosenCategory + "|" + query
        if (!filtering && lastFilter != filter) {
            lastFilter = filter
            if (filtered.isNotEmpty()) channelState.scrollToItem(0)
        }
    }
    val selected = remember(filtered, selectedKey) {
        selectedKey?.let { key -> filtered.firstOrNull { itemKey(it) == key } }
    }
    // Only index the currently selected channel, not all 20,000 programmes on the UI thread.
    val epgId = selected?.epgId
    var selectedPrograms by remember(epg, epgId) { mutableStateOf<List<EpgProgram>>(emptyList()) }
    LaunchedEffect(epg, epgId) {
        if (!epgId.isNullOrBlank()) selectedPrograms = withContext(Dispatchers.Default) {
            epg.filter { it.channelId == epgId }
        }
    }
    val program = selectedPrograms.firstOrNull { it.startEpochMs <= now && it.endEpochMs > now }
    LaunchedEffect(categories, chosenCategory) {
        if (categories.none { it.key == chosenCategory }) chosenCategory = ALL
    }
    fun open(item: MediaItem) {
        val target = resolveLiveFormat(item, playbackPreferences.liveFormat)
        if (playbackPreferences.externalPlayer != ExternalPlayer.INTERNAL ||
            !previewSlot.handoff(target, liveHandoff, muted)) previewSlot.stop()
        selectedKey = null
        returnToLiveItems = true
        if (item.kind == MediaKind.LIVE) onLiveOpen(item, if (chosenCategory == ALL) filtered.filter { it.sourceKey == item.sourceKey && it.categoryKey == item.categoryKey } else filtered)
        else onSelect(item)
    }
    // Keep the last watched channel in view after zapping; don't restart its preview.
    LaunchedEffect(lastLiveItem, filtered, returnToLiveItems) {
        if (returnToLiveItems && lastLiveItem != null) {
            val index = filtered.indexOfFirst { itemKey(it) == itemKey(lastLiveItem) }
            if (index >= 0 && channelState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                channelState.scrollToItem(index)
            }
        }
    }
    fun selectCategory(key: String) {
        previewSlot.stop()
        selectedKey = null
        returnToLiveItems = false
        chosenCategory = key
    }
    fun switchTab(next: String) {
        previewSlot.leaveTab()
        selectedKey = null
        onTab(next)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(wajedStageBrush())) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.10f
            val smallHeight = maxHeight < 430.dp
            val detailHeight = (maxHeight * .42f).coerceIn(190.dp, 320.dp).coerceAtMost(maxHeight * .66f)
            // Prioritize complete names while retaining a 16:9 video preview.
            val categoryFraction = .27f
            val channelFraction = .34f
            val previewFraction = 1f - categoryFraction - channelFraction
            val widePreviewHeight = minOf(maxWidth * previewFraction * 9f / 16f, maxHeight * .65f)
            Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 7.dp else 9.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogTopBar(tab, query, { value -> query = value; previewSlot.stop(); selectedKey = null },
                    ::switchTab, onNotifications, onParental, wide,
                    searchBase = base, searchScope = categories.firstOrNull { it.key == chosenCategory }?.name.orEmpty(), includeCategory = true)
                if (wide) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(categoryFraction).fillMaxHeight()
                            .clip(RoundedCornerShape(9.dp)).background(WajedInk.panel)
                            .border(1.dp, wajedDepthRim(), RoundedCornerShape(9.dp)).padding(4.dp)) {
                            CategoryRailHeader("التصنيفات", categories.size) { categoryPickerOpen = true }
                            LazyColumn(Modifier.fillMaxWidth().weight(1f)
                                .focusRequester(categoryFocus).focusRestorer().focusGroup(),
                                state = categoryState, verticalArrangement = Arrangement.spacedBy(4.dp),
                                contentPadding = PaddingValues(bottom = 4.dp)) {
                                items(categories, key = { it.key }) { category ->
                                    CategoryLine(category, category.key == chosenCategory, smallHeight,
                                        Modifier.focusProperties { if (filtered.isNotEmpty()) right = contentFocus }) {
                                        selectCategory(category.key)
                                    }
                                }
                            }
                        }
                        Box(Modifier.weight(channelFraction).fillMaxHeight()) {
                            CatalogueItems(filtered, selectedKey ?: lastLiveItem?.let(::itemKey), favorites, favoriteKey, smallHeight, channelState, contentFocus, categoryFocus,
                                filtering = filtering, onPreview = { previewSlot.stop(); selectedKey = itemKey(it) }) { item ->
                                if (selectedKey == itemKey(item)) open(item)
                                else { previewSlot.stop(); selectedKey = itemKey(item) }
                            }
                        }
                        CatalogDetails(
                            selected, program, muted, { muted = !muted },
                            selected?.let { favoriteKey(it) in favorites } ?: false,
                            { selected?.let(onFavorite) }, { selected?.let(::open) },
                            previewSlot, Modifier.weight(previewFraction).fillMaxHeight(), smallHeight,
                            previewHeight = widePreviewHeight
                        )
                    }
                } else {
                    CategoryPickerButton(categories.firstOrNull { it.key == chosenCategory },
                        Modifier.focusRequester(categoryFocus)) { categoryPickerOpen = true }
                    if (selected != null) CatalogDetails(selected, program, muted, { muted = !muted },
                        favoriteKey(selected) in favorites, { onFavorite(selected) }, { open(selected) },
                        previewSlot, Modifier.fillMaxWidth().height(detailHeight), true)
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        CatalogueItems(filtered, selectedKey ?: lastLiveItem?.let(::itemKey), favorites, favoriteKey, true, channelState, contentFocus, null,
                            filtering = filtering, onPreview = { previewSlot.stop(); selectedKey = itemKey(it) }) { item ->
                            if (selectedKey == itemKey(item)) open(item)
                            else { previewSlot.stop(); selectedKey = itemKey(item) }
                        }
                    }
                }
            }
        }
        if (categoryPickerOpen) CategoryChooser(categories, chosenCategory,
            onDismiss = { categoryPickerOpen = false },
            onSelect = { category -> categoryPickerOpen = false; selectCategory(category.key) })
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun CatalogTopBar(
    tab: String, query: String, onQuery: (String) -> Unit, onTab: (String) -> Unit,
    onNotifications: () -> Unit, onParental: (() -> Unit)?, wide: Boolean,
    searchBase: List<MediaItem>? = null, searchScope: String = "", includeCategory: Boolean = false
) {
    var searchOpen by remember(tab) { mutableStateOf(false) }
    val tabs = listOf("HOME" to "الرئيسية", "LIVE" to "مباشر", "MOVIES" to "أفلام", "SERIES" to "المسلسلات",
        "FAVORITES" to "المفضلة", "PLATFORMS" to "المنصات", "EPG" to "دليل البرامج", "HISTORY" to "المشاهدة")
    val navState = rememberLazyListState()
    LaunchedEffect(tab) {
        val index = tabs.indexOfFirst { it.first == tab }
        if (index >= 0 && navState.layoutInfo.visibleItemsInfo.none { it.index == index }) navState.scrollToItem(index)
    }
    val nav: @Composable (Modifier) -> Unit = { modifier ->
        LazyRow(modifier.focusRestorer().focusGroup(), state = navState,
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            items(tabs, key = { it.first }) { (id, label) ->
                var focused by remember { mutableStateOf(false) }
                TextButton(onClick = { if (id != tab) onTab(id) },
                    modifier = Modifier.heightIn(min = 38.dp).onFocusChanged { focused = it.isFocused }
                        .then(if (focused || id == tab) Modifier.background(wajedDepthFace(focused, id == tab), RoundedCornerShape(7.dp))
                            .wajedBevel(7.dp, focused) else Modifier),
                    contentPadding = PaddingValues(horizontal = if (wide) 5.dp else 8.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(containerColor = Color.Transparent),
                    border = when {
                        focused -> BorderStroke(2.dp, wajedDepthRim(true))
                        id == tab -> BorderStroke(1.dp, wajedDepthRim(selected = true))
                        else -> null
                    },
                    shape = RoundedCornerShape(7.dp)) {
                    Text(label, color = if (id == tab && !focused) BrowserOrange else Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (id == tab || focused) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
    val searchButton: @Composable (Modifier) -> Unit = { modifier ->
        var focused by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { searchOpen = true },
            modifier = modifier.onFocusChanged { focused = it.isFocused }.background(wajedDepthFace(focused), RoundedCornerShape(9.dp))
                .wajedBevel(9.dp, focused),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = BrowserAccent)) {
            Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(query.ifBlank { "البحث" }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth().background(wajedDepthFace(), RoundedCornerShape(11.dp))
            .border(1.dp, wajedDepthRim(), RoundedCornerShape(11.dp)).padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            nav(Modifier.weight(1f))
            searchButton(Modifier.width(106.dp).heightIn(min = 40.dp))
            if (onParental != null) CatalogIcon(Icons.Rounded.Lock, "الرقابة الأبوية", onParental)
            CatalogIcon(Icons.Rounded.NotificationsNone, "الإشعارات", onNotifications)
            CatalogIcon(Icons.Rounded.Settings, "الإعدادات") { onTab("SETTINGS") }
            WajedBrandLockup(compact = true, wordmarkWidth = 61.dp)
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            nav(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                searchButton(Modifier.weight(1f))
                if (onParental != null) CatalogIcon(Icons.Rounded.Lock, "الرقابة الأبوية", onParental)
                CatalogIcon(Icons.Rounded.NotificationsNone, "الإشعارات", onNotifications)
                CatalogIcon(Icons.Rounded.Settings, "الإعدادات") { onTab("SETTINGS") }
            }
        }
    }
    if (searchOpen) {
        WajedSectionSearchDialog(
            tab = tab, query = query, items = searchBase, scope = searchScope, includeCategory = includeCategory,
            onDismiss = { searchOpen = false },
            onApply = { onQuery(it); searchOpen = false }
        )
    }
}

@Composable
private fun CatalogIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    IconButton(onClick = onClick, modifier = Modifier.size(43.dp).onFocusChanged { focused = it.isFocused }
        .background(wajedDepthFace(focused), RoundedCornerShape(8.dp))
        .border(if (focused) 2.dp else 1.dp, wajedDepthRim(focused), RoundedCornerShape(8.dp))) {
        WajedRaisedIcon(icon, 25.dp, focused, description = label, plate = false)
    }
}

@Composable
private fun CategoryRailHeader(label: String, count: Int, onSearch: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 7.dp, top = 2.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = WajedInk.text,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (LocalContentCounts.current) Text(count.toString(), color = BrowserMuted, fontSize = 11.sp)
        IconButton(onClick = onSearch, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Search, "بحث التصنيفات", tint = BrowserAccent, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun CategoryPickerButton(category: BrowserCategory?, modifier: Modifier = Modifier, showArtwork: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Card(onClick = onClick,
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused, selected = true))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 49.dp).background(wajedDepthFace(focused, true))
            .wajedBevel(10.dp, focused).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showArtwork) CategoryArtwork(category?.name ?: "الجميع", Modifier.size(36.dp, 25.dp), providerLogo = category?.logoUrl)
            Column(Modifier.weight(1f)) {
                Text("التصنيف", color = BrowserAccent, fontSize = 11.sp)
                Text(category?.name ?: "الجميع", color = WajedInk.text, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
            }
            if (LocalContentCounts.current) Text(category?.count?.toString().orEmpty(), color = BrowserMuted, fontSize = 12.sp)
            Icon(Icons.Rounded.ExpandMore, "اختيار التصنيف", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CategoryChooser(categories: List<BrowserCategory>, selected: String,
    showArtwork: Boolean = true, onDismiss: () -> Unit, onSelect: (BrowserCategory) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(categories, query) {
        if (query.isBlank()) categories else categories.filter { it.name.contains(query.trim(), true) }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex =
        categories.indexOfFirst { it.key == selected }.coerceAtLeast(0))
    val focus = remember { FocusRequester() }
    val remote = WajedRemoteMode()
    LaunchedEffect(query) {
        if (query.isNotBlank() && matches.isNotEmpty()) listState.scrollToItem(0)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WajedInitialFocus(focus, remote && matches.isNotEmpty())
        Box(Modifier.widthIn(max = 660.dp).fillMaxWidth(.92f).fillMaxHeight(.86f)
            .clip(RoundedCornerShape(20.dp)).background(wajedSearchBackdrop())
            .border(1.5.dp, wajedSearchRim(), RoundedCornerShape(20.dp))) {
            val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                SearchDialogHeader("البحث في التصنيفات", if (LocalContentCounts.current) "${matches.size} تصنيف" else null, Icons.Rounded.Search, onDismiss)
                WajedSearchField(query, { query = it }, "اكتب اسم التصنيف", Modifier.fillMaxWidth()) {
                    keyboard?.hide()
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1f).focusRequester(focus).focusRestorer().focusGroup(),
                    state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(matches, key = { it.key }) { category ->
                        CategoryLine(category, category.key == selected, compact = false, showArtwork = showArtwork) { onSelect(category) }
                    }
                    if (matches.isEmpty()) item {
                        Text("لا توجد نتائج", color = BrowserMuted, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryLine(category: BrowserCategory, selected: Boolean, compact: Boolean,
    modifier: Modifier = Modifier, showArtwork: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()
        .onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused, selected)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Row(Modifier.fillMaxWidth().heightIn(min = if (showArtwork) (if (compact) 34.dp else 42.dp) else (if (compact) 46.dp else 54.dp))
            .background(wajedDepthFace(focused, selected)).wajedBevel(10.dp, focused)
            .padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.width(3.dp).height(22.dp)
                .background(if (focused) WajedInk.amber else if (selected) BrowserAccent else Color.Transparent,
                    RoundedCornerShape(2.dp)))
            if (showArtwork) CategoryArtwork(category.name, Modifier.size(if (compact) 27.dp else 34.dp, if (compact) 20.dp else 24.dp),
                tint = if (selected) WajedInk.amber else WajedInk.muted, providerLogo = category.logoUrl)
            Text(category.name, Modifier.weight(1f),
                color = if (selected && !focused) WajedInk.amber else Color.White,
                fontSize = if (showArtwork) (if (compact) 12.sp else 14.sp) else (if (compact) 14.sp else 16.sp),
                lineHeight = if (compact) 16.sp else 19.sp, softWrap = true,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal)
            if (LocalContentCounts.current) Text(category.count.toString(), color = if (selected && !focused) WajedInk.amber else WajedInk.muted,
                fontSize = if (compact) 11.sp else 12.sp,
                modifier = Modifier.background(Color(0x550A0613), RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 3.dp))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun CatalogueItems(
    items: List<MediaItem>, selected: String?, favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    compact: Boolean, listState: androidx.compose.foundation.lazy.LazyListState,
    contentFocus: FocusRequester, categoryFocus: FocusRequester?,
    filtering: Boolean = false,
    onPreview: ((MediaItem) -> Unit)? = null,
    onClick: (MediaItem) -> Unit
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(BrowserPanel), contentAlignment = Alignment.Center) {
            if (filtering) CircularProgressIndicator(Modifier.size(28.dp), color = BrowserAccent)
            else Text("لا يوجد محتوى", color = BrowserMuted)
        }
    } else LazyColumn(Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)).background(WajedInk.panel)
        .border(1.dp, wajedDepthRim(), RoundedCornerShape(9.dp)).padding(3.dp).focusRequester(contentFocus)
        .focusRestorer().focusGroup(), state = listState, verticalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = PaddingValues(bottom = 4.dp)) {
        itemsIndexed(items, key = { _, item -> itemKey(item) }) { i, item ->
            var focused by remember { mutableStateOf(false) }
            val active = selected == itemKey(item)
            Card(modifier = Modifier.fillMaxWidth()
                    .focusProperties { if (categoryFocus != null) left = categoryFocus }
                    .onFocusChanged { focused = it.isFocused }
                    .combinedClickable(onClick = { onClick(item) },
                        onLongClick = if (item.kind == MediaKind.LIVE && onPreview != null) ({ onPreview(item) }) else null),
                shape = RoundedCornerShape(10.dp), border = BorderStroke(if (focused) 2.dp else 1.dp,
                    wajedDepthRim(focused, active)),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Row(Modifier.fillMaxWidth().heightIn(min = if (item.kind == MediaKind.LIVE) (if (compact) 36.dp else 44.dp) else (if (compact) 48.dp else 58.dp))
                    .background(wajedDepthFace(focused, active)).wajedBevel(10.dp, focused)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text((i + 1).toString(), color = if (active) BrowserOrange else BrowserMuted, fontSize = 11.sp, modifier = Modifier.widthIn(min = 19.dp))
                    if (item.kind == MediaKind.LIVE) {
                        ChannelLogo(item, Modifier.size(if (compact) 30.dp else 38.dp, if (compact) 24.dp else 30.dp))
                    } else {
                        val artwork = item.logoUrl.ifBlank { item.posterUrl }
                        if (artwork.isNotBlank()) AsyncImage(artwork, null, Modifier.size(if (compact) 28.dp else 36.dp)
                            .background(Color(0x14FFFFFF), RoundedCornerShape(8.dp)).padding(2.dp), contentScale = ContentScale.Fit)
                        else WajedRaisedIcon(if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                            if (compact) 24.dp else 33.dp, focused, plate = false)
                    }
                    Text(item.title, Modifier.weight(1f), color = if (active && !focused) WajedInk.amber else WajedInk.text,
                        fontSize = if (compact) 12.sp else 14.sp, lineHeight = if (compact) 16.sp else 19.sp, softWrap = true,
                        fontWeight = if (active || focused) FontWeight.SemiBold else FontWeight.Normal)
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
    slot: PreviewSlot, modifier: Modifier, compact: Boolean, previewHeight: Dp? = null
) {
    val live = item?.kind == MediaKind.LIVE
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(wajedDepthFace(selected = true))
        .border(1.dp, wajedDepthRim(selected = true), RoundedCornerShape(12.dp)).wajedBevel(12.dp).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().then(if (previewHeight != null) Modifier.height(previewHeight) else Modifier.weight(1f))
            .border(2.dp, wajedDepthRim(selected = true), RoundedCornerShape(8.dp)).padding(2.dp)
            .clip(RoundedCornerShape(6.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            when {
                item == null -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WajedRaisedIcon(Icons.Rounded.LiveTv, 49.dp, false)
                    Text("اختر قناة للتشغيل", color = WajedInk.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                live && item.streamUrl.isNotBlank() -> {
                    StreamPreview(item, muted, slot, onOpen)
                    // A Compose hit target over the video works for both touch and TV OK.
                    var previewFocused by remember { mutableStateOf(false) }
                    Box(Modifier.matchParentSize()
                        .onFocusChanged { previewFocused = it.isFocused }
                        .clickable(onClickLabel = "ملء الشاشة", onClick = onOpen)
                        .then(if (previewFocused) Modifier.border(2.dp, Color.White, RoundedCornerShape(6.dp)) else Modifier),
                        contentAlignment = Alignment.BottomEnd) {

                    }
                }
                item.posterUrl.isNotBlank() || item.logoUrl.isNotBlank() ->
                    AsyncImage(item.posterUrl.ifBlank { item.logoUrl }, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else -> Icon(if (item.kind == MediaKind.LIVE) Icons.Rounded.LiveTv else if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                    null, tint = BrowserAccent, modifier = Modifier.size(45.dp))
            }
        }
        if (item == null && previewHeight != null) {
            Text("OK للمعاينة · OK مرة أخرى للتشغيل", color = BrowserMuted,
                fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(8.dp))
        }
        if (item != null) {
            Column(Modifier.fillMaxWidth().heightIn(max = if (compact) 76.dp else 112.dp)
                .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, color = WajedInk.text, fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 15.sp else 19.sp, lineHeight = if (compact) 20.sp else 25.sp)
                Text(item.category, color = BrowserMuted, fontSize = 12.sp, lineHeight = 16.sp)
                if (program != null) Text(program.title, color = BrowserAccent, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!live) Button(onClick = onOpen, modifier = Modifier.weight(1f).heightIn(min = 37.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrowserOrange, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp), shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (item.kind == MediaKind.SERIES) "الحلقات" else "تشغيل", fontSize = 12.sp, maxLines = 1)
                }
                CatalogIcon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) "إزالة من المفضلة" else "إضافة إلى المفضلة", onFavorite)
                if (live) CatalogIcon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    if (muted) "تشغيل صوت المعاينة" else "كتم صوت المعاينة", onMute)
            }
        }
    }
}

private const val FOLLOWED = "__wajed_browser_followed__"
private const val WATCHED = "__wajed_browser_watched__"
private enum class VodSort(val label: String) {
    PROVIDER("ترتيب المصدر"), NEWEST("الأحدث إضافة"), NAME("الاسم")
}

/** Poster catalogue for movies and series, with an independent category rail. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WajedVodBrowser(
    section: CatalogueSection, savedFavorites: List<MediaItem>,
    tab: String, sourceLibrary: List<MediaItem>, history: List<WatchHistoryEntry>,
    favorites: Set<String>, favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit, onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit, onNotifications: () -> Unit, onParental: (() -> Unit)?
) {
    val latest = tab == "LATEST"
    var latestKind by rememberSaveable(tab) { mutableStateOf("MOVIES") }
    val movies = if (latest) latestKind == "MOVIES" else tab == "MOVIES"
    val movieCount = remember(sourceLibrary, latest) { if (latest) sourceLibrary.count { it.kind == MediaKind.MOVIE } else 0 }
    val seriesCount = remember(sourceLibrary, latest) { if (latest) sourceLibrary.count { it.kind == MediaKind.SERIES } else 0 }
    val library = remember(sourceLibrary, latest, movies) {
        if (!latest) sourceLibrary else sourceLibrary.filter {
            it.kind == (if (movies) MediaKind.MOVIE else MediaKind.SERIES)
        }
    }
    val categoryFocus = remember(tab) { FocusRequester() }
    val contentFocus = remember(tab) { FocusRequester() }
    val latestFocus = remember(tab) { FocusRequester() }
    val categoryState = rememberLazyListState()
    val remote = WajedRemoteMode()
    var returnToPosters by rememberSaveable(tab) { mutableStateOf(false) }
    val initialVodFocus = remember(tab) { if (returnToPosters && sourceLibrary.isNotEmpty()) contentFocus else if (latest) latestFocus else categoryFocus }
    WajedInitialFocus(initialVodFocus, remote)
    var chosenCategory by rememberSaveable(tab) { mutableStateOf(ALL) }
    var categoryPickerOpen by rememberSaveable(tab) { mutableStateOf(false) }
    var query by rememberSaveable(tab) { mutableStateOf("") }
    var sort by rememberSaveable(tab) { mutableStateOf(if (latest) VodSort.NEWEST else VodSort.PROVIDER) }
    var sortOpen by remember(tab) { mutableStateOf(false) }
    var actionItem by remember(tab) { mutableStateOf<MediaItem?>(null) }

    val followContext = LocalContext.current
    var followed by remember(tab, library) { mutableStateOf(emptyList<MediaItem>()) }
    var followUnavailable by remember(tab) { mutableStateOf(false) }
    LaunchedEffect(library, movies, chosenCategory) {
        if (!movies && !latest) {
            try {
                followed = com.goldeniptv.player.notifications.PanelMessages.followedSeries(followContext, library)
                followUnavailable = false
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { followUnavailable = true }
        }
    }
    val favoriteItems = remember(section, savedFavorites) { section.favorites(savedFavorites) }
    // Resume movies from the current visible catalogue, not an old stream URL.
    // Series history contains playable episode entries rather than parent IDs.
    val watched = remember(section, library, history, movies) {
        history.asSequence().sortedByDescending { it.updatedAt }.mapNotNull { entry ->
            val item = entry.item
            if (movies) {
                if (item.kind == MediaKind.MOVIE &&
                    shouldOfferResume(item.kind, entry.positionMs, entry.durationMs)) {
                    section.current(item)?.let { entry.copy(item = it) }
                } else null
            } else if (item.kind == MediaKind.EPISODE && section.hasSource(item.sourceKey) &&
                shouldOfferResume(item.kind, entry.positionMs, entry.durationMs)) {
                entry
            } else null
        }.distinctBy { itemKey(it.item) }.toList()
    }
    val watchedByKey = remember(watched) { watched.associateBy { itemKey(it.item) } }
    val providerCategories = section.categories
    val categories = remember(section, favoriteItems.size, watched.size, followed.size, movies, latest, library.size) {
        buildList {
            if (!latest) add(BrowserCategory(WATCHED, if (movies) "استئناف المشاهدة" else "شوهدت مؤخرًا", watched.size))
            if (!movies && !latest) add(BrowserCategory(FOLLOWED, "المسلسلات التي أتابعها", followed.size))
            add(BrowserCategory(ALL, "الجميع", library.size))
            if (!latest) add(BrowserCategory(FAV, "المفضلة", favoriteItems.size))
            providerCategories.forEach { add(BrowserCategory(it.key, it.label, it.count)) }
        }
    }
    val base = remember(section, library, favoriteItems, watched, followed, chosenCategory) {
        when (chosenCategory) {
            WATCHED -> watched.map { it.item }
            FOLLOWED -> followed
            ALL -> library
            FAV -> favoriteItems
            else -> section.category(chosenCategory)
        }
    }
    // Sorting is keyed by the category and sort order, not by every keystroke.
    val workerSort = chosenCategory != WATCHED && sort != VodSort.PROVIDER &&
        !(latest && chosenCategory == ALL && sort == VodSort.NEWEST)
    var sorted by remember(base, sort, workerSort) {
        mutableStateOf<List<MediaItem>?>(if (workerSort) null else base)
    }
    LaunchedEffect(base, sort, workerSort) {
        if (workerSort) sorted = withContext(Dispatchers.Default) {
            when (sort) {
                VodSort.NEWEST -> MediaRecency.newestFirst(base)
                VodSort.NAME -> CatalogueSearch.byName(base)
                VodSort.PROVIDER -> base
            }
        }
    }
    val searchResult = catalogueQuery(sorted, query, includeCategory = false)
    val filtering = searchResult == null
    val filtered = searchResult.orEmpty()
    LaunchedEffect(categories, chosenCategory) {
        if (categories.none { it.key == chosenCategory }) chosenCategory = ALL
    }
    val gridState = rememberLazyGridState()
    var previousLatestKind by rememberSaveable(tab) { mutableStateOf(latestKind) }
    LaunchedEffect(latestKind) {
        if (previousLatestKind != latestKind) {
            previousLatestKind = latestKind
            categoryState.scrollToItem(0)
        }
    }
    var lastGridFilter by rememberSaveable(tab) { mutableStateOf(latestKind + "|" + chosenCategory + "|" + query + "|" + sort.name) }
    LaunchedEffect(tab, latestKind, chosenCategory, query, sort, filtering) {
        val filter = latestKind + "|" + chosenCategory + "|" + query + "|" + sort.name
        if (!filtering && lastGridFilter != filter) {
            lastGridFilter = filter
            if (filtered.isNotEmpty()) gridState.scrollToItem(0)
        }
    }
    val sectionTitle = categories.firstOrNull { it.key == chosenCategory }?.name ?: "الجميع"

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(wajedStageBrush())
        ) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.10f
            val categoryFraction = if (maxWidth < 840.dp) .32f else .28f
            val availableWidth = if (wide) (maxWidth - 30.dp) * (1f - categoryFraction) else maxWidth - 24.dp
            val targetPosterWidth = if (wide) 128.dp else 145.dp
            val columns = ((availableWidth + 10.dp).value / (targetPosterWidth + 10.dp).value)
                .toInt().coerceIn(2, 7)
            val cardGap = 10.dp
            val compact = maxHeight < 440.dp
            Column(
                Modifier.fillMaxSize().padding(horizontal = if (wide) 10.dp else 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CatalogTopBar(tab, query, { query = it }, onTab, onNotifications, onParental, wide,
                    searchBase = sorted ?: base, searchScope = categories.firstOrNull { it.key == chosenCategory }?.name.orEmpty())
                HorizontalDivider(color = BrowserLine)
                if (latest) {
                    Row(Modifier.fillMaxWidth().focusGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        LatestChoice("أحدث الأفلام", movieCount, movies,
                            Modifier.weight(1f).then(if (movies) Modifier.focusRequester(latestFocus) else Modifier),
                            { latestKind = "MOVIES"; chosenCategory = ALL; returnToPosters = false })
                        LatestChoice("أحدث المسلسلات", seriesCount, !movies,
                            Modifier.weight(1f).then(if (!movies) Modifier.focusRequester(latestFocus) else Modifier),
                            { latestKind = "SERIES"; chosenCategory = ALL; returnToPosters = false })
                    }
                }
                val catalogue: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (!latest && chosenCategory != WATCHED) {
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
                            Text(if (LocalContentCounts.current) "$sectionTitle  (${filtered.size})" else sectionTitle, modifier = Modifier.weight(1f).heightIn(max = if (compact) 72.dp else 100.dp)
                                    .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                                color = WajedInk.text, fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End, fontSize = if (wide) 15.sp else 13.sp,
                                lineHeight = 20.sp)
                        }
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                if (filtering) CircularProgressIndicator(Modifier.size(28.dp), color = BrowserAccent)
                                else Text(
                                    if (chosenCategory == WATCHED) "لا توجد مشاهدات سابقة"
                                    else if (chosenCategory == FOLLOWED) if (followUnavailable) "تعذر جلب المتابعات؛ حاول مجدداً" else "لا توجد مسلسلات متابعة في اشتراكك"
                                    else if (chosenCategory == FAV) "لا توجد عناصر في المفضلة"
                                    else if (latest && library.isEmpty()) "لا توجد إضافات بتاريخ متاح من المصدر"
                                    else "لا توجد نتائج",
                                    color = BrowserMuted, fontSize = 14.sp
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(contentFocus).focusRestorer().focusGroup(),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(cardGap),
                                verticalArrangement = Arrangement.spacedBy(cardGap),
                                contentPadding = PaddingValues(bottom = 10.dp, start = 4.dp, end = 4.dp, top = 5.dp)
                            ) {
                                gridItemsIndexed(filtered, key = { _, item -> itemKey(item) }) { index, item ->
                                    VodPosterCard(item, watchedByKey[itemKey(item)], favoriteKey(item) in favorites,
                                        compact, { returnToPosters = true; onSelect(item) }, { actionItem = item },
                                        modifier = Modifier.focusProperties { if (wide && index % columns == 0) left = categoryFocus },
                                        showDate = latest)
                                }
                            }
                        }
                    }
                }
                if (wide) {
                    Row(Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.weight(categoryFraction).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                                .background(WajedInk.panel).border(1.dp,
                                    wajedDepthRim(), RoundedCornerShape(10.dp)).padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CategoryRailHeader(if (movies) "تصنيفات الأفلام" else "تصنيفات المسلسلات",
                                categories.size) { categoryPickerOpen = true }
                            LazyColumn(Modifier.fillMaxWidth().weight(1f).focusRequester(categoryFocus).focusRestorer().focusGroup(),
                                state = categoryState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(categories, key = { it.key }) { category ->
                                    CategoryLine(category, category.key == chosenCategory, compact,
                                        Modifier.focusProperties { if (filtered.isNotEmpty()) right = contentFocus }, showArtwork = false) {
                                        chosenCategory = category.key
                                        returnToPosters = false
                                    }
                                }
                            }
                        }
                        catalogue(Modifier.weight(1f - categoryFraction).fillMaxHeight())
                    }
                } else {
                    CategoryPickerButton(categories.firstOrNull { it.key == chosenCategory },
                        Modifier.focusRequester(categoryFocus), showArtwork = false) { categoryPickerOpen = true }
                    catalogue(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        if (categoryPickerOpen) CategoryChooser(categories, chosenCategory, showArtwork = false,
            onDismiss = { categoryPickerOpen = false },
            onSelect = { category ->
                categoryPickerOpen = false
                chosenCategory = category.key
                returnToPosters = false
            })
        // Long press offers actions without adding separate focus stops to each poster.
        actionItem?.let { item ->
            val favorite = favoriteKey(item) in favorites
            AlertDialog(
                onDismissRequest = { actionItem = null },
                title = { Text(item.title) },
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
                    Button(onClick = { actionItem = null; returnToPosters = true; onSelect(item) }) {
                        Text(if (item.kind == MediaKind.SERIES) "الحلقات" else "تشغيل")
                    }
                },
                dismissButton = { TextButton(onClick = { actionItem = null }) { Text("إغلاق") } }
            )
        }
    }
}

@Composable
private fun LatestChoice(label: String, count: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(onClick = onClick, modifier = modifier.height(39.dp).onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused, selected)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Row(Modifier.fillMaxSize().background(wajedDepthFace(focused, selected)).wajedBevel(8.dp, focused).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            Text(label, color = if (selected && !focused) BrowserOrange else Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (LocalContentCounts.current) {
                Spacer(Modifier.width(7.dp))
                Text(count.toString(), color = BrowserMuted, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VodPosterCard(
    item: MediaItem, history: WatchHistoryEntry?, favorite: Boolean, compact: Boolean,
    onClick: () -> Unit, onOptions: () -> Unit, modifier: Modifier = Modifier, showDate: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val ramadan = remember(item.kind, item.category) {
        item.kind == MediaKind.SERIES && (item.category.contains("رمضان") || item.category.contains("ramadan", ignoreCase = true))
    }
    val rim = if (ramadan && !focused) Brush.linearGradient(listOf(WajedInk.amber, Color(0xFF94643A), WajedInk.amber))
        else wajedDepthRim(focused)
    Column(
        modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .wajedLift(focused, shape, compactMotion = true)
            .border(if (focused) 3.dp else if (ramadan) 2.dp else 1.dp, rim, shape)
            .clip(shape).background(wajedDepthFace(focused)).wajedBevel(14.dp, focused)
            .combinedClickable(onClick = onClick, onLongClick = onOptions,
                onClickLabel = if (item.kind == MediaKind.SERIES) "عرض الحلقات" else "تشغيل",
                onLongClickLabel = "خيارات المفضلة"),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).padding(2.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(wajedDepthFace(focused, selected = true)),
            contentAlignment = Alignment.Center
        ) {
            WajedRaisedIcon(if (item.kind == MediaKind.SERIES || item.kind == MediaKind.EPISODE) Icons.Rounded.Tv else Icons.Rounded.Movie,
                if (compact) 38.dp else 50.dp, focused)
            val poster = item.posterUrl.ifBlank { item.logoUrl }
            if (poster.isNotBlank()) {
                AsyncImage(poster, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (favorite) {
                Box(Modifier.align(Alignment.TopEnd).padding(5.dp).background(Color(0xEA0D111D), RoundedCornerShape(6.dp)).padding(5.dp)) {
                    Icon(Icons.Rounded.Favorite, "مفضل", tint = Color(0xFFFFB4CA), modifier = Modifier.size(16.dp))
                }
            }
            if (focused) {
                Box(Modifier.align(Alignment.Center).background(Color(0xED111525),
                    androidx.compose.foundation.shape.CircleShape).padding(5.dp)) {
                    WajedRaisedIcon(Icons.Rounded.PlayArrow, 37.dp, true, plate = false)
                }
            }
            val progress = if (history != null && history.durationMs > 0L) {
                (history.positionMs.toFloat() / history.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            if (progress > 0f) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(WajedInk.line)) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(BrowserOrange))
                }
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 55.dp)
            .padding(horizontal = 7.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(item.title, color = WajedInk.text, fontSize = if (compact) 13.sp else 15.sp,
                lineHeight = if (compact) 19.sp else 22.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (showDate && item.catalogueTimestampMs > 0L) {
                val date = remember(item.catalogueTimestampMs) {
                    java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                        .format(java.util.Date(item.catalogueTimestampMs))
                }
                Text(date, color = BrowserMuted, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}


@Composable
private fun catalogueQuery(base: List<MediaItem>?, query: String, includeCategory: Boolean): List<MediaItem>? {
    val term = query.trim()
    var result by remember(base, term, includeCategory) {
        mutableStateOf<List<MediaItem>?>(if (term.isBlank()) base else null)
    }
    LaunchedEffect(base, term, includeCategory) {
        if (base != null && term.isNotBlank()) {
            delay(120L)
            result = withContext(Dispatchers.Default) { CatalogueSearch.filter(base, term, includeCategory) }
        }
    }
    return result
}
