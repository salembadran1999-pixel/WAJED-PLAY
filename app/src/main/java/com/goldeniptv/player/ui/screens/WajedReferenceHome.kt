package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.shouldOfferResume
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.goldeniptv.player.ui.viewmodel.GoldenUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val HomeAccent = WajedInk.violet
private val HomeText = WajedInk.text
private val HomePanel = WajedInk.panel
private val HomeMuted = WajedInk.muted

/**
 * Physical card positioning follows the WAJED owner-provided landscape reference.
 * Data, ads, account details, navigation and player actions are all from the existing app.
 */
@Composable
internal fun WajedReferenceHome(
    state: GoldenUiState,
    items: List<MediaItem>,
    resumeHistory: List<WatchHistoryEntry>,
    onResume: (MediaItem) -> Unit,
    onTab: (String) -> Unit,
    onSelect: (MediaItem) -> Unit,
    onLogout: () -> Unit,
    onRestart: () -> Unit,
    onNotifications: () -> Unit,
    onParental: (() -> Unit)?,
    interfaceSettings: com.goldeniptv.player.notifications.PanelInterface = com.goldeniptv.player.notifications.PanelInterface()
) {
    var showResume by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<HomeConfirmationAction?>(null) }
    var ads by remember { mutableStateOf<List<GoldenAd>>(emptyList()) }
    var adIndex by remember { mutableIntStateOf(0) }
    var adFocused by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tv = WajedRemoteMode()
    val firstFocus = remember { FocusRequester() }
    val movieFocus = remember { FocusRequester() }
    val seriesFocus = remember { FocusRequester() }
    val favoriteFocus = remember { FocusRequester() }
    val latestFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        while (true) {
            val loaded = GoldenAdsFeed.load()
            ads = loaded
            adIndex = if (loaded.isEmpty()) 0 else adIndex % loaded.size
            delay(60_000L)
        }
    }
    LaunchedEffect(ads, adIndex, adFocused) {
        if (ads.size > 1 && !adFocused) {
            delay((ads.getOrNull(adIndex)?.durationSeconds ?: 5) * 1000L)
            adIndex = (adIndex + 1) % ads.size
        }
    }
    val lockedForResume = state.parentalEnabled && !state.parentalUnlocked
    val unfinished by produceState(emptyList<WatchHistoryEntry>(), resumeHistory, items, lockedForResume) {
        value = emptyList()
        value = withContext(Dispatchers.Default) {
            val sources = items.mapTo(HashSet()) { it.sourceKey }
            val fresh = items.asSequence().filter { it.kind == MediaKind.MOVIE }.associateBy { it.sourceKey to it.id }
            resumeHistory.asSequence().filter { entry -> entry.item.sourceKey in sources &&
                shouldOfferResume(entry.item.kind, entry.positionMs, entry.durationMs) }.mapNotNull { entry ->
                val current = if (entry.item.kind == MediaKind.MOVIE) fresh[entry.item.sourceKey to entry.item.id]
                    else entry.item.takeIf { it.kind == MediaKind.EPISODE && !lockedForResume }
                current?.let { entry.copy(item = it) }
            }.take(8).toList()
        }
    }
    val showLive = interfaceSettings.live
    val showMovies = interfaceSettings.movies
    val showSeries = interfaceSettings.series
    val showPlatforms = interfaceSettings.platforms
    val showRequests = interfaceSettings.requestsVisible
    val showTop = showMovies || showSeries
    val showBottom = showRequests || showPlatforms
    val showMiddle = showTop || showBottom
    val hasMainTiles = showLive || showMiddle
    // Explicit focus links are used only when every linked target exists.
    val complete = showLive && showMovies && showSeries && showRequests && showPlatforms
    WajedInitialFocus(firstFocus, tv)
    // If a remote update removes a tile, restore a valid D-pad target.
    LaunchedEffect(showLive, showMovies, showSeries, showPlatforms, showRequests, tv) {
        if (tv && !complete) {
            withFrameNanos { }
            runCatching { firstFocus.requestFocus() }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(WajedInk.canvas)) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.16f
            val compact = maxHeight < 480.dp || maxWidth < 840.dp
            val short = wide && maxHeight < 365.dp
            val gap = if (short) 6.dp else if (compact) 9.dp else 14.dp
            val pad = if (wide) (maxWidth * .026f).coerceIn(12.dp, 38.dp) else 14.dp
            val headerHeight = if (wide) (maxHeight * .205f).coerceIn(54.dp, 146.dp) else 174.dp
            // Leave the bottom skyline visible, just as in the approved design.
            val footerHeight = if (wide) (maxHeight * .105f).coerceIn(20.dp, 72.dp) else 35.dp

            HomeBackdrop(Modifier.matchParentSize())
            if (wide) {
                Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (short) 5.dp else 8.dp)) {
                    ReferenceHeader(
                        state, compact, Modifier.fillMaxWidth().height(headerHeight),
                        onNotifications = onNotifications,
                        onAccount = { onTab("ACCOUNT") }, onParental = onParental
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val controlsHeight = if (short) 42.dp else if (compact) 48.dp else 58.dp
                        val adSide = (maxHeight - controlsHeight - gap).coerceAtLeast(1.dp).coerceAtMost(maxWidth * .43f)
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (showLive) ReferenceTile("مباشر", Icons.Rounded.LiveTv, Modifier.weight(.30f).fillMaxHeight().focusRequester(firstFocus).then(if (complete) Modifier.focusProperties { right = movieFocus } else Modifier),
                                    iconSize = if (short) 82.dp else if (compact) 105.dp else 145.dp, labelSize = if (compact) 20 else 27, onClick = { onTab("LIVE") })
                                if (showMiddle) Column(Modifier.weight(.70f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                                    if (showTop) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                        if (showMovies) ReferenceTile("أفلام", Icons.Rounded.Movie, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive) firstFocus else movieFocus).then(if (complete) Modifier.focusProperties { left = firstFocus; right = seriesFocus; down = favoriteFocus } else Modifier), if (short) 54.dp else if (compact) 70.dp else 100.dp, if (compact) 15 else 22) { onTab("MOVIES") }
                                        if (showSeries) ReferenceTile("مسلسلات", Icons.Rounded.Tv, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive && !showMovies) firstFocus else seriesFocus).then(if (complete) Modifier.focusProperties { left = movieFocus; down = if (showPlatforms) latestFocus else favoriteFocus } else Modifier), if (short) 54.dp else if (compact) 70.dp else 100.dp, if (compact) 15 else 22) { onTab("SERIES") }
                                    }
                                    if (showBottom) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                        if (showRequests) ReferenceTile("طلبات المحتوى", Icons.Rounded.PostAdd, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive && !showMovies && !showSeries) firstFocus else favoriteFocus).then(if (complete) Modifier.focusProperties { left = firstFocus; if (showPlatforms) right = latestFocus; up = movieFocus } else Modifier), if (short) 54.dp else if (compact) 70.dp else 100.dp, if (compact) 15 else 22) { onTab("REQUESTS") }
                                        if (showPlatforms) ReferenceTile("المنصات", Icons.Rounded.Apps, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive && !showTop && !showRequests) firstFocus else latestFocus).then(if (complete) Modifier.focusProperties { left = favoriteFocus; up = seriesFocus } else Modifier), if (short) 54.dp else if (compact) 70.dp else 100.dp, if (compact) 15 else 22) { onTab("PLATFORMS") }
                                    }
                                }
                                ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.size(adSide))
                            }
                            Row(Modifier.fillMaxWidth().height(controlsHeight), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("استكمال المشاهدة", Icons.Rounded.PlayArrow, Modifier.weight(1f).fillMaxHeight().then(if (!hasMainTiles) Modifier.focusRequester(firstFocus) else Modifier), if (compact) 25.dp else 38.dp, if (compact) 11 else 16, control = true) { showResume = true }
                                ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), if (compact) 25.dp else 38.dp, if (compact) 11 else 16, control = true) { onTab("SETTINGS") }
                                ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), if (compact) 25.dp else 38.dp, if (compact) 11 else 16, control = true) { confirmation = HomeConfirmationAction.RESTART }
                                ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), if (compact) 25.dp else 38.dp, if (compact) 11 else 16, control = true) { confirmation = HomeConfirmationAction.LOGOUT }
                            }
                        }
                    }
                    ReferenceFooter(Modifier.fillMaxWidth().height(footerHeight))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = pad, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReferenceHeader(state, true, Modifier.fillMaxWidth().height(headerHeight), onNotifications, { onTab("ACCOUNT") }, onParental, portrait = true)
                    if (showLive) ReferenceTile("مباشر", Icons.Rounded.LiveTv, Modifier.fillMaxWidth().height(138.dp).focusRequester(firstFocus), 75.dp, 22) { onTab("LIVE") }
                    if (showMovies || showSeries) Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showMovies) ReferenceTile("أفلام", Icons.Rounded.Movie, Modifier.weight(1f).fillMaxHeight().then(if (!showLive) Modifier.focusRequester(firstFocus) else Modifier), 36.dp, 16) { onTab("MOVIES") }
                        if (showSeries) ReferenceTile("مسلسلات", Icons.Rounded.Tv, Modifier.weight(1f).fillMaxHeight().then(if (!showLive && !showMovies) Modifier.focusRequester(firstFocus) else Modifier), 36.dp, 16) { onTab("SERIES") }
                    }
                    if (showBottom) Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showRequests) ReferenceTile("طلبات المحتوى", Icons.Rounded.PostAdd, Modifier.weight(1f).fillMaxHeight().then(if (!showLive && !showMovies && !showSeries) Modifier.focusRequester(firstFocus) else Modifier), 36.dp, 16) { onTab("REQUESTS") }
                        if (showPlatforms) ReferenceTile("المنصات", Icons.Rounded.Apps, Modifier.weight(1f).fillMaxHeight().then(if (!showLive && !showTop && !showRequests) Modifier.focusRequester(firstFocus) else Modifier), 36.dp, 14) { onTab("PLATFORMS") }
                    }
                    ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.fillMaxWidth().aspectRatio(1f))
                    Row(Modifier.fillMaxWidth().height(62.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("استكمال المشاهدة", Icons.Rounded.PlayArrow, Modifier.weight(1f).fillMaxHeight().then(if (!hasMainTiles) Modifier.focusRequester(firstFocus) else Modifier), 28.dp, 13, control = true) { showResume = true }
                        ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), 28.dp, 13, control = true) { onTab("SETTINGS") }
                    }
                    Row(Modifier.fillMaxWidth().height(62.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), 28.dp, 13, control = true) { confirmation = HomeConfirmationAction.RESTART }
                        ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), 28.dp, 13, control = true) { confirmation = HomeConfirmationAction.LOGOUT }
                    }
                    ReferenceFooter(Modifier.fillMaxWidth().height(footerHeight))
                }
            }
        }
    }

    if (showResume) ResumeDialog(unfinished, { showResume = false }) { item -> showResume = false; onResume(item) }

    confirmation?.let { action ->
        PremiumHomeConfirmation(
            action = action,
            onDismiss = { confirmation = null },
            onConfirm = {
                confirmation = null
                if (action == HomeConfirmationAction.RESTART) onRestart() else onLogout()
            }
        )
    }
}

