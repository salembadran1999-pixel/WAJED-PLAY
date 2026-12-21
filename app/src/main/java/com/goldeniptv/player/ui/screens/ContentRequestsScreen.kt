package com.goldeniptv.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.ContentRequestSearch
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ContentRequestsScreen(
    catalogue: List<MediaItem>, visible: List<MediaItem>, complete: Boolean, authorized: Boolean,
    onOpen: (MediaItem) -> Unit, onBack: () -> Unit, onFavorites: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(MediaKind.MOVIE) }
    // Invalidate a previous search if the title, type, or catalogue changes.
    var searched by remember(name, kind, catalogue, complete) { mutableStateOf<List<MediaItem>?>(null) }
    var image by remember(name, kind) { mutableStateOf<Uri?>(null) }
    var searching by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<PanelMessages.ContentRequest>>(emptyList()) }
    var historyError by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var historyTab by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) image = uri
    }
    LaunchedEffect(authorized, reload) {
        history = emptyList()
        if (authorized) while (true) {
            try { history = PanelMessages.contentRequests(context); historyError = false }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { historyError = true }
            delay(30_000)
        }
    }
    val matches = searched
    val visibleMatches = remember(matches, visible) {
        if (matches.isNullOrEmpty()) emptyList() else {
            val allowed = visible.toHashSet()
            matches.filter { it in allowed }.take(50)
        }
    }
    val queryValid = ContentRequestSearch.validTitle(name)
    val possible = complete && catalogue.isNotEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack) { Text("رجوع") }
                Column(Modifier.weight(1f)) {
                    Text("طلبات المحتوى", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("ابحث في مكتبتك أو اطلب إضافة عمل جديد", color = WajedInk.muted)
                }
                Icon(Icons.Rounded.PostAdd, contentDescription = null, tint = WajedInk.violet, modifier = Modifier.size(32.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !historyTab, onClick = { historyTab = false }, label = { Text("طلب جديد") })
                FilterChip(selected = historyTab, onClick = { historyTab = true; reload++ }, label = { Text("طلباتي") })
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onFavorites) { Text("المفضلة") }
            }
        }
        if (historyTab) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("متابعة الطلبات", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { reload++ }, enabled = authorized) { Text("تحديث") }
                }
                if (!authorized) Text("خدمة الطلبات غير مفعلة لهذا الجهاز.")
                else if (historyError) Text("تعذر جلب الطلبات؛ حاول التحديث.", color = MaterialTheme.colorScheme.error)
                else if (history.isEmpty()) Text("لا توجد طلبات مسجلة.")
            }
            items(history, key = { it.id }) { entry ->
                val status = when (entry.status) {
                    "fulfilled" -> "تمت الإضافة"
                    "reviewing" -> "قيد التجهيز"
                    "rejected" -> "تعذر توفير المحتوى"
                    else -> "بانتظار المراجعة"
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text("$status  •  #${entry.id}", color = if (entry.status == "fulfilled") Color(0xFF95DBCD) else WajedInk.amber)
                        Text(entry.created, color = WajedInk.muted, style = MaterialTheme.typography.bodySmall)
                        if (entry.message.isNotBlank() && entry.message != "null") Text(entry.message)
                        if (entry.status == "fulfilled") OutlinedButton(onClick = {
                            kind = if (entry.type == "series") MediaKind.SERIES else MediaKind.MOVIE
                            name = entry.title; historyTab = false; message = "ابحث في المكتبة المحدثة لتشغيل المحتوى."
                        }) { Text("البحث عن المحتوى") }
                    }
                }
            }
        } else {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WajedInk.panel)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("نوع المحتوى", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(kind == MediaKind.MOVIE, { kind = MediaKind.MOVIE; message = "" },
                                { Text("فيلم") }, enabled = !searching && !sending, leadingIcon = { Icon(Icons.Rounded.Movie, null) })
                            FilterChip(kind == MediaKind.SERIES, { kind = MediaKind.SERIES; message = "" },
                                { Text("مسلسل") }, enabled = !searching && !sending, leadingIcon = { Icon(Icons.Rounded.Tv, null) })
                        }
                        OutlinedTextField(name, { name = it.take(180); message = "" }, Modifier.fillMaxWidth(),
                            enabled = !searching && !sending, singleLine = true, label = { Text("اسم الفيلم أو المسلسل") })
                        Button(onClick = {
                            searching = true; message = ""
                            scope.launch {
                                try { searched = withContext(Dispatchers.Default) { ContentRequestSearch.find(catalogue, name, kind) } }
                                finally { searching = false }
                            }
                        }, enabled = queryValid && !searching && !sending && catalogue.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Search, null); Spacer(Modifier.width(8.dp)); Text(if (searching) "جارٍ البحث..." else "البحث في المكتبة")
                        }
                        if (!complete) Text("المكتبة غير مكتملة حالياً؛ حدّث القوائم قبل إرسال طلب.", color = WajedInk.amber)
                        if (message.isNotBlank()) Text(message, color = WajedInk.amber)
                    }
                }
            }
            if (!matches.isNullOrEmpty()) {
                item {
                    Text("المحتوى موجود بالفعل", color = Color(0xFF95DBCD), style = MaterialTheme.typography.titleMedium)
                    Text("لا حاجة لإرسال طلب. اختر العمل لتشغيله أو فتح حلقاته.")
                    if (visibleMatches.isEmpty()) Text("المحتوى موجود لكن غير متاح للعرض في إعدادات هذا الملف.")
                    if (visibleMatches.size == 50) Text("حسّن اسم البحث لعرض نتائج أكثر تحديداً.")
                }
                items(visibleMatches) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AsyncImage(model = item.posterUrl.ifBlank { item.logoUrl }, contentDescription = null,
                                contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp, 92.dp).clip(RoundedCornerShape(9.dp)))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.Bold)
                                Text(item.category, color = WajedInk.muted, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = { onOpen(item) }) { Text(if (item.kind == MediaKind.SERIES) "الحلقات" else "تشغيل") }
                        }
                    }
                }
            } else if (matches != null) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("لم نجد نتائج مطابقة", style = MaterialTheme.typography.titleMedium)
                            if (!possible) Text("لا يمكن التأكد من توفر هذا القسم. حدّث المكتبة وحاول مرة أخرى.")
                            else if (!authorized) Text("تحتاج إلى اشتراك متصل باللوحة وتفعيل خدمة الطلبات.")
                            else {
                                Text("أرفق صورة واضحة للعمل لإرسال طلبك إلى الإدارة.")
                                image?.let { AsyncImage(it, "الصورة المرفقة", Modifier.height(130.dp).fillMaxWidth(), contentScale = ContentScale.Fit) }
                                OutlinedButton(onClick = {
                                    try { picker.launch("image/*") }
                                    catch (_: Exception) { message = "لا يوجد منتقي صور على هذا الجهاز." }
                                }, enabled = !sending, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp))
                                    Text(if (image == null) "إرفاق صورة (إلزامي)" else "تغيير الصورة")
                                }
                                if (message.isNotBlank()) Text(message, color = WajedInk.amber)
                                Text("JPG / PNG / WEBP • حتى 3 MB", style = MaterialTheme.typography.bodySmall, color = WajedInk.muted)
                                Button(onClick = {
                                    val selectedImage = image ?: return@Button
                                    sending = true
                                    scope.launch {
                                        try {
                                            val check = withContext(Dispatchers.Default) { ContentRequestSearch.find(catalogue, name, kind) }
                                            if (check.isNotEmpty()) { searched = check; return@launch }
                                            if (PanelMessages.requestContent(context, name, if (kind == MediaKind.MOVIE) "movie" else "series", selectedImage)) {
                                                name = ""; image = null; message = "تم تسجيل الطلب. تابع حالته من طلباتي."; reload++; historyTab = true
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
                                }, enabled = image != null && !sending, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (sending) "جارٍ الإرسال..." else "إرسال الطلب")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
