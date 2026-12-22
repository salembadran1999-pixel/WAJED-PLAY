package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.goldeniptv.player.notifications.PanelMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.PlatformCatalogue
import com.goldeniptv.player.ui.theme.WajedInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PlatformsScreen(library: List<MediaItem>, onOpen: (MediaItem) -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("all") }
    var type by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var verified by remember(library) { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var syncing by remember { mutableStateOf(false) }
    var credits by remember { mutableStateOf(false) }
    LaunchedEffect(library, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!PanelMessages.hasManagedSession(context)) return@repeatOnLifecycle
            val candidates = withContext(Dispatchers.Default) {
                library.filter { it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES }
                    .distinctBy(PlatformCatalogue::itemKey)
            }
            val finished = mutableSetOf<String>()
            val matches = verified.toMutableMap()
            syncing = candidates.isNotEmpty()
            try {
                while (finished.size < candidates.size) {
                    var dirty = false
                    var batches = 0
                    for (batch in candidates.asSequence().filter { PlatformCatalogue.itemKey(it) !in finished }.chunked(20)) {
                        val response = PanelMessages.tmdbMatch(context, batch)
                        for (result in response) {
                            val key = PlatformCatalogue.itemKey(batch[result.index])
                            if (result.status == "matched" || result.status == "unresolved") finished.add(key)
                            if (result.status == "matched" && result.providers.isNotEmpty() && matches[key] != result.providers) {
                                matches[key] = result.providers
                                dirty = true
                            }
                        }
                        if (++batches % 4 == 0 && dirty) {
                            verified = matches.toMap()
                            dirty = false
                        }
                        delay(4000)
                    }
                    if (dirty) verified = matches.toMap()
                    if (finished.size < candidates.size) delay(30000)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Optional panel service; keep the local catalogue available.
            } finally {
                verified = matches.toMap()
                syncing = false
            }
        }
    }
    val grouped by produceState<Map<String, List<MediaItem>>?>(null, library, verified) {
        value = withContext(Dispatchers.Default) { PlatformCatalogue.group(library, verified) }
    }
    val available by produceState(PlatformCatalogue.platforms, verified) {
        value = withContext(Dispatchers.Default) { PlatformCatalogue.platforms + PlatformCatalogue.verifiedPlatforms(verified) }
    }
    val filtered by produceState<List<MediaItem>?>(null, library, grouped, selected, type, query) {
        val index = grouped
        value = if (index == null) null else withContext(Dispatchers.Default) {
            val base = if (selected == "all") library else index[selected].orEmpty()
            base.filter { (it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES) &&
                (type == "all" || (type == "movie" && it.kind == MediaKind.MOVIE) || (type == "series" && it.kind == MediaKind.SERIES)) &&
                (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
        }
    }
    val first = remember { FocusRequester() }
    WajedInitialFocus(first, WajedRemoteMode())
    if (credits) AlertDialog(onDismissRequest = { credits = false },
        title = { Text("مصادر بيانات المنصات") },
        text = { Text("بيانات إتاحة المشاهدة حسب الدولة: JustWatch عبر TMDB.\nThis product uses the TMDB API but is not endorsed or certified by TMDB.") },
        confirmButton = { TextButton(onClick = { credits = false }) { Text("إغلاق") } })
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(Modifier.fillMaxSize().background(wajedStageBrush()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.focusRequester(first)) { Icon(Icons.Rounded.ArrowBack, "رجوع") }
                Column(Modifier.weight(1f)) {
                    Text("المنصات", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 23.sp)
                    Text("تصفح الأفلام والمسلسلات الموجودة في مكتبتك", color = WajedInk.muted, fontSize = 12.sp)
                }
                if (syncing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = WajedInk.amber)
                TextButton(onClick = { credits = true }) { Text("TMDB · JustWatch", fontSize = 11.sp) }
                WajedBrandLockup(compact = true, wordmarkWidth = 75.dp)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                item { PlatformChip("كل المحتوى", selected == "all") { selected = "all" } }
                items(available, key = { it.key }) { p -> PlatformChip(p.label, selected == p.key) { selected = p.key } }
                if (grouped?.get("unknown")?.isNotEmpty() == true) item {
                    PlatformChip("غير مصنف", selected == "unknown") { selected = "unknown" }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "الكل", "movie" to "أفلام", "series" to "مسلسلات").forEach { (id, label) ->
                    PlatformChip(label, type == id) { type = id }
                }
                OutlinedTextField(query, { query = it.take(180) }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("ابحث بالاسم", maxLines = 1) }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
            }
            if (selected == "unknown") Text("أعمال لا تتوفر لها معلومات موثوقة عن المنصة.", color = WajedInk.muted, fontSize = 12.sp)
            val results = filtered
            if (results == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WajedInk.amber)
            } else if (results.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("لا يوجد محتوى مطابق", color = WajedInk.muted)
            } else LazyVerticalGrid(columns = GridCells.Adaptive(116.dp), modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { "${it.sourceKey}:${it.kind}:${it.id}" }) { item ->
                    var focused by remember { mutableStateOf(false) }
                    Card(onClick = { onOpen(item) }, modifier = Modifier.onFocusChanged { focused = it.isFocused },
                        shape = RoundedCornerShape(12.dp), border = BorderStroke(if (focused) 3.dp else 1.dp,
                            if (focused) WajedInk.amber else Color(0xFF493652)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF21162B))) {
                        Box(Modifier.fillMaxWidth().aspectRatio(.70f).background(Color(0xFF302038)), contentAlignment = Alignment.Center) {
                            Icon(if (item.kind == MediaKind.SERIES) Icons.Rounded.Tv else Icons.Rounded.Movie, null, tint = WajedInk.muted)
                            if (item.posterUrl.isNotBlank()) AsyncImage(item.posterUrl, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Text(item.title, color = Color.White, fontSize = 12.sp, maxLines = 3,
                            modifier = Modifier.fillMaxWidth().padding(8.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformChip(label: String, selected: Boolean, click: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick = click, modifier = Modifier.onFocusChanged { focused = it.isFocused },
        color = if (selected) Color(0xFF4A2C50) else Color(0xFF21162B), shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused || selected) WajedInk.amber else Color(0xFF493652))) {
        Text(label, color = if (selected) WajedInk.amber else Color.White, fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
    }
}

