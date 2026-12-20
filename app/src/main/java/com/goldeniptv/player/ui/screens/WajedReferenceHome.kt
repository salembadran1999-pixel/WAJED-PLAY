package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.goldeniptv.player.ui.viewmodel.GoldenUiState
import kotlinx.coroutines.delay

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
    onTab: (String) -> Unit,
    onSelect: (MediaItem) -> Unit,
    onLogout: () -> Unit,
    onRestart: () -> Unit,
    onNotifications: () -> Unit,
    onParental: (() -> Unit)?
) {
    var searchOpen by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<String?>(null) }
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
            delay(15 * 60 * 1000L)
        }
    }
    LaunchedEffect(ads, adIndex, adFocused) {
        if (ads.size > 1 && !adFocused) {
            delay((ads.getOrNull(adIndex)?.durationSeconds ?: 5) * 1000L)
            adIndex = (adIndex + 1) % ads.size
        }
    }
    WajedInitialFocus(firstFocus, tv)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxSize().background(WajedInk.canvas)) {
            val wide = maxWidth >= 590.dp && maxWidth > maxHeight * 1.16f
            val compact = maxHeight < 480.dp || maxWidth < 840.dp
            val short = wide && maxHeight < 365.dp
            val gap = if (short) 6.dp else if (compact) 9.dp else 14.dp
            val pad = if (wide) (maxWidth * .026f).coerceIn(12.dp, 38.dp) else 14.dp
            val headerHeight = if (wide) (maxHeight * .23f).coerceIn(72.dp, 116.dp) else 132.dp
            val footerHeight = if (wide) (maxHeight * .075f).coerceIn(23.dp, 34.dp) else 35.dp

            HomeBackdrop(Modifier.matchParentSize())
            if (wide) {
                Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = 3.dp)) {
                    ReferenceHeader(
                        state, compact, Modifier.fillMaxWidth().height(headerHeight),
                        onSearch = { searchOpen = true }, onNotifications = onNotifications,
                        onAccount = { onTab("ACCOUNT") }, onParental = onParental
                    )
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        ReferenceTile("مباشر", Icons.Rounded.LiveTv, Modifier.weight(.22f).fillMaxHeight().focusRequester(firstFocus).focusProperties { right = movieFocus },
                            iconSize = if (compact) 69.dp else 96.dp, labelSize = if (compact) 21 else 30, onClick = { onTab("LIVE") })
                        Column(Modifier.weight(.36f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("أفلام", Icons.Rounded.Movie, Modifier.weight(1f).fillMaxHeight().focusRequester(movieFocus).focusProperties { left = firstFocus; right = seriesFocus; down = favoriteFocus }, if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("MOVIES") }
                                ReferenceTile("مسلسلات", Icons.Rounded.Tv, Modifier.weight(1f).fillMaxHeight().focusRequester(seriesFocus).focusProperties { left = movieFocus; down = latestFocus }, if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("SERIES") }
                            }
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("المفضلة", Icons.Rounded.FavoriteBorder, Modifier.weight(1f).fillMaxHeight().focusRequester(favoriteFocus).focusProperties { left = firstFocus; right = latestFocus; up = movieFocus }, if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 15 else 22) { onTab("FAVORITES") }
                                ReferenceTile("أحدث الإضافات", null, Modifier.weight(1f).fillMaxHeight().focusRequester(latestFocus).focusProperties { left = favoriteFocus; up = seriesFocus }, if (short) 32.dp else if (compact) 45.dp else 65.dp, if (compact) 14 else 20) { onTab("LATEST") }
                            }
                        }
                        Column(Modifier.weight(.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                            ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.weight(.70f).fillMaxWidth())
                            Row(Modifier.weight(.30f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { onTab("SETTINGS") }
                                ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { confirmation = "restart" }
                                ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), if (short) 17.dp else if (compact) 21.dp else 31.dp, if (compact) 10 else 14, control = true) { confirmation = "logout" }
                            }
                        }
                    }
                    ReferenceFooter(Modifier.fillMaxWidth().height(footerHeight))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = pad, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReferenceHeader(state, true, Modifier.fillMaxWidth().height(headerHeight), { searchOpen = true }, onNotifications, { onTab("ACCOUNT") }, onParental, portrait = true)
                    ReferenceTile("مباشر", Icons.Rounded.LiveTv, Modifier.fillMaxWidth().height(138.dp).focusRequester(firstFocus), 52.dp, 22) { onTab("LIVE") }
                    Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("أفلام", Icons.Rounded.Movie, Modifier.weight(1f).fillMaxHeight(), 36.dp, 16) { onTab("MOVIES") }
                        ReferenceTile("مسلسلات", Icons.Rounded.Tv, Modifier.weight(1f).fillMaxHeight(), 36.dp, 16) { onTab("SERIES") }
                    }
                    Row(Modifier.fillMaxWidth().height(105.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("المفضلة", Icons.Rounded.FavoriteBorder, Modifier.weight(1f).fillMaxHeight(), 36.dp, 16) { onTab("FAVORITES") }
                        ReferenceTile("أحدث الإضافات", null, Modifier.weight(1f).fillMaxHeight(), 36.dp, 14) { onTab("LATEST") }
                    }
                    ReferenceAd(ads, adIndex, { adFocused = it }, Modifier.fillMaxWidth().aspectRatio(2.15f))
                    Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReferenceTile("الإعدادات", Icons.Rounded.Settings, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { onTab("SETTINGS") }
                        ReferenceTile("إعادة التشغيل", Icons.Rounded.Refresh, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { confirmation = "restart" }
                        ReferenceTile("تسجيل الخروج", Icons.Rounded.Logout, Modifier.weight(1f).fillMaxHeight(), 24.dp, 12, control = true) { confirmation = "logout" }
                    }
                    ReferenceFooter(Modifier.fillMaxWidth().height(footerHeight))
                }
            }
        }
    }

    if (searchOpen) ReferenceSearch(items, { searchOpen = false }) { searchOpen = false; onSelect(it) }
    confirmation?.let { action ->
        val restarting = action == "restart"
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(if (restarting) "إعادة التشغيل" else "تسجيل الخروج") },
            text = { Text(if (restarting) "سيتم إعادة تحميل اشتراكك الحالي والتحقق من بياناته." else "هل تريد تسجيل الخروج من اشتراكك الحالي؟") },
            confirmButton = { TextButton(onClick = {
                confirmation = null
                if (restarting) onRestart() else onLogout()
            }) { Text("تأكيد") } },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun HomeBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(wajedStageBrush())
        drawRect(Brush.radialGradient(
            colors = listOf(WajedInk.violet.copy(alpha = .075f), Color.Transparent),
            center = Offset(size.width * .50f, 0f), radius = size.maxDimension * .52f
        ))
    }
}

