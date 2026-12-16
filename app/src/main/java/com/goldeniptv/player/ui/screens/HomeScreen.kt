package com.goldeniptv.player.ui.screens

import android.app.Activity
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.CategoryOrdering
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaCategoryOption
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.MediaRecency
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.ui.viewmodel.GoldenUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldenBackground = Color(0xFF05030A)
private val GoldenPanel = Color(0xFF100B18)
private val GoldenPanelRaised = Color(0xFF171020)
private val AccentGold = Color(0xFFB52CFF)
private val BrandGold = Color(0xFFB52CFF)
private const val ALL_CATEGORIES = "__GOLDEN_ALL_CATEGORIES__"

@Composable
fun HomeScreen(
    state: GoldenUiState,
    epgPrograms: List<EpgProgram>,
    visibleItems: List<MediaItem>,
    favoriteKey: (MediaItem) -> String,
    onTab: (String) -> Unit,
    onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit,
    onLogout: () -> Unit,
    history: List<WatchHistoryEntry>,
    parentalEnabled: Boolean,
    parentalUnlocked: Boolean,
    onUnlockParental: (String) -> Boolean,
    onLockParental: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var parentalPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var selectedCategory by remember(state.activeTab) { mutableStateOf(ALL_CATEGORIES) }
    var showNotifications by remember { mutableStateOf(false) }
    var showNavigationDrawer by remember { mutableStateOf(false) }
    var currentTimeMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val categories = remember(visibleItems) {
        CategoryOrdering.build(visibleItems)
    }
    LaunchedEffect(categories, selectedCategory) {
        if (selectedCategory != ALL_CATEGORIES && categories.none { it.key == selectedCategory }) {
            selectedCategory = ALL_CATEGORIES
        }
    }
    val sourceItems = remember(visibleItems, state.activeTab) {
        if (state.activeTab == "LATEST") {
            MediaRecency.newestFirst(visibleItems.filter {
                it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES
            })
        } else visibleItems
    }
    val filtered = remember(sourceItems, search, selectedCategory) {
        sourceItems.filter { item ->
            val category = item.category.trim().ifBlank { "Uncategorized" }
            val matchesCategory = selectedCategory == ALL_CATEGORIES || item.categoryKey == selectedCategory
            val matchesSearch = search.isBlank() ||
                item.title.contains(search, ignoreCase = true) ||
                category.contains(search, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }
    val epgByChannel = remember(epgPrograms) { epgPrograms.groupBy { it.channelId } }
    val currentTime = System.currentTimeMillis()

    val title = when (state.activeTab) {
        "HOME" -> stringResource(R.string.home)
        "ACCOUNT" -> "تفاصيل الاشتراك"
        "LIVE" -> stringResource(R.string.live_tv)
        "MOVIES" -> stringResource(R.string.movies)
        "SERIES" -> stringResource(R.string.series)
        "FAVORITES" -> stringResource(R.string.favorites)
        "LATEST" -> "أحدث الإضافات"
        else -> stringResource(R.string.app_name)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF05030A), Color(0xFF090511), Color(0xFF05030A))))
            .safeDrawingPadding()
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
        val isCompact = !isTv && !isWideWindow
        val compactNavigation = !isTv && isWideWindow && maxWidth < 900.dp
        // Use a dedicated short-landscape layout; normal portrait and TV layouts stay unchanged.
        val compactDashboard = !isTv && isLandscapeWindow && maxHeight < 420.dp
        val showPermanentSidebar = state.activeTab !in setOf("HOME", "LIVE") && !isCompact && (isTv || maxWidth >= 720.dp)
        val sidebarWidth = if (maxWidth < 850.dp) 188.dp else 226.dp

        Box(Modifier.fillMaxSize()) {
            WajedAmbientBackground()
            Row(Modifier.fillMaxSize()) {
                if (showPermanentSidebar) {
                    WajedRightSidebar(
                        width = sidebarWidth,
                        compact = compactDashboard,
                        state = state,
                        activeTab = state.activeTab,
                        onTab = onTab,
                        onLogout = onLogout,
                        parentalEnabled = parentalEnabled,
                        parentalUnlocked = parentalUnlocked,
                        onParentalClick = {
                            if (parentalUnlocked) onLockParental() else showPinDialog = true
                        }
                    )
                }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(
                        horizontal = when {
                            state.activeTab == "HOME" -> 8.dp
                            isCompact -> 12.dp
                            compactDashboard -> 14.dp
                            else -> 20.dp
                        },
                        vertical = when {
                            state.activeTab == "HOME" -> 4.dp
                            isCompact -> 8.dp
                            compactDashboard -> 4.dp
                            else -> 12.dp
                        }
                    )
            ) {
                if (state.activeTab != "HOME" && state.activeTab != "LIVE") {
                    HomeTopBar(
                        title = title,
                        sourceName = state.sourceName,
                        isHome = false,
                        showBrand = !showPermanentSidebar,
                        showMenuButton = !showPermanentSidebar,
                        search = search,
                        onSearchChange = { search = it },
                        compact = isCompact || compactDashboard,
                        compactHeight = compactDashboard,
                        currentTimeMs = currentTimeMs,
                        parentalEnabled = parentalEnabled,
                        parentalUnlocked = parentalUnlocked,
                        onParentalClick = {
                            if (parentalUnlocked) onLockParental() else showPinDialog = true
                        },
                        onNotificationsClick = { showNotifications = true },
                        onMenuClick = { showNavigationDrawer = !showNavigationDrawer },
                        onAccountClick = { onTab("ACCOUNT") }
                    )
                    Spacer(Modifier.height(if (compactDashboard) 4.dp else 8.dp))
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (state.activeTab == "ACCOUNT") {
                        SubscriptionDetailsScreen(state = state)
                    } else if (state.activeTab == "HOME") {
                        WajedV51Dashboard(
                            state = state,
                            search = search,
                            onSearchChange = { search = it },
                            onTab = onTab,
                            onLogout = onLogout,
                            onNotificationsClick = { showNotifications = true },
                            onAccountClick = { onTab("ACCOUNT") },
                            parentalEnabled = parentalEnabled,
                            onParentalClick = {
                                if (parentalUnlocked) onLockParental() else showPinDialog = true
                            }
                        )
                    } else if (state.activeTab == "LIVE") {
                        WajedLiveScreen(
                            items = filtered,
                            categories = categories,
                            selectedCategory = selectedCategory,
                            totalCount = visibleItems.size,
                            search = search,
                            onSearchChange = { search = it },
                            epgPrograms = epgPrograms,
                            favoriteKeys = state.favoriteKeys,
                            favoriteKey = favoriteKey,
                            onFavorite = onFavorite,
                            onTab = onTab,
                            onNotificationsClick = { showNotifications = true },
                            onAccountClick = { onTab("ACCOUNT") },
                            onCategorySelect = { selectedCategory = it },
                            currentTimeMs = currentTimeMs,
                            isLoading = state.isLoading
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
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
                                    Text(stringResource(R.string.loading), color = Color(0xFF9BA1AE), fontSize = 10.sp)
                                } else {
                                    Text("WAJED PLAY", color = Color(0xFF777D89), fontSize = 9.sp, letterSpacing = 1.2.sp)
                                }
                            }

                            if (
                                state.activeTab in setOf("LIVE", "MOVIES", "SERIES", "FAVORITES") &&
                                categories.isNotEmpty()
                            ) {
                                CategoryFilterRow(
                                    selectedCategory = selectedCategory,
                                    categories = categories,
                                    totalCount = visibleItems.size,
                                    compact = isCompact,
                                    onSelect = { selectedCategory = it }
                                )
                            }

                            if (filtered.isEmpty()) {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    EmptyLibrary(
                                        message = if (visibleItems.isEmpty()) stringResource(R.string.no_content)
                                        else stringResource(R.string.no_category_content)
                                    )
                                }
                            } else if (state.activeTab == "LIVE") {
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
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
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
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

            }
        }

        if (showNavigationDrawer && !showPermanentSidebar) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color(0xCC05040A))
                    .clickable { showNavigationDrawer = false }
            ) {
                Column(
                    Modifier.align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(290.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF21102F),
                                    Color(0xFF11121B),
                                    Color(0xFF090A10)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Color(0xFF7133A0),
                            RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                        )
                        .padding(horizontal = 15.dp, vertical = 17.dp)
                        .clickable(enabled = false) {},
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showNavigationDrawer = false }
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "إغلاق",
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "WAJED PLAY",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Image(
                            painter = painterResource(R.drawable.wajed_brand_mark),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    val profileName = state.xtreamUsername.ifBlank {
                        state.profiles.firstOrNull {
                            it.id == state.activeProfileId
                        }?.name?.takeIf { it.isNotBlank() } ?: "مستخدم"
                    }

                    Card(
                        onClick = {
                            showNavigationDrawer = false
                            onTab("ACCOUNT")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(17.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF21152D)
                        ),
                        border = BorderStroke(1.dp, Color(0xFF713A91))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(43.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF512078)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(25.dp)
                                )
                            }

                            Spacer(Modifier.width(11.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    profileName,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "حسابي وتفاصيل الاشتراك",
                                    color = Color(0xFFB58CCB),
                                    fontSize = 10.sp
                                )
                            }

                            val active = state.xtreamStatus.equals("Active", true) ||
                                state.xtreamStatus.equals("نشط", true)

                            Text(
                                if (active) "نشط" else "الحساب",
                                color = if (active) Color(0xFF27D69B)
                                    else Color(0xFFD1B7E0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Text(
                        "القائمة الرئيسية",
                        color = Color(0xFFB58CCB),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 7.dp, bottom = 2.dp)
                    )

                    val drawerItems = listOf(
                        Triple("HOME", "الرئيسية", Icons.Rounded.Home),
                        Triple("LIVE", "القنوات المباشرة", Icons.Rounded.LiveTv),
                        Triple("MOVIES", "الأفلام", Icons.Rounded.Movie),
                        Triple("SERIES", "المسلسلات", Icons.Rounded.Tv),
                        Triple("FAVORITES", "المفضلة", Icons.Rounded.Favorite),
                        Triple("REQUESTS", "طلبات الإضافة", Icons.Rounded.ContentCopy),
                        Triple("HISTORY", "سجل المشاهدة", Icons.Rounded.History),
                        Triple("EPG", "دليل البرامج", Icons.Rounded.Schedule),
                        Triple("PROFILES", "الملفات الشخصية", Icons.Rounded.Person)
                    )

                    drawerItems.forEach { (tab, label, icon) ->
                        val selected = state.activeTab == tab

                        Row(
                            Modifier.fillMaxWidth()
                                .height(47.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (selected) Color(0xFF54217A)
                                    else Color(0xFF171721)
                                )
                                .border(
                                    if (selected) 1.dp else 0.5.dp,
                                    if (selected) Color(0xFFBD55FF)
                                    else Color(0xFF292431),
                                    RoundedCornerShape(13.dp)
                                )
                                .clickable {
                                    showNavigationDrawer = false
                                    onTab(tab)
                                }
                                .padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = if (selected) Color(0xFFE5A8FF)
                                    else Color(0xFFBB70E6),
                                modifier = Modifier.size(21.dp)
                            )

                            Spacer(Modifier.width(13.dp))

                            Text(
                                label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold
                                    else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )

                            if (selected) {
                                Box(
                                    Modifier.size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE6A4FF))
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(3.dp))

                    Divider(color = Color(0xFF493153))

                    Text(
                        "التطبيق والحساب",
                        color = Color(0xFFB58CCB),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    listOf(
                        Triple("SETTINGS", "الإعدادات", Icons.Rounded.Settings),
                        Triple("ACCOUNT", "تفاصيل الاشتراك", Icons.Rounded.ManageAccounts)
                    ).forEach { (tab, label, icon) ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF171721))
                                .clickable {
                                    showNavigationDrawer = false
                                    onTab(tab)
                                }
                                .padding(horizontal = 13.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = Color(0xFFCA83EF),
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(Modifier.width(13.dp))
                            Text(
                                label,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = null,
                                tint = Color(0xFF777080),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (parentalEnabled) {
                        TextButton(
                            onClick = {
                                showNavigationDrawer = false
                                if (parentalUnlocked) onLockParental()
                                else showPinDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFFCA83EF)
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                if (parentalUnlocked) "قفل التصنيفات"
                                else "الرقابة الأبوية",
                                color = Color.White
                            )
                        }
                    }

                    }


                    TextButton(
                        onClick = {
                            showNavigationDrawer = false
                            onLogout()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Rounded.Logout,
                            contentDescription = null,
                            tint = Color(0xFFFF7777)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text("تسجيل الخروج", color = Color(0xFFFF7777))
                    }
                }
            }
        }
    }
    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text(stringResource(R.string.notifications_title)) },
            text = { Text(stringResource(R.string.notifications_empty)) },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) {
                    Text(stringResource(R.string.confirm))
                }
            }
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
}

