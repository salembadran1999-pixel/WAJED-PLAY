package com.goldeniptv.player.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.goldeniptv.player.R
import com.goldeniptv.player.notifications.PanelNotice
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.ContentRequestSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.delay

/** Same inbox/popup data; large, aspect-preserving artwork with a TV-accessible image viewer. */
@Composable
internal fun WajedNoticeDialog(
    notices: List<PanelNotice>, error: Boolean, onDismiss: () -> Unit, onLink: (PanelNotice) -> Unit,
    catalogue: List<MediaItem> = emptyList(), refreshing: Boolean = false,
    onRefresh: () -> Unit = {}, onPlay: (MediaItem) -> Unit = {},
    onWatchNotice: (MediaItem, PanelNotice) -> Unit = { item, _ -> onPlay(item) }
) {
    var index by remember(notices.map { it.id }) { mutableIntStateOf(0) }
    val notice = notices.getOrNull(index)
    var expanded by remember(notice?.id) { mutableStateOf(false) }
    val initialFocus = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    val context = LocalContext.current
    fun close() { if (expanded) expanded = false else onDismiss() }
    LaunchedEffect(tv, expanded, notice?.id) {
        if (tv) { delay(90); runCatching { initialFocus.requestFocus() } }
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                val wide = maxWidth > maxHeight
                val hasImage = !notice?.image.orEmpty().isBlank()
                if (notice != null && (notice.requestId > 0 || (notice.contentType in setOf("series","movie","episode") && notice.contentName.isNotBlank()))) {
                    ContentNoticePanel(notice, catalogue, refreshing,
                        Modifier.width(minOf(maxWidth * .94f, 760.dp)).heightIn(max = maxHeight * .91f),
                        wide, maxHeight < 430.dp, onRefresh, { item -> onWatchNotice(item, notice) }, ::close, index, notices.size,
                        onPrevious = { if (index > 0) index-- }, onNext = { if (index < notices.lastIndex) index++ },
                        initialFocus = initialFocus)
                } else if (expanded && notice != null) {
                    NoticeImageViewer(notice.image, initialFocus, onClose = { expanded = false })
                } else {
                    val shape = RoundedCornerShape(16.dp)
                    val panelWidth = if (hasImage && wide) minOf(maxWidth * .66f, 760.dp) else minOf(maxWidth * .92f, 540.dp)
                    val panelHeight = if (hasImage && wide) (maxHeight * .62f).coerceAtLeast(minOf(210.dp, maxHeight * .85f)) else if (hasImage) maxHeight * .78f else minOf(maxHeight * .62f, 320.dp)
                    Column(Modifier.width(panelWidth).height(panelHeight).clip(shape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF281639), Color(0xFF140C22))))
                        .border(1.dp, Brush.horizontalGradient(listOf(WajedInk.violet, WajedInk.magenta, WajedInk.amber)), shape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.NotificationsNone, null, tint = WajedInk.amber, modifier = Modifier.size(22.dp))
                            Text(stringResource(R.string.notifications_title), color = Color.White,
                                fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = ::close, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
                            }
                        }
                        if (notice == null) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Text(if (error) "تعذر الاتصال بالإشعارات. حاول مرة أخرى." else stringResource(R.string.notifications_empty),
                                    color = Color.White, textAlign = TextAlign.Center)
                            }
                        } else if (hasImage) {
                            val hasText = notice.title.isNotBlank() || notice.body.isNotBlank() || notice.link.isNotBlank()
                            if (wide && hasText) {
                                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    NoticeMessage(notice, Modifier.weight(.42f).fillMaxHeight())
                                    NoticePhoto(notice.image, Modifier.weight(.58f).fillMaxHeight(), onExpand = { expanded = true })
                                }
                            } else {
                                NoticePhoto(notice.image, Modifier.fillMaxWidth().weight(1f), onExpand = { expanded = true })
                                if (hasText) NoticeMessage(notice, Modifier.fillMaxWidth()
                                    .heightIn(max = panelHeight * .24f))
                            }
                        } else {
                            NoticeMessage(notice, Modifier.fillMaxWidth().weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (notice != null && notice.link.isNotBlank()) {
                                val host = Uri.parse(notice.link).host.orEmpty().lowercase(java.util.Locale.ROOT)
                                val whatsapp = host == "wa.me" || host == "whatsapp.com" || host.endsWith(".whatsapp.com")
                                val label = notice.button.takeUnless { it.isBlank() || it == "فتح الرابط" }
                                    ?: if (whatsapp) "تواصل معنا" else "زيارة الموقع"
                                NoticeControl(label, Modifier.weight(1f), primary = true, contact = whatsapp, onClick = {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(notice.link))
                                    if (intent.data?.scheme == "https") {
                                        if (runCatching { context.startActivity(intent) }.isFailure) {
                                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("WAJED PLAY", notice.link))
                                            android.widget.Toast.makeText(context, "لا يوجد تطبيق لفتح الرابط. تم نسخ الرابط.", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                })
                            } else Spacer(Modifier.weight(1f))
                            if (hasImage) NoticeControl("عرض الصورة", onClick = { expanded = true })
                            NoticeControl(stringResource(R.string.confirm), Modifier.focusRequester(initialFocus), primary = true, onClick = onDismiss)
                        }
                        if (notices.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            NoticeControl("السابق", enabled = index > 0, onClick = { index-- })
                            Text("${index + 1} / ${notices.size}", color = WajedInk.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp))
                            NoticeControl("التالي", enabled = index < notices.lastIndex, onClick = { index++ })
                        }
                    }
                }
            }
        }
    }
}

