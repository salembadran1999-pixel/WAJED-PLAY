package com.goldeniptv.player.ui.screens

import android.widget.Toast
import android.content.Intent
import android.net.Uri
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

        Column(Modifier.fillMaxSize()) {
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
                    onNotificationsClick = { showNotifications = true },
                    onMenuClick = { showNavigationDrawer = !showNavigationDrawer },
                    onAccountClick = { onTab("ACCOUNT") }
                )

                Spacer(Modifier.height(8.dp))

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

            }
        }
        if (showNavigationDrawer) {
            Box(
                Modifier.fillMaxSize().background(Color(0x99000000))
            ) {
                Column(
                    Modifier.align(Alignment.CenterStart).fillMaxHeight().width(250.dp)
                        .background(Color(0xFF10131B)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("WAJED PLAY", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { showNavigationDrawer = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق القائمة", tint = Color.White)
                        }
                    }
                    listOf(
                        "HOME" to "الرئيسية", "LIVE" to "القنوات المباشرة",
                        "MOVIES" to "الأفلام", "SERIES" to "المسلسلات",
                        "FAVORITES" to "المفضلة", "REQUESTS" to "طلبات الإضافة",
                        "HISTORY" to "سجل المشاهدة", "EPG" to "دليل البرامج",
                        "PROFILES" to "الملفات الشخصية", "SETTINGS" to "الإعدادات",
                        "ACCOUNT" to "تفاصيل الاشتراك"
                    ).forEach { (tab, label) ->
                        TextButton(onClick = { showNavigationDrawer = false; onTab(tab) }, modifier = Modifier.fillMaxWidth()) {
                            Text(label, color = if (state.activeTab == tab) Color(0xFFD65BFF) else Color.White)
                        }
                    }
                    if (parentalEnabled) {
                        TextButton(onClick = { showNavigationDrawer = false; if (parentalUnlocked) onLockParental() else showPinDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (parentalUnlocked) "قفل التصنيفات" else "الرقابة الأبوية", color = Color.White)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showNavigationDrawer = false; onLogout() }, modifier = Modifier.fillMaxWidth()) {
                        Text("تسجيل الخروج", color = Color(0xFFFF9A91))
                    }
                }
                Box(Modifier.fillMaxSize().padding(start = 250.dp).clickable { showNavigationDrawer = false })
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
    onNotificationsClick: () -> Unit,
    onMenuClick: () -> Unit,
    onAccountClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(62.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(onClick = onMenuClick, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = Color.White, modifier = Modifier.size(30.dp))
        }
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
            modifier = Modifier.width(if (compact) 190.dp else 330.dp).height(54.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xFF15101F)),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search), maxLines = 1, fontSize = 10.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(17.dp)) },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodySmall
        )
        IconButton(
            onClick = onNotificationsClick,
            modifier = Modifier.size(42.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF3A1854), Color(0xFF17111F))))
                .border(1.dp, Color(0xFF8C3EB8), CircleShape)
        ) {
            Icon(Icons.Rounded.NotificationsNone, contentDescription = stringResource(R.string.notifications_title), tint = Color.White)
        }
        IconButton(
            onClick = onAccountClick,
            modifier = Modifier.size(44.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF3A1854), Color(0xFF17111F))))
                .border(1.dp, Color(0xFF8C3EB8), CircleShape)
        ) {
            Icon(Icons.Rounded.Person, contentDescription = "تفاصيل الاشتراك", tint = Color.White, modifier = Modifier.size(23.dp))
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
                        modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 360.dp).aspectRatio(2.25f)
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
            listOf(Color(0xFF3A0030), Color(0xFFE000A8)), Color(0xFFFF54C8), R.drawable.ic_category_live_tv),
        DashboardTileData("MOVIES", "الأفلام", "$movieCount فيلم", Icons.Rounded.Movie,
            listOf(Color(0xFF00243D), Color(0xFF009FE3)), Color(0xFF39D3FF), R.drawable.ic_category_movies),
        DashboardTileData("SERIES", "المسلسلات", "$seriesCount مسلسل", Icons.Rounded.Tv,
            listOf(Color(0xFF25004B), Color(0xFF9815E8)), Color(0xFFD66BFF), R.drawable.ic_category_series),
        DashboardTileData("FAVORITES", "المفضلة", "$favoriteCount عنصر", Icons.Rounded.Favorite,
            listOf(Color(0xFF392000), Color(0xFFFFA900)), Color(0xFFFFC342), R.drawable.ic_category_favorites)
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
    var focused by remember(tile.tab) { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    Card(
        onClick = { onTab(tile.tab) },
        modifier = modifier
            .heightIn(min = 132.dp, max = 164.dp)
            .onFocusChanged { focused = it.isFocused }
            .shadow(
                elevation = if (focused) 15.dp else 7.dp,
                shape = shape,
                ambientColor = tile.glow.copy(alpha = 0.30f),
                spotColor = tile.glow.copy(alpha = 0.38f)
            )
            .border(
                width = if (focused) 3.dp else 1.dp,
                brush = Brush.linearGradient(
                    if (focused) {
                        listOf(Color.White, tile.glow, Color.White)
                    } else {
                        listOf(tile.glow.copy(alpha = 0.85f), tile.glow.copy(alpha = 0.25f))
                    }
                ),
                shape = shape
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = tile.colors.first()
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(tile.colors))
        ) {
            if (tile.artworkRes != null) {
                Image(
                    painter = painterResource(tile.artworkRes),
                    contentDescription = tile.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 1f
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.38f to Color(0x22000000),
                                1f to Color(0xE8000000)
                            )
                        )
                )
            } else {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(100.dp),
                    tint = Color.White.copy(alpha = 0.12f)
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xDD000000))
                        )
                    )
                )
            }

            if (focused) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.055f))
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tile.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = tile.count,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(
                            1.dp,
                            tile.glow.copy(alpha = 0.75f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 11.dp, vertical = 4.dp)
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