@Composable
private fun HomeTopBar(
    title: String,
    sourceName: String,
    isHome: Boolean,
    showBrand: Boolean,
    showMenuButton: Boolean,
    search: String,
    onSearchChange: (String) -> Unit,
    compact: Boolean,
    compactHeight: Boolean,
    currentTimeMs: Long,
    parentalEnabled: Boolean,
    parentalUnlocked: Boolean,
    onParentalClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onMenuClick: () -> Unit,
    onAccountClick: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(search.isNotBlank()) }

    LaunchedEffect(search) {
        if (search.isNotBlank()) searchExpanded = true
    }

    val actionSize = if (compactHeight) 40.dp else if (compact) 42.dp else 46.dp
    val rowHeight = if (compactHeight) 44.dp else if (compact) 48.dp else 56.dp
    val logoSize = if (compactHeight) 36.dp else if (compact) 39.dp else 44.dp

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 5.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(rowHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactHeight) 6.dp else 8.dp)
        ) {
            if (isHome && showBrand) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Image(
                        painter = painterResource(R.drawable.wajed_brand_mark),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(logoSize)
                            .shadow(12.dp, CircleShape, ambientColor = Color(0xFF9D24E8), spotColor = Color(0xFF9D24E8))
                            .clip(CircleShape)
                            .border(1.2.dp, Brush.linearGradient(listOf(Color(0xFFE8B5FF), Color(0xFF8B22D2))), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column(Modifier.width(if (compact) 90.dp else 112.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(stringResource(R.string.app_name), color = Color.White, fontSize = if (compactHeight) 14.sp else 17.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.home_tagline), color = Color(0xFFC65CFF), fontSize = if (compactHeight) 7.sp else 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = Color.White, fontSize = if (compactHeight) 13.sp else 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF24D69A)))
                        Text(sourceName.ifBlank { "GOLDEN" }, color = Color(0xFFB6A7C4), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (showMenuButton) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.size(actionSize)
                        .shadow(10.dp, CircleShape, ambientColor = Color(0xFF8B24D5), spotColor = Color(0xFF8B24D5))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF251331), Color(0xFF100A18))))
                        .border(1.dp, Brush.linearGradient(listOf(Color(0xFFE5B2FF), Color(0xFF6B219C))), CircleShape)
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = Color.White, modifier = Modifier.size(if (compactHeight) 21.dp else 24.dp))
                }
            }

            IconButton(
                onClick = {
                    if (searchExpanded) {
                        searchExpanded = false
                        onSearchChange("")
                    } else {
                        searchExpanded = true
                    }
                },
                modifier = Modifier.size(actionSize)
                    .shadow(12.dp, CircleShape, ambientColor = Color(0xFF9B20E8), spotColor = Color(0xFF9B20E8))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFB52CFF), Color(0xFF7012B7), Color(0xFF35104F))))
                    .border(1.2.dp, Brush.linearGradient(listOf(Color(0xFFF1C6FF), Color(0xFF8A2FC2))), CircleShape)
            ) {
                Icon(
                    if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "بحث",
                    tint = Color.White,
                    modifier = Modifier.size(if (compactHeight) 20.dp else 23.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier.size(actionSize)
                    .shadow(8.dp, CircleShape, ambientColor = Color(0xFF7726A7), spotColor = Color(0xFF7726A7))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF21152D), Color(0xFF100C18))))
                    .border(1.dp, Brush.linearGradient(listOf(Color(0xFFB85BE8), Color(0xFF4B315D))), CircleShape)
            ) {
                Icon(
                    Icons.Rounded.NotificationsNone,
                    contentDescription = stringResource(R.string.notifications_title),
                    tint = Color.White,
                    modifier = Modifier.size(if (compactHeight) 20.dp else 22.dp)
                )
            }

            IconButton(
                onClick = onAccountClick,
                modifier = Modifier.size(actionSize)
                    .shadow(8.dp, CircleShape, ambientColor = Color(0xFF7726A7), spotColor = Color(0xFF7726A7))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF21152D), Color(0xFF100C18))))
                    .border(1.dp, Brush.linearGradient(listOf(Color(0xFFB85BE8), Color(0xFF4B315D))), CircleShape)
            ) {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = "تفاصيل الاشتراك",
                    tint = Color.White,
                    modifier = Modifier.size(if (compactHeight) 20.dp else 22.dp)
                )
            }
        }

        if (searchExpanded) {
            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth()
                    .height(if (compactHeight) 44.dp else 53.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF15101D)),
                singleLine = true,
                placeholder = {
                    Text(
                        stringResource(R.string.search),
                        color = Color(0xFF89909D),
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xFFC65CFF),
                        modifier = Modifier.size(20.dp)
                    )
                },
                shape = RoundedCornerShape(15.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontSize = 13.sp
                )
            )
        }
    }
}


private fun liveChannelKey(item: MediaItem): String =
    item.sourceKey + ":" + item.id

private fun formatLiveTime(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))

@Composable
private fun WajedLiveScreen(
    items: List<MediaItem>,
    categories: List<MediaCategoryOption>,
    selectedCategory: String,
    totalCount: Int,
    search: String,
    onSearchChange: (String) -> Unit,
    epgPrograms: List<EpgProgram>,
    favoriteKeys: Set<String>,
    favoriteKey: (MediaItem) -> String,
    onFavorite: (MediaItem) -> Unit,
    onTab: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onAccountClick: () -> Unit,
    onCategorySelect: (String) -> Unit,
    currentTimeMs: Long,
    isLoading: Boolean
) {
    var selectedLiveKey by remember { mutableStateOf<String?>(null) }
    var playerFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(items) {
        if (items.isEmpty()) {
            selectedLiveKey = null
        } else if (items.none { liveChannelKey(it) == selectedLiveKey }) {
            selectedLiveKey = liveChannelKey(items.first())
        }
    }

    val selectedItem = items.firstOrNull { liveChannelKey(it) == selectedLiveKey }
        ?: items.firstOrNull()

    LaunchedEffect(selectedItem) {
        if (selectedItem == null) playerFullscreen = false
    }

    val stepLiveChannel: (Int) -> Unit = { step ->
        if (items.isNotEmpty()) {
            val currentIndex = items.indexOfFirst { liveChannelKey(it) == selectedLiveKey }
                .let { if (it < 0) 0 else it }
            val nextIndex = (currentIndex + step).coerceIn(0, items.lastIndex)
            selectedLiveKey = liveChannelKey(items[nextIndex])
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val liveMaxHeight = maxHeight
        val wideLayout = maxWidth >= 760.dp && maxWidth > maxHeight * 1.08f
        val compact = maxWidth < 980.dp

        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WajedLiveTopBar(
                search = search,
                onSearchChange = onSearchChange,
                onTab = onTab,
                onNotificationsClick = onNotificationsClick,
                onAccountClick = onAccountClick,
                compact = compact,
                isLoading = isLoading
            )

            if (wideLayout) {
                // RTL order: categories RIGHT, channels CENTER, player LEFT.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Row(
                        Modifier.weight(1f).fillMaxWidth().focusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        WajedLiveCategoriesPanel(
                            modifier = Modifier
                                .width(if (compact) 142.dp else 184.dp)
                                .fillMaxHeight()
                                .focusGroup(),
                            categories = categories,
                            selectedCategory = selectedCategory,
                            totalCount = totalCount,
                            compact = compact,
                            onSelect = onCategorySelect
                        )
                        WajedLiveChannelsPanel(
                            modifier = Modifier
                                .width(if (compact) 224.dp else 304.dp)
                                .fillMaxHeight()
                                .focusGroup(),
                            items = items,
                            selectedItem = selectedItem,
                            epgPrograms = epgPrograms,
                            favoriteKeys = favoriteKeys,
                            favoriteKey = favoriteKey,
                            currentTimeMs = currentTimeMs,
                            compact = compact,
                            onSelect = { selectedLiveKey = liveChannelKey(it) },
                            onFavorite = onFavorite
                        )
                        WajedLivePlayerPanel(
                            modifier = Modifier.weight(1f).fillMaxHeight().focusGroup(),
                            item = selectedItem,
                            epgPrograms = epgPrograms,
                            currentTimeMs = currentTimeMs,
                            isFullscreen = playerFullscreen,
                            onFullscreenChange = { playerFullscreen = it },
                            onChannelStep = stepLiveChannel
                        )
                    }
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WajedLiveCategoriesHorizontal(
                        modifier = Modifier.fillMaxWidth().height(56.dp).focusGroup(),
                        categories = categories,
                        selectedCategory = selectedCategory,
                        totalCount = totalCount,
                        onSelect = onCategorySelect
                    )
                    WajedLivePlayerPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(minOf(maxWidth, liveMaxHeight * 0.48f).coerceIn(170.dp, 360.dp))
                            .focusGroup(),
                        item = selectedItem,
                        epgPrograms = epgPrograms,
                        currentTimeMs = currentTimeMs,
                        isFullscreen = playerFullscreen,
                        onFullscreenChange = { playerFullscreen = it },
                        onChannelStep = stepLiveChannel
                    )
                    WajedLiveChannelsPanel(
                        modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
                        items = items,
                        selectedItem = selectedItem,
                        epgPrograms = epgPrograms,
                        favoriteKeys = favoriteKeys,
                        favoriteKey = favoriteKey,
                        currentTimeMs = currentTimeMs,
                        compact = true,
                        onSelect = { selectedLiveKey = liveChannelKey(it) },
                        onFavorite = onFavorite
                    )
                }
            }
        }
    }
}

