package com.goldeniptv.player.ui.screens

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
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

private val GoldenBackground = Color(0xFF08090D)
private val GoldenPanel = Color(0xFF11141B)
private val GoldenPanelRaised = Color(0xFF191D27)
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
    val filtered = remember(visibleItems, search, selectedCategory) {
        visibleItems.filter { item ->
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
        val isCompact = !isTv && !isWideWindow
        val compactNavigation = !isTv && isWideWindow && maxWidth < 900.dp

        val navWidth = if (compactNavigation) 86.dp else 176.dp
        val categoryWidth = if (compactNavigation) 150.dp else 196.dp
        val categoryTileVisible = state.activeTab in setOf("LIVE", "MOVIES", "SERIES", "FAVORITES")

        if (state.activeTab == "HOME" && isWideWindow) {
            WajedWideDashboard(
                state = state,
                items = visibleItems,
                search = search,
                onSearchChange = { search = it },
                onTab = onTab,
                onNotificationsClick = { showNotifications = true }
            )
        } else {
        Row(Modifier.fillMaxSize()) {
            if (!isCompact && !isWideWindow) {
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

                if (isWideWindow) {
                    WajedNavigationRow(state.activeTab, onTab)
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(8.dp))
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (state.activeTab == "ACCOUNT") {
                        SubscriptionDetailsScreen(state = state)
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
                                    Text(stringResource(R.string.loading), color = Color(0xFF9BA1AE), fontSize = 10.sp)
                                } else {
                                    Text("WAJED PLAY", color = Color(0xFF777D89), fontSize = 9.sp, letterSpacing = 1.2.sp)
                                }
                            }

                            if (filtered.isEmpty()) {
                                EmptyLibrary(
                                    message = if (visibleItems.isEmpty()) stringResource(R.string.no_content)
                                    else stringResource(R.string.no_category_content)
                                )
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

@Composable
private fun WajedWideDashboard(
    state: GoldenUiState,
    items: List<MediaItem>,
    search: String,
    onSearchChange: (String) -> Unit,
    onTab: (String) -> Unit,
    onNotificationsClick: () -> Unit
) {
    val context = LocalContext.current
    var ads by remember { mutableStateOf<List<GoldenAd>>(emptyList()) }
    var adIndex by remember { mutableStateOf(0) }
    var adFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            ads = GoldenAdsFeed.load()
            if (ads.isNotEmpty()) adIndex %= ads.size
            delay(15 * 60 * 1000L)
        }
    }
    LaunchedEffect(ads, adIndex, adFocused) {
        if (ads.size > 1 && !adFocused) {
            delay((ads.getOrNull(adIndex)?.durationSeconds ?: 6).coerceAtLeast(3) * 1000L)
            adIndex = (adIndex + 1) % ads.size
        }
    }

    val liveCount = items.count { it.kind == MediaKind.LIVE }
    val movieCount = items.count { it.kind == MediaKind.MOVIE }
    val seriesCount = items.count { it.kind == MediaKind.SERIES }
    val userName = state.xtreamUsername.ifBlank { state.subscriptionName.ifBlank { "مستخدم WAJED" } }
    val activeCount = state.activeConnections?.toString() ?: "—"
    val maxConnections = state.allowedConnections.takeIf { it > 0 }?.toString() ?: "—"
    val expiry = state.subscriptionExpiryDate.ifBlank { "غير محدد" }
    val pageBg = Color(0xFF07050D)
    val panel = Color(0xFF171021)
    val purple = Color(0xFFB620FF)
    val pink = Color(0xFFFF28D7)
    val orange = Color(0xFFFF9D16)

    BoxWithConstraints(Modifier.fillMaxSize().background(pageBg)) {
        // Landscape phones have very little vertical space. Give every dashboard
        // section an explicit responsive height so the category cards never collapse
        // into the thin coloured strips seen in the previous build.
        val compactLayout = maxHeight < 430.dp || maxWidth < 760.dp
        val horizontalPadding = if (compactLayout) 8.dp else 20.dp
        val verticalPadding = if (compactLayout) 3.dp else 10.dp
        val sectionSpacing = if (compactLayout) 4.dp else 10.dp
        val headerHeight = if (compactLayout) (maxHeight * 0.12f).coerceIn(30.dp, 44.dp) else 54.dp
        val bannerHeight = if (compactLayout) {
            (maxHeight * 0.22f).coerceIn(56.dp, 100.dp)
        } else {
            (maxHeight * 0.34f).coerceIn(150.dp, 300.dp)
        }
        val categoryCardsHeight = if (compactLayout) {
            (maxHeight * 0.27f).coerceIn(70.dp, 120.dp)
        } else {
            (maxHeight * 0.28f).coerceIn(170.dp, 250.dp)
        }
        val footerHeight = if (compactLayout) (maxHeight * 0.13f).coerceIn(36.dp, 52.dp) else 66.dp
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(sectionSpacing)
        ) {
            // Branded header: logo, Arabic search, premium, notifications and profile.
            Row(
                Modifier.fillMaxWidth().height(headerHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compactLayout) 5.dp else 12.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.wajed_brand_mark),
                    contentDescription = "WAJED PLAY",
                    modifier = Modifier.width(if (compactLayout) 88.dp else 180.dp).height(headerHeight - 2.dp),
                    contentScale = ContentScale.Fit
                )
                Box(
                    Modifier.weight(1f).height(if (compactLayout) 30.dp else 48.dp).clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF171321)).border(1.dp, Color(0xFF3A2450), RoundedCornerShape(28.dp)).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFFD9CDE5), modifier = Modifier.size(if (compactLayout) 15.dp else 23.dp))
                        Spacer(Modifier.width(if (compactLayout) 5.dp else 10.dp))
                        BasicTextField(
                            value = search,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = if (compactLayout) 10.sp else 15.sp),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box {
                                    if (search.isBlank()) Text("ابحث عن القنوات أو الأفلام أو المسلسلات ...", color = Color(0xFF9B91A8), fontSize = if (compactLayout) 10.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    inner()
                                }
                            }
                        )
                    }
                }
                Row(
                    Modifier.clip(RoundedCornerShape(28.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF4B2A08), Color(0xFF17101A))))
                        .border(1.5.dp, orange, RoundedCornerShape(28.dp)).padding(horizontal = if (compactLayout) 7.dp else 17.dp, vertical = if (compactLayout) 4.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = orange, modifier = Modifier.size(if (compactLayout) 12.dp else 20.dp))
                    Spacer(Modifier.width(if (compactLayout) 3.dp else 7.dp))
                    Text("بريميوم", color = Color(0xFFFFD35C), fontWeight = FontWeight.ExtraBold, fontSize = if (compactLayout) 8.sp else 14.sp)
                }
                IconButton(onClick = onNotificationsClick, modifier = Modifier.size(if (compactLayout) 30.dp else 46.dp).clip(CircleShape).background(panel)) {
                    Icon(Icons.Rounded.NotificationsNone, contentDescription = "الإشعارات", tint = Color.White, modifier = Modifier.size(if (compactLayout) 15.dp else 24.dp))
                }
                IconButton(
                    onClick = { onTab("SETTINGS") },
                    modifier = Modifier.size(if (compactLayout) 30.dp else 44.dp).clip(CircleShape).background(panel)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "الإعدادات", tint = Color.White, modifier = Modifier.size(if (compactLayout) 16.dp else 23.dp))
                }
                Box(Modifier.size(if (compactLayout) 30.dp else 44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF9C5BC6), Color(0xFF30203E)))).border(1.dp, Color(0xFFB77AE8), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.ManageAccounts, contentDescription = "الملف الشخصي", tint = Color.White, modifier = Modifier.size(if (compactLayout) 17.dp else 25.dp))
                }
            }

            // Large top advertising placement. The ad itself is loaded from the configured campaign feed.
            val currentAd = ads.getOrNull(adIndex)
            val bannerShape = RoundedCornerShape(28.dp)
            Card(
                onClick = {
                    currentAd?.targetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure { Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show() }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(bannerHeight).onFocusChanged { adFocused = it.isFocused }
                    .border(2.dp, Brush.linearGradient(listOf(pink, purple, orange, pink)), bannerShape),
                shape = bannerShape,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B0928))
            ) {
                Box(Modifier.fillMaxSize()) {
                    if (!currentAd?.imageUrl.isNullOrBlank()) {
                        AsyncImage(model = currentAd?.imageUrl, contentDescription = currentAd?.title ?: "إعلان", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFF180B2B), Color(0xFF39005D), Color(0xFF100A1D)))))
                        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.42f).background(Brush.radialGradient(listOf(Color(0xFF9E20E8), Color.Transparent))))
                        Image(painter = painterResource(R.drawable.wajed_brand_mark), contentDescription = null, modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight(0.82f).fillMaxWidth(0.38f).padding(12.dp), contentScale = ContentScale.Fit)
                    }
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xD9070410), Color(0x77090416), Color.Transparent))))
                    Column(Modifier.align(Alignment.CenterEnd).padding(horizontal = if (compactLayout) 10.dp else 28.dp).fillMaxWidth(0.60f), horizontalAlignment = Alignment.End) {
                        Text("إعلان", color = Color.White, fontSize = if (compactLayout) 7.sp else 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(listOf(pink, purple))).padding(horizontal = if (compactLayout) 7.dp else 18.dp, vertical = if (compactLayout) 2.dp else 6.dp))
                        Spacer(Modifier.height(if (compactLayout) 1.dp else 8.dp))
                        Text(currentAd?.title?.takeIf { it.isNotBlank() } ?: "مساحتك الإعلانية هنا", color = Color.White, fontSize = if (compactLayout) 12.sp else 27.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(currentAd?.description?.takeIf { it.isNotBlank() } ?: "اعرض منتجك أو خدمتك لآلاف المشاهدين", color = Color(0xFFF0E7F7), fontSize = if (compactLayout) 8.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(if (compactLayout) 1.dp else 8.dp))
                        Text(if (currentAd == null) "مساحة مخصصة للإعلانات" else "اضغط لمعرفة المزيد", color = Color.White, fontSize = if (compactLayout) 7.sp else 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(Brush.horizontalGradient(listOf(pink, Color(0xFF8D13E8)))).padding(horizontal = if (compactLayout) 7.dp else 20.dp, vertical = if (compactLayout) 2.dp else 8.dp))
                    }
                    if (ads.size > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ads.forEachIndexed { index, _ -> Box(Modifier.size(if (index == adIndex) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (index == adIndex) Color.White else Color(0x99FFFFFF))) }
                    }
                }
            }

            // The dashboard uses one clear set of large category cards. The duplicate
            // navigation pills were removed so each destination appears only once.
            // Four equal cards keep Favorites visually consistent with Movies and Series.
            Row(
                Modifier.fillMaxWidth().height(categoryCardsHeight),
                horizontalArrangement = Arrangement.spacedBy(if (compactLayout) 6.dp else 14.dp)
            ) {
                WajedCategoryCard("القنوات المباشرة", "${liveCount} قناة", Icons.Rounded.Tv, listOf(Color(0xFF30001F), Color(0xFFE000B8)), Color(0xFFFF3C72), Modifier.weight(1f), compactLayout) { onTab("LIVE") }
                WajedCategoryCard("الأفلام", "${movieCount} فيلم", Icons.Rounded.Movie, listOf(Color(0xFF001D3D), Color(0xFF008BD8)), Color(0xFF20C7FF), Modifier.weight(1f), compactLayout) { onTab("MOVIES") }
                WajedCategoryCard("المسلسلات", "${seriesCount} مسلسل", Icons.Rounded.VideoLibrary, listOf(Color(0xFF26004D), Color(0xFF8B16E8)), Color(0xFFC46AFF), Modifier.weight(1f), compactLayout) { onTab("SERIES") }
                WajedCategoryCard("المفضلة", "${state.favoriteItems.size} عنصر", Icons.Rounded.Favorite, listOf(Color(0xFF392507), Color(0xFFB87908)), Color(0xFFFFC247), Modifier.weight(1f), compactLayout) { onTab("FAVORITES") }
            }

            // Account and subscription strip.
            Row(
                Modifier.fillMaxWidth().height(footerHeight).clip(RoundedCornerShape(if (compactLayout) 12.dp else 28.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF1B0D2B), Color(0xFF100B19), Color(0xFF1C0D2D))))
                    .border(1.dp, Color(0xFF48245F), RoundedCornerShape(if (compactLayout) 12.dp else 28.dp)).padding(horizontal = if (compactLayout) 7.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("مرحباً بك", color = Color(0xFFD6B9E8), fontSize = if (compactLayout) 7.sp else 11.sp, maxLines = 1)
                    Text(userName, color = Color.White, fontSize = if (compactLayout) 9.sp else 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                WajedFooterMetric("الأجهزة المتصلة", "$activeCount / $maxConnections", Icons.Rounded.Tv, compact = compactLayout)
                WajedFooterMetric("حالة الاشتراك", if (state.xtreamStatus.isBlank() || state.xtreamStatus.equals("active", true)) "نشط" else state.xtreamStatus, Icons.Rounded.Star, Color(0xFF00D98B), compactLayout)
                WajedFooterMetric("تاريخ الانتهاء", expiry, Icons.Rounded.Schedule, compact = compactLayout)
            }
        }
    }
}