/** Content confirmations use a dedicated cinematic panel and resolve the real
 * current-profile media before offering playback; no untrusted URL is played. */
@Composable
private fun ContentNoticePanel(
    notice: PanelNotice, catalogue: List<MediaItem>, refreshing: Boolean, modifier: Modifier,
    wide: Boolean, compact: Boolean, onRefresh: () -> Unit, onPlay: (MediaItem) -> Unit, onClose: () -> Unit,
    index: Int, count: Int, onPrevious: () -> Unit, onNext: () -> Unit, initialFocus: FocusRequester
) {
    val kind = if (notice.contentType in setOf("series","episode")) MediaKind.SERIES else MediaKind.MOVIE
    val title = notice.contentName.ifBlank { notice.title }
    val contentAlert = notice.requestId == 0 && notice.contentName.isNotBlank()
    val matches by produceState<List<MediaItem>>(emptyList(), notice.id, catalogue, title) {
        value = emptyList()
        if ((notice.requestFulfilled || contentAlert) && notice.contentName.isNotBlank()) value = withContext(Dispatchers.Default) {
            val result = ContentRequestSearch.find(catalogue, title, kind)
            if (notice.categoryName.isBlank()) result else result.filter {
                ContentRequestSearch.titleKey(it.category) == ContentRequestSearch.titleKey(notice.categoryName)
            }.ifEmpty { result }
        }
    }
    val artwork = notice.image.ifBlank { matches.firstOrNull()?.let { it.posterUrl.ifBlank { it.logoUrl } }.orEmpty() }
    val success = notice.requestFulfilled || contentAlert
    val statusColor = if (success) Color(0xFF9BF3AC) else Color(0xFFFFCF67)
    val shape = RoundedCornerShape(21.dp)
    Column(modifier.clip(shape).background(
        Brush.verticalGradient(listOf(Color(0xFF38214D), Color(0xFF1D102B), Color(0xFF100A18))))
        .border(1.dp, Brush.horizontalGradient(listOf(Color(0xFF975CB5),Color(0xFFDE74E8))), shape)
        .padding(if (compact) 10.dp else if (wide) 15.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(statusColor.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
                Icon(if (success) Icons.Rounded.CheckCircle else Icons.Rounded.Info, null, tint = statusColor, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(if(contentAlert) "محتوى جديد" else if (success) "تمت إضافة طلبك" else "تحديث طلبك", color = statusColor, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("WAJED PLAY", color = WajedInk.muted, fontSize = 11.sp)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White) }
        }
        val body: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, color = Color.White, fontSize = if (compact) 20.sp else if (wide) 25.sp else 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (contentAlert) Text(notice.body, color = Color.White, fontSize = 13.sp)
                if (success) {
                    val category = matches.singleOrNull()?.category ?: notice.categoryName
                    Text(if (matches.isEmpty()) "القسم المبلغ عنه" else "مكان المحتوى", color = WajedInk.muted, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF352244)).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie, null, tint = WajedInk.violet, modifier = Modifier.size(19.dp))
                        Text(requestLocation(kind, category), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                    }
                    if (matches.isEmpty()) Text("لم يظهر في مكتبتك الحالية بعد. حدّث القوائم للتحقق.", color = WajedInk.muted, fontSize = 12.sp)
                } else Text(notice.body, color = Color.White, fontSize = 14.sp)
            }
        }
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                RequestArtwork(notice.requestId, true, artwork, kind,
                    Modifier.width(if (compact) 90.dp else 112.dp).height(if (compact) 108.dp else 146.dp).clip(RoundedCornerShape(12.dp)))
                Box(Modifier.weight(1f)) { body() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                RequestArtwork(notice.requestId, true, artwork, kind, Modifier.size(86.dp, 114.dp).clip(RoundedCornerShape(10.dp)))
                Box(Modifier.weight(1f)) { body() }
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (success && matches.size > 1) {
                matches.take(12).forEach { item ->
                    NoticeControl(requestLocation(item.kind, item.category), Modifier.fillMaxWidth(), primary = true, onClick = { onPlay(item) })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (success && matches.size == 1) {
                NoticeControl(if (notice.contentType == "episode") "شاهد الآن" else if (kind == MediaKind.SERIES) "فتح الحلقات" else "شاهد الآن",
                    Modifier.weight(1f).focusRequester(initialFocus), primary = true, onClick = { onPlay(matches.single()) })
                NoticeControl("إغلاق", onClick = onClose)
            } else if (success && matches.isEmpty()) {
                NoticeControl(if (refreshing) "جارٍ تحديث المكتبة" else "تحديث المكتبة", Modifier.weight(1f).focusRequester(initialFocus),
                    enabled = !refreshing, primary = true, onClick = onRefresh)
                NoticeControl("إغلاق", onClick = onClose)
            } else NoticeControl("إغلاق", Modifier.weight(1f).focusRequester(initialFocus), primary = true, onClick = onClose)
        }
        if (count > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            NoticeControl("السابق", enabled = index > 0, onClick = onPrevious)
            Text("${index+1} / $count", Modifier.padding(horizontal = 8.dp), color = WajedInk.muted, fontSize = 11.sp)
            NoticeControl("التالي", enabled = index < count-1, onClick = onNext)
        }
    }
}