@Composable
private fun WajedLiveTopBar(
    search: String,
    onSearchChange: (String) -> Unit,
    onTab: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onAccountClick: () -> Unit,
    compact: Boolean,
    isLoading: Boolean
) {
    val tabs = listOf(
        Triple("LIVE", "البث المباشر", Icons.Rounded.LiveTv),
        Triple("MOVIES", "الأفلام", Icons.Rounded.Movie),
        Triple("SERIES", "المسلسلات", Icons.Rounded.Tv),
        Triple("FAVORITES", "المفضلة", Icons.Rounded.Favorite),
        Triple("LATEST", "أحدث الإضافات", Icons.Rounded.MoreHoriz)
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (compact) 58.dp else 66.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF160A20), Color(0xFF090610), Color(0xFF160A20))
                    )
                )
                .border(
                    1.dp,
                    Brush.horizontalGradient(listOf(Color(0xFFB94BEB), Color(0xFF392044), Color(0xFFB94BEB))),
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = if (compact) 8.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(if (compact) 126.dp else 160.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.wajed_brand_mark),
                    contentDescription = "WAJED PLAY",
                    modifier = Modifier.size(if (compact) 38.dp else 46.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        "WAJED PLAY",
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                    Text(
                        "مع واجد كل شيء واحد",
                        color = Color(0xFFBD8BD7),
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.width(7.dp))

            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(tabs, key = { it.first }) { tab ->
                    WajedLiveTopTab(
                        label = tab.second,
                        icon = tab.third,
                        selected = tab.first == "LIVE",
                        compact = compact,
                        onClick = { onTab(tab.first) }
                    )
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .width(if (compact) 112.dp else 166.dp)
                    .height(48.dp),
                singleLine = true,
                placeholder = {
                    Text(
                        "ابحث عن قناة",
                        color = Color(0xFF9F8AAE),
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = Color.White,
                    fontSize = 10.sp
                ),
                shape = RoundedCornerShape(24.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFFCE65FF),
                    unfocusedBorderColor = Color(0xFF573466),
                    focusedContainerColor = Color(0xFF100A18),
                    unfocusedContainerColor = Color(0xFF100A18),
                    cursorColor = Color(0xFFE5A4FF)
                )
            )

            IconButton(onClick = onNotificationsClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Rounded.NotificationsNone,
                    contentDescription = "الإشعارات",
                    tint = Color(0xFFE6B4FF),
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(onClick = onAccountClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = "الحساب",
                    tint = Color(0xFFE6B4FF),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }

    if (isLoading) {
        Text(
            "جارٍ تحديث القنوات...",
            color = Color(0xFFB98DD0),
            fontSize = 9.sp,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun WajedLiveTopTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .height(if (compact) 37.dp else 42.dp)
            .border(
                1.dp,
                if (selected) Color(0xFFE58AFF) else Color(0xFF51305F),
                shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF6816A0) else Color(0xFF120D1A)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 5.dp else 0.dp)
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 9.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Color.White else Color(0xFFC47CE8),
                modifier = Modifier.size(if (compact) 15.dp else 18.dp)
            )
            Text(
                label,
                color = Color.White,
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WajedLiveCategoriesPanel(
    modifier: Modifier,
    categories: List<MediaCategoryOption>,
    selectedCategory: String,
    totalCount: Int,
    compact: Boolean,
    onSelect: (String) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1A0D24), Color(0xFF0C0812))))
                .border(1.dp, Color(0xFF71368D), shape)
                .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = 11.dp)
        ) {
            Text(
                "التصنيفات",
                color = Color.White,
                fontSize = if (compact) 13.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item(key = "live-all") {
                    WajedLiveCategoryCard(
                        label = "الكل",
                        count = totalCount,
                        selected = selectedCategory == ALL_CATEGORIES,
                        compact = compact,
                        icon = Icons.Rounded.LiveTv,
                        onClick = { onSelect(ALL_CATEGORIES) }
                    )
                }
                items(categories, key = { it.key }) { category ->
                    WajedLiveCategoryCard(
                        label = category.label,
                        count = category.count,
                        selected = selectedCategory == category.key,
                        compact = compact,
                        icon = categoryIcon(category.label),
                        onClick = { onSelect(category.key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WajedLiveCategoriesHorizontal(
    modifier: Modifier,
    categories: List<MediaCategoryOption>,
    selectedCategory: String,
    totalCount: Int,
    onSelect: (String) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        LazyRow(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "live-all-horizontal") {
                WajedLiveCategoryChip(
                    label = "الكل",
                    count = totalCount,
                    selected = selectedCategory == ALL_CATEGORIES,
                    onClick = { onSelect(ALL_CATEGORIES) }
                )
            }
            items(categories, key = { it.key }) { category ->
                WajedLiveCategoryChip(
                    label = category.label,
                    count = category.count,
                    selected = selectedCategory == category.key,
                    onClick = { onSelect(category.key) }
                )
            }
        }
    }
}

@Composable
private fun WajedLiveCategoryCard(
    label: String,
    count: Int,
    selected: Boolean,
    compact: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    var focused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 46.dp else 53.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                when {
                    focused -> 2.dp
                    selected -> 1.7.dp
                    else -> 1.dp
                },
                when {
                    focused -> Color(0xFFF2D6FF)
                    selected -> Color(0xFFE58AFF)
                    else -> Color(0xFF51305F)
                },
                shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF67149D) else Color(0xFF171020)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 5.dp else 0.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color(0xFFD88AFF),
                modifier = Modifier.size(if (compact) 17.dp else 20.dp)
            )
            Text(
                label,
                color = Color.White,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                count.toString(),
                color = if (selected) Color.White else Color(0xFFB98ACD),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WajedLiveCategoryChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .height(47.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) Color(0xFFF2D6FF) else if (selected) Color(0xFFE58AFF) else Color(0xFF51305F),
                shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF6816A0) else Color(0xFF171020)
        )
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
            Text(count.toString(), color = Color(0xFFD99AFF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WajedLiveChannelsPanel(
    modifier: Modifier,
    items: List<MediaItem>,
    selectedItem: MediaItem?,
    epgPrograms: List<EpgProgram>,
    favoriteKeys: Set<String>,
    favoriteKey: (MediaItem) -> String,
    currentTimeMs: Long,
    compact: Boolean,
    onSelect: (MediaItem) -> Unit,
    onFavorite: (MediaItem) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val epgByChannel = remember(epgPrograms) { epgPrograms.groupBy { it.channelId } }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF160D20), Color(0xFF0A0710))))
                .border(1.dp, Color(0xFF71368D), shape)
                .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = 11.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "القنوات",
                    color = Color.White,
                    fontSize = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    items.size.toString(),
                    color = Color(0xFFD58AFF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (items.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("لا توجد قنوات في هذا التصنيف", color = Color(0xFFB7A1C3), fontSize = 11.sp)
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(items, key = { _, item -> liveChannelKey(item) }) { index, item ->
                        val nowPlaying = epgByChannel[item.epgId]?.firstOrNull { program ->
                            program.startEpochMs <= currentTimeMs &&
                                program.endEpochMs > currentTimeMs
                        }?.title
                        WajedLiveChannelCard(
                            number = index + 1,
                            item = item,
                            nowPlaying = nowPlaying,
                            selected = selectedItem?.let { liveChannelKey(it) == liveChannelKey(item) } == true,
                            isFavorite = favoriteKey(item) in favoriteKeys,
                            compact = compact,
                            onClick = { onSelect(item) },
                            onFavorite = { onFavorite(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WajedLiveChannelCard(
    number: Int,
    item: MediaItem,
    nowPlaying: String?,
    selected: Boolean,
    isFavorite: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    var focused by remember(item.sourceKey, item.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 72.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                when {
                    focused -> 2.dp
                    selected -> 1.8.dp
                    else -> 1.dp
                },
                when {
                    focused -> Color(0xFFF2D6FF)
                    selected -> Color(0xFFE58AFF)
                    else -> Color(0xFF493153)
                },
                shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF43145F) else Color(0xFF17111F)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 5.dp else 0.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(if (compact) 42.dp else 49.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF22202B)),
                contentAlignment = Alignment.Center
            ) {
                val logo = item.logoUrl.ifBlank { item.posterUrl }
                if (logo.isNotBlank()) {
                    AsyncImage(
                        model = logo,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Color(0xFFD88AFF))
                }
            }

            Column(
                Modifier.weight(1f).padding(horizontal = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    item.title,
                    color = Color.White,
                    fontSize = if (compact) 9.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    nowPlaying?.takeIf { it.isNotBlank() } ?: item.category.ifBlank { "بث مباشر" },
                    color = Color(0xFFB99AC9),
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onFavorite, modifier = Modifier.size(31.dp)) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "المفضلة",
                        tint = if (isFavorite) Color(0xFFFF2C91) else Color(0xFFB9A7C4),
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    String.format(Locale.ROOT, "%03d", number),
                    color = Color(0xFFC78BE2),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun WajedLivePlayerPanel(
    modifier: Modifier,
    item: MediaItem?,
    epgPrograms: List<EpgProgram>,
    currentTimeMs: Long,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onChannelStep: (Int) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)

    if (item == null) {
        Box(
            modifier
                .clip(shape)
                .background(Color(0xFF100A17))
                .border(1.dp, Color(0xFF71368D), shape),
            contentAlignment = Alignment.Center
        ) {
            Text("اختر قناة لبدء المشاهدة", color = Color(0xFFBD91D2), fontSize = 13.sp)
        }
        return
    }

    val context = LocalContext.current
    val player = remember(item.streamUrl) {
        ExoPlayer.Builder(context.applicationContext).build()
    }
    var isPlaying by remember(item.streamUrl) { mutableStateOf(false) }
    var isBuffering by remember(item.streamUrl) { mutableStateOf(true) }
    var playbackError by remember(item.streamUrl) { mutableStateOf(false) }
    var playerFocused by remember(item.streamUrl) { mutableStateOf(false) }
    var fullscreenControlsVisible by remember(item.streamUrl) { mutableStateOf(true) }

    val channelPrograms = remember(item.epgId, epgPrograms) {
        if (item.epgId.isBlank()) emptyList()
        else epgPrograms.filter { it.channelId == item.epgId }.sortedBy { it.startEpochMs }
    }
    val currentProgram = channelPrograms.firstOrNull {
        it.startEpochMs <= currentTimeMs && it.endEpochMs > currentTimeMs
    }
    val nextProgram = channelPrograms.firstOrNull { it.startEpochMs > currentTimeMs }
    val progress = currentProgram?.let {
        ((currentTimeMs - it.startEpochMs).toFloat() /
            (it.endEpochMs - it.startEpochMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    } ?: 0f

    LaunchedEffect(player, item.streamUrl) {
        runCatching {
            if (item.streamUrl.isBlank()) error("Empty live stream URL")
            player.setMediaItem(Media3Item.fromUri(item.streamUrl))
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            playbackError = true
            isBuffering = false
        }
    }

    LaunchedEffect(isFullscreen, fullscreenControlsVisible, isPlaying) {
        if (isFullscreen && fullscreenControlsVisible && isPlaying) {
            delay(4000)
            fullscreenControlsVisible = false
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) playbackError = false
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = true
                isBuffering = false
            }
        }
        player.addListener(listener)
        onDispose {
            runCatching { player.removeListener(listener) }
            runCatching { player.release() }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF160D20), Color(0xFF08060E))))
                .border(1.dp, if (playerFocused) Color(0xFFE9B2FF) else Color(0xFF8B43A8), shape)
                .padding(7.dp)
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // Keep the channel preview square within the available player panel.
                val videoSize = minOf(maxWidth - 8.dp, maxHeight - 8.dp).coerceAtLeast(1.dp)
                Box(
                    Modifier
                        .size(videoSize)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .border(
                            if (playerFocused) 2.dp else 1.dp,
                            if (playerFocused) Color(0xFFF2D6FF) else Color(0xFF5C326F),
                            RoundedCornerShape(14.dp)
                        )
                        .onFocusChanged { playerFocused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                false
                            } else {
                                when (event.nativeKeyEvent.keyCode) {
                                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                                    AndroidKeyEvent.KEYCODE_ENTER -> {
                                        onFullscreenChange(true)
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                        if (player.isPlaying) player.pause() else player.play()
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                                        player.play()
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                        player.pause()
                                        true
                                    }
                                    else -> false
                                }
                            }
                        }
                        .clickable { onFullscreenChange(true) }
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            PlayerView(viewContext).apply {
                                this.player = if (isFullscreen) null else player
                                useController = false
                                setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                                keepScreenOn = true
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { playerView ->
                            // Detach the preview surface while fullscreen owns the player.
                            playerView.player = if (isFullscreen) null else player
                            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                        }
                    )

                    Text(
                        "مباشر",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFE91E63))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )

                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            when {
                                playbackError -> "تعذر تشغيل القناة"
                                isBuffering -> "جارٍ الاتصال بالبث..."
                                isPlaying -> "يعمل الآن"
                                else -> "متوقف مؤقتاً"
                            },
                            color = Color.White,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onFullscreenChange(true) }) {
                            Text("⛶ تكبير", color = Color(0xFFE9B2FF), fontSize = 10.sp)
                        }
                    }

                    if (playbackError) {
                        TextButton(
                            onClick = {
                                playbackError = false
                                isBuffering = true
                                player.prepare()
                                player.playWhenReady = true
                            },
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text("إعادة المحاولة", color = Color.White)
                        }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            currentProgram?.title?.takeIf { it.isNotBlank() }
                                ?: item.category.ifBlank { "بث مباشر" },
                            color = Color(0xFFC59AD7),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "مباشر",
                        color = Color(0xFFFF5B9B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (currentProgram != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "الآن: " + currentProgram.title,
                            color = Color(0xFFDAC6E4),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatLiveTime(currentProgram.startEpochMs) + " - " +
                                formatLiveTime(currentProgram.endEpochMs),
                            color = Color(0xFFB98ACD),
                            fontSize = 8.sp
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF382543))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF9D22D5), Color(0xFFE66AFF))
                                    )
                                )
                        )
                    }
                }

                if (nextProgram != null) {
                    Text(
                        "التالي: " + nextProgram.title + " • " +
                            formatLiveTime(nextProgram.startEpochMs),
                        color = Color(0xFF9F8AAE),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { onFullscreenChange(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val controlsFocusRequester = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                runCatching { controlsFocusRequester.requestFocus() }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else {
                            when (event.nativeKeyEvent.keyCode) {
                                AndroidKeyEvent.KEYCODE_BACK,
                                AndroidKeyEvent.KEYCODE_ESCAPE -> {
                                    onFullscreenChange(false)
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    if (player.isPlaying) player.pause() else player.play()
                                    fullscreenControlsVisible = true
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    player.play()
                                    fullscreenControlsVisible = true
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                    player.pause()
                                    fullscreenControlsVisible = true
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_CHANNEL_UP,
                                AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                                    onChannelStep(-1)
                                    fullscreenControlsVisible = true
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_CHANNEL_DOWN,
                                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                    onChannelStep(1)
                                    fullscreenControlsVisible = true
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                                AndroidKeyEvent.KEYCODE_ENTER -> {
                                    if (!fullscreenControlsVisible) {
                                        fullscreenControlsVisible = true
                                        true
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                        }
                    }
                    .clickable { fullscreenControlsVisible = !fullscreenControlsVisible }
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = false
                            setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            keepScreenOn = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { playerView ->
                        playerView.player = player
                        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                    }
                )

                if (fullscreenControlsVisible) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color(0xD9000000), Color.Transparent)))
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onFullscreenChange(false) }) {
                                Text("تصغير", color = Color(0xFFE8B1FF))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE8000000))))
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (player.isPlaying) player.pause() else player.play()
                                    fullscreenControlsVisible = true
                                },
                                modifier = Modifier
                                    .focusRequester(controlsFocusRequester)
                                    .size(52.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                when {
                                    playbackError -> "تعذر تشغيل القناة"
                                    isBuffering -> "جارٍ الاتصال بالبث..."
                                    isPlaying -> "يعمل الآن"
                                    else -> "متوقف مؤقتاً"
                                },
                                color = Color.White,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { onFullscreenChange(false) }) {
                                Text("إغلاق ملء الشاشة", color = Color(0xFFE8B1FF))
                            }
                        }
                    }
                }
            }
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
            .shadow(12.dp, rowShape, ambientColor = Color(0xFF7E25B4).copy(alpha = 0.18f), spotColor = Color(0xFF7E25B4).copy(alpha = 0.18f))
            .border(width = if (focused) 2.dp else 1.dp, brush = Brush.linearGradient(listOf(if (focused) Color(0xFFF0C8FF) else Color(0xFF8E43B3), Color(0xFF35223F), Color(0xFF5C2B77))), shape = rowShape),
        shape = rowShape,
        colors = CardDefaults.cardColors(containerColor = if (focused) Color(0xFF281936) else Color(0xFF15111D)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(39.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF514126), Color(0xFF292217)))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    String.format(Locale.ROOT, "%03d", number),
                    color = Color(0xFFE9B7FF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(54.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF222936))
                    .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                val logo = item.logoUrl.ifBlank { item.posterUrl }
                if (logo.isNotBlank()) {
                    AsyncImage(
                        model = logo,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize().padding(5.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(
                        Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = BrandGold,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Column(
                Modifier.weight(1f).padding(start = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    item.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF48C78E)))
                    Spacer(Modifier.width(5.dp))
                    Text("مباشر", color = Color(0xFF73D9A7), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    if (!nowPlaying.isNullOrBlank()) {
                        Text("  •  ", color = Color(0xFF687181), fontSize = 9.sp)
                        Text(
                            nowPlaying,
                            color = Color(0xFFAEB6C3),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            "  •  ${item.category}",
                            color = Color(0xFF8993A2),
                            fontSize = 9.sp,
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
                    tint = if (isFavorite) BrandGold else Color(0xFF9DA7B5),
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                Modifier.size(37.dp)
                    .clip(CircleShape)
                    .background(if (focused) Color(0xFFE9B7FF) else Color(0xFF3A3020)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.play_now),
                    tint = if (focused) Color(0xFF08090D) else BrandGold,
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
        Text(label, color = Color(0xFFB9B3A6), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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


private data class GoldenAd(
    val imageUrl: String,
    val title: String,
    val description: String,
    val targetUrl: String,
    val durationSeconds: Int
)

private object GoldenAdsFeed {
    private val client = OkHttpClient()

    suspend fun load(): List<GoldenAd> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(com.goldeniptv.player.BuildConfig.WAJED_ADS_API)
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emptyList()
                } else {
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
                                val target = item.optString("target_url").ifBlank { item.optString("link") }
                                val targetUri = runCatching { Uri.parse(target) }.getOrNull()
                                add(
                                    GoldenAd(
                                        imageUrl = image,
                                        title = item.optString("title"),
                                        description = item.optString("description"),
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
        }.getOrElse { emptyList() }
    }
}

@Composable
private fun WajedV51Dashboard(
    state: GoldenUiState,
    search: String,
    onSearchChange: (String) -> Unit,
    onTab: (String) -> Unit,
    onLogout: () -> Unit,
    onNotificationsClick: () -> Unit,
    onAccountClick: () -> Unit,
    parentalEnabled: Boolean,
    onParentalClick: () -> Unit
) {
    val context = LocalContext.current
    var goldenAds by remember { mutableStateOf<List<GoldenAd>>(emptyList()) }
    var goldenAdIndex by remember { mutableStateOf(0) }
    var goldenAdFocused by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(search.isNotBlank()) }

    LaunchedEffect(Unit) {
        while (true) {
            goldenAds = GoldenAdsFeed.load()
            if (goldenAds.isNotEmpty()) goldenAdIndex %= goldenAds.size
            delay(15 * 60 * 1000L)
        }
    }
    LaunchedEffect(goldenAds, goldenAdIndex, goldenAdFocused) {
        if (goldenAds.size > 1 && !goldenAdFocused) {
            delay(goldenAds.getOrNull(goldenAdIndex)?.durationSeconds?.times(1000L) ?: 5000L)
            goldenAdIndex = (goldenAdIndex + 1) % goldenAds.size
        }
    }

    val expiry = state.subscriptionExpiryDate.ifBlank { "غير متاح" }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dashboardMaxHeight = maxHeight
        WajedV51Background()
        val wideLandscape = maxWidth >= 420.dp && maxWidth > maxHeight * 1.08f
        val compactLandscape = maxHeight < 300.dp
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            if (wideLandscape) {
                Column(
                    Modifier.fillMaxSize().padding(
                        horizontal = if (compactLandscape) 6.dp else 12.dp,
                        vertical = if (compactLandscape) 2.dp else 5.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 4.dp else 7.dp)
                ) {
                    WajedV51Header(
                        modifier = Modifier.fillMaxWidth().height(
                            if (compactLandscape) 56.dp else (dashboardMaxHeight * 0.23f).coerceIn(76.dp, 108.dp)
                        ),
                        expiry = expiry,
                        compact = compactLandscape,
                        onNotificationsClick = onNotificationsClick,
                        onSearchClick = {
                            if (searchExpanded) onSearchChange("")
                            searchExpanded = !searchExpanded
                        },
                        onAccountClick = onAccountClick,
                        parentalEnabled = parentalEnabled,
                        onParentalClick = onParentalClick
                    )
                    if (searchExpanded) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.search), color = Color(0xFFB7A2C5), fontSize = 10.sp) },
                            shape = RoundedCornerShape(13.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White, fontSize = 11.sp)
                        )
                    }
                    Row(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 6.dp else 10.dp)
                    ) {
                        WajedV51Tile(
                            modifier = Modifier.weight(0.22f).fillMaxHeight(),
                            title = "مباشر",
                            icon = Icons.Rounded.Tv,
                            large = true,
                            compact = compactLandscape,
                            glow = Color(0xFFE14BFF),
                            onClick = { onTab("LIVE") }
                        )
                        Column(
                            Modifier.weight(0.36f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 10.dp)
                        ) {
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 10.dp)) {
                                WajedV51Tile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "أفلام",
                                    icon = Icons.Rounded.Movie,
                                    compact = compactLandscape,
                                    glow = Color(0xFFE05BFF),
                                    onClick = { onTab("MOVIES") }
                                )
                                WajedV51Tile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "مسلسلات",
                                    icon = Icons.Rounded.Tv,
                                    compact = compactLandscape,
                                    glow = Color(0xFFD74CFF),
                                    onClick = { onTab("SERIES") }
                                )
                            }
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 10.dp)) {
                                WajedV51Tile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "المفضلة",
                                    icon = Icons.Rounded.FavoriteBorder,
                                    compact = compactLandscape,
                                    glow = Color(0xFFDA55FF),
                                    onClick = { onTab("FAVORITES") }
                                )
                                WajedV51Tile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "أحدث الإضافات",
                                    icon = null,
                                    badgeText = "NEW",
                                    compact = compactLandscape,
                                    glow = Color(0xFFE14BFF),
                                    onClick = { onTab("LATEST") }
                                )
                            }
                        }
                        Column(
                            Modifier.weight(0.42f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 9.dp)
                        ) {
                            WajedV51AdPanel(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                ads = goldenAds,
                                adIndex = goldenAdIndex,
                                compact = compactLandscape,
                                onFocusChanged = { goldenAdFocused = it }
                            )
                            Row(
                                Modifier.fillMaxWidth().height(
                                    if (compactLandscape) 42.dp else (dashboardMaxHeight * 0.17f).coerceIn(58.dp, 80.dp)
                                ),
                                horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 9.dp)
                            ) {
                                WajedV51UtilityTile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "الإعدادات",
                                    icon = Icons.Rounded.Settings,
                                    glow = Color(0xFFD58BFF),
                                    compact = compactLandscape,
                                    onClick = { onTab("SETTINGS") }
                                )
                                WajedV51UtilityTile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "إعادة التشغيل",
                                    icon = Icons.Rounded.Refresh,
                                    glow = Color(0xFFD58BFF),
                                    compact = compactLandscape,
                                    onClick = { (context as? Activity)?.recreate() }
                                )
                                WajedV51UtilityTile(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    title = "تسجيل الخروج",
                                    icon = Icons.Rounded.Logout,
                                    glow = Color(0xFFFF5B9E),
                                    compact = compactLandscape,
                                    onClick = { showLogoutDialog = true }
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(if (compactLandscape) 18.dp else 22.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            "v5.1",
                            color = Color.White,
                            fontSize = if (compactLandscape) 9.sp else 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(Color(0x66160722))
                                .border(1.dp, Color(0xFFB62BEB), RoundedCornerShape(50))
                                .padding(horizontal = 11.dp, vertical = 1.dp)
                        )
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WajedV51Header(
                        modifier = Modifier.fillMaxWidth().height(98.dp),
                        expiry = expiry,
                        compact = true,
                        onNotificationsClick = onNotificationsClick,
                        onSearchClick = {
                            if (searchExpanded) onSearchChange("")
                            searchExpanded = !searchExpanded
                        },
                        onAccountClick = onAccountClick,
                        parentalEnabled = parentalEnabled,
                        onParentalClick = onParentalClick
                    )
                    if (searchExpanded) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.search), color = Color(0xFFB7A2C5), fontSize = 11.sp) },
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White, fontSize = 12.sp)
                        )
                    }
                    WajedV51AdPanel(
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        ads = goldenAds,
                        adIndex = goldenAdIndex,
                        compact = false,
                        onFocusChanged = { goldenAdFocused = it }
                    )
                    Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WajedV51Tile(Modifier.weight(1f).fillMaxHeight(), "مباشر", Icons.Rounded.Tv, large = true, glow = Color(0xFFE14BFF), onClick = { onTab("LIVE") })
                        WajedV51Tile(Modifier.weight(1f).fillMaxHeight(), "أفلام", Icons.Rounded.Movie, glow = Color(0xFFE05BFF), onClick = { onTab("MOVIES") })
                    }
                    Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WajedV51Tile(Modifier.weight(1f).fillMaxHeight(), "مسلسلات", Icons.Rounded.Tv, glow = Color(0xFFD74CFF), onClick = { onTab("SERIES") })
                        WajedV51Tile(Modifier.weight(1f).fillMaxHeight(), "المفضلة", Icons.Rounded.FavoriteBorder, glow = Color(0xFFDA55FF), onClick = { onTab("FAVORITES") })
                    }
                    WajedV51Tile(
                        modifier = Modifier.fillMaxWidth().height(112.dp),
                        title = "أحدث الإضافات",
                        icon = null,
                        badgeText = "NEW",
                        glow = Color(0xFFE14BFF),
                        onClick = { onTab("LATEST") }
                    )
                    Row(Modifier.fillMaxWidth().height(78.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WajedV51UtilityTile(Modifier.weight(1f).fillMaxHeight(), "الإعدادات", Icons.Rounded.Settings, Color(0xFFD58BFF)) { onTab("SETTINGS") }
                        WajedV51UtilityTile(Modifier.weight(1f).fillMaxHeight(), "إعادة التشغيل", Icons.Rounded.Refresh, Color(0xFFD58BFF)) { (context as? Activity)?.recreate() }
                        WajedV51UtilityTile(Modifier.weight(1f).fillMaxHeight(), "تسجيل الخروج", Icons.Rounded.Logout, Color(0xFFFF5B9E)) { showLogoutDialog = true }
                    }
                    Text(
                        "v5.1",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(50))
                            .background(Color(0x66160722))
                            .border(1.dp, Color(0xFFB62BEB), RoundedCornerShape(50))
                            .padding(horizontal = 13.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFF15091F),
            title = { Text("تسجيل الخروج", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد تسجيل الخروج من WAJED PLAY؟", color = Color(0xFFD7C6E2)) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onLogout()
                }) { Text("تسجيل الخروج", color = Color(0xFFFF6AA8)) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("إلغاء", color = Color.White) }
            }
        )
    }
}