@Composable
private fun WajedNavigationRow(activeTab: String, onTab: (String) -> Unit, height: Dp = 48.dp, compact: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 9.dp), verticalAlignment = Alignment.CenterVertically) {
        WajedNavPill("الرئيسية", Icons.Rounded.Home, activeTab == "HOME", Modifier.weight(1f), compact) { onTab("HOME") }
        WajedNavPill("القنوات المباشرة", Icons.Rounded.Tv, activeTab == "LIVE", Modifier.weight(1.25f), compact) { onTab("LIVE") }
        WajedNavPill("الأفلام", Icons.Rounded.Movie, activeTab == "MOVIES", Modifier.weight(0.9f), compact) { onTab("MOVIES") }
        WajedNavPill("المسلسلات", Icons.Rounded.VideoLibrary, activeTab == "SERIES", Modifier.weight(1.05f), compact) { onTab("SERIES") }
        WajedNavPill("المفضلة", Icons.Rounded.Favorite, activeTab == "FAVORITES", Modifier.weight(0.95f), compact) { onTab("FAVORITES") }
        WajedNavPill("الإعدادات", Icons.Rounded.Settings, activeTab == "SETTINGS", Modifier.weight(0.95f), compact) { onTab("SETTINGS") }
    }
}

@Composable
private fun WajedNavPill(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxHeight().border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFFFF36E4) else Color(0xFF30223F), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF8E00B8) else Color(0xFF171321))
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compact) 15.dp else 20.dp))
            Spacer(Modifier.width(if (compact) 4.dp else 7.dp))
            Text(label, color = Color.White, fontSize = if (compact) 9.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WajedCategoryCard(title: String, count: String, icon: ImageVector, colors: List<Color>, glow: Color, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(25.dp)
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxHeight().border(1.5.dp, Brush.linearGradient(listOf(glow, Color(0xFF54206C), glow)), shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.first())
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors))) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = if (compact) 2.dp else 14.dp).size(if (compact) 38.dp else 112.dp).clip(CircleShape).background(Brush.radialGradient(listOf(glow.copy(alpha = 0.45f), Color.Transparent))))
            Column(Modifier.align(Alignment.Center).padding(if (compact) 3.dp else 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 8.dp)) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compact) 22.dp else 68.dp))
                Text(title, color = Color.White, fontSize = if (compact) 9.sp else 23.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(count, color = Color.White, fontSize = if (compact) 7.sp else 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0x55000000)).border(1.dp, glow, RoundedCornerShape(24.dp)).padding(horizontal = if (compact) 5.dp else 18.dp, vertical = if (compact) 1.dp else 7.dp))
            }
        }
    }
}