@Composable
private fun NoticeMessage(notice: PanelNotice, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (notice.title.isNotBlank()) Text(notice.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (notice.body.isNotBlank()) Text(notice.body, color = Color(0xFFE7DCEA), fontSize = 12.sp, lineHeight = 16.sp)

    }
}

@Composable
private fun NoticeControl(label: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    primary: Boolean = false, contact: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(modifier.heightIn(min = 34.dp).onFocusChanged { focused = it.isFocused }.clip(shape)
        .background(when {
            contact && focused -> Color(0xFF197345)
            contact -> Color(0xFF145338)
            focused -> Color(0xFF593370)
            primary -> Color(0xFF9428BC)
            else -> Color(0xFF23182E)
        }).border(if (focused) 2.dp else 1.dp,
            if (focused || primary) WajedInk.amber else Color(0xFF5B4269), shape)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (contact) Icon(Icons.Rounded.Chat, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(label, color = if (enabled) Color.White else WajedInk.muted, fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

/** Frame follows the decoded aspect ratio, not a fixed card rectangle. The image is never cropped. */
@Composable
private fun NoticePhoto(url: String, modifier: Modifier, onExpand: (() -> Unit)? = null,
    zoom: Float = 1f, pan: Offset = Offset.Zero, onTransform: ((Float, Offset) -> Unit)? = null,
    onPanClamped: ((Offset) -> Unit)? = null) {
    val context = LocalContext.current
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url).size(1920, 1920).crossfade(false).build()
    }
    var ratio by remember(url) { mutableStateOf(16f / 9f) }
    var loaded by remember(url) { mutableStateOf(false) }
    var error by remember(url) { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val transform = rememberTransformableState { scale, offset, _ -> onTransform?.invoke(scale, offset) }
    BoxWithConstraints(modifier.clipToBounds()
        .then(if (onTransform != null) Modifier.transformable(transform) else Modifier),
        contentAlignment = Alignment.Center) {
        val safeRatio = ratio.coerceIn(.02f, 50f)
        val photoWidth = minOf(maxWidth, maxHeight * safeRatio)
        val photoHeight = photoWidth / safeRatio
        val density = LocalDensity.current
        val boundX = with(density) { ((photoWidth * zoom - maxWidth).toPx() / 2f).coerceAtLeast(0f) }
        val boundY = with(density) { ((photoHeight * zoom - maxHeight).toPx() / 2f).coerceAtLeast(0f) }
        val clampedPan = Offset(pan.x.coerceIn(-boundX, boundX), pan.y.coerceIn(-boundY, boundY))
        LaunchedEffect(clampedPan, pan) {
            if (clampedPan != pan) onPanClamped?.invoke(clampedPan)
        }
        val frame = RoundedCornerShape(5.dp)
        Box(Modifier.size(photoWidth, photoHeight)
            .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = clampedPan.x; translationY = clampedPan.y }
            .onFocusChanged { focused = it.isFocused }
            .clip(frame).background(Color(0xFF100B1C))
            .border(if (focused) 3.dp else 1.dp, Brush.linearGradient(listOf(WajedInk.amber, WajedInk.magenta, WajedInk.violet)), frame)
            .then(if (onExpand != null) Modifier.clickable(onClickLabel = "تكبير الصورة", onClick = onExpand) else Modifier)
            .padding(2.dp), contentAlignment = Alignment.Center) {
            AsyncImage(model = request, contentDescription = "صورة الإشعار", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onLoading = { loaded = false; error = false },
                onSuccess = { result ->
                    val d = result.result.drawable
                    if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) ratio = d.intrinsicWidth.toFloat() / d.intrinsicHeight
                    loaded = true; error = false
                },
                onError = { loaded = false; error = true })
            if (error) Text("تعذر تحميل الصورة", color = Color.White, fontSize = 13.sp)
            else if (!loaded) CircularProgressIndicator(color = WajedInk.amber, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
private fun NoticeImageViewer(url: String, initialFocus: FocusRequester, onClose: () -> Unit) {
    var zoom by remember(url) { mutableFloatStateOf(1f) }
    var pan by remember(url) { mutableStateOf(Offset.Zero) }
    fun setZoom(next: Float) { zoom = next.coerceIn(1f, 4f); if (zoom == 1f) pan = Offset.Zero }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0D0914)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            NoticeControl("رجوع", Modifier.focusRequester(initialFocus), primary = true, onClick = onClose)
            Spacer(Modifier.weight(1f))
            NoticeControl("−", enabled = zoom > 1f, onClick = { setZoom(zoom - .5f) })
            NoticeControl("${(zoom * 100).toInt()}%", onClick = { setZoom(1f) })
            NoticeControl("+", enabled = zoom < 4f, onClick = { setZoom(zoom + .5f) })
        }
        NoticePhoto(url, Modifier.fillMaxWidth().weight(1f), zoom = zoom, pan = pan,
            onTransform = { scale, delta -> setZoom(zoom * scale); if (zoom > 1f) pan += delta },
            onPanClamped = { pan = it })
        if (zoom > 1f) {
            val step = with(LocalDensity.current) { 100.dp.toPx() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                NoticeControl("↑", onClick = { pan -= Offset(0f, step) })
                NoticeControl("↓", onClick = { pan += Offset(0f, step) })
                NoticeControl("→", onClick = { pan += Offset(step, 0f) })
                NoticeControl("←", onClick = { pan -= Offset(step, 0f) })
            }
        }
    }
}
