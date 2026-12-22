package com.goldeniptv.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.ContentRequestSearch
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val RequestWhite = Color(0xFFF9F5FC)
private val RequestMuted = Color(0xFFC5B7D2)
private val RequestGreen = Color(0xFF9CF4AB)
private val RequestAmber = Color(0xFFFFCF67)
private val RequestStroke = Color(0xFF41324E)
private val RequestPanel = Color(0xFF17101F)
private val RequestShape = RoundedCornerShape(20.dp)
private val RequestControlShape = RoundedCornerShape(12.dp)

private data class RequestSearchOutcome(
    val title: String, val kind: MediaKind, val catalogue: List<MediaItem>,
    val complete: Boolean, val matches: List<MediaItem>
)

@Composable
internal fun ContentRequestsScreen(
    catalogue: List<MediaItem>, visible: List<MediaItem>, complete: Boolean, authorized: Boolean,
    onOpen: (MediaItem) -> Unit, onBack: () -> Unit, onFavorites: () -> Unit,
    onRefreshCatalogue: () -> Unit = {}, refreshing: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val latestCatalogue by rememberUpdatedState(catalogue)
    val latestComplete by rememberUpdatedState(complete)
    val latestAuthorized by rememberUpdatedState(authorized)
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(MediaKind.MOVIE) }
    var outcome by remember { mutableStateOf<RequestSearchOutcome?>(null) }
    var image by remember(name, kind) { mutableStateOf<Uri?>(null) }
    var searching by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<PanelMessages.ContentRequest>>(emptyList()) }
    var historyError by remember { mutableStateOf(false) }
    var historyLoading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var historyTab by remember { mutableStateOf(false) }
    var historyFilter by remember { mutableStateOf("all") }
    val filteredHistory = remember(history, historyFilter) { history.filter {
        when (historyFilter) {
            "open" -> it.status != "fulfilled" && it.status != "rejected"
            "fulfilled" -> it.status == "fulfilled"
            else -> true
        }
    } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { image = uri; message = "" }
    }
    LaunchedEffect(authorized, reload) {
        if (!authorized) {
            history = emptyList(); historyError = false; historyLoading = false
            return@LaunchedEffect
        }
        historyLoading = true
        while (true) {
            try {
                history = PanelMessages.contentRequests(context)
                historyError = false
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { historyError = true }
            finally { historyLoading = false }
            delay(30_000)
        }
    }

    val matches = outcome?.takeIf {
        it.title == name && it.kind == kind && it.catalogue === catalogue && it.complete == complete
    }?.matches
    val visibleMatches = remember(matches, visible) {
        if (matches.isNullOrEmpty()) emptyList() else {
            val allowed = visible.toHashSet()
            matches.filter { it in allowed }.take(50)
        }
    }
    // Match the administrator's actual title, never a similar title. The visible
    // catalogue respects hidden categories and parental restrictions.
    var historyMatches by remember(visible, history) { mutableStateOf<Map<Int, List<MediaItem>>>(emptyMap()) }
    LaunchedEffect(visible, history) {
        if (history.isNotEmpty()) historyMatches = withContext(Dispatchers.Default) {
            val pending = history.groupBy { (if (it.type == "series") MediaKind.SERIES else MediaKind.MOVIE) to
                ContentRequestSearch.titleKey(it.addedTitle.ifBlank { it.title }) }
            val scanContext = kotlinx.coroutines.currentCoroutineContext()
            val found = mutableMapOf<Int, MutableList<MediaItem>>()
            for (item in visible) {
                scanContext.ensureActive()
                pending[item.kind to ContentRequestSearch.titleKey(item.title)]?.forEach { entry ->
                    found.getOrPut(entry.id) { mutableListOf() }.add(item)
                }
            }
            found.mapValues { (id, matches) ->
                val category = history.firstOrNull { it.id == id }?.addedCategory.orEmpty()
                matches.filter { ContentRequestSearch.titleKey(it.category) == ContentRequestSearch.titleKey(category) }
                    .ifEmpty { matches }.toList()
            }
        }
    }
    val possible = complete && catalogue.isNotEmpty()
    val canSearch = ContentRequestSearch.validTitle(name) && !searching && !sending && catalogue.isNotEmpty()
    val searchAction: () -> Unit = {
        if (canSearch) {
            keyboard?.hide()
            searching = true; message = ""; confirmation = ""
            val title = name
            val type = kind
            scope.launch {
                try {
                    val found = withContext(Dispatchers.Default) { ContentRequestSearch.find(catalogue, title, type) }
                    outcome = RequestSearchOutcome(title, type, catalogue, complete, found)
                }
                finally { searching = false }
            }
        }
    }
    val sendAction: () -> Unit = send@{
        val selectedImage = image ?: return@send
        if (sending || !possible || !authorized || matches == null || matches.isNotEmpty()) return@send
        val title = name
        val type = kind
        sending = true; message = ""
        scope.launch {
            try {
                val current = latestCatalogue
                val check = withContext(Dispatchers.Default) { ContentRequestSearch.find(current, title, type) }
                if (check.isNotEmpty()) { outcome = RequestSearchOutcome(title, type, current, latestComplete, check); return@launch }
                if (current !== latestCatalogue || !latestComplete || !latestAuthorized) {
                    message = "تغيرت المكتبة أو حالة الاشتراك. أعد البحث أولاً."
                    return@launch
                }
                if (PanelMessages.requestContent(context, title, if (type == MediaKind.MOVIE) "movie" else "series", selectedImage)) {
                    name = ""; image = null; confirmation = "تم تسجيل طلبك بنجاح"; reload++; historyTab = true
                } else message = "تعذر إرسال الطلب."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                message = when (e.message) {
                    "image_too_large" -> "الصورة أكبر من 3 ميجابايت."
                    "invalid_image" -> "اختر صورة JPG أو PNG أو WEBP."
                    else -> "تعذر إرسال الطلب؛ حاول مرة أخرى."
                }
            } finally { sending = false }
        }
    }
    val pickAction: () -> Unit = {
        try { picker.launch("image/*") }
        catch (_: Exception) { message = "لا يوجد منتقي صور على هذا الجهاز." }
    }
    val historyAction: (PanelMessages.ContentRequest) -> Unit = {
        if (!sending && !searching) {
            kind = if (it.type == "series") MediaKind.SERIES else MediaKind.MOVIE
            name = it.addedTitle.ifBlank { it.title }; message = ""; historyTab = false
            if (catalogue.isNotEmpty()) {
                val title = it.addedTitle.ifBlank { it.title }
                val type = kind
                searching = true
                scope.launch {
                    try {
                        val found = withContext(Dispatchers.Default) { ContentRequestSearch.find(catalogue, title, type) }
                        outcome = RequestSearchOutcome(title, type, catalogue, complete, found)
                    } finally { searching = false }
                }
            }
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color(0xFF21112D), Color(0xFF100B18), Color(0xFF0B0810)))
            )
        ) {
            val wide = maxWidth >= 640.dp && maxWidth > maxHeight * 1.08f
            val short = maxHeight < 430.dp
            val gutter = if (short) 12.dp else 20.dp
            val space = if (short) 10.dp else 16.dp
            val backFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { runCatching { backFocus.requestFocus() } }
            Column(Modifier.fillMaxSize().padding(gutter), verticalArrangement = Arrangement.spacedBy(space)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    var focused by remember { mutableStateOf(false) }
                    OutlinedIconButton(
                        onClick = onBack, modifier = Modifier.size(if (short) 38.dp else 46.dp)
                            .focusRequester(backFocus).onFocusChanged { focused = it.isFocused },
                        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = RequestWhite),
                        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else RequestStroke)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(Modifier.weight(1f)) {
                        Text("طلبات المحتوى", color = RequestWhite, fontSize = if (short) 22.sp else 27.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1)
                        if (wide || !short) Text("ابحث عن عمل أو اطلب إضافته",
                            color = RequestMuted, fontSize = if (short) 12.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (wide) {
                        WajedBrandLockup(compact = true, wordmarkWidth = if (short) 88.dp else 115.dp, modifier = Modifier)
                    }
                }
                if (!wide) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RequestButton("طلب جديد", { historyTab = false }, Modifier.weight(1f), selected = !historyTab)
                        RequestButton("طلباتي", { historyTab = true; reload++ }, Modifier.weight(1f), selected = historyTab)
                        TextButton(onClick = onFavorites) { Text("المفضلة", color = RequestMuted, maxLines = 1) }
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(space)) {
                    if (wide || !historyTab) {
                        RequestSection(if (wide) Modifier.weight(1.65f).fillMaxHeight() else Modifier.fillMaxSize()) {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(if (short) 12.dp else 18.dp),
                                verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 12.dp)) {
                                item {
                                    RequestPanelHeading("طلب جديد", "اختر نوع المحتوى", Icons.Rounded.AddCircleOutline, short)
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        RequestTypeCard("فيلم", Icons.Rounded.Movie, kind == MediaKind.MOVIE, !searching && !sending,
                                            { kind = MediaKind.MOVIE; message = ""; confirmation = "" }, Modifier.weight(1f), short)
                                        RequestTypeCard("مسلسل", Icons.Rounded.Tv, kind == MediaKind.SERIES, !searching && !sending,
                                            { kind = MediaKind.SERIES; message = ""; confirmation = "" }, Modifier.weight(1f), short)
                                    }
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = name, onValueChange = { name = it.take(180); message = ""; confirmation = "" },
                                            modifier = Modifier.weight(1f), enabled = !searching && !sending,
                                            placeholder = { Text(if (kind == MediaKind.MOVIE) "اسم الفيلم بالكامل" else "اسم المسلسل بالكامل", color = RequestMuted, maxLines = 1) },
                                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = RequestMuted) },
                                            singleLine = true, shape = RequestControlShape,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(onSearch = { searchAction() }),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = RequestWhite, unfocusedTextColor = RequestWhite,
                                                focusedBorderColor = WajedInk.focus, unfocusedBorderColor = RequestStroke,
                                                disabledTextColor = RequestMuted, disabledBorderColor = RequestStroke,
                                                cursorColor = WajedInk.violet, focusedContainerColor = Color(0xFF1D1329),
                                                unfocusedContainerColor = Color(0xFF1D1329)
                                            )
                                        )
                                        RequestButton(if (searching) "جارٍ البحث" else "تحقق", searchAction, enabled = canSearch, icon = Icons.Rounded.Search)
                                    }
                                    if (!complete) Text("المكتبة غير مكتملة؛ حدّث القوائم قبل الإرسال.", color = RequestAmber, fontSize = 12.sp)
                                }
                                if (message.isNotBlank()) item { Text(message, color = RequestAmber, fontSize = 13.sp) }
                                if (!matches.isNullOrEmpty()) {
                                    item {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Icon(Icons.Rounded.CheckCircle, null, tint = RequestGreen, modifier = Modifier.size(20.dp))
                                            Text("المحتوى موجود بالفعل", color = RequestGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                        }
                                        if (visibleMatches.isEmpty()) Text("المحتوى غير متاح للعرض في إعدادات هذا الملف.", color = RequestMuted)
                                    }
                                    items(visibleMatches) { item -> RequestResultCard(item, { onOpen(item) }, short) }
                                } else if (matches != null) {
                                    item {
                                        Column(Modifier.fillMaxWidth().clip(RequestControlShape)
                                            .background(Color(0xFF22152F)).border(1.dp, RequestStroke, RequestControlShape).padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Rounded.SearchOff, null, tint = RequestAmber)
                                                Text("المحتوى غير موجود", color = RequestWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                            }
                                            if (!possible) Text("حدّث مكتبتك أولاً لنتأكد من توفر المحتوى.", color = RequestMuted)
                                            else if (!authorized) Text("خدمة الطلبات غير مفعلة لهذا الجهاز.", color = RequestMuted)
                                            else {
                                                Text("أرفق صورة العمل لإرسال الطلب إلى الإدارة.", color = RequestMuted, fontSize = 13.sp)
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    if (image != null) AsyncImage(image, "الصورة المرفقة",
                                                        Modifier.size(72.dp, 76.dp).clip(RequestControlShape), contentScale = ContentScale.Crop)
                                                    Column(Modifier.weight(1f)) {
                                                        RequestButton(if (image == null) "إرفاق صورة" else "تغيير الصورة", pickAction,
                                                            Modifier.fillMaxWidth(), selected = false, enabled = !sending, icon = Icons.Rounded.AddPhotoAlternate)
                                                        Text("إلزامي · JPG / PNG / WEBP · 3 MB", color = RequestMuted, fontSize = 11.sp)
                                                    }
                                                }
                                                RequestButton(if (sending) "جارٍ الإرسال..." else "إرسال الطلب", sendAction, Modifier.fillMaxWidth(),
                                                    enabled = image != null && !sending, icon = Icons.Rounded.Send)
                                            }
                                        }
                                    }
                                } else {
                                    item {
                                        Row(Modifier.fillMaxWidth().clip(RequestControlShape).background(Color(0xFF110D19))
                                            .border(1.dp, RequestStroke, RequestControlShape).padding(if (short) 12.dp else 18.dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Box(Modifier.size(if (short) 44.dp else 58.dp).background(Color(0xFF2B1B39), RoundedCornerShape(14.dp)),
                                                contentAlignment = Alignment.Center) {
                                                if (searching) CircularProgressIndicator(Modifier.size(25.dp), color = RequestAmber, strokeWidth = 2.dp)
                                                else Icon(Icons.Rounded.Search, null, tint = RequestAmber, modifier = Modifier.size(26.dp))
                                            }
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(if (searching) "جارٍ فحص المكتبة..." else "التحقق من توفر المحتوى",
                                                    color = RequestWhite, fontSize = if (short) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
                                                Text("إذا كان العمل متاحًا يمكنك تشغيله، وإلا يمكنك إرفاق صورة وإرسال الطلب.", color = RequestMuted, fontSize = if (short) 11.sp else 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (wide || historyTab) {
                        RequestSection(if (wide) Modifier.weight(1f).fillMaxHeight() else Modifier.fillMaxSize()) {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(if (short) 10.dp else 16.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                item {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) {
                                            RequestPanelHeading("طلباتي", "متابعة حالة الطلب", Icons.Rounded.History, short)
                                        }
                                        var focused by remember { mutableStateOf(false) }
                                        IconButton(onClick = { reload++ }, enabled = authorized, modifier = Modifier.size(36.dp)
                                            .onFocusChanged { focused = it.isFocused }.border(if (focused) 2.dp else 0.dp,
                                                if (focused) WajedInk.focus else Color.Transparent, RequestControlShape)) {
                                            Icon(Icons.Rounded.Refresh, "تحديث الطلبات", tint = RequestMuted)
                                        }
                                    }
                                    if (confirmation.isNotBlank()) Text(confirmation, color = RequestGreen, fontSize = 13.sp)
                                    when {
                                        !authorized -> Text("الخدمة غير مفعلة", color = RequestMuted)
                                        historyLoading && history.isEmpty() -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = WajedInk.violet)
                                        historyError -> Text("تعذر تحديث الطلبات.", color = RequestAmber)
                                        history.isEmpty() -> Column(Modifier.fillMaxWidth().clip(RequestControlShape)
                                            .background(Color(0xFF110D19)).border(1.dp, RequestStroke, RequestControlShape)
                                            .padding(if (short) 14.dp else 22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.Inbox, null, tint = RequestAmber, modifier = Modifier.size(if (short) 30.dp else 42.dp))
                                            Text("لا توجد طلبات بعد", color = RequestWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            Text("هنا ستظهر حالة طلباتك بعد إرسالها.", color = RequestMuted, fontSize = 12.sp,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                        }
                                    }
                                }
                                if (history.isNotEmpty()) item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf("all" to "الكل", "open" to "الجارية", "fulfilled" to "المضافة").forEach { (id, label) ->
                                            RequestFilterChip(label, historyFilter == id, { historyFilter = id }, Modifier.weight(1f))
                                        }
                                    }
                                    if (filteredHistory.isEmpty()) Text("لا توجد طلبات في هذه الحالة", color = RequestMuted, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp))
                                }
                                items(filteredHistory, key = { it.id }) { entry ->
                                    val candidates = historyMatches[entry.id].orEmpty()
                                    RequestHistoryCard(entry, candidates, onOpen = {
                                        when {
                                            candidates.size == 1 -> onOpen(candidates.single())
                                            candidates.isNotEmpty() -> historyAction(entry)
                                            else -> onRefreshCatalogue()
                                        }
                                    }, enabled = !searching && !sending && !refreshing, refreshing = refreshing)
                                }
                                if (wide) item {
                                    RequestButton("المفضلة", onFavorites, Modifier.fillMaxWidth(), selected = false, icon = Icons.Rounded.FavoriteBorder)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestPanelHeading(title: String, subtitle: String, icon: ImageVector, short: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(if (short) 35.dp else 45.dp).background(Color(0xFF39263D), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = RequestAmber, modifier = Modifier.size(if (short) 21.dp else 25.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = RequestWhite, fontSize = if (short) 17.sp else 21.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = RequestMuted, fontSize = if (short) 10.sp else 12.sp)
        }
    }
}

@Composable
private fun RequestFilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick = onClick, modifier = modifier.onFocusChanged { focused = it.isFocused },
        color = if (selected) Color(0xFF483235) else Color(0xFF21182D),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) WajedInk.focus else if (selected) RequestAmber else RequestStroke)) {
        Box(Modifier.padding(horizontal = 3.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 11.sp, color = if (selected) RequestAmber else RequestMuted, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun RequestSection(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(RequestShape).background(
        Brush.verticalGradient(listOf(Color(0xFF241832), RequestPanel, Color(0xFF130E1B)))
    ).border(1.dp, RequestStroke, RequestShape)) {
        content()
    }
}

/** All actions have a high contrast keyboard/DPAD focus outline. */
@Composable
private fun RequestButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    selected: Boolean = true, enabled: Boolean = true, icon: ImageVector? = null) {
    var focused by remember { mutableStateOf(false) }
    val fill = if (!enabled) listOf(Color(0xFF32283E), Color(0xFF32283E))
        else if (selected) listOf(Color(0xFFFFDA82), Color(0xFFE6A844))
        else listOf(Color(0xFF2B1939), Color(0xFF23132D))
    Button(onClick = onClick, enabled = enabled, modifier = modifier
        .clip(RequestControlShape).background(Brush.verticalGradient(fill))
        .onFocusChanged { focused = it.isFocused },
        shape = RequestControlShape,
        border = BorderStroke(if (focused) 2.dp else 1.dp, when {
            focused -> WajedInk.focus
            enabled && selected -> RequestAmber
            else -> RequestStroke
        }),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent, contentColor = if (selected) Color(0xFF241329) else RequestWhite,
            disabledContainerColor = Color.Transparent, disabledContentColor = Color(0xFFA69AB0)),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RequestTypeCard(label: String, icon: ImageVector, selected: Boolean, enabled: Boolean,
    onClick: () -> Unit, modifier: Modifier, short: Boolean) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.height(if (short) 50.dp else 68.dp)
        .onFocusChanged { focused = it.isFocused },
        shape = RequestControlShape, color = Color.Transparent,
        border = BorderStroke(if (focused || selected) 2.dp else 1.dp, when {
            focused -> WajedInk.focus
            selected -> RequestAmber
            else -> RequestStroke
        })
    ) {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            if (selected) listOf(Color(0xFF4A2D35), Color(0xFF33203C))
            else listOf(Color(0xFF1C1527), Color(0xFF261A34))
        )), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = if (selected) RequestAmber else RequestMuted, modifier = Modifier.size(if (short) 25.dp else 33.dp))
                Text(label, color = RequestWhite, fontSize = if (short) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = RequestAmber, modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(16.dp))
        }
    }
}