@Composable
private fun ReferenceHeader(
    state: GoldenUiState,
    compact: Boolean,
    modifier: Modifier,
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onAccount: () -> Unit,
    onParental: (() -> Unit)?,
    portrait: Boolean = false
) {
    val logoSize = if (compact) 46.dp else 66.dp
    val headerActionSize = if (portrait) 36.dp else if (compact) 42.dp else 46.dp
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(Modifier.align(if (portrait) Alignment.TopCenter else Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(logoSize).padding(3.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.wajed_brand_mark), "WAJED PLAY", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("WAJED", color = HomeText, fontSize = if (compact) 16.sp else 24.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                Text("PLAY", color = WajedInk.amber, fontSize = if (compact) 16.sp else 24.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
            }
        }
        Row(Modifier.align(Alignment.TopStart).padding(top = if (portrait) 1.dp else 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (portrait) 3.dp else 7.dp)) {
            HeaderAction(Icons.Rounded.NotificationsNone, "الإشعارات", headerActionSize, onNotifications)
            HeaderAction(Icons.Rounded.Search, "البحث", headerActionSize, onSearch)
            if (onParental != null) HeaderAction(Icons.Rounded.Lock, "الرقابة الأبوية", headerActionSize, onParental)
        }
        val expiry = state.subscriptionExpiryDate.trim().takeUnless { it.isBlank() || it.equals("null", true) || it == "0" } ?: "غير متاح"
        val expiryModifier = if (portrait) Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            else Modifier.align(Alignment.TopEnd).widthIn(max = if (compact) 240.dp else 330.dp).padding(top = 9.dp)
        var focused by remember { mutableStateOf(false) }
        TextButton(onClick = onAccount,
            modifier = expiryModifier.onFocusChanged { focused = it.isFocused }
                .border(if (focused) 2.dp else 0.dp, if (focused) HomeText else Color.Transparent, RoundedCornerShape(9.dp)),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = HomeAccent, modifier = Modifier.size(if (compact) 15.dp else 19.dp))
                    Text("ينتهي الاشتراك", modifier = Modifier.weight(1f, fill = false), color = HomeMuted, fontSize = if (compact) 11.sp else 13.sp, maxLines = if (portrait) 1 else 2, overflow = TextOverflow.Ellipsis)
                    Text(expiry, color = HomeAccent, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val radius = if (control) 14.dp else 19.dp
    val live = icon == Icons.Rounded.LiveTv
    val accent = when {
        focused || live -> WajedInk.focus
        icon == Icons.Rounded.FavoriteBorder -> Color(0xFFF1AAC4)
        icon == Icons.Rounded.Tv -> Color(0xFFA6C9FF)
        icon == null -> Color(0xFF98D9CB)
        control -> WajedInk.muted
        else -> WajedInk.violet
    }
    val shape = RoundedCornerShape(radius)
    Card(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused }
            .wajedLift(focused, shape, compactMotion = control),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, wajedDepthRim(focused, selected = false))
    ) {
        Box(Modifier.fillMaxSize().background(wajedDepthFace(focused))
            .wajedBevel(radius, focused), contentAlignment = Alignment.Center) {
            if (live) {
                Canvas(Modifier.matchParentSize()) {
                    val origin = Offset(size.width * .12f, size.height * .92f)
                    drawRect(Brush.linearGradient(listOf(Color(0xFF554580), Color(0xFF2A264A))))
                    for (n in 1..3) drawCircle(
                        color = Color.White.copy(alpha = .069f), center = origin,
                        radius = size.minDimension * (.36f + n * .12f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            } else if (!control) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    listOf(accent.copy(alpha = .06f), Color.Transparent))))
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = if (control) 2.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(iconSize).then(
                    if (control) Modifier else Modifier.background(accent.copy(alpha = .115f),
                        RoundedCornerShape(iconSize * .32f))
                ), contentAlignment = Alignment.Center) {
                    Icon(icon ?: Icons.Rounded.NewReleases, null,
                        modifier = Modifier.size(iconSize * (if (control) .73f else .60f)), tint = accent)
                }
                Spacer(Modifier.height(if (control) 2.dp else 6.dp))
                Text(label, color = WajedInk.text, fontSize = labelSize.coerceAtLeast(11).sp,
                    lineHeight = (labelSize + if (control) 4 else 6).sp,
                    fontWeight = if (control) FontWeight.Medium else FontWeight.SemiBold,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ReferenceAd(ads: List<GoldenAd>, index: Int, onFocus: (Boolean) -> Unit, modifier: Modifier) {
    val ad = ads.getOrNull(index)
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(21.dp)
    Card(
        onClick = {
            val url = ad?.targetUrl.orEmpty()
            if (url.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(context, "تعذر فتح رابط الإعلان", Toast.LENGTH_SHORT).show() }
        },
        enabled = ad?.targetUrl?.isNotBlank() == true,
        modifier = modifier.onFocusChanged { focused = it.isFocused; onFocus(focused) }
            .wajedLift(focused, shape, compactMotion = true),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = WajedInk.panel, disabledContainerColor = WajedInk.panel),
        border = BorderStroke(if (focused) 3.dp else 1.dp, wajedDepthRim(focused))
    ) {
        Box(Modifier.fillMaxSize().wajedBevel(21.dp, focused), contentAlignment = Alignment.Center) {
            if (ad != null) {
                AsyncImage(model = ad.imageUrl, contentDescription = ad.title.ifBlank { "إعلان" },
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Image(painterResource(R.drawable.wajed_brand_mark), null, Modifier.size(42.dp), contentScale = ContentScale.Fit)
                    Text("WAJED PLAY", color = HomeText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
            if (ad != null) Text("إعلان", color = HomeText, fontWeight = FontWeight.Medium, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(20.dp))
                    .background(Color(0xD90D111D)).border(1.dp, WajedInk.line, RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
            if (ads.size > 1) Row(Modifier.align(Alignment.TopEnd).padding(7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

@Composable
private fun ReferenceSearch(items: List<MediaItem>, onDismiss: () -> Unit, onSelect: (MediaItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    val term = query.trim()
    // Reset results for each query; old background searches cannot publish into a newer query.
    var result by remember(items, term) { mutableStateOf<List<MediaItem>?>(null) }
    LaunchedEffect(items, term) {
        if (term.isBlank()) { result = emptyList(); return@LaunchedEffect }
        result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            items.asSequence()
                .filter { it.title.contains(term, true) || it.category.contains(term, true) }
                .take(100).toList()
        }
    }
    val found = result.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("البحث") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("ابحث عن قناة أو فيلم أو مسلسل") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) })
                if (term.isNotBlank() && result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (term.isNotBlank() && result?.isEmpty() == true) Text("لا توجد نتائج")
                if (found.isNotEmpty()) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 245.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(found, key = { "${it.sourceKey}:${it.kind}:${it.id}" }) { item ->
                        Card(onClick = { onSelect(item) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = HomePanel)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(item.title, color = WajedInk.text, fontSize = 15.sp, lineHeight = 20.sp)
                                Text(item.category, color = HomeMuted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}
