package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.content.Intent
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
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.shouldOfferResume
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.goldeniptv.player.ui.viewmodel.GoldenUiState
import kotlinx.coroutines.delay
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
    val complete = showLive && showMovies && showSeries
    WajedInitialFocus(firstFocus, tv)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(WajedInk.canvas)) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.16f
            val compact = maxHeight < 480.dp || maxWidth < 840.dp
            val short = wide && maxHeight < 365.dp
            val gap = if (short) 6.dp else if (compact) 9.dp else 14.dp
            val pad = if (wide) (maxWidth * .026f).coerceIn(12.dp, 38.dp) else 14.dp
            val headerHeight = if (wide) (maxHeight * .215f).coerceIn(58.dp, 138.dp) else 174.dp
            // Leave the bottom skyline visible, just as in the approved design.
            val footerHeight = if (wide) (maxHeight * .11f).coerceIn(22.dp, 85.dp) else 35.dp

            HomeBackdrop(Modifier.matchParentSize())
            if (wide) {
                Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (short) 5.dp else 8.dp)) {
                    ReferenceHeader(
                        state, compact, Modifier.fillMaxWidth().height(headerHeight),
                        onNotifications = onNotifications,
                        onAccount = { onTab("ACCOUNT") }, onParental = onParental
                    )
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        if (showLive) ReferenceTile("مباشر", Icons.Rounded.LiveTv, Modifier.weight(.22f).fillMaxHeight().focusRequester(firstFocus).then(if (complete) Modifier.focusProperties { right = movieFocus } else Modifier),
                            iconSize = if (short) 91.dp else if (compact) 116.dp else 160.dp, labelSize = if (compact) 21 else 30, onClick = { onTab("LIVE") })
                        Column(Modifier.weight(.36f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            if (showMovies || showSeries) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                if (showMovies) ReferenceTile("أفلام", Icons.Rounded.Movie, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive) firstFocus else movieFocus).then(if (complete) Modifier.focusProperties { left = firstFocus; right = seriesFocus; down = favoriteFocus } else Modifier), if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("MOVIES") }
                                if (showSeries) ReferenceTile("مسلسلات", Icons.Rounded.Tv, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive && !showMovies) firstFocus else seriesFocus).then(if (complete) Modifier.focusProperties { left = movieFocus; down = latestFocus } else Modifier), if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("SERIES") }
                            }
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("طلبات المحتوى", Icons.Rounded.PostAdd, Modifier.weight(1f).fillMaxHeight().focusRequester(if (!showLive && !showMovies && !showSeries) firstFocus else favoriteFocus).then(if (complete) Modifier.focusProperties { left = firstFocus; right = latestFocus; up = movieFocus } else Modifier), if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("REQUESTS") }
                                ReferenceTile("المنصات", Icons.Rounded.Apps, Modifier.weight(1f).fillMaxHeight().focusRequester(latestFocus).then(if (complete) Modifier.focusProperties { left = favoriteFocus; up = seriesFocus } else Modifier), if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 14 else 20) { onTab("PLATFORMS") }
                            }
                        }
                        Column(Modifier.weight(.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.weight(.70f).fillMaxWidth())
                            Row(Modifier.weight(.30f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { onTab("SETTINGS") }
                                ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { confirmation = HomeConfirmationAction.RESTART }
                                ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { confirmation = HomeConfirmationAction.LOGOUT }
                            }
                        }
                    }
                    if (unfinished.isNotEmpty()) ResumeStrip(unfinished, onResume, compact = true, modifier = Modifier.fillMaxWidth().height(if (short) 46.dp else 58.dp))
                    ReferenceFooter(Modifier.fillMaxWidth().height(if (unfinished.isNotEmpty()) minOf(footerHeight, 26.dp) else footerHeight))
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
                    Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("طلبات المحتوى", Icons.Rounded.PostAdd, Modifier.weight(1f).fillMaxHeight().then(if (!showLive && !showMovies && !showSeries) Modifier.focusRequester(firstFocus) else Modifier), 36.dp, 16) { onTab("REQUESTS") }
                        ReferenceTile("المنصات", Icons.Rounded.Apps, Modifier.weight(1f).fillMaxHeight(), 36.dp, 14) { onTab("PLATFORMS") }
                    }
                    if (unfinished.isNotEmpty()) ResumeStrip(unfinished, onResume, compact = false, modifier = Modifier.fillMaxWidth().height(76.dp))
                    ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.fillMaxWidth().aspectRatio(2.15f))
                    Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { onTab("SETTINGS") }
                        ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { confirmation = HomeConfirmationAction.RESTART }
                        ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { confirmation = HomeConfirmationAction.LOGOUT }
                    }
                    ReferenceFooter(Modifier.fillMaxWidth().height(footerHeight))
                }
            }
        }
    }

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
private fun HeaderAction(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    IconButton(onClick = onClick, modifier = Modifier.size(size).onFocusChanged { focused = it.isFocused }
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
    val accent = when {
        live -> WajedInk.focus
        icon == Icons.Rounded.PostAdd -> Color(0xFFFFA9C7)
        icon == Icons.Rounded.Apps -> WajedInk.amber
        icon == Icons.Rounded.Tv -> Color(0xFFA6D9FF)
        icon == null -> Color(0xFF9AEAD7)
        control -> WajedInk.text
        else -> WajedInk.violet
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
            // Fit artwork and reserve two lines of text even on short TV/phone windows.
            val availableIcon = (maxHeight - (labelSize * 2 + if (control) 12 else 23).dp).coerceAtLeast(10.dp)
            val fittedIcon = iconSize.coerceAtMost(availableIcon).coerceAtMost(maxWidth * .72f)
            val fittedPlatformsIcon = (fittedIcon * 1.28f).coerceAtMost(availableIcon).coerceAtMost(maxWidth * .72f)
            if (live) Box(Modifier.matchParentSize().background(Brush.linearGradient(
                listOf(Color(0x07FFB64A), Color(0x15FF26D7), Color(0x10150324)))))
            Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = if (control) 2.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (live) {
                    Image(painterResource(R.drawable.wajed_premium_live_icon), null,
                        Modifier.size(fittedIcon), contentScale = ContentScale.Fit)
                } else if (icon == Icons.Rounded.Apps) {
                    WajedPlatformsGlyph(Modifier.size(fittedPlatformsIcon))
                } else {
                    Box(Modifier.size(fittedIcon).background(Brush.radialGradient(listOf(
                        accent.copy(alpha = if (focused) .27f else .16f), Color.Transparent
                    )), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(icon ?: Icons.Rounded.NewReleases, null,
                            modifier = Modifier.size(fittedIcon * (if (control) .78f else .92f)),
                            tint = if (focused) Color.White else accent)
                    }
                }
                Spacer(Modifier.height(if (control) 2.dp else 7.dp))
                Text(label, color = WajedInk.text, fontSize = labelSize.coerceAtLeast(11).sp,
                    lineHeight = (labelSize + if (control) 4 else 6).sp,
                    fontWeight = if (control) FontWeight.Medium else FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ReferenceAd(ads: List<GoldenAd>, index: Int, onFocus: (Boolean) -> Unit, modifier: Modifier) {
    val ad = ads.getOrNull(index)
    var loaded by remember(ad?.imageUrl) { mutableStateOf(false) }
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Card(
        onClick = {
            val url = ad?.targetUrl.orEmpty()
            if (url.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show() }
        },
        enabled = loaded && ad?.targetUrl?.isNotBlank() == true,
        modifier = modifier.onFocusChanged { focused = it.isFocused; onFocus(focused) }
            .wajedLift(focused, shape, compactMotion = true),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = WajedInk.panel, disabledContainerColor = WajedInk.panel),
        border = BorderStroke(if (focused) 3.dp else 1.dp, wajedDepthRim(focused))
    ) {
        Box(Modifier.fillMaxSize().wajedBevel(16.dp, focused), contentAlignment = Alignment.Center) {
            if (!loaded) {
                Image(painterResource(R.drawable.wajed_premium_home_banner), null,
                    Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    WajedBrandLockup(compact = true, wordmarkWidth = (maxHeight * .70f).coerceIn(64.dp, 150.dp),
                        modifier = Modifier.padding(top = maxHeight * .14f))
                }
            }
            if (ad != null) {
                AsyncImage(model = ad.imageUrl, contentDescription = ad.title.ifBlank { "إعلان" },
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    onSuccess = { loaded = true }, onError = { loaded = false })
            }
            if (ad != null && loaded) Text("إعلان", color = HomeText, fontWeight = FontWeight.Medium, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(20.dp))
                    .background(Color(0xD90D111D)).border(1.dp, WajedInk.line, RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
            if (ads.size > 1 && loaded) Row(Modifier.align(Alignment.TopEnd).padding(7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ads.forEachIndexed { i, _ -> Box(Modifier.size(if (i == index) 7.dp else 5.dp).clip(CircleShape).background(if (i == index) HomeAccent else Color(0x99FFFFFF))) }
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
private fun ResumeStrip(entries: List<WatchHistoryEntry>, onResume: (MediaItem) -> Unit, compact: Boolean, modifier: Modifier) {
    Row(modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("استكمال المشاهدة", color = WajedInk.amber, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(if (compact) 86.dp else 92.dp))
        LazyRow(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entries, key = { "${it.item.sourceKey}:${it.item.kind}:${it.item.id}" }) { entry ->
                var focused by remember { mutableStateOf(false) }
                Card(onClick = { onResume(entry.item) }, modifier = Modifier.width(if (compact) 160.dp else 175.dp)
                    .fillMaxHeight().onFocusChanged { focused = it.isFocused },
                    border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) WajedInk.amber else Color(0xFF62406F)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xE520142A)), shape = RoundedCornerShape(8.dp)) {
                    Row(Modifier.fillMaxSize().padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = WajedInk.amber, modifier = Modifier.size(19.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.item.title, color = Color.White, fontSize = 11.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            LinearProgressIndicator(progress = { (entry.positionMs.toFloat() / entry.durationMs.coerceAtLeast(1L)).coerceIn(0f,1f) },
                                modifier = Modifier.fillMaxWidth().height(3.dp), color = WajedInk.amber, trackColor = Color(0xFF4A3A54))
                        }
                    }
                }
            }
        }
    }
}