@Composable
private fun RequestResultCard(item: MediaItem, onOpen: () -> Unit, short: Boolean) {
    val artwork = item.posterUrl.ifBlank { item.logoUrl }
    Box(Modifier.fillMaxWidth().heightIn(min = if (short) 105.dp else 150.dp).clip(RequestShape)
        .background(Color(0xFF20112E)).border(1.dp, RequestStroke, RequestShape)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(if (short) 100.dp else 148.dp).height(if (short) 123.dp else 170.dp)
                .background(Color(0xFF332341)), contentAlignment = Alignment.Center) {
                Icon(if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
                    null, tint = RequestMuted, modifier = Modifier.size(38.dp))
                if (artwork.isNotBlank()) AsyncImage(artwork, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.title, color = RequestWhite, fontSize = if (short) 17.sp else 23.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(requestLocation(item.kind, item.category), color = RequestMuted, fontSize = 12.sp, maxLines = 2)
                RequestButton(if (item.kind == MediaKind.SERIES) "فتح الحلقات" else "تشغيل الآن", onOpen, icon = Icons.Rounded.PlayArrow)
            }
        }
    }
}

internal fun requestLocation(kind: MediaKind, category: String): String =
    (if (kind == MediaKind.SERIES) "المسلسلات" else "الأفلام") +
        if (category.isBlank()) "" else "  ←  $category"