@Composable
private fun WajedV51Header(
    modifier: Modifier,
    expiry: String,
    compact: Boolean,
    onNotificationsClick: () -> Unit,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
    parentalEnabled: Boolean,
    onParentalClick: () -> Unit
) {
    Box(modifier) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(if (compact) 38.dp else 62.dp)
                    .shadow(14.dp, CircleShape, ambientColor = Color(0xFFB51CFF), spotColor = Color(0xFFB51CFF))
                    .clip(CircleShape)
                    .border(1.4.dp, Color(0xFFE8B4FF), CircleShape),
                contentScale = ContentScale.Crop
            )
            Text(
                "WAJED PLAY",
                color = Color.White,
                fontSize = if (compact) 13.sp else 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.3.sp,
                maxLines = 1
            )
        }
        Row(
            Modifier.align(Alignment.TopEnd)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onAccountClick)
                .padding(horizontal = if (compact) 3.dp else 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                if (compact) "تنتهي صلاحية القائمة:" else "تنتهي صلاحية قائمة التشغيل الحالية:",
                color = Color.White,
                fontSize = if (compact) 7.sp else 10.sp,
                maxLines = 1
            )
            Text(
                expiry,
                color = Color(0xFFE44BFF),
                fontSize = if (compact) 7.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text("♛", color = Color(0xFFE44BFF), fontSize = if (compact) 15.sp else 22.sp)
        }
        Row(
            Modifier.align(Alignment.TopStart).padding(top = 1.dp, start = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            IconButton(onClick = onNotificationsClick, modifier = Modifier.size(if (compact) 25.dp else 36.dp)) {
                Icon(Icons.Rounded.NotificationsNone, contentDescription = stringResource(R.string.notifications_title), tint = Color(0xFFE9C9FF), modifier = Modifier.size(if (compact) 15.dp else 20.dp))
            }
            IconButton(onClick = onSearchClick, modifier = Modifier.size(if (compact) 25.dp else 36.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = "بحث", tint = Color(0xFFE9C9FF), modifier = Modifier.size(if (compact) 15.dp else 20.dp))
            }
            if (parentalEnabled) {
                IconButton(onClick = onParentalClick, modifier = Modifier.size(if (compact) 25.dp else 36.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = stringResource(R.string.parental_control), tint = Color(0xFFE9C9FF), modifier = Modifier.size(if (compact) 14.dp else 19.dp))
                }
            }
        }
    }
}