@Composable
private fun HomeBackdrop(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.wajed_premium_home_backdrop), null,
        modifier, contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
}

@Composable
private fun ReferenceHeader(
    state: GoldenUiState,
    compact: Boolean,
    modifier: Modifier,
    onNotifications: () -> Unit,
    onAccount: () -> Unit,
    onParental: (() -> Unit)?,
    portrait: Boolean = false
) {
    val headerActionSize = if (portrait) 36.dp else if (compact) 42.dp else 46.dp
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        WajedBrandLockup(
            compact = compact || portrait,
            wordmarkWidth = if (portrait) 120.dp else (maxHeight * 1.52f).coerceAtMost(if (compact) 136.dp else 166.dp),
            modifier = Modifier.align(if (portrait) Alignment.TopCenter else Alignment.Center)
                .padding(top = if (portrait) 49.dp else 0.dp)
        )
        Row(Modifier.align(if (portrait) Alignment.TopStart else Alignment.CenterStart).padding(top = if (portrait) 1.dp else 0.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (portrait) 3.dp else 7.dp)) {
            HeaderAction(Icons.Rounded.NotificationsNone, "الإشعارات", headerActionSize, onNotifications)
            if (onParental != null) HeaderAction(Icons.Rounded.Lock, "الرقابة الأبوية", headerActionSize, onParental)
        }
        val expiry = state.subscriptionExpiryDate.trim().takeUnless { it.isBlank() || it.equals("null", true) || it == "0" } ?: "غير متاح"
        val expiryModifier = if (portrait) Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            else Modifier.align(Alignment.CenterEnd).widthIn(max = if (compact) 175.dp else 280.dp)
        var focused by remember { mutableStateOf(false) }
        TextButton(onClick = onAccount,
            modifier = expiryModifier.onFocusChanged { focused = it.isFocused }
                .border(if (focused) 2.dp else 0.dp, if (focused) WajedInk.focus else Color.Transparent, RoundedCornerShape(9.dp)),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = WajedInk.amber, modifier = Modifier.size(if (compact) 15.dp else 19.dp))
                    Text("ينتهي الاشتراك", modifier = Modifier.weight(1f, fill = false), color = HomeMuted, fontSize = if (compact) 11.sp else 13.sp, maxLines = if (portrait) 1 else 2, overflow = TextOverflow.Ellipsis)
                    Text(expiry, color = WajedInk.amber, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    IconButton(onClick = onClick, modifier = modifier.size(size).onFocusChanged { focused = it.isFocused }
        .border(if (focused) 2.dp else 1.dp, wajedDepthRim(focused), CircleShape)
        .background(wajedDepthFace(focused), CircleShape)) {
        WajedRaisedIcon(icon, size * .75f, focused, description = label, plate = false)
    }
}

@Composable
private fun ReferenceTile(
    label: String, icon: ImageVector?, modifier: Modifier,
    iconSize: Dp, labelSize: Int, control: Boolean = false, onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val radius = if (control) 14.dp else 20.dp
    val live = icon == Icons.Rounded.LiveTv
    val art = when (icon) {
        Icons.Rounded.LiveTv -> R.drawable.wajed_premium_live_icon
        Icons.Rounded.Movie -> R.drawable.wajed_home_movies
        Icons.Rounded.Tv -> R.drawable.wajed_home_series
        Icons.Rounded.PostAdd -> R.drawable.wajed_home_requests
        Icons.Rounded.Apps -> R.drawable.wajed_home_platforms
        Icons.Rounded.PlayArrow -> R.drawable.wajed_home_resume
        Icons.Rounded.Settings -> R.drawable.wajed_home_settings
        Icons.Rounded.Refresh -> R.drawable.wajed_home_restart
        Icons.Rounded.Logout -> R.drawable.wajed_home_logout
        else -> null
    }
    val shape = RoundedCornerShape(radius)
    Card(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused }
            .premiumNeon(focused, shape).wajedLift(focused, shape, compactMotion = control),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, premiumRim(focused))
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(premiumGlass(focused)), contentAlignment = Alignment.Center) {
            if (control) {
                val size = iconSize.coerceAtMost(maxHeight * .68f).coerceAtMost(maxWidth * .28f)
                Row(Modifier.fillMaxSize().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    if (art != null) Image(painterResource(art), null, Modifier.size(size), contentScale = ContentScale.Fit)
                    Spacer(Modifier.width(4.dp))
                    Text(label, color = WajedInk.text, fontSize = labelSize.sp, lineHeight = (labelSize + 3).sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } else {
                val available = (maxHeight - (labelSize + 18).dp).coerceAtLeast(10.dp)
                val width = (iconSize * if (icon == Icons.Rounded.Apps) 1.45f else 1.15f).coerceAtMost(maxWidth * if (live) .72f else .64f)
                val height = (iconSize * if (live || icon == Icons.Rounded.Apps) 1.02f else .90f).coerceAtMost(available).coerceAtMost(maxHeight * if (live || icon == Icons.Rounded.Apps) .60f else .56f)
                Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (art != null) Image(painterResource(art), null, Modifier.width(width).height(height), contentScale = ContentScale.Fit)
                    Spacer(Modifier.height(if (live) 10.dp else 5.dp))
                    Text(label, color = WajedInk.text, fontSize = labelSize.sp, lineHeight = (labelSize + 5).sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class HomeAdFrame(val ad: GoldenAd, val drawable: Drawable, val aspect: Float)

private fun Modifier.softAdEdges(vertical: Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val extent = if (vertical) size.height else size.width
        val fade = (6.dp.toPx() / extent.coerceAtLeast(1f)).coerceIn(.015f, .065f)
        val brush = if (vertical) Brush.verticalGradient(
            0f to Color.Transparent, fade to Color.Black, (1f - fade) to Color.Black, 1f to Color.Transparent
        ) else Brush.horizontalGradient(
            0f to Color.Transparent, fade to Color.Black, (1f - fade) to Color.Black, 1f to Color.Transparent
        )
        drawRect(brush = brush, blendMode = BlendMode.DstIn)
    }

@Composable
private fun ReferenceAd(ads: List<GoldenAd>, index: Int, onFocus: (Boolean) -> Unit, modifier: Modifier) {
    val ad = ads.getOrNull(index)
    val context = LocalContext.current
    var displayed by remember { mutableStateOf<HomeAdFrame?>(null) }
    var focused by remember { mutableStateOf(false) }
    // Do not remove the current banner until the next one has actually loaded.
    LaunchedEffect(ad, context) {
        if (ad == null) {
            displayed = null
        } else if (displayed?.ad != ad) {
            try {
                val result = context.imageLoader.execute(ImageRequest.Builder(context)
                    .data(ad.imageUrl).size(840).build())
                if (result is SuccessResult) {
                    val art = result.drawable
                    val aspect = if (art.intrinsicWidth > 0 && art.intrinsicHeight > 0)
                        art.intrinsicWidth.toFloat() / art.intrinsicHeight else 1f
                    displayed = HomeAdFrame(ad, art, aspect)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the last successfully displayed banner. */ }
        }
    }
    val activeIndex = ads.indexOfFirst { it.imageUrl == displayed?.ad?.imageUrl }
    val shape = RoundedCornerShape(16.dp)
    Card(
        onClick = {
            val url = displayed?.ad?.targetUrl.orEmpty()
            if (url.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show() }
        },
        enabled = displayed?.ad?.targetUrl?.isNotBlank() == true,
        modifier = modifier.onFocusChanged { focused = it.isFocused; onFocus(focused) }
            .wajedLift(focused, shape, compactMotion = true),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = WajedInk.panel, disabledContainerColor = WajedInk.panel),
        border = BorderStroke(if (focused) 3.dp else 1.dp, wajedDepthRim(focused))
    ) {
        Box(Modifier.fillMaxSize().wajedBevel(16.dp, focused), contentAlignment = Alignment.Center) {
            Crossfade(targetState = displayed, modifier = Modifier.fillMaxSize(),
                animationSpec = tween(380), label = "ad-banner") { frame ->
                if (frame == null) {
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Image(painterResource(R.drawable.wajed_premium_home_banner), null,
                            Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
                        WajedBrandLockup(compact = true, wordmarkWidth = (maxHeight * .70f).coerceIn(64.dp, 150.dp),
                            modifier = Modifier.padding(top = maxHeight * .14f))
                    }
                } else {
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val ratio = frame.aspect.coerceIn(.05f, 20f)
                        val fittedWidth = minOf(maxWidth, maxHeight * ratio)
                        val fittedHeight = minOf(maxHeight, maxWidth / ratio)
                        val needsBackdrop = ratio !in .98f..1.02f
                        if (needsBackdrop) {
                            AsyncImage(model = frame.drawable, contentDescription = null,
                                modifier = Modifier.matchParentSize().blur(24.dp), contentScale = ContentScale.Crop, alpha = .70f)
                            Box(Modifier.matchParentSize().background(Color(0x6511071B)))
                        }
                        AsyncImage(model = frame.drawable, contentDescription = frame.ad.title.ifBlank { "إعلان" },
                            modifier = Modifier.size(fittedWidth, fittedHeight).then(
                                if (needsBackdrop) Modifier.softAdEdges(vertical = ratio > 1f) else Modifier),
                            contentScale = ContentScale.Fit)
                    }
                }
            }
            if (displayed != null) Text("إعلان", color = HomeText, fontWeight = FontWeight.Medium, fontSize = 9.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xBB150B21)).border(1.dp, WajedInk.line, RoundedCornerShape(12.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
            if (ads.size > 1 && activeIndex >= 0) Row(Modifier.align(Alignment.BottomCenter).padding(7.dp)
                .background(Color(0xB4150B21), RoundedCornerShape(20.dp)).padding(horizontal = 7.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ads.forEachIndexed { i, _ -> Box(Modifier.width(if (i == activeIndex) 13.dp else 5.dp).height(5.dp)
                    .clip(CircleShape).background(if (i == activeIndex) WajedInk.amber else Color(0x99FFFFFF))) }
            }
        }
    }
}

@Composable
private fun ReferenceFooter(modifier: Modifier) {
    Box(modifier) {
        Text("v${BuildConfig.VERSION_NAME.substringBefore('-')}", color = HomeText, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterEnd).background(wajedDepthFace(), RoundedCornerShape(16.dp)).border(1.dp, wajedDepthRim(), RoundedCornerShape(16.dp)).padding(horizontal = 11.dp, vertical = 2.dp))
    }
}

internal enum class HomeConfirmationAction { EXIT, LOGOUT, RESTART }

/** Focus defaults to Cancel, not the destructive action. */
@Composable
internal fun PremiumHomeConfirmation(action: HomeConfirmationAction, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val title = when (action) {
        HomeConfirmationAction.EXIT -> "الخروج من التطبيق"
        HomeConfirmationAction.LOGOUT -> "تسجيل الخروج"
        HomeConfirmationAction.RESTART -> "إعادة التشغيل"
    }
    val message = when (action) {
        HomeConfirmationAction.EXIT -> "هل تريد الخروج من التطبيق؟ ستظل حساباتك وبيانات اشتراكك محفوظة."
        HomeConfirmationAction.LOGOUT -> "هل تريد تسجيل الخروج من اشتراكك الحالي؟"
        HomeConfirmationAction.RESTART -> "سيتم تحديث القنوات والأفلام والمسلسلات من مصدر اشتراكك الحالي دون تسجيل الخروج."
    }
    val cancelFocus = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            WajedInitialFocus(cancelFocus, tv)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                val compact = maxWidth < 720.dp
                val shape = RoundedCornerShape(24.dp)
                Column(Modifier.widthIn(max = if (compact) 440.dp else 510.dp).fillMaxWidth()
                    .shadow(8.dp, shape, clip = false, ambientColor = WajedInk.magenta, spotColor = WajedInk.magenta)
                    .clip(shape).background(Brush.radialGradient(listOf(Color(0xFF3C1747), Color(0xFF1B0929))))
                    .border(2.dp, Brush.linearGradient(listOf(WajedInk.magenta, WajedInk.violet, WajedInk.magenta)), shape)
                    .verticalScroll(rememberScrollState()).padding(if (compact) 16.dp else 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
                    Box(Modifier.size(if (compact) 55.dp else 70.dp)
                        .border(2.dp, WajedInk.amber, CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0x594E2938), Color.Transparent)), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(if (action == HomeConfirmationAction.RESTART) Icons.Rounded.Refresh else Icons.Rounded.Logout, null,
                            Modifier.size(if (compact) 30.dp else 39.dp), tint = WajedInk.violet)
                    }
                    Text(title,
                        color = WajedInk.text, fontSize = if (compact) 24.sp else 29.sp, fontWeight = FontWeight.Bold)
                    Text(message,
                        textAlign = TextAlign.Center, color = WajedInk.muted, fontSize = if (compact) 14.sp else 17.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        PremiumConfirmButton(if (action == HomeConfirmationAction.EXIT) "البقاء في التطبيق" else "إلغاء", false, Modifier.weight(1f).focusRequester(cancelFocus), onDismiss)
                        PremiumConfirmButton(if (action == HomeConfirmationAction.EXIT) "خروج" else title, true,
                            Modifier.weight(1f), onConfirm)
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumConfirmButton(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box(modifier.height(43.dp).onFocusChanged { focused = it.isFocused }.premiumNeon(focused, shape)
        .clip(shape).background(if (primary) Brush.horizontalGradient(listOf(WajedInk.actionViolet, WajedInk.actionMagenta))
        else premiumGlass(focused)).border(if (focused) 2.dp else 1.dp,
            if (focused) WajedInk.focus else WajedInk.line, shape)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WajedInk.text,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
private fun ResumeDialog(entries: List<WatchHistoryEntry>, onDismiss: () -> Unit, onResume: (MediaItem) -> Unit) {
    val first = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            WajedInitialFocus(first, tv)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                val compact = maxWidth < 680.dp
                val cardWidth = if (compact) 132.dp else 168.dp
                val posterHeight = (maxHeight * .34f).coerceIn(76.dp, if (compact) 125.dp else 180.dp)
                val shape = RoundedCornerShape(22.dp)
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF32183F), Color(0xFF170D22))))
                    .border(1.5.dp, Brush.linearGradient(listOf(WajedInk.violet, WajedInk.amber, WajedInk.magenta)), shape)
                    .padding(if (compact) 12.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(painterResource(R.drawable.wajed_home_resume), null, Modifier.size(if (compact) 32.dp else 42.dp), contentScale = ContentScale.Fit)
                        Text("استكمال المشاهدة", color = WajedInk.text, fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 19.sp else 24.sp, modifier = Modifier.weight(1f))
                        HeaderAction(Icons.Rounded.Close, "إغلاق", if (compact) 34.dp else 40.dp,
                            modifier = if (entries.isEmpty()) Modifier.focusRequester(first) else Modifier,
                            onClick = onDismiss)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, WajedInk.violet, Color.Transparent))))
                    if (entries.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            Text("لا توجد مشاهدة غير مكتملة", color = WajedInk.muted)
                        }
                    } else {
                        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 3.dp)) {
                            items(entries, key = { "${it.item.sourceKey}:${it.item.kind}:${it.item.id}" }) { entry ->
                                var focused by remember { mutableStateOf(false) }
                                val progress = (entry.positionMs.toDouble() / entry.durationMs.coerceAtLeast(1L)).coerceIn(0.0, 1.0).toFloat()
                                val tileShape = RoundedCornerShape(12.dp)
                                Card(onClick = { onResume(entry.item) }, modifier = Modifier.width(cardWidth)
                                    .then(if (entry == entries.first()) Modifier.focusRequester(first) else Modifier)
                                    .onFocusChanged { focused = it.isFocused },
                                    shape = tileShape,
                                    colors = CardDefaults.cardColors(containerColor = if (focused) Color(0xFF3D254B) else Color(0xFF24172F)),
                                    border = BorderStroke(if (focused) 3.dp else 1.dp, if (focused) WajedInk.amber else Color(0xFF6D447C))) {
                                    Box(Modifier.fillMaxWidth().height(posterHeight).background(Color(0xFF21172B)), contentAlignment = Alignment.Center) {
                                        Icon(if (entry.item.kind == MediaKind.MOVIE) Icons.Rounded.Movie else Icons.Rounded.Tv,
                                            null, tint = WajedInk.muted, modifier = Modifier.size(30.dp))
                                        if (entry.item.posterUrl.isNotBlank()) AsyncImage(entry.item.posterUrl, null,
                                            Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(50.dp)
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD10091A)))))
                                        Box(Modifier.align(Alignment.Center).size(42.dp).background(Color(0xBD150C20), CircleShape)
                                            .border(1.5.dp, WajedInk.amber, CircleShape), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = WajedInk.amber, modifier = Modifier.size(27.dp))
                                        }
                                    }
                                    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(entry.item.title, color = WajedInk.text, fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.height(32.dp))
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFF503B5B))) {
                                                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(WajedInk.amber, CircleShape))
                                            }
                                        }
                                        Text("تمت مشاهدة ${(progress * 100).toInt()}%", color = WajedInk.muted, fontSize = 10.sp, maxLines = 1)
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
