package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.data.network.withWajedUserAgent
import com.goldeniptv.player.ui.theme.WajedInk

import android.widget.Toast
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.notifications.PanelNotice
import com.goldeniptv.player.notifications.PanelUpdate
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.CategoryOrdering
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaCategoryOption
import com.goldeniptv.player.data.model.ContentRequestSearch
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.MediaRecency
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.ui.viewmodel.GoldenUiState
import kotlinx.coroutines.delay
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldenBackground = WajedInk.canvas
private val GoldenPanel = WajedInk.panel
private val GoldenPanelRaised = WajedInk.raised
private val AccentGold = WajedInk.violet
private val BrandGold = WajedInk.violet
private const val ALL_CATEGORIES = "__GOLDEN_ALL_CATEGORIES__"

@Composable
internal fun HomeScreen(
    section: com.goldeniptv.player.data.model.CatalogueSection?,
    state: GoldenUiState,
    panelInterface: com.goldeniptv.player.notifications.PanelInterface,
    epgPrograms: List<EpgProgram>,
    visibleItems: List<MediaItem>,
    favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit,
    onSelect: (MediaItem) -> Unit,
    onResume: (MediaItem) -> Unit,
    onLiveOpen: (MediaItem, List<MediaItem>) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onLogout: () -> Unit,
    onRestart: () -> Unit,
    onManagedPlaylist: () -> Unit = {},
    noticeCatalogue: List<MediaItem> = emptyList(),
    pendingNoticeId: Int = 0,
    pendingWatch: Boolean = false,
    onNoticeWatch: (MediaItem, Int, Int) -> Unit = { _, _, _ -> },
    onNoticeConsumed: () -> Unit = {},
    onRefreshCatalogue: () -> Unit = {},
    history: List<WatchHistoryEntry>,
    parentalEnabled: Boolean,
    parentalUnlocked: Boolean,
    onUnlockParental: (String) -> Boolean,
    onLockParental: () -> Unit
) {
    var search by remember(state.activeTab) { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var parentalPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var selectedCategory by remember(state.activeTab) { mutableStateOf(ALL_CATEGORIES) }
    var showNotifications by remember { mutableStateOf(false) }
    val panelContext = LocalContext.current
    val panelScope = rememberCoroutineScope()
    var panelAuthorized by remember(state.activeProfileId) { mutableStateOf(false) }
    LaunchedEffect(state.activeProfileId) {
        while (true) {
            panelAuthorized = runCatching { PanelMessages.hasManagedSession(panelContext) }.getOrDefault(false)
            delay(30_000L)
        }
    }

    var notices by remember(state.activeProfileId) { mutableStateOf(emptyList<PanelNotice>()) }
    var noticeError by remember(state.activeProfileId) { mutableStateOf(false) }
    var popup by remember(state.activeProfileId) { mutableStateOf<PanelNotice?>(null) }
    LaunchedEffect(pendingNoticeId, pendingWatch, state.activeProfileId) {
        if (pendingNoticeId > 0) {
            try {
                val inbox = PanelMessages.notices(panelContext, pendingNoticeId)
                val selected = inbox.firstOrNull { it.id == pendingNoticeId }
                if (selected != null) {
                    panelContext.getSharedPreferences("wajed_panel_seen_" + state.activeProfileId, android.content.Context.MODE_PRIVATE)
                        .edit().putBoolean("notice_" + selected.id, true).apply()
                    popup = selected; showNotifications = false
                    if (pendingWatch && selected.watchable) {
                        val kind = if (selected.contentType in setOf("series", "episode")) MediaKind.SERIES else MediaKind.MOVIE
                        val matches = withContext(Dispatchers.Default) {
                            val found = ContentRequestSearch.find(noticeCatalogue, selected.contentName, kind)
                            if (selected.categoryName.isBlank()) found else found.filter {
                                ContentRequestSearch.titleKey(it.category) == ContentRequestSearch.titleKey(selected.categoryName)
                            }
                        }
                        val target = matches.singleOrNull()
                        if (target != null) {
                            popup = null
                            onNoticeConsumed()
                            onNoticeWatch(target, selected.seasonNumber, selected.episodeNumber)
                            return@LaunchedEffect
                        }
                    }
                }
                else { showNotifications = true; noticeError = false }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { showNotifications = true; noticeError = true }
            onNoticeConsumed()
        }
    }
    var pendingUpdate by remember { mutableStateOf<PanelUpdate?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateFile by remember { mutableStateOf<java.io.File?>(null) }
    var updateError by remember { mutableStateOf("") }
    val seen = remember(state.activeProfileId) { panelContext.getSharedPreferences("wajed_panel_seen_" + state.activeProfileId, android.content.Context.MODE_PRIVATE) }
    LaunchedEffect(state.activeProfileId) {
        var ticks = 0
        while (true) {
            try {
                notices = PanelMessages.notices(panelContext)
                noticeError = false
                val next = notices.firstOrNull { (it.popup || it.requestFulfilled) && !seen.getBoolean("notice_" + it.id,false) }
                if (popup == null && next != null) {
                    popup = next
                    seen.edit().putBoolean("notice_" + next.id,true).apply()
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { noticeError = true }
            if (ticks++ % 15 == 0 && pendingUpdate == null) {
                try {
                    val update = PanelMessages.update(panelContext)
                    if (update != null && !seen.getBoolean("update_" + update.code,false)) pendingUpdate = update
                } catch (e: CancellationException) { throw e } catch (_: Exception) { }
            }
            delay(20_000L)
        }
    }
    var currentTimeMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.activeTab) {
        if (state.activeTab == "LIVE" || state.activeTab == "FAVORITES") {
            while (true) {
                currentTimeMs = System.currentTimeMillis()
                delay(30_000L)
            }
        }
    }

    val legacyCatalogue = state.activeTab !in setOf("HOME", "LIVE", "MOVIES", "SERIES", "FAVORITES", "LATEST", "REQUESTS")
    val categories = remember(visibleItems, legacyCatalogue) {
        if (legacyCatalogue) CategoryOrdering.build(visibleItems) else emptyList()
    }
    LaunchedEffect(categories, selectedCategory) {
        if (selectedCategory != ALL_CATEGORIES && categories.none { it.key == selectedCategory }) {
            selectedCategory = ALL_CATEGORIES
        }
    }
    val filtered = remember(visibleItems, search, selectedCategory, legacyCatalogue) {
        if (!legacyCatalogue) emptyList() else visibleItems.filter { item ->
            val category = item.category.trim().ifBlank { "Uncategorized" }
            val matchesCategory = selectedCategory == ALL_CATEGORIES || item.categoryKey == selectedCategory
            val matchesSearch = search.isBlank() ||
                item.title.contains(search, ignoreCase = true) ||
                category.contains(search, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }
    val epgByChannel = remember(epgPrograms, legacyCatalogue) { if (legacyCatalogue) epgPrograms.groupBy { it.channelId } else emptyMap() }
    val currentTime = currentTimeMs

    val title = when (state.activeTab) {
        "HOME" -> stringResource(R.string.home)
        "ACCOUNT" -> "تفاصيل الاشتراك"
        "LATEST" -> stringResource(R.string.latest_additions)
        "LIVE" -> stringResource(R.string.live_tv)
        "MOVIES" -> stringResource(R.string.movies)
        "SERIES" -> stringResource(R.string.series)
        "FAVORITES" -> stringResource(R.string.favorites)
        else -> stringResource(R.string.app_name)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(GoldenBackground)
    ) {
        val configuration = LocalConfiguration.current
        val context = LocalContext.current

        val isTv =
            context.packageManager.hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_LEANBACK
            ) ||
            (configuration.uiMode and
                android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
                android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

        // Decide from the CURRENT window bounds, not smallestScreenWidthDp.
        // smallestScreenWidthDp remains the portrait width after rotation and was
        // incorrectly forcing landscape phones into the compact/bottom-nav layout.
        val isLandscapeWindow = maxWidth > maxHeight * 1.10f
        val isWideWindow = maxWidth >= 600.dp || isLandscapeWindow
        val isCompact = !isWideWindow
        val compactNavigation = isWideWindow && maxWidth < 1000.dp

        val navWidth = if (compactNavigation) 86.dp else 176.dp
        val categoryWidth = if (compactNavigation) 150.dp else 196.dp
        val useWideLivePreview = maxWidth >= 820.dp
        val categoryTileVisible = state.activeTab in setOf("LIVE", "MOVIES", "SERIES", "FAVORITES", "LATEST")

        if (state.activeTab == "HOME") {
            WajedReferenceHome(
                state = state,
                items = visibleItems,
                resumeHistory = history,
                onResume = onResume,
                onTab = onTab,
                onSelect = onSelect,
                onLogout = onLogout,
                onRestart = onRestart,
                onNotifications = { showNotifications = true; panelScope.launch {
                    try { notices = PanelMessages.notices(panelContext); noticeError = false }
                    catch (e: CancellationException) { throw e } catch (_: Exception) { noticeError = true }
                } },
                interfaceSettings = panelInterface,
                onParental = if (parentalEnabled) ({
                    if (parentalUnlocked) onLockParental() else showPinDialog = true
                }) else null
            )
        } else if (state.activeTab == "REQUESTS") {
            ContentRequestsScreen(state.items, visibleItems, !state.isLoading && state.partialNotice == null,
                panelAuthorized && panelInterface.requests, onSelect,
                onBack = { onTab("HOME") }, onFavorites = { onTab("FAVORITES") },
                onRefreshCatalogue = onRefreshCatalogue, refreshing = state.isLoading)
        } else if (categoryTileVisible) {
            WajedCatalogBrowser(
                section = section,
                savedFavorites = state.favoriteItems,
                tab = state.activeTab,
                library = visibleItems,
                epg = epgPrograms,
                now = currentTimeMs,
                favorites = state.favoriteKeys,
                favoriteKey = favoriteKey,
                history = history,
                onTab = onTab,
                onSelect = onSelect,
                onLiveOpen = onLiveOpen,
                lastLiveItem = state.lastLiveItem,
                onFavorite = onFavorite,
                onNotifications = { showNotifications = true },
                onParental = if (parentalEnabled) ({
                    if (parentalUnlocked) onLockParental() else showPinDialog = true
                }) else null
            )
        } else Row(Modifier.fillMaxSize()) {
            if (!isCompact) {
                PrimaryNavigation(
                    width = navWidth,
                    compact = compactNavigation,
                    activeTab = state.activeTab,
                    onTab = onTab,
                    onLogout = onLogout
                )
            }

            if (categoryTileVisible && !isCompact) {
                CategoryNavigation(
                    width = categoryWidth,
                    title = stringResource(R.string.categories),
                    allLabel = stringResource(R.string.all_categories),
                    selectedCategory = selectedCategory,
                    categories = categories,
                    totalCount = visibleItems.size,
                    compact = compactNavigation,
                    onSelect = { selectedCategory = it }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = if (isCompact) 12.dp else 20.dp, vertical = if (isCompact) 8.dp else 12.dp)
            ) {
                HomeTopBar(
                    title = title,
                    sourceName = state.sourceName,
                    isHome = state.activeTab == "HOME",
                    search = search,
                    onSearchChange = { search = it },
                    compact = isCompact,
                    currentTimeMs = currentTimeMs,
                    parentalEnabled = parentalEnabled,
                    parentalUnlocked = parentalUnlocked,
                    onParentalClick = {
                        if (parentalUnlocked) onLockParental() else showPinDialog = true
                    },
                    onNotificationsClick = { showNotifications = true }
                )

                Spacer(Modifier.height(8.dp))
                if (categoryTileVisible && isCompact) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                        item { androidx.compose.material3.FilterChip(selectedCategory == ALL_CATEGORIES, { selectedCategory = ALL_CATEGORIES }, label = { Text(stringResource(R.string.all_categories)) }) }
                        items(categories, key = { it.key }) { category ->
                            androidx.compose.material3.FilterChip(selectedCategory == category.key, { selectedCategory = category.key },
                                label = { Text(category.label, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (state.activeTab == "ACCOUNT") {
                        Column(Modifier.fillMaxSize()) {
                            if (panelAuthorized && panelInterface.playlists) {
                                OutlinedButton(onClick = onManagedPlaylist, modifier = Modifier.fillMaxWidth()) {
                                    Text("استلام قائمة اللوحة")
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) { SubscriptionDetailsScreen(state = state) }
                        }
                    } else if (state.activeTab == "HOME") {
                        DashboardContent(
                            items = visibleItems,
                            subscriptionState = state,
                            history = history,
                            query = search,
                            favoriteKeys = state.favoriteKeys,
                            favoriteKey = favoriteKey,
                            onSelect = onSelect,
                            onFavorite = onFavorite,
                            onLogout = onLogout,
                            onTab = onTab,
                            currentTimeMs = currentTimeMs
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.items_loaded, filtered.size),
                                    color = AccentGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.weight(1f))
                                if (state.isLoading) {
                                    Text(stringResource(R.string.loading), color = WajedInk.muted, fontSize = 11.sp)
                                } else {
                                    WajedBrandLockup(compact = true, wordmarkWidth = 66.dp)
                                }
                            }

                            if (filtered.isEmpty()) {
                                EmptyLibrary(
                                    message = if (visibleItems.isEmpty()) stringResource(R.string.no_content)
                                    else stringResource(R.string.no_category_content)
                                )
                            } else if (state.activeTab == "LIVE" && useWideLivePreview) {
                                LiveBrowser(filtered, epgByChannel, currentTime, state.favoriteKeys, favoriteKey, onFavorite, onSelect)
                            } else if (state.activeTab == "LIVE") {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 18.dp, top = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(filtered, key = { _, item -> "${item.sourceKey}:${item.kind}:${item.id}" }) { index, item ->
                                        val nowPlaying = epgByChannel[item.epgId]?.firstOrNull { program ->
                                            program.startEpochMs <= currentTime && program.endEpochMs > currentTime
                                        }?.title
                                        LiveChannelRow(
                                            number = index + 1,
                                            item = item,
                                            nowPlaying = nowPlaying,
                                            isFavorite = favoriteKey(item) in state.favoriteKeys,
                                            onClick = { onSelect(item) },
                                            onFavorite = { onFavorite(item) }
                                        )
                                    }
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = if (isCompact) 112.dp else 158.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 18.dp, top = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                                ) {
                                    items(filtered, key = { "${it.sourceKey}:${it.kind}:${it.id}" }) { item ->
                                        MediaCard(
                                            item = item,
                                            isFavorite = favoriteKey(item) in state.favoriteKeys,
                                            nowPlaying = null,
                                            onClick = { onSelect(item) },
                                            onFavorite = { onFavorite(item) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isCompact) {
                    BottomPrimaryNavigation(activeTab = state.activeTab, onTab = onTab)
                }
            }
        }
    }
    if (showNotifications || popup != null) {
        val shown = popup?.let { listOf(it) } ?: notices
        WajedNoticeDialog(notices = shown, error = noticeError,
            catalogue = noticeCatalogue, refreshing = state.isLoading,
            onRefresh = onRefreshCatalogue,
            onWatchNotice = { item, notice ->
                showNotifications = false; popup = null
                if (notice.watchable) onNoticeWatch(item, notice.seasonNumber, notice.episodeNumber) else onSelect(item)
            },
            onDismiss = { showNotifications = false; popup = null },
            onLink = { notice ->
                runCatching { panelContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.link))) }
            })
    }
    if (pendingUpdate != null && popup == null && !showNotifications) {
        val release = pendingUpdate!!
        AlertDialog(
            onDismissRequest = { if (!updateBusy) { seen.edit().putBoolean("update_" + release.code,true).apply(); pendingUpdate = null; updateFile = null; panelScope.launch { try { PanelMessages.report(panelContext,release,"dismissed") } catch (e: CancellationException) { throw e } catch (_: Exception) { } } } },
            title = { Text((if (release.mandatory) "تحديث مهم " else "تحديث ") + "WAJED PLAY " + release.version) },
            text = { Column {
                Text(release.notes.ifBlank { "يتوفر إصدار أحدث من التطبيق." })
                if (updateBusy) Text("جارٍ تنزيل التحديث والتحقق منه…")
                if (updateError.isNotBlank()) Text(updateError,color=MaterialTheme.colorScheme.error)
                if (updateFile != null) Text("الملف جاهز. اضغط تثبيت ووافق على طلب Android.")
            } },
            confirmButton = {
                TextButton(enabled = !updateBusy,onClick = {
                    panelScope.launch {
                        updateBusy = true; updateError = ""
                        try {
                            val file = updateFile ?: PanelMessages.download(panelContext,release).also { updateFile = it }
                            PanelMessages.install(panelContext,file)
                        } catch (e: CancellationException) { throw e } catch (_: Exception) { updateError = "تعذر تنزيل أو تثبيت التحديث. تحقق من الاتصال وتوقيع الملف." }
                        finally { updateBusy = false }
                    }
                }) { Text(if (updateFile == null) "تنزيل التحديث" else "تثبيت") }
            },
            dismissButton = { TextButton(enabled = !updateBusy,onClick = {
                seen.edit().putBoolean("update_" + release.code,true).apply(); pendingUpdate = null; updateFile = null; panelScope.launch { try { PanelMessages.report(panelContext,release,"dismissed") } catch (e: CancellationException) { throw e } catch (_: Exception) { } }; updateError = ""
            }) { Text("لاحقاً") } }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false; parentalPin = ""; pinError = false },
            title = { Text(stringResource(R.string.parental_control)) },
            text = {
                Column {
                    Text(stringResource(R.string.enter_pin))
                    OutlinedTextField(
                        value = parentalPin,
                        onValueChange = { parentalPin = it.filter(Char::isDigit).take(8); pinError = false },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    if (pinError) Text("Incorrect PIN", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onUnlockParental(parentalPin)) {
                        showPinDialog = false
                        parentalPin = ""
                    } else pinError = true
                }) { Text(stringResource(R.string.unlock)) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false; parentalPin = "" }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun HomeTopBar(
    title: String,
    sourceName: String,
    isHome: Boolean,
    search: String,
    onSearchChange: (String) -> Unit,
    compact: Boolean,
    currentTimeMs: Long,
    parentalEnabled: Boolean,
    parentalUnlocked: Boolean,
    onParentalClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(62.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isHome) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WajedBrandLockup(compact = true, wordmarkWidth = if (compact) 84.dp else 94.dp)
            }
        } else {
            Column(Modifier.weight(1f)) {
                Text(title, color = WajedInk.text, fontSize = if (compact) 18.sp else 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(sourceName, color = WajedInk.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.width(if (compact) 108.dp else 180.dp).height(52.dp)
                .clip(RoundedCornerShape(18.dp)).background(WajedInk.panel),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search), maxLines = 1, fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(17.dp)) },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodySmall
        )
        IconButton(onClick = onNotificationsClick) {
            Icon(Icons.Rounded.NotificationsNone, contentDescription = stringResource(R.string.notifications_title), tint = BrandGold)
        }
        if (parentalEnabled) {
            IconButton(onClick = onParentalClick) {
                Icon(Icons.Rounded.Lock, contentDescription = stringResource(if (parentalUnlocked) R.string.lock_categories else R.string.unlock_categories), tint = BrandGold)
            }
        }
        if (!compact) Column(horizontalAlignment = Alignment.End) {
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTimeMs)), color = WajedInk.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(currentTimeMs)), color = WajedInk.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun LiveChannelRow(
    number: Int,
    item: MediaItem,
    nowPlaying: String?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    var focused by remember(item.sourceKey, item.id) { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(18.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .onFocusChanged { focused = it.isFocused }
            .shadow(
                elevation = if (focused) 10.dp else 2.dp,
                shape = rowShape,
                ambientColor = if (focused) BrandGold else Color.Black,
                spotColor = if (focused) BrandGold else Color.Black
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) WajedInk.text else WajedInk.line,
                shape = rowShape
            ),
        shape = rowShape,
        colors = CardDefaults.cardColors(
            containerColor = if (focused) WajedInk.selected else WajedInk.panel
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(39.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(WajedInk.selected, WajedInk.selected))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    String.format(Locale.ROOT, "%03d", number),
                    color = WajedInk.violet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(54.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(WajedInk.raised)
                    .border(1.dp, WajedInk.line, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                ChannelLogo(item, Modifier.fillMaxSize().padding(3.dp))
            }
            Column(
                Modifier.weight(1f).padding(start = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    item.title,
                    color = WajedInk.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF48C78E)))
                    Spacer(Modifier.width(5.dp))
                    Text("مباشر", color = Color(0xFF73D9A7), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (!nowPlaying.isNullOrBlank()) {
                        Text("  •  ", color = Color(0xFF687181), fontSize = 11.sp)
                        Text(
                            nowPlaying,
                            color = WajedInk.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            "  •  ${item.category}",
                            color = WajedInk.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onFavorite, modifier = Modifier.size(42.dp)) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.favorites),
                    tint = if (isFavorite) BrandGold else WajedInk.muted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                Modifier.size(37.dp)
                    .clip(CircleShape)
                    .background(if (focused) WajedInk.violet else Color(0xFF3A3020)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.play_now),
                    tint = if (focused) WajedInk.canvas else BrandGold,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun SubscriptionMetric(
    modifier: Modifier,
    label: String,
    value: String,
    valueColor: Color
) {
    Column(
        modifier.background(Color(0xFF20232B), RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(label, color = Color(0xFFB9B3A6), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

private fun calculateSubscriptionDaysRemaining(rawDate: String): Long? {
    if (rawDate.isBlank()) return null
    val patterns = listOf("yyyy-MM-dd", "yyyy-MM-dd HH:mm:ss", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy/MM/dd")
    val expiry = patterns.firstNotNullOfOrNull { pattern ->
        runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(rawDate.trim())
        }.getOrNull()
    } ?: rawDate.trim().toLongOrNull()?.let { epoch -> Date(if (epoch < 10_000_000_000L) epoch * 1000L else epoch) }
        ?: return null
    val endOfExpiryDay = java.util.Calendar.getInstance().apply {
        time = expiry
        set(java.util.Calendar.HOUR_OF_DAY, 23)
        set(java.util.Calendar.MINUTE, 59)
        set(java.util.Calendar.SECOND, 59)
        set(java.util.Calendar.MILLISECOND, 999)
    }.timeInMillis
    val diff = endOfExpiryDay - System.currentTimeMillis()
    if (diff <= 0L) return 0L
    return (diff + 86_400_000L - 1L) / 86_400_000L
}


internal data class GoldenAd(
    val imageUrl: String,
    val title: String,
    val description: String,
    val targetUrl: String,
    val durationSeconds: Int
)

internal object GoldenAdsFeed {
    private val client = OkHttpClient.Builder().withWajedUserAgent()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(12, java.util.concurrent.TimeUnit.SECONDS).build()
    private val gate = Mutex()
    private var cached = emptyList<GoldenAd>()
    private var retryAt = 0L

    suspend fun load(): List<GoldenAd> = gate.withLock {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < retryAt) return@withLock cached
        try {
            val request = Request.Builder()
                .url(com.goldeniptv.player.BuildConfig.GOLDEN_ADS_API)
                .header("Accept", "application/json")
                .get()
                .build()
            val loaded = client.newCall(request).consumeCancellable<List<GoldenAd>> { response ->
                if (!response.isSuccessful) throw java.io.IOException("Ads unavailable")
                else {
                    val body = response.body?.string().orEmpty()
                    val array = JSONObject(body).optJSONArray("ads")
                    if (array == null) {
                        emptyList()
                    } else {
                        buildList {
                            for (i in 0 until array.length()) {
                                val item = array.optJSONObject(i) ?: continue
                                if (item.has("enabled") && !item.optBoolean("enabled", false)) continue
                                val image = item.optString("image_url")
                                    .ifBlank { item.optString("image") }
                                    .ifBlank { item.optString("url") }
                                val imageUri = runCatching { Uri.parse(image) }.getOrNull()
                                if (imageUri?.scheme != "https" || imageUri.host.isNullOrBlank()) continue
                                val target = item.optString("target_url").ifBlank { item.optString("click_url") }.ifBlank { item.optString("link") }
                                val targetUri = runCatching { Uri.parse(target) }.getOrNull()
                                add(
                                    GoldenAd(
                                        imageUrl = image,
                                        title = item.optString("title"),
                                        description = item.optString("description").ifBlank { item.optString("body") },
                                        targetUrl = if (targetUri?.scheme == "https" && !targetUri.host.isNullOrBlank()) target else "",
                                        durationSeconds = item.optInt("duration_seconds", 5).coerceIn(3, 15)
                                    )
                                )
                                if (size == 10) break
                            }
                        }
                    }
                }
            }
            cached = loaded
            retryAt = android.os.SystemClock.elapsedRealtime() + 60_000L
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Do not retain expired campaigns when the panel cannot be refreshed.
            cached = emptyList()
            retryAt = android.os.SystemClock.elapsedRealtime() + 60_000L
        }
        cached
    }
}

@Composable
private fun DashboardContent(
    items: List<MediaItem>,
    subscriptionState: GoldenUiState,
    history: List<WatchHistoryEntry>,
    query: String,
    favoriteKeys: Set<String>,
    favoriteKey: (MediaItem) -> String,
    onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onLogout: () -> Unit,
    onTab: (String) -> Unit,
    currentTimeMs: Long
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var goldenAds by remember { mutableStateOf<List<GoldenAd>>(emptyList()) }
    var goldenAdIndex by remember { mutableStateOf(0) }
    var goldenAdFocused by remember { mutableStateOf(false) }

    // The public ads feed is served by GOLDEN Host Manager; the player remains usable
    // while the panel endpoint is unavailable or has no active campaigns.
    LaunchedEffect(Unit) {
        while (true) {
            goldenAds = GoldenAdsFeed.load()
            if (goldenAds.isNotEmpty()) goldenAdIndex %= goldenAds.size
            delay(60_000L)
        }
    }
    LaunchedEffect(goldenAds, goldenAdIndex, goldenAdFocused) {
        if (goldenAds.size > 1 && !goldenAdFocused) {
            delay(goldenAds.getOrNull(goldenAdIndex)?.durationSeconds?.times(1000L) ?: 5000L)
            goldenAdIndex = (goldenAdIndex + 1) % goldenAds.size
        }
    }

    val filteredItems = if (query.isBlank()) items else items.filter {
        it.title.contains(query, true) || it.category.contains(query, true)
    }
    val filteredHistory = if (query.isBlank()) history else history.filter {
        it.item.title.contains(query, true) || it.item.category.contains(query, true)
    }
    val movies = MediaRecency.newestFirst(filteredItems.filter { it.kind == MediaKind.MOVIE }).take(12)
    val series = MediaRecency.newestFirst(filteredItems.filter { it.kind == MediaKind.SERIES }).take(12)
    val latest = MediaRecency.newestFirst(
        filteredItems.filter { it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES }
    ).take(12)
    val featuredItems = latest.filter { it.posterUrl.isNotBlank() }.take(6).ifEmpty { latest.take(6) }
    var featuredIndex by remember(featuredItems) { mutableStateOf(0) }
    // Keep the featured banner stable while the user navigates with a remote.
    // The existing previous/next controls remain available for manual selection.
    val featured = featuredItems.getOrNull(featuredIndex)
    val live = filteredItems.filter { it.kind == MediaKind.LIVE }.take(12)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(13.dp),
        contentPadding = PaddingValues(bottom = 22.dp)
    ) {
        item(key = "wajed-category-dashboard") {
            CategoryDashboardTiles(
                items = filteredItems,
                favoriteCount = favoriteKeys.size,
                onTab = onTab
            )
        }
        item(key = "wajed-subscription-strip") {
            SubscriptionStatusStrip(state = subscriptionState)
        }
        if (goldenAds.isNotEmpty()) {
            item(key = "golden-ad-carousel") {
                val ad = goldenAds.getOrNull(goldenAdIndex)
                if (ad != null) {
                    val adShape = RoundedCornerShape(18.dp)
                    Card(
                        onClick = {
                            if (ad.targetUrl.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ad.targetUrl)))
                                }.onFailure {
                                    Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 230.dp, max = 310.dp).aspectRatio(2.65f)
                            .onFocusChanged { goldenAdFocused = it.isFocused }
                            .border(if (goldenAdFocused) 3.dp else 2.dp, Brush.linearGradient(listOf(WajedInk.violet, WajedInk.violet, WajedInk.amber, Color(0xFF6A3190))), adShape),
                        shape = adShape,
                        colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = ad.imageUrl,
                                contentDescription = ad.title.ifBlank { "GOLDEN advertisement" },
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(Modifier.fillMaxSize().background(
                                Brush.horizontalGradient(listOf(Color(0xD908090D), Color(0x5508090D), Color.Transparent))
                            ))
                            Column(
                                Modifier.align(Alignment.CenterEnd).padding(horizontal = 28.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    "إعلان",
                                    color = WajedInk.canvas,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(BrandGold).padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                                if (ad.title.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(ad.title, color = WajedInk.text, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (ad.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(ad.description, color = Color(0xFFE0E0E0), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (goldenAds.size > 1) {
                                Row(
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    goldenAds.forEachIndexed { index, _ ->
                                        Box(Modifier.size(width = if (index == goldenAdIndex) 18.dp else 5.dp, height = 5.dp)
                                            .clip(CircleShape)
                                            .background(if (index == goldenAdIndex) BrandGold else Color(0x99FFFFFF)))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (goldenAds.isEmpty() && featured != null) {
            item(key = "featured-carousel") {
                var featuredFocused by remember(featured.sourceKey, featured.id) { mutableStateOf(false) }
                val featuredShape = RoundedCornerShape(18.dp)
                Card(
                    onClick = { onSelect(featured) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 230.dp, max = 310.dp).aspectRatio(2.65f)
                        .onFocusChanged { featuredFocused = it.isFocused }
                        .border(if (featuredFocused) 3.dp else 0.dp, if (featuredFocused) WajedInk.text else Color.Transparent, featuredShape),
                    shape = featuredShape,
                    colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised)
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (featured.posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = featured.posterUrl,
                                contentDescription = featured.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2D261B), GoldenPanelRaised))))
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.horizontalGradient(listOf(Color(0xF008090D), Color(0xA608090D), Color.Transparent))
                            )
                        )
                        Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp, end = 100.dp, top = 14.dp, bottom = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.featured_content), color = BrandGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                if (featured.catalogueTimestampMs > 0L && currentTimeMs - featured.catalogueTimestampMs in 0L..(30L * 24L * 60L * 60L * 1000L)) {
                                    Text(
                                        stringResource(R.string.new_badge),
                                        color = WajedInk.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 9.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFB21F2D)).padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(featured.title, color = WajedInk.text, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(featured.category, color = Color(0xFFD0D2D8), fontSize = 11.sp, maxLines = 1)
                            Spacer(Modifier.height(9.dp))
                            Button(onClick = { onSelect(featured) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.play_now))
                            }
                        }
                        if (featuredItems.size > 1) {
                            IconButton(
                                onClick = { featuredIndex = (featuredIndex - 1 + featuredItems.size) % featuredItems.size },
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).background(Color(0x9908090D), CircleShape)
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(R.string.previous_featured), tint = Color.White)
                            }
                            IconButton(
                                onClick = { featuredIndex = (featuredIndex + 1) % featuredItems.size },
                                modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).background(Color(0x9908090D), CircleShape)
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(R.string.next_featured), tint = Color.White)
                            }
                            Row(
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                featuredItems.forEachIndexed { index, _ ->
                                    Box(
                                        Modifier.size(width = if (index == featuredIndex) 18.dp else 5.dp, height = 5.dp)
                                            .clip(CircleShape)
                                            .background(if (index == featuredIndex) BrandGold else Color(0x99FFFFFF))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (latest.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.latest_additions)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(latest.take(10), key = { "latest:${it.sourceKey}:${it.kind}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(142.dp))
                    }
                }
            }
        }
        if (filteredHistory.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.continue_watching)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filteredHistory.take(10), key = { "history:${it.item.sourceKey}:${it.item.id}" }) { entry ->
                        val progress = if (entry.durationMs > 0) (entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f) else 0f
                        var historyFocused by remember(entry.item.sourceKey, entry.item.id) { mutableStateOf(false) }
                        val historyShape = RoundedCornerShape(13.dp)
                        Card(
                            onClick = { onSelect(entry.item) },
                            modifier = Modifier.width(190.dp).height(128.dp)
                                .onFocusChanged { historyFocused = it.isFocused }
                                .border(if (historyFocused) 2.dp else 0.dp, if (historyFocused) WajedInk.text else Color.Transparent, historyShape),
                            shape = historyShape,
                            colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised)
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                AsyncImage(model = entry.item.posterUrl, contentDescription = entry.item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF008090D)))))
                                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(9.dp)) {
                                    Text(entry.item.title, color = WajedInk.text, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(3.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF51545B))) {
                                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(AccentGold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (movies.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(if (movies.any { it.catalogueTimestampMs > 0L }) R.string.recently_added else R.string.movies)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(movies, key = { "home-movie:${it.sourceKey}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(150.dp))
                    }
                }
            }
        }
        if (series.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.series)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(series, key = { "home-series:${it.sourceKey}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(150.dp))
                    }
                }
            }
        }
        if (live.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.live_tv)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(live, key = { "home-live:${it.sourceKey}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(170.dp))
                    }
                }
            }
        }
        if (filteredItems.isEmpty() && filteredHistory.isEmpty()) {
            item { EmptyLibrary(stringResource(R.string.no_content)) }
        }
    }
}

@Composable
private fun CategoryDashboardTiles(
    items: List<MediaItem>,
    favoriteCount: Int,
    onTab: (String) -> Unit
) {
    val liveCount = items.count { it.kind == MediaKind.LIVE }
    val movieCount = items.count { it.kind == MediaKind.MOVIE }
    val seriesCount = items.count { it.kind == MediaKind.SERIES }
    // Compose follows the Arabic RTL layout direction: the first tile appears on the right.
    val tiles = listOf(
        DashboardTileData("LIVE", "القنوات المباشرة", "$liveCount قناة", Icons.Rounded.LiveTv,
            listOf(Color(0xFF231332), Color(0xFF4D2366)), WajedInk.violet, R.drawable.tile_live_tv),
        DashboardTileData("MOVIES", "الأفلام", "$movieCount فيلم", Icons.Rounded.Movie,
            listOf(Color(0xFF1B132A), Color(0xFF35224E)), Color(0xFFBA8DFF), R.drawable.tile_movies),
        DashboardTileData("SERIES", "المسلسلات", "$seriesCount مسلسل", Icons.Rounded.Tv,
            listOf(Color(0xFF251334), Color(0xFF4A245E)), Color(0xFFD66BFF), R.drawable.tile_series),
        DashboardTileData("REQUESTS", "طلبات المحتوى", "اطلب إضافة محتوى", Icons.Rounded.PostAdd,
            listOf(Color(0xFF2D1924), Color(0xFF3D2532)), Color(0xFFFFAA51), null),
        DashboardTileData("LATEST", "أحدث الإضافات", "", Icons.Rounded.History,
            listOf(Color(0xFF251932), Color(0xFF3D2653)), WajedInk.violet, null)
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = if (maxWidth < 600.dp) 9.dp else 12.dp
        if (maxWidth >= 600.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                tiles.forEach { tile ->
                    DashboardCategoryTile(tile, Modifier.weight(1f), onTab)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                tiles.chunked(2).forEach { rowTiles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        rowTiles.forEach { tile -> DashboardCategoryTile(tile, Modifier.weight(1f), onTab) }
                        if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class DashboardTileData(
    val tab: String,
    val title: String,
    val count: String,
    val icon: ImageVector,
    val colors: List<Color>,
    val glow: Color,
    val artworkRes: Int?
)

@Composable
private fun DashboardCategoryTile(
    tile: DashboardTileData,
    modifier: Modifier = Modifier,
    onTab: (String) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    var focused by remember(tile.tab) { mutableStateOf(false) }
    Card(
        onClick = { onTab(tile.tab) },
        modifier = modifier
            .height(138.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else tile.glow.copy(alpha = 0.45f), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = tile.colors.first())
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(tile.colors))) {
            if (tile.artworkRes != null) {
                Image(
                    painter = painterResource(tile.artworkRes),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f
                )
            } else {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(104.dp),
                    tint = Color.White.copy(alpha = 0.075f)
                )
            }
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 15.dp).size(50.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.12f))))
                    .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 5.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(tile.title, color = WajedInk.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (LocalContentCounts.current && tile.count.isNotBlank()) Text(
                    tile.count,
                    color = WajedInk.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.24f))
                        .border(1.dp, tile.glow.copy(alpha = 0.8f), RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SubscriptionStatusStrip(state: GoldenUiState) {
    val profileName = state.xtreamUsername.ifBlank {
        state.profiles.firstOrNull { it.id == state.activeProfileId }?.name?.takeIf { it.isNotBlank() } ?: "مستخدم"
    }
    val connected = state.activeConnections?.let { "$it / ${state.allowedConnections.takeIf { n -> n > 0 } ?: "–"}" } ?: "– / –"
    val expiry = state.subscriptionExpiryDate.ifBlank { "غير متاح" }
    val active = state.xtreamStatus.equals("Active", true) || state.xtreamStatus.equals("نشط", true)
    val parts = listOf(
        Triple("مرحباً بك", profileName, Icons.Rounded.ManageAccounts),
        Triple("الأجهزة المتصلة", connected, Icons.Rounded.Tv),
        Triple("حالة الاشتراك", if (active) "نشط" else state.xtreamStatus.ifBlank { "غير متاح" }, Icons.Rounded.Favorite),
        Triple("تاريخ الانتهاء", expiry, Icons.Rounded.Schedule)
    )
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF160D20), Color(0xFF100C18), Color(0xFF1D1028))))
            .border(1.dp, Color(0xFF67318A), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEachIndexed { index, part ->
            if (index > 0) Box(Modifier.width(1.dp).height(38.dp).background(Color(0x665F3A75)))
            Row(
                Modifier.weight(1f).padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .background(Color(0xFF321B49)).border(1.dp, Color(0x665F3A75), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(part.third, contentDescription = null, tint = if (index == 2 && active) Color(0xFF19D69A) else Color.White, modifier = Modifier.size(17.dp)) }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(part.first, color = Color(0xFFB8A9C5), fontSize = 11.sp, maxLines = 1)
                    Text(part.second, color = if (index == 2 && active) Color(0xFF19D69A) else Color.White,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SubscriptionDetailsScreen(state: GoldenUiState) {
    val remainingDays = remember(state.subscriptionExpiryDate) {
        calculateSubscriptionDaysRemaining(state.subscriptionExpiryDate)
    }
    val username = state.xtreamUsername.ifBlank { "غير متاح" }
    val gold = WajedInk.violet
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("تفاصيل الاشتراك", color = WajedInk.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("بيانات حسابك وحالة اشتراكك", color = Color(0xFF9FA4AE), fontSize = 11.sp)
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF11141B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.selected)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("اسم المستخدم", color = Color(0xFFBDA6C9), fontSize = 11.sp)
                            Text(username, color = WajedInk.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = {
                            if (username != "غير متاح") {
                                clipboard.setText(AnnotatedString(username))
                                Toast.makeText(context, "تم نسخ اسم المستخدم", Toast.LENGTH_SHORT).show()
                            }
                        }, enabled = username != "غير متاح") {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ اسم المستخدم", tint = gold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubscriptionMetric(Modifier.weight(1f), "الأيام المتبقية", remainingDays?.let { if (it == 0L) "ينتهي اليوم" else "$it يوم" } ?: "غير متاح", gold)
                        SubscriptionMetric(Modifier.weight(1f), "الأجهزة المسموح بها", state.allowedConnections.takeIf { it > 0 }?.let { "$it جهاز" } ?: "غير متاح", gold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubscriptionMetric(Modifier.weight(1f), "تاريخ البداية", state.subscriptionStartDate.ifBlank { "غير متاح" }, Color.White)
                        SubscriptionMetric(Modifier.weight(1f), "تاريخ الانتهاء", state.subscriptionExpiryDate.ifBlank { "غير متاح" }, Color.White)
                    }
                    Text(
                        "الحالة: ${state.xtreamStatus.ifBlank { "غير متاح" }}",
                        color = if (state.xtreamStatus.equals("Active", true)) Color(0xFF75D69A) else gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardSectionTitle(title: String) {
    Text(title, color = WajedInk.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun BottomPrimaryNavigation(
    activeTab: String,
    onTab: (String) -> Unit
) {
    var showMore by remember { mutableStateOf(false) }
    val items = listOf(
        Triple("HOME", "الرئيسية", Icons.Rounded.Home),
        Triple("LIVE", "القنوات", Icons.Rounded.LiveTv),
        Triple("MOVIES", "أفلام", Icons.Rounded.Movie),
        Triple("SERIES", "مسلسلات", Icons.Rounded.Tv),
        Triple("REQUESTS", "الطلبات", Icons.Rounded.PostAdd)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF111018))
            .border(1.dp, Color(0x553F2455), RoundedCornerShape(18.dp))
            .padding(horizontal = 3.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, label, icon) ->
            var focused by remember(tab) { mutableStateOf(false) }
            Card(
                onClick = { onTab(tab) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 2.dp)
                    .onFocusChanged { focused = it.isFocused },
                shape = RoundedCornerShape(13.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (activeTab == tab) Color(0xFF321447) else Color.Transparent
                ),
                border = if (focused) BorderStroke(2.dp, WajedInk.violet)
                    else if (activeTab == tab) BorderStroke(1.dp, WajedInk.violet) else null
            ) {
                Column(
                    Modifier.fillMaxSize().padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (activeTab == tab) WajedInk.violet else Color(0xFFB8B1C2),
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = label,
                        color = if (activeTab == tab) Color.White else Color(0xFFB8B1C2),
                        fontSize = 11.sp,
                        maxLines = 1,
                        fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
        Card(
            onClick = { showMore = true },
            modifier = Modifier.weight(1f).heightIn(min = 54.dp).padding(horizontal = 2.dp),
            shape = RoundedCornerShape(13.dp),
            colors = CardDefaults.cardColors(containerColor = if (showMore) Color(0xFF321447) else Color.Transparent)
        ) {
            Column(Modifier.fillMaxSize().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "المزيد", tint = WajedInk.violet, modifier = Modifier.size(21.dp))
                Text("المزيد", color = WajedInk.text, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
    if (showMore) {
        AlertDialog(
            onDismissRequest = { showMore = false },
            containerColor = Color(0xFF17121F),
            title = { Text("المزيد من WAJED PLAY", color = WajedInk.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "LATEST" to "أحدث الإضافات",
                        "HISTORY" to "سجل المشاهدة",
                        "EPG" to "دليل البرامج",
                        "PROFILES" to "قوائم التشغيل",
                        "SETTINGS" to "الإعدادات",
                        "ACCOUNT" to "تفاصيل الاشتراك"
                    ).forEach { (tab, label) ->
                        TextButton(onClick = { showMore = false; onTab(tab) }, modifier = Modifier.fillMaxWidth()) {
                            Text(label, color = WajedInk.violet)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMore = false }) { Text("إغلاق", color = Color.White) } }
        )
    }
}

@Composable
private fun PrimaryNavigation(
    width: Dp,
    compact: Boolean,
    activeTab: String,
    onTab: (String) -> Unit,
    onLogout: () -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(Color(0xFF140C1D))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (compact) 7.dp else 11.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        WajedBrandLockup(compact = true,
            modifier = Modifier.padding(bottom = 16.dp, top = 2.dp),
            wordmarkWidth = if (compact) 45.dp else 102.dp)

        NavigationItem(
            label = stringResource(R.string.home),
            selected = activeTab == "HOME",
            compact = compact,
            icon = Icons.Rounded.Home,
            onClick = { onTab("HOME") }
        )
        NavigationItem(
            label = stringResource(R.string.live_tv),
            selected = activeTab == "LIVE",
            compact = compact,
            icon = Icons.Rounded.LiveTv,
            onClick = { onTab("LIVE") }
        )
        NavigationItem(
            label = stringResource(R.string.movies),
            selected = activeTab == "MOVIES",
            compact = compact,
            icon = Icons.Rounded.Movie,
            onClick = { onTab("MOVIES") }
        )
        NavigationItem(
            label = stringResource(R.string.series),
            selected = activeTab == "SERIES",
            compact = compact,
            icon = Icons.Rounded.Tv,
            onClick = { onTab("SERIES") }
        )
        NavigationItem(
            label = stringResource(R.string.favorites),
            selected = activeTab == "FAVORITES",
            compact = compact,
            icon = Icons.Rounded.FavoriteBorder,
            onClick = { onTab("FAVORITES") }
        )
        NavigationItem(
            label = stringResource(R.string.latest_additions),
            selected = activeTab == "LATEST",
            compact = compact,
            icon = Icons.Rounded.History,
            onClick = { onTab("LATEST") }
        )
        NavigationItem(
            label = stringResource(R.string.history_title),
            selected = activeTab == "HISTORY",
            compact = compact,
            icon = Icons.Rounded.History,
            onClick = { onTab("HISTORY") }
        )
        NavigationItem(
            label = stringResource(R.string.epg_title),
            selected = activeTab == "EPG",
            compact = compact,
            icon = Icons.Rounded.Schedule,
            onClick = { onTab("EPG") }
        )
        NavigationItem(
            label = stringResource(R.string.profiles_title),
            selected = activeTab == "PROFILES",
            compact = compact,
            icon = Icons.Rounded.ManageAccounts,
            onClick = { onTab("PROFILES") }
        )

        Spacer(Modifier.height(12.dp))
        Divider(color = Color(0xFF292D36))
        Spacer(Modifier.height(8.dp))
        NavigationItem(
            label = stringResource(R.string.settings_title),
            selected = activeTab == "SETTINGS",
            compact = compact,
            icon = Icons.Rounded.Settings,
            onClick = { onTab("SETTINGS") }
        )
        Spacer(Modifier.height(5.dp))
        Divider(color = WajedInk.selected)
        Spacer(Modifier.height(5.dp))
        NavigationItem(
            label = "تفاصيل الاشتراك",
            selected = activeTab == "ACCOUNT",
            compact = compact,
            icon = Icons.Rounded.ManageAccounts,
            onClick = { onTab("ACCOUNT") }
        )
        LogoutNavigationCard(
            compact = compact,
            onClick = { showLogoutDialog = true }
        )
    }
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Color(0xFF17191F),
            title = { Text("تسجيل الخروج", color = WajedInk.text, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد تسجيل الخروج والعودة لاختيار حساب آخر؟", color = Color(0xFFD0D2D8)) },
            confirmButton = { TextButton(onClick = { showLogoutDialog = false; onLogout() }) { Text("تسجيل الخروج", color = Color(0xFFFF8585)) } },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("إلغاء", color = Color.White) } }
        )
    }
}

@Composable
private fun LogoutNavigationCard(
    compact: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 62.dp else 72.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) WajedInk.text else Color(0xFF9A7040),
                shape = shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (focused) Color(0xFF49351F) else Color(0xFF211C19)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (focused) 7.dp else 1.dp)
    ) {
        if (compact) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = "تسجيل الخروج", tint = Color(0xFFFF9A91))
                Text("خروج", color = Color(0xFFFFB0A8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(39.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF49391F)).border(1.dp, Color(0xFFB88B42), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = WajedInk.amber, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تسجيل الخروج", color = Color(0xFFFFD98B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("العودة لاختيار الحساب", color = Color(0xFFB68D91), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CategoryNavigation(
    width: Dp,
    title: String,
    allLabel: String,
    selectedCategory: String,
    categories: List<MediaCategoryOption>,
    totalCount: Int,
    compact: Boolean,
    onSelect: (String) -> Unit
) {
    var categoryQuery by remember(title) { mutableStateOf("") }
    val filteredCategories = remember(categories, categoryQuery) {
        if (categoryQuery.isBlank()) categories
        else categories.filter { it.label.contains(categoryQuery.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(Color(0xFF1A1125))
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 15.dp)
    ) {
        Text(
            title.uppercase(),
            color = WajedInk.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(WajedInk.raised)
                .border(1.dp, Color(0xFF343A46), RoundedCornerShape(10.dp))
                .padding(horizontal = 7.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = WajedInk.muted, modifier = Modifier.size(14.dp))
            Box(Modifier.weight(1f).padding(start = 5.dp)) {
                if (categoryQuery.isEmpty()) {
                    Text(stringResource(R.string.filter_categories), color = WajedInk.muted, fontSize = 11.sp, maxLines = 1)
                }
                BasicTextField(
                    value = categoryQuery,
                    onValueChange = { categoryQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelSmall.copy(color = Color.White)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            item(key = "all-categories") {
                CategoryItem(
                    label = allLabel,
                    count = totalCount,
                    selected = selectedCategory == ALL_CATEGORIES,
                    compact = compact,
                    onClick = { onSelect(ALL_CATEGORIES) }
                )
            }
            if (filteredCategories.isEmpty()) {
                item(key = "no-category-match") {
                    Text(
                        stringResource(R.string.no_categories_match),
                        color = WajedInk.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(filteredCategories, key = { it.key }) { category ->
                    CategoryItem(
                        label = category.label,
                        count = category.count,
                        selected = selectedCategory == category.key,
                        compact = compact,
                        onClick = { onSelect(category.key) }
                    )
                }
            }
        }
    }
}

private fun categoryIcon(label: String): ImageVector {
    val value = label.lowercase()
    return when {
        value.contains("sport") || value.contains("رياض") -> Icons.Rounded.SportsSoccer
        value.contains("movie") || value.contains("film") || value.contains("أفلام") -> Icons.Rounded.Movie
        value.contains("series") || value.contains("مسلسل") -> Icons.Rounded.Tv
        value.contains("kid") || value.contains("طفل") -> Icons.Rounded.ChildCare
        else -> Icons.Rounded.LiveTv
    }
}

@Composable
private fun CategoryItem(
    label: String,
    count: Int,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val itemShape = RoundedCornerShape(11.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 48.dp else 52.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (focused) WajedInk.text else if (selected) WajedInk.violet else Color.Transparent,
                shape = itemShape
            ),
        shape = itemShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) AccentGold else Color.Transparent
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryArtwork(label, Modifier.size(34.dp, 23.dp),
                tint = if (selected) WajedInk.canvas else Color(0xFF9DA5B2))
            Text(
                label,
                color = if (selected) WajedInk.canvas else Color(0xFFB9BFCA),
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                softWrap = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, end = 4.dp)
            )
            if (LocalContentCounts.current) Text(
                count.toString(),
                color = if (selected) WajedInk.canvas else Color(0xFF777F8D),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


@Composable
private fun NavigationItem(
    label: String,
    selected: Boolean,
    compact: Boolean,
    icon: ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val gold = Color(0xFFE4BD68)
    var focused by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 62.dp else 53.dp)
            .padding(bottom = 4.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                if (focused) 2.dp else if (selected) 1.5.dp else 1.dp,
                when {
                    focused -> Color(0xFFFFE8AA)
                    selected -> gold
                    danger -> Color(0xFF704044)
                    else -> Color(0xFF292D37)
                },
                shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                selected -> WajedInk.selected
                danger -> Color(0xFF24171B)
                focused -> Color(0xFF24232B)
                else -> Color(0xFF141821)
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (focused || selected) 5.dp else 0.dp
        )
    ) {
        if (compact) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) gold else WajedInk.raised),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (selected) WajedInk.canvas else gold,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    label,
                    color = if (selected) gold else Color(0xFFD0D3DA),
                    fontSize = 8.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(35.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) gold else WajedInk.raised),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (selected) WajedInk.canvas else gold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    label,
                    color = if (selected) WajedInk.violet
                        else if (danger) Color(0xFFFF9A91)
                        else Color(0xFFE8D8F5),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp)
                )
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Box(
                        Modifier.size(5.dp)
                            .clip(CircleShape)
                            .background(gold)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(GoldenPanel),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = Color(0xFF737987),
                modifier = Modifier.size(42.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MediaCard(
    item: MediaItem,
    isFavorite: Boolean,
    nowPlaying: String?,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val isLive = item.kind == MediaKind.LIVE
    val ageMs = System.currentTimeMillis() - item.catalogueTimestampMs
    val isNew = item.catalogueTimestampMs > 0L && ageMs in 0L..(30L * 24L * 60L * 60L * 1000L)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) AccentGold else Color.Transparent,
                shape = RoundedCornerShape(15.dp)
            ),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised),
        elevation = CardDefaults.cardElevation(defaultElevation = if (focused) 7.dp else 1.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLive) 1.72f else 0.72f)
                    .background(Color(0xFF222630))
            ) {
                if (item.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = if (isLive) ContentScale.Fit else ContentScale.Crop
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(WajedInk.selected, Color(0xFF1C2029))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Rounded.Tv else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                if (isNew && !isLive) {
                    Text(
                        stringResource(R.string.new_badge),
                        color = WajedInk.text,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                            .background(Color(0xFFB21F2D), RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                IconButton(
                    onClick = onFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(31.dp)
                        .background(Color(0xCC090A0D), CircleShape)
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) WajedInk.violet else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Text(
                    text = if (isLive) "LIVE" else item.kind.name,
                    color = AccentGold,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .background(Color(0xCC090A0D), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
                Text(
                    item.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = WajedInk.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
                Text(
                    item.category,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = WajedInk.muted,
                    fontSize = 11.sp
                )
                if (!nowPlaying.isNullOrBlank()) {
                    Text(
                        stringResource(R.string.now_label, nowPlaying),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = AccentGold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