@Composable
private fun WajedV51Tile(
    modifier: Modifier,
    title: String,
    icon: ImageVector?,
    badgeText: String? = null,
    large: Boolean = false,
    compact: Boolean = false,
    glow: Color = Color(0xFFE14BFF),
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (large) 23.dp else 20.dp)
    val iconSize = when {
        compact && large -> 34.dp
        compact -> 23.dp
        large -> 64.dp
        else -> 42.dp
    }
    val titleSize = when {
        compact && large -> 12.sp
        compact -> 8.sp
        large -> 23.sp
        else -> 15.sp
    }
    Card(
        onClick = onClick,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .shadow(if (focused) 20.dp else 13.dp, shape, ambientColor = glow.copy(alpha = 0.42f), spotColor = glow.copy(alpha = 0.38f))
            .border(if (focused) 2.dp else 1.3.dp, Brush.linearGradient(listOf(Color(0xFFF4D7FF), glow, Color(0xFF6F168E))), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF13051D))
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF2B0A3B), Color(0xFF160720), Color(0xFF08040D))))
        ) {
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, glow, Color.Transparent)))
            )
            Box(
                Modifier.align(Alignment.TopCenter).size(if (large) 170.dp else 120.dp)
                    .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.23f), Color.Transparent)), CircleShape)
            )
            Column(
                Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = if (compact) 2.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = glow.copy(alpha = 0.60f),
                            modifier = Modifier.size(iconSize + 4.dp)
                                .shadow(12.dp, CircleShape, ambientColor = glow, spotColor = glow)
                        )
                        Icon(icon, contentDescription = null, tint = Color(0xFFF7E9FF), modifier = Modifier.size(iconSize))
                    }
                } else {
                    Box(
                        Modifier.size(if (compact) 28.dp else 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, glow, RoundedCornerShape(14.dp))
                            .background(Color(0x332A0A3B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(badgeText ?: "NEW", color = Color(0xFFF7E9FF), fontSize = if (compact) 9.sp else 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                }
                Spacer(Modifier.height(if (compact) 2.dp else if (large) 12.dp else 7.dp))
                Text(
                    title,
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WajedV51UtilityTile(
    modifier: Modifier,
    title: String,
    icon: ImageVector,
    glow: Color,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        onClick = onClick,
        modifier = modifier
            .shadow(10.dp, shape, ambientColor = glow.copy(alpha = 0.30f), spotColor = glow.copy(alpha = 0.25f))
            .border(1.dp, Brush.linearGradient(listOf(Color(0xFFE9C9FF), glow, Color(0xFF612276))), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF16091F))
    ) {
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B0B3B), Color(0xFF0C0612))))
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = title, tint = Color(0xFFF6E8FF), modifier = Modifier.size(if (compact) 19.dp else 30.dp))
            Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
            Text(title, color = Color.White, fontSize = if (compact) 7.sp else 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WajedV51AdPanel(
    modifier: Modifier,
    ads: List<GoldenAd>,
    adIndex: Int,
    compact: Boolean,
    onFocusChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val ad = ads.getOrNull(adIndex)
    val shape = RoundedCornerShape(22.dp)
    Card(
        onClick = {
            if (!ad?.targetUrl.isNullOrBlank()) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ad!!.targetUrl)))
                }.onFailure {
                    Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show()
                }
            }
        },
        modifier = modifier
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .shadow(20.dp, shape, ambientColor = Color(0xFFB820F0).copy(alpha = 0.38f), spotColor = Color(0xFFB820F0).copy(alpha = 0.34f))
            .border(1.6.dp, Brush.linearGradient(listOf(Color(0xFFF2C8FF), Color(0xFFCE32FF), Color(0xFF7C1AA9))), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF100519))
    ) {
        Box(Modifier.fillMaxSize()) {
            if (ad != null) {
                AsyncImage(
                    model = ad.imageUrl,
                    contentDescription = ad.title.ifBlank { "WAJED PLAY advertisement" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0x4405000B), Color.Transparent, Color(0x2205000B)))))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22000000), Color.Transparent, Color(0x3304000A)))))
            } else {
                Box(
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF220A32), Color(0xFF0B0612), Color(0xFF260B39)))),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = Color(0xFFE5A0FF), modifier = Modifier.size(if (compact) 22.dp else 34.dp))
                        Text("المنطقة الإعلانية", color = Color.White, fontSize = if (compact) 9.sp else 14.sp, fontWeight = FontWeight.Bold)
                        if (!compact) Text("تظهر هنا الإعلانات المنشورة من لوحة التحكم", color = Color(0xFFC7A5D8), fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
            Text(
                "المنطقة الإعلانية",
                color = Color.White,
                fontSize = if (compact) 6.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(if (compact) 4.dp else 9.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xB80C0415))
                    .border(1.dp, Color(0x88E45BFF), RoundedCornerShape(50))
                    .padding(horizontal = if (compact) 5.dp else 10.dp, vertical = if (compact) 2.dp else 5.dp)
            )
            if (ads.size > 1) {
                Row(
                    Modifier.align(Alignment.TopEnd).padding(if (compact) 5.dp else 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ads.forEachIndexed { index, _ ->
                        Box(
                            Modifier.size(if (index == adIndex) 10.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (index == adIndex) Color(0xFFE849FF) else Color(0x99FFFFFF))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WajedV51Background() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF020105), Color(0xFF0A0312), Color(0xFF020105))))
        val glowCenter = Offset(w * 0.5f, h * 0.42f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x557C00B8), Color(0x222B0048), Color.Transparent),
                center = glowCenter,
                radius = w * 0.58f
            ),
            radius = w * 0.58f,
            center = glowCenter
        )
        val upperArc = Path().apply {
            moveTo(w * 0.22f, h * 0.22f)
            cubicTo(w * 0.32f, -h * 0.12f, w * 0.68f, -h * 0.12f, w * 0.78f, h * 0.22f)
        }
        drawPath(upperArc, color = Color(0x337D00B8), style = Stroke(width = 28f, cap = StrokeCap.Round))
        drawPath(upperArc, color = Color(0x997D16B8), style = Stroke(width = 7f, cap = StrokeCap.Round))
        drawPath(upperArc, color = Color(0xCCCF39FF), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        val lowerArc = Path().apply {
            moveTo(-w * 0.08f, h * 0.84f)
            cubicTo(w * 0.20f, h * 1.08f, w * 0.80f, h * 1.08f, w * 1.08f, h * 0.84f)
        }
        drawPath(lowerArc, color = Color(0x337C00B8), style = Stroke(width = 30f, cap = StrokeCap.Round))
        drawPath(lowerArc, color = Color(0xAA9D00D8), style = Stroke(width = 8f, cap = StrokeCap.Round))
        drawPath(lowerArc, color = Color(0xFFE02BFF), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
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
    currentTimeMs: Long,
    compactHeight: Boolean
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
            delay(15 * 60 * 1000L)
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
    val live = filteredItems.filter { it.kind == MediaKind.LIVE }.take(12)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 6.dp else 13.dp),
        contentPadding = PaddingValues(bottom = if (compactHeight) 12.dp else 22.dp)
    ) {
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
                        modifier = Modifier.fillMaxWidth()
                            .then(
                                if (compactHeight) Modifier.height(100.dp)
                                else Modifier.heightIn(min = 190.dp, max = 260.dp).aspectRatio(3.05f)
                            )
                            .onFocusChanged { goldenAdFocused = it.isFocused }
                            .shadow(18.dp, adShape, ambientColor = Color(0xFF8F24D0).copy(alpha = 0.36f), spotColor = Color(0xFF8F24D0).copy(alpha = 0.32f))
                            .border(if (goldenAdFocused) 3.dp else 1.5.dp, Brush.linearGradient(listOf(Color(0xFFF0C5FF), Color(0xFF9E20E8), Color(0xFFEB65C7), Color(0xFF54206F))), adShape),
                        shape = adShape,
                        colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = ad.imageUrl,
                                contentDescription = ad.title.ifBlank { "WAJED PLAY promotion" },
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.horizontalGradient(listOf(Color(0xD905020B), Color(0x82080212), Color(0x12080212), Color.Transparent))
                                )
                            )
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(listOf(Color(0x18000000), Color.Transparent, Color(0x5504000A)))
                                )
                            )
                            Text(
                                "إعلان",
                                color = Color.White,
                                fontSize = if (compactHeight) 8.sp else 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopEnd)
                                    .padding(9.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xB84B176E))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            if (goldenAds.size > 1) {
                                Row(
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                        .padding(bottom = if (compactHeight) 5.dp else 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    goldenAds.forEachIndexed { index, _ ->
                                        Box(
                                            Modifier.size(
                                                width = if (index == goldenAdIndex) 18.dp else 5.dp,
                                                height = 5.dp
                                            )
                                                .clip(CircleShape)
                                                .background(
                                                    if (index == goldenAdIndex) Color(0xFFE8B6FF)
                                                    else Color(0x99FFFFFF)
                                                )
                                        )
                                    }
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
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(if (compactHeight) 112.dp else 142.dp), showCategory = false)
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
                                .border(if (historyFocused) 2.dp else 0.dp, if (historyFocused) Color(0xFFF2D6FF) else Color.Transparent, historyShape),
                            shape = historyShape,
                            colors = CardDefaults.cardColors(containerColor = GoldenPanelRaised)
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                AsyncImage(model = entry.item.posterUrl, contentDescription = entry.item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF008090D)))))
                                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(9.dp)) {
                                    Text(entry.item.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(if (compactHeight) 118.dp else 150.dp), showCategory = false)
                    }
                }
            }
        }
        if (series.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.series)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(series, key = { "home-series:${it.sourceKey}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(if (compactHeight) 118.dp else 150.dp), showCategory = false)
                    }
                }
            }
        }
        if (live.isNotEmpty()) {
            item { DashboardSectionTitle(stringResource(R.string.live_tv)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(live, key = { "home-live:${it.sourceKey}:${it.id}" }) { item ->
                        MediaCard(item, favoriteKey(item) in favoriteKeys, null, { onSelect(item) }, { onFavorite(item) }, Modifier.width(if (compactHeight) 140.dp else 170.dp))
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
    compactHeight: Boolean,
    onTab: (String) -> Unit
) {
    val liveCount = items.count { it.kind == MediaKind.LIVE }
    val movieCount = items.count { it.kind == MediaKind.MOVIE }
    val seriesCount = items.count { it.kind == MediaKind.SERIES }
    // Compose follows the Arabic RTL layout direction: the first tile appears on the right.
    val tiles = listOf(
        DashboardTileData(
            "LIVE", "القنوات المباشرة", "$liveCount قناة", Icons.Rounded.LiveTv,
            listOf(Color(0xFF0751C8), Color(0xFF092B78), Color(0xFF06183F)),
            Color(0xFF3C91FF), null
        ),
        DashboardTileData(
            "MOVIES", "الأفلام", "$movieCount فيلم", Icons.Rounded.Movie,
            listOf(Color(0xFF8B16D5), Color(0xFF4B087F), Color(0xFF21063F)),
            Color(0xFFC15AFF), null
        ),
        DashboardTileData(
            "SERIES", "المسلسلات", "$seriesCount مسلسل", Icons.Rounded.Tv,
            listOf(Color(0xFFC20C45), Color(0xFF780B31), Color(0xFF36051B)),
            Color(0xFFFF477C), null
        ),
        DashboardTileData(
            "FAVORITES", "المفضلة", "$favoriteCount عنصر", Icons.Rounded.Favorite,
            listOf(Color(0xFFD20A78), Color(0xFF790044), Color(0xFF380020)),
            Color(0xFFFF65B9), null
        )
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = if (compactHeight) 7.dp else if (maxWidth < 600.dp) 9.dp else 12.dp
        if (maxWidth >= 600.dp || (compactHeight && maxWidth >= 440.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                tiles.forEach { tile ->
                    DashboardCategoryTile(tile, Modifier.weight(1f), compactHeight, onTab)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                tiles.chunked(2).forEach { rowTiles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        rowTiles.forEach { tile -> DashboardCategoryTile(tile, Modifier.weight(1f), compactHeight, onTab) }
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
    compactHeight: Boolean,
    onTab: (String) -> Unit
) {
    var focused by remember(tile.tab) { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)

    Card(
        onClick = { onTab(tile.tab) },
        modifier = modifier
            .height(if (compactHeight) 84.dp else 118.dp)
            .onFocusChanged { focused = it.isFocused }
            .shadow(
                elevation = if (focused) 10.dp else 4.dp,
                shape = shape,
                ambientColor = tile.glow.copy(alpha = 0.22f),
                spotColor = tile.glow.copy(alpha = 0.30f)
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else tile.glow.copy(alpha = 0.62f),
                shape = shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = tile.colors.first())
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(tile.colors))
        ) {
            Box(
                Modifier.align(Alignment.TopStart)
                    .size(if (compactHeight) 84.dp else 128.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(tile.glow.copy(alpha = 0.34f), Color.Transparent)
                        ),
                        CircleShape
                    )
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.28f)
                        )
                    )
                )
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compactHeight) 27.dp else 39.dp)
                )
                Spacer(Modifier.height(if (compactHeight) 1.dp else 3.dp))
                Text(
                    text = tile.title,
                    color = Color.White,
                    fontSize = if (compactHeight) 11.sp else 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.count,
                    color = Color.White,
                    fontSize = if (compactHeight) 8.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x99060912))
                        .padding(
                            horizontal = if (compactHeight) 7.dp else 10.dp,
                            vertical = if (compactHeight) 1.dp else 3.dp
                        )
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
                    Text(part.first, color = Color(0xFFB8A9C5), fontSize = 9.sp, maxLines = 1)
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
    val password = state.profiles.firstOrNull { it.id == state.activeProfileId }?.password.orEmpty()
    val gold = Color(0xFFB52CFF)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("تفاصيل الاشتراك", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("بيانات حسابك وحالة اشتراكك", color = Color(0xFF9FA4AE), fontSize = 11.sp)
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF11141B)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF66512C))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("اسم المستخدم", color = Color(0xFFBDA6C9), fontSize = 11.sp)
                            Text(username, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("كلمة المرور", color = Color(0xFFBDA6C9), fontSize = 11.sp)
                            Text(if (password.isBlank()) "غير متاحة" else "••••••••", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = {
                            if (password.isNotBlank()) {
                                clipboard.setText(AnnotatedString(password))
                                Toast.makeText(context, "تم نسخ كلمة المرور", Toast.LENGTH_SHORT).show()
                            }
                        }, enabled = password.isNotBlank()) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ كلمة المرور", tint = gold)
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.width(4.dp)
                    .height(23.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFE9B7FF), Color(0xFF9E20E8))
                        )
                    )
            )
            Text(
                title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            "عرض الكل",
            color = Color(0xFFC65CFF),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Icon(
            Icons.Rounded.ChevronLeft,
            contentDescription = null,
            tint = Color(0xFFC65CFF),
            modifier = Modifier.size(17.dp)
        )
    }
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
        Triple("FAVORITES", "مفضلتي", Icons.Rounded.FavoriteBorder)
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
                border = if (focused) BorderStroke(2.dp, Color(0xFFE9B7FF))
                    else if (activeTab == tab) BorderStroke(1.dp, Color(0xFFB52CFF)) else null
            ) {
                Column(
                    Modifier.fillMaxSize().padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (activeTab == tab) Color(0xFFE5A7FF) else Color(0xFFB8B1C2),
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = label,
                        color = if (activeTab == tab) Color.White else Color(0xFFB8B1C2),
                        fontSize = 9.sp,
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
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "المزيد", tint = Color(0xFFE5A7FF), modifier = Modifier.size(21.dp))
                Text("المزيد", color = Color.White, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
    if (showMore) {
        AlertDialog(
            onDismissRequest = { showMore = false },
            containerColor = Color(0xFF17121F),
            title = { Text("المزيد من WAJED PLAY", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "HISTORY" to "سجل المشاهدة",
                        "EPG" to "دليل البرامج",
                        "PROFILES" to "الملفات الشخصية",
                        "SETTINGS" to "الإعدادات",
                        "ACCOUNT" to "تفاصيل الاشتراك"
                    ).forEach { (tab, label) ->
                        TextButton(onClick = { showMore = false; onTab(tab) }, modifier = Modifier.fillMaxWidth()) {
                            Text(label, color = Color(0xFFE9B7FF))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMore = false }) { Text("إغلاق", color = Color.White) } }
        )
    }
}

@Composable
private fun WajedAmbientBackground() {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.TopStart).size(560.dp)
            .background(Brush.radialGradient(listOf(Color(0x665B1688), Color(0x22320A4D), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.BottomEnd).size(500.dp)
            .background(Brush.radialGradient(listOf(Color(0x554B0E73), Color(0x1A2B0A3E), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.CenterStart).width(3.dp).fillMaxHeight()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x887A25B0), Color(0x33D46BFF), Color.Transparent))))
    }
}