@Composable
private fun WajedFooterMetric(label: String, value: String, icon: ImageVector, valueColor: Color = Color.White, compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 9.dp)) {
        Box(Modifier.size(if (compact) 22.dp else 40.dp).clip(CircleShape).background(Color(0x66000000)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compact) 11.dp else 21.dp))
        }
        Column {
            Text(label, color = Color(0xFFCFC2D9), fontSize = if (compact) 6.sp else 11.sp, maxLines = 1)
            Text(value, color = valueColor, fontSize = if (compact) 8.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
                Image(
                    painter = painterResource(R.drawable.wajed_brand_mark),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(if (compact) 34.dp else 42.dp).clip(RoundedCornerShape(10.dp))
                )
                Column {
                    Text(stringResource(R.string.app_name), color = Color.White, fontSize = if (compact) 17.sp else 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text(stringResource(R.string.home_tagline), color = BrandGold, fontSize = 9.sp, maxLines = 1)
                }
            }
        } else {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = if (compact) 18.sp else 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(sourceName, color = Color(0xFF9297A2), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.width(if (compact) 150.dp else 230.dp).height(52.dp),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search), maxLines = 1, fontSize = 10.sp) },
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
        Column(horizontalAlignment = Alignment.End) {
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTimeMs)), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(currentTimeMs)), color = Color(0xFF9DA3AE), fontSize = 9.sp)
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
                color = if (focused) Color(0xFFF2D6FF) else Color(0xFF292F3A),
                shape = rowShape
            ),
        shape = rowShape,
        colors = CardDefaults.cardColors(
            containerColor = if (focused) Color(0xFF28251E) else Color(0xFF141922)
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
                .url(com.goldeniptv.player.BuildConfig.GOLDEN_ADS_API)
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
                            .border(if (goldenAdFocused) 3.dp else 2.dp, Brush.linearGradient(listOf(Color(0xFFE9B7FF), Color(0xFF9E20E8), Color(0xFFFFA52A), Color(0xFF6A3190))), adShape),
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
                                    color = Color(0xFF08090D),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(BrandGold).padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                                if (ad.title.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(ad.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        if (featured != null) {
            item(key = "featured-carousel") {
                var featuredFocused by remember(featured.sourceKey, featured.id) { mutableStateOf(false) }
                val featuredShape = RoundedCornerShape(18.dp)
                Card(
                    onClick = { onSelect(featured) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 230.dp, max = 310.dp).aspectRatio(2.65f)
                        .onFocusChanged { featuredFocused = it.isFocused }
                        .border(if (featuredFocused) 3.dp else 0.dp, if (featuredFocused) Color(0xFFF2D6FF) else Color.Transparent, featuredShape),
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
                                Text(stringResource(R.string.featured_content), color = BrandGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                if (featured.catalogueTimestampMs > 0L && currentTimeMs - featured.catalogueTimestampMs in 0L..(30L * 24L * 60L * 60L * 1000L)) {
                                    Text(
                                        stringResource(R.string.new_badge),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 9.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFB21F2D)).padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(featured.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(featured.category, color = Color(0xFFD0D2D8), fontSize = 10.sp, maxLines = 1)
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
private fun SubscriptionDetailsScreen(state: GoldenUiState) {
    val remainingDays = remember(state.subscriptionExpiryDate) {
        calculateSubscriptionDaysRemaining(state.subscriptionExpiryDate)
    }
    val username = state.xtreamUsername.ifBlank { "غير متاح" }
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
    Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                                    listOf(Color(0xFF33203F), Color(0xFF1C2029))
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
                        color = Color.White,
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
                        tint = if (isFavorite) Color(0xFF9E20E8) else Color.White,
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
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
                Text(
                    item.category,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFF9DA3AE),
                    fontSize = 10.sp
                )
                if (!nowPlaying.isNullOrBlank()) {
                    Text(
                        stringResource(R.string.now_label, nowPlaying),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = AccentGold,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}