@Composable
internal fun RequestArtwork(id: Int, fetchUploaded: Boolean, fallback: String?, kind: MediaKind, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bytes by produceState<ByteArray?>(null, id, fetchUploaded) {
        value = null
        if (fetchUploaded && id > 0) {
            try { value = PanelMessages.requestImage(context, id) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the actual catalogue artwork or the media icon. */ }
        }
    }
    Box(modifier.background(Color(0xFF3A244A)), contentAlignment = Alignment.Center) {
        Icon(if (kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie,
            null, tint = RequestMuted, modifier = Modifier.size(30.dp))
        val artwork: Any? = bytes ?: fallback?.takeIf { it.isNotBlank() }
        if (artwork != null) AsyncImage(artwork, "صورة المحتوى", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun RequestHistoryCard(entry: PanelMessages.ContentRequest, candidates: List<MediaItem>,
                               onOpen: () -> Unit, enabled: Boolean, refreshing: Boolean) {
    val (status, tint, icon) = when (entry.status) {
        "fulfilled" -> Triple("تمت الإضافة", RequestGreen, Icons.Rounded.CheckCircle)
        "reviewing" -> Triple("قيد التجهيز", RequestAmber, Icons.Rounded.Schedule)
        "rejected" -> Triple("تعذر التوفير", Color(0xFFFFA3AD), Icons.Rounded.Close)
        else -> Triple("قيد المراجعة", RequestAmber, Icons.Rounded.Schedule)
    }
    val kind = if (entry.type == "series") MediaKind.SERIES else MediaKind.MOVIE
    val media = candidates.firstOrNull()
    Column(Modifier.fillMaxWidth().clip(RequestControlShape).background(
        Brush.verticalGradient(listOf(Color(0xFF35214A), Color(0xFF21152E))))
        .border(1.dp, RequestStroke, RequestControlShape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            RequestArtwork(entry.id, entry.hasImage, media?.let { it.posterUrl.ifBlank { it.logoUrl } }, kind,
                Modifier.size(76.dp, 104.dp).clip(RoundedCornerShape(9.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.addedTitle.ifBlank { entry.title }, color = RequestWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp, softWrap = true)
                Row(Modifier.clip(RoundedCornerShape(20.dp)).background(tint.copy(alpha = .14f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
                    Text(status, color = tint, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (entry.status == "fulfilled") Text(requestLocation(kind, media?.category ?: entry.addedCategory),
                    color = RequestMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                else Text(entry.created.take(10), color = RequestMuted, fontSize = 11.sp, maxLines = 1)
            }
        }
        if (entry.message.isNotBlank() && entry.message != "null" && entry.status != "fulfilled") Text(entry.message, color = RequestMuted, fontSize = 12.sp)
        if (entry.status == "fulfilled") RequestButton(when {
            refreshing -> "جارٍ التحديث..."
            candidates.isEmpty() -> "تحديث المكتبة"
            candidates.size > 1 -> "اختيار المحتوى"
            kind == MediaKind.SERIES -> "فتح الحلقات"
            else -> "تشغيل الآن"
        }, onOpen, Modifier.fillMaxWidth(), enabled = enabled, selected = candidates.isNotEmpty(),
            icon = if (candidates.isEmpty()) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow)
    }
}