@Composable
private fun WajedRightSidebar(
    width: Dp,
    compact: Boolean,
    state: GoldenUiState,
    activeTab: String,
    onTab: (String) -> Unit,
    onLogout: () -> Unit,
    parentalEnabled: Boolean,
    parentalUnlocked: Boolean,
    onParentalClick: () -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val profileName = state.xtreamUsername.ifBlank {
        state.profiles.firstOrNull { it.id == state.activeProfileId }?.name?.takeIf { it.isNotBlank() } ?: "مستخدم"
    }
    val isActive = state.xtreamStatus.equals("Active", true) || state.xtreamStatus.equals("نشط", true)
    val panelShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)

    Column(
        modifier = Modifier.width(width).fillMaxHeight()
            .shadow(24.dp, panelShape, ambientColor = Color(0xFF8D20D0).copy(alpha = 0.36f), spotColor = Color(0xFF8D20D0).copy(alpha = 0.30f))
            .clip(panelShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1D0A2B), Color(0xFF100819), Color(0xFF07050D))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFE5A7FF), Color(0xFF7D26B4), Color(0xFF351344))), panelShape)
            .padding(horizontal = if (compact) 9.dp else 14.dp, vertical = if (compact) 9.dp else 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = if (compact) 2.dp else 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(if (compact) 38.dp else 52.dp)
                    .shadow(13.dp, CircleShape, ambientColor = Color(0xFF9B26E5), spotColor = Color(0xFF9B26E5))
                    .clip(CircleShape)
                    .border(1.2.dp, Brush.linearGradient(listOf(Color(0xFFF0C8FF), Color(0xFF8A2ABF))), CircleShape),
                contentScale = ContentScale.Crop
            )
            Text("WAJED PLAY", color = Color.White, fontSize = if (compact) 13.sp else 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp, maxLines = 1)
            Text("مع واجد كل شيء واحد", color = Color(0xFFC76BFA), fontSize = if (compact) 8.sp else 9.sp, maxLines = 1)
        }
        Card(
            onClick = { onTab("ACCOUNT") },
            modifier = Modifier.fillMaxWidth().border(1.dp, Brush.linearGradient(listOf(Color(0xFFB85CE7), Color(0xFF55306C))), RoundedCornerShape(17.dp)),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF21142D))
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 8.dp else 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier.size(if (compact) 32.dp else 39.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF7A22B0), Color(0xFF35134D)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(profileName, color = Color.White, fontSize = if (compact) 10.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("حسابي والاشتراك", color = Color(0xFFB9A2C9), fontSize = if (compact) 8.sp else 9.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isActive) Color(0xFF28D69B) else Color(0xFFDA9B50)))
                    Text(if (isActive) "نشط" else state.xtreamStatus.ifBlank { "الحساب" }, color = if (isActive) Color(0xFF43DDAA) else Color(0xFFE5C5A2), fontSize = 8.sp, maxLines = 1)
                }
            }
        }
        Text("القائمة الرئيسية", color = Color(0xFFC58DDD), fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 5.dp))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
            val primaryItems = listOf(
                Triple("HOME", "الرئيسية", Icons.Rounded.Home),
                Triple("LIVE", "القنوات المباشرة", Icons.Rounded.LiveTv),
                Triple("MOVIES", "الأفلام", Icons.Rounded.Movie),
                Triple("SERIES", "المسلسلات", Icons.Rounded.Tv),
                Triple("FAVORITES", "المفضلة", Icons.Rounded.Favorite)
            )
            primaryItems.forEach { (tab, label, icon) ->
                WajedSidebarItem(label, icon, activeTab == tab, compact) { onTab(tab) }
            }
            Divider(color = Color(0x664D2D60), thickness = 1.dp)
            Text("مكتبتك وإعداداتك", color = Color(0xFF9C7AAF), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 5.dp, top = 2.dp, bottom = 1.dp))
            val secondaryItems = listOf(
                Triple("REQUESTS", "طلبات الإضافة", Icons.Rounded.ContentCopy),
                Triple("HISTORY", "سجل المشاهدة", Icons.Rounded.History),
                Triple("EPG", "دليل البرامج", Icons.Rounded.Schedule),
                Triple("PROFILES", "الملفات الشخصية", Icons.Rounded.ManageAccounts),
                Triple("SETTINGS", "الإعدادات", Icons.Rounded.Settings)
            )
            secondaryItems.forEach { (tab, label, icon) ->
                WajedSidebarItem(label, icon, activeTab == tab, compact) { onTab(tab) }
            }
            if (parentalEnabled) {
                WajedSidebarItem(if (parentalUnlocked) "قفل التصنيفات" else "الرقابة الأبوية", Icons.Rounded.Lock, false, compact, onParentalClick)
            }
        }
        Card(
            onClick = { showLogoutDialog = true },
            modifier = Modifier.fillMaxWidth().height(if (compact) 42.dp else 50.dp)
                .border(1.dp, Brush.linearGradient(listOf(Color(0xFFFF5A91), Color(0xFF812047))), RoundedCornerShape(15.dp)),
            shape = RoundedCornerShape(15.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF270D1B))
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Logout, contentDescription = null, tint = Color(0xFFFF829D), modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج", color = Color(0xFFFF829D), fontSize = if (compact) 10.sp else 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Color(0xFF171020),
            title = { Text("تسجيل الخروج", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد تسجيل الخروج والعودة لاختيار حساب آخر؟", color = Color(0xFFD0C4DC)) },
            confirmButton = { TextButton(onClick = { showLogoutDialog = false; onLogout() }) { Text("تسجيل الخروج", color = Color(0xFFFF829D)) } },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("إلغاء", color = Color.White) } }
        )
    }
}

