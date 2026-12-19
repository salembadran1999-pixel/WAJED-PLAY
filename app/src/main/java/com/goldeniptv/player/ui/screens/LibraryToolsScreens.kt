package com.goldeniptv.player.ui.screens

import androidx.compose.foundation.border

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.data.model.UserProfile
import com.goldeniptv.player.data.model.WatchHistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ToolsBackground = Color(0xFF08090D)
private val ToolsPanel = Color(0xFF151820)
private val ToolsGold = Color(0xFFB52CFF)

@Composable
fun EpgScreen(
    status: String?,
    channels: List<MediaItem>,
    programs: List<EpgProgram>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (MediaItem) -> Unit
) {
    var selectedProgram by remember { mutableStateOf<EpgProgram?>(null) }
    var search by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val programMap = remember(programs) { programs.groupBy { it.channelId }.mapValues { it.value.sortedBy(EpgProgram::startEpochMs) } }
    val matchedChannels = remember(channels, search) {
        channels.filter { channel ->
            channel.epgId.isNotBlank() && (search.isBlank() || channel.title.contains(search, true))
        }.distinctBy { it.epgId }
    }

    Column(Modifier.fillMaxSize().background(ToolsBackground).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, stringResource(R.string.back), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.epg_title), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(status ?: "${programs.size} برنامج · ${matchedChannels.size} قناة", color = Color(0xFF9DA3AE), fontSize = 10.sp)
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, stringResource(R.string.refresh_epg), tint = ToolsGold) }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.search)) }
        )
        Spacer(Modifier.height(12.dp))
        if (programs.isEmpty() || matchedChannels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    status ?: stringResource(if (programs.isEmpty()) R.string.no_epg else R.string.no_epg_matches),
                    color = Color(0xFF9DA3AE)
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(matchedChannels, key = { it.epgId }) { channel ->
                    val schedule = programMap[channel.epgId].orEmpty()
                    val current = schedule.firstOrNull { it.startEpochMs <= now && it.endEpochMs > now }
                    val upcoming = schedule.filter { it.startEpochMs > now }.take(5)
                    Card(
                        onClick = { onPlay(channel) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = ToolsPanel),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = channel.logoUrl.ifBlank { channel.posterUrl },
                                    contentDescription = channel.title,
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(channel.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(channel.epgId, color = Color(0xFF858C99), fontSize = 9.sp, maxLines = 1)
                                }
                                IconButton(onClick = { onPlay(channel) }) {
                                    Icon(Icons.Rounded.PlayArrow, "Play ${channel.title}", tint = ToolsGold)
                                }
                            }
                            if (current != null) {
                                Spacer(Modifier.height(9.dp))
                                Text(stringResource(R.string.now_playing), color = ToolsGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(current.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${clock(current.startEpochMs)} – ${clock(current.endEpochMs)}",
                                    color = Color(0xFF9DA3AE),
                                    fontSize = 9.sp
                                )
                                val progress = ((now - current.startEpochMs).toFloat() / (current.endEpochMs - current.startEpochMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                                Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF30343D))) {
                                    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(ToolsGold))
                                }
                            }
                            if (upcoming.isNotEmpty()) {
                                Spacer(Modifier.height(9.dp))
                                Text(stringResource(R.string.up_next), color = ToolsGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    upcoming.forEach { programme ->
                                        Card(
                                            onClick = { selectedProgram = programme },
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF20242D)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.width(180.dp)
                                        ) {
                                            Column(Modifier.padding(9.dp)) {
                                                Text(clock(programme.startEpochMs), color = ToolsGold, fontSize = 9.sp)
                                                Text(programme.title, color = Color.White, fontSize = 10.sp, maxLines = 2, fontWeight = FontWeight.SemiBold)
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
    }

    selectedProgram?.let { programme ->
        AlertDialog(
            onDismissRequest = { selectedProgram = null },
            title = { Text(programme.title) },
            text = {
                Column {
                    Text("${clock(programme.startEpochMs)} – ${clock(programme.endEpochMs)}")
                    if (programme.description.isNotBlank()) Text(programme.description, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(onClick = { selectedProgram = null }) { Text(stringResource(R.string.confirm)) } }
        )
    }
}

@Composable
fun HistoryScreen(
    history: List<WatchHistoryEntry>,
    onBack: () -> Unit,
    onPlay: (MediaItem) -> Unit,
    onRemove: (MediaItem) -> Unit,
    onClear: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(ToolsBackground).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, stringResource(R.string.back), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.history_title), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("${history.size} items", color = Color(0xFF9DA3AE), fontSize = 10.sp)
            }
            TextButton(onClick = { confirmClear = true }, enabled = history.isNotEmpty()) { Text(stringResource(R.string.clear_history), color = ToolsGold) }
        }
        Spacer(Modifier.height(10.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_history), color = Color(0xFF9DA3AE))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(history, key = { "${it.item.sourceKey}:${it.item.kind}:${it.item.id}" }) { entry ->
                    val progress = if (entry.durationMs > 0) (entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f) else 0f
                    Card(
                        onClick = { onPlay(entry.item) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = ToolsPanel),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = entry.item.posterUrl,
                                contentDescription = entry.item.title,
                                modifier = Modifier.size(width = 74.dp, height = 90.dp).clip(RoundedCornerShape(9.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(entry.item.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(entry.item.category, color = Color(0xFF9DA3AE), fontSize = 10.sp, maxLines = 1)
                                Spacer(Modifier.height(8.dp))
                                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF30343D))) {
                                    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(ToolsGold))
                                }
                                Text(
                                    "${(progress * 100).toInt()}% · ${clock(entry.updatedAt)}",
                                    color = ToolsGold,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                            IconButton(onClick = { onRemove(entry.item) }) {
                                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.remove), tint = Color(0xFF9DA3AE))
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text("Remove all watch history for this profile?") },
            confirmButton = { TextButton(onClick = { onClear(); confirmClear = false }) { Text(stringResource(R.string.confirm)) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

private val ToolsProfileAvatars = listOf(
    "👨", "👩", "🧔", "👨‍💻",
    "👩‍💻", "🧑‍🚀", "🥷", "🦁",
    "🐯", "🦊", "🐼", "🐺"
)

@Composable
fun ProfilesScreen(
    profiles: List<UserProfile>,
    activeProfileId: String,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<UserProfile?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(ToolsBackground)) {
            Image(
                painter = painterResource(R.drawable.profile_cinematic_backdrop),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x82050910),
                        0.52f to Color(0xC6080C14),
                        1f to Color(0xED080A10)
                    )
                )
            )
            Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = Color.White
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            stringResource(R.string.app_name),
                            color = ToolsGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.8.sp
                        )
                        Text(
                            stringResource(R.string.profiles_title),
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "إدارة حساباتك وملفات المشاهدة بشكل مستقل",
                            color = Color(0xFFADB4C0),
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        color = Color(0xA51A1E27),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0x66D7B15A))
                    ) {
                        Text(
                            "${profiles.size} ملفات",
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = {
                            name = ""
                            showAdd = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = ToolsGold,
                            contentColor = Color(0xFF08090D)
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("إضافة ملف شخصي", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(18.dp))

                BoxWithConstraints(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val columns = when {
                        maxWidth < 700.dp -> 2
                        profiles.size <= 1 -> 2
                        else -> 3
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.widthIn(max = 1240.dp).fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(17.dp),
                        verticalArrangement = Arrangement.spacedBy(17.dp)
                    ) {
                        gridItems(profiles, key = { it.id }) { profile ->
                            val active = profile.id == activeProfileId
                            Card(
                                onClick = { onSelect(profile.id) },
                                modifier = Modifier.fillMaxWidth().height(205.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (active) Color(0xE52B2418) else Color(0xD9141A25)
                                ),
                                border = BorderStroke(
                                    if (active) 2.dp else 1.dp,
                                    if (active) ToolsGold else Color(0x66434C5A)
                                ),
                                elevation = CardDefaults.cardElevation(
                                    defaultElevation = if (active) 7.dp else 2.dp
                                )
                            ) {
                                Box(Modifier.fillMaxSize().padding(15.dp)) {
                                    if (active) {
                                        Row(
                                            Modifier.align(Alignment.TopEnd)
                                                .clip(RoundedCornerShape(50))
                                                .background(Color(0x33D7B15A))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = ToolsGold,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text("نشط", color = ToolsGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (!profile.isDefault) {
                                        IconButton(
                                            onClick = { pendingDelete = profile },
                                            modifier = Modifier.align(Alignment.TopStart).size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.delete_profile),
                                                tint = Color(0xFFB9A7A0),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        Modifier.fillMaxSize().padding(top = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            Modifier.size(66.dp).clip(CircleShape).background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF51286A), Color(0xFF25152E), Color(0xFF171B24))
                                                )
                                            ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                ToolsProfileAvatars.getOrElse(profile.avatarId) { ToolsProfileAvatars[0] },
                                                fontSize = 34.sp
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            profile.name,
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            when {
                                                active -> "الملف النشط حاليًا"
                                                profile.username.isNotBlank() -> "حساب مرتبط · ${profile.username}"
                                                else -> "لم تتم إضافة بيانات الدخول"
                                            },
                                            color = if (active) ToolsGold else Color(0xFFADB4C0),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(9.dp))
                                        Surface(
                                            color = if (active) ToolsGold else Color(0x332B3442),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                if (active) "الملف الحالي" else "تبديل إلى هذا الملف",
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                color = if (active) Color(0xFF08090D) else ToolsGold,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "profiles-add-tile") {
                            var addFocused by remember { mutableStateOf(false) }
                            val addShape = RoundedCornerShape(22.dp)
                            Card(
                                onClick = {
                                    name = ""
                                    showAdd = true
                                },
                                modifier = Modifier.fillMaxWidth().height(205.dp)
                                    .onFocusChanged { addFocused = it.isFocused }
                                    .border(
                                        if (addFocused) 2.dp else 1.dp,
                                        if (addFocused) Color(0xFFE9B7FF) else Color(0x997D6339),
                                        addShape
                                    ),
                                shape = addShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (addFocused) Color(0xFF2A1836) else Color(0xE5121822)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (addFocused) 9.dp else 2.dp)
                            ) {
                                Box(
                                    Modifier.fillMaxSize().background(
                                        Brush.linearGradient(listOf(Color(0xB84C3B20), Color(0xB81B202A), Color(0xF20B1019)))
                                    ).padding(15.dp)
                                ) {
                                    Text(
                                        "ملف جديد",
                                        modifier = Modifier.align(Alignment.TopEnd)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0x332EBD8A))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        color = Color(0xFF9BE0BE),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Column(
                                        Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            Modifier.size(68.dp).clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(Color(0xFF673184), Color(0xFF34291A))))
                                                .border(1.dp, Color(0x88FFE3A0), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFE9B7FF), modifier = Modifier.size(34.dp))
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text("إضافة ملف شخصي", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                        Spacer(Modifier.height(4.dp))
                                        Text("مساحة مستقلة للمشاهدة", color = Color(0xFFADB4C0), fontSize = 10.sp)
                                        Spacer(Modifier.height(11.dp))
                                        Row(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(if (addFocused) Color(0xFFE9B7FF) else Color(0xFF3B3020))
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text("إضافة الآن", color = if (addFocused) Color(0xFF08090D) else ToolsGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = if (addFocused) Color(0xFF08090D) else ToolsGold, modifier = Modifier.size(13.dp))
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

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = ToolsPanel,
            title = { Text("إضافة ملف شخصي", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAdd(name.trim())
                        name = ""
                        showAdd = false
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text(stringResource(R.string.confirm), color = ToolsGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) {
                    Text(stringResource(R.string.cancel), color = Color.LightGray)
                }
            }
        )
    }

    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = ToolsPanel,
            title = { Text("حذف الملف الشخصي؟", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم إزالة ملف «${profile.name}» من قائمة الملفات على هذا الجهاز.",
                    color = Color(0xFFCFD3DB)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(profile.id)
                    pendingDelete = null
                }) {
                    Text("حذف", color = Color(0xFFFF8A80))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("إلغاء", color = Color.LightGray)
                }
            }
        )
    }
}

private fun clock(time: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(time))