@Composable
private fun WajedSidebarItem(label: String, icon: ImageVector, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    var focused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(if (compact) 39.dp else 45.dp)
            .onFocusChanged { focused = it.isFocused }
            .shadow(if (selected || focused) 10.dp else 2.dp, shape, ambientColor = Color(0xFF9A27D5).copy(alpha = if (selected || focused) 0.38f else 0.08f), spotColor = Color(0xFF9A27D5).copy(alpha = if (selected || focused) 0.32f else 0.06f))
            .border(if (selected || focused) 1.2.dp else 0.7.dp, Brush.linearGradient(listOf(if (selected || focused) Color(0xFFE9B7FF) else Color(0xFF59346D), if (selected || focused) Color(0xFF8B24C2) else Color(0xFF282033))), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(Modifier.fillMaxSize().background(if (selected) Brush.linearGradient(listOf(Color(0xFF8D16D0), Color(0xFF5B168C), Color(0xFF391052))) else Brush.linearGradient(listOf(Color(0xFF1A1222), Color(0xFF100C17))))) {
            Row(Modifier.fillMaxSize().padding(horizontal = if (compact) 8.dp else 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = if (selected) Color.White else Color(0xFFC17CE2), modifier = Modifier.size(if (compact) 17.dp else 20.dp))
                Text(label, color = Color.White, fontSize = if (compact) 9.sp else 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (selected) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFF0C8FF)))
            }
        }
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
            .background(Color(0xFF0D1016))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (compact) 7.dp else 11.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.wajed_brand_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
            )
            if (!compact) {
                Column(Modifier.padding(start = 8.dp)) {
                    Text(stringResource(R.string.app_name), color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text("PLAYER VIP", color = BrandGold, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
        }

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
        Divider(color = Color(0xFF66512C))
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
            title = { Text("تسجيل الخروج", color = Color.White, fontWeight = FontWeight.Bold) },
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
                color = if (focused) Color(0xFFF2D6FF) else Color(0xFF9A7040),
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
                Text("خروج", color = Color(0xFFFFB0A8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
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
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = Color(0xFFFFA52A), modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("تسجيل الخروج", color = Color(0xFFFFD98B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("العودة لاختيار الحساب", color = Color(0xFFB68D91), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: String,
    categories: List<MediaCategoryOption>,
    totalCount: Int,
    compact: Boolean,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "التصنيفات",
            color = Color(0xFFB58CCB),
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(end = 2.dp)
        ) {
            item(key = "all-categories-chip") {
                CategoryFilterChip(
                    label = "الكل",
                    count = totalCount,
                    selected = selectedCategory == ALL_CATEGORIES,
                    compact = compact,
                    onClick = { onSelect(ALL_CATEGORIES) }
                )
            }
            items(categories, key = { it.key }) { category ->
                CategoryFilterChip(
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

@Composable
private fun CategoryFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    var focused by remember(label) { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Card(
        onClick = onClick,
        modifier = Modifier
            .height(if (compact) 38.dp else 42.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (selected || focused) Color(0xFFDDA2FF) else Color(0xFF493456),
                shape = shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF63218E) else Color(0xFF17111F)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                label,
                color = Color.White,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                count.toString(),
                color = if (selected) Color.White else Color(0xFFB58CCB),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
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
            .background(Color(0xFF11141B))
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 15.dp)
    ) {
        Text(
            title.uppercase(),
            color = Color(0xFF8F96A4),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A1E27))
                .border(1.dp, Color(0xFF343A46), RoundedCornerShape(10.dp))
                .padding(horizontal = 7.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF8F96A4), modifier = Modifier.size(14.dp))
            Box(Modifier.weight(1f).padding(start = 5.dp)) {
                if (categoryQuery.isEmpty()) {
                    Text(stringResource(R.string.filter_categories), color = Color(0xFF8F96A4), fontSize = 9.sp, maxLines = 1)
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
                        color = Color(0xFF9297A2),
                        fontSize = 9.sp,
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
                color = if (focused) Color(0xFFF2D6FF) else if (selected) Color(0xFFB52CFF) else Color.Transparent,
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
            Icon(
                imageVector = categoryIcon(label),
                contentDescription = null,
                tint = if (selected) Color(0xFF08090D) else Color(0xFF9DA5B2),
                modifier = Modifier.size(16.dp)
            )
            Text(
                label,
                color = if (selected) Color(0xFF08090D) else Color(0xFFB9BFCA),
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                softWrap = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, end = 4.dp)
            )
            Text(
                count.toString(),
                color = if (selected) Color(0xFF08090D) else Color(0xFF777F8D),
                fontSize = 9.sp,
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
                selected -> Color(0xFF2A1836)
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
                        .background(if (selected) gold else Color(0xFF242A34)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (selected) Color(0xFF08090D) else gold,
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
                        .background(if (selected) gold else Color(0xFF242A34)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (selected) Color(0xFF08090D) else gold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    label,
                    color = if (selected) Color(0xFFE9B7FF)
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
    modifier: Modifier = Modifier,
    showCategory: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val isLive = item.kind == MediaKind.LIVE
    val ageMs = System.currentTimeMillis() - item.catalogueTimestampMs
    val isNew = item.catalogueTimestampMs > 0L &&
        ageMs in 0L..(30L * 24L * 60L * 60L * 1000L)
    val posterShape = RoundedCornerShape(14.dp)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .shadow(elevation = if (focused) 14.dp else 7.dp, shape = posterShape, ambientColor = Color(0xFF8B20C8).copy(alpha = if (focused) 0.42f else 0.20f), spotColor = Color(0xFF8B20C8).copy(alpha = if (focused) 0.34f else 0.16f))
            .border(width = if (focused) 1.8.dp else 1.dp, brush = Brush.linearGradient(listOf(if (focused) Color(0xFFF3D2FF) else Color(0xFF9A4DBA), Color(0xFF382044), Color(0xFF6D2D8E))), shape = posterShape),
        shape = posterShape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF100B16)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (focused) 8.dp else 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLive) 1.72f else 0.72f)
                    .background(Color(0xFF21172B))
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
                        Modifier.fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF4B176E), Color(0xFF17101F))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Rounded.Tv else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = Color(0xFFC65CFF),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Transparent, Color(0x26000000))
                        )
                    )
                )

                if (isNew && !isLive) {
                    Text(
                        stringResource(R.string.new_badge),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFE3134F))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                IconButton(
                    onClick = onFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .shadow(7.dp, CircleShape, ambientColor = Color(0xFF9B25CF), spotColor = Color(0xFF9B25CF))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xDD1C1027), Color(0xB8050309))))
                        .border(1.dp, Brush.linearGradient(listOf(Color(0xFFE8B8FF), Color(0xFF693487))), CircleShape)
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.favorites),
                        tint = if (isFavorite) Color(0xFFFF4F9A) else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (isLive) {
                    Text(
                        "LIVE",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC09070E))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    item.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                if (showCategory && item.category.isNotBlank()) {
                    Text(
                        item.category,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFF8F879A),
                        fontSize = 9.sp
                    )
                }
                if (!nowPlaying.isNullOrBlank()) {
                    Text(
                        stringResource(R.string.now_label, nowPlaying),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFFC65CFF),
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

