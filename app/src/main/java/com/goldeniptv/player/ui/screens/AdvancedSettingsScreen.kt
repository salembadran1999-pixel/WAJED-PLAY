package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.R
import com.goldeniptv.player.core.backup.EncryptedBackup
import com.goldeniptv.player.core.backup.GoldenBackupPayload
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.core.settings.LiveFormat
import com.goldeniptv.player.core.settings.ExternalPlayer
import com.goldeniptv.player.core.settings.LiveSort
import com.goldeniptv.player.core.settings.ControlMode
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.data.model.UserProfile

private val SettingsBackground = WajedInk.canvas
private val SettingsPanel = WajedInk.panel
private val SettingsGold = WajedInk.violet

private data class SettingsTile(
    val key: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

@Composable
fun SettingsScreen(
    sources: List<SavedSource>,
    activeSourceId: String,
    profiles: List<UserProfile>,
    activeProfileId: String,
    parentalEnabled: Boolean,
    parentalPinSet: Boolean,
    onBack: () -> Unit,
    onAddSource: () -> Unit,
    onSelectSource: (String) -> Unit,
    onDeleteSource: (String) -> Unit,
    onSetPin: (String) -> Boolean,
    onToggleParental: (Boolean, String) -> Boolean,
    onRestoreBackup: (GoldenBackupPayload) -> Unit,
    catalogue: List<MediaItem> = emptyList(),
    onClearHistoryKind: (MediaKind) -> Unit = {},
    onRefreshCatalogue: () -> Unit = {},
    refreshStatus: String? = null,
    historyClearStatus: String? = null,
    refreshing: Boolean = false
) {
    val context = LocalContext.current
    var selectedSection by rememberSaveable { mutableStateOf("") }
    var preferences by remember { mutableStateOf(PlayerPreferences.read(context)) }
    val modal = selectedSection in setOf("format", "external", "sort", "control")
    val root = selectedSection.isBlank() || modal
    val remote = WajedRemoteMode()
    val firstFocus = remember { FocusRequester() }
    WajedInitialFocus(firstFocus, remote && selectedSection.isBlank())
    BackHandler(enabled = selectedSection.isNotBlank()) { selectedSection = "" }

    val tiles = listOf(
        SettingsTile("format", "صيغة البث المباشر", preferences.liveFormat.label, Icons.Rounded.LiveTv),
        SettingsTile("external", "المشغلات الخارجية", preferences.externalPlayer.label, Icons.Rounded.PlayCircle),
        SettingsTile("player", stringResource(R.string.settings_player), stringResource(R.string.settings_player_desc), Icons.Rounded.Settings),
        SettingsTile("sort", "ترتيب القنوات", preferences.liveSort.label, Icons.Rounded.Sort),
        SettingsTile("hide_live", "إخفاء فئات مباشر", "تخصيص القائمة", Icons.Rounded.VisibilityOff),
        SettingsTile("hide_movie", "إخفاء فئات الأفلام", "تخصيص القائمة", Icons.Rounded.Movie),
        SettingsTile("hide_series", "إخفاء فئات المسلسلات", "تخصيص القائمة", Icons.Rounded.Tv),
        SettingsTile("history", "إدارة سجل المشاهدة", "مسح المحدد فقط", Icons.Rounded.History),
        SettingsTile("subtitles", stringResource(R.string.settings_subtitles), stringResource(R.string.settings_subtitles_desc), Icons.Rounded.Subtitles),
        SettingsTile("audio", stringResource(R.string.settings_audio), stringResource(R.string.settings_audio_desc), Icons.Rounded.GraphicEq),
        SettingsTile("control", "نوع التحكم", preferences.controlMode.label, Icons.Rounded.Devices),
        SettingsTile("sources", stringResource(R.string.settings_sources), stringResource(R.string.settings_sources_desc), Icons.Rounded.Dns),
        SettingsTile("parental", stringResource(R.string.parental_control), stringResource(R.string.settings_parental_desc), Icons.Rounded.Security),
        SettingsTile("refresh", "تحديث القوائم الآن", if (refreshing) "جارٍ التحديث" else "تحديث المحتوى", Icons.Rounded.Refresh),
        SettingsTile("interface", "اللغة والواجهة", stringResource(R.string.settings_interface_desc), Icons.Rounded.Palette),
        SettingsTile("backup", stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_desc), Icons.Rounded.CloudDownload),
        SettingsTile("general", stringResource(R.string.settings_general), stringResource(R.string.settings_general_desc), Icons.Rounded.Info)
    )
    val currentTile = tiles.firstOrNull { it.key == selectedSection }

    Column(Modifier.fillMaxSize().background(wajedStageBrush()).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!root || modal) selectedSection = "" else onBack() }) {
                Icon(Icons.Rounded.ArrowBack, stringResource(R.string.back), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(if (root) stringResource(R.string.settings_title) else currentTile?.title.orEmpty(),
                    color = WajedInk.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            WajedBrandLockup(compact = true, wordmarkWidth = 80.dp)
        }
        Spacer(Modifier.height(10.dp))

        if (root) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(tiles, key = { it.key }) { tile ->
                    var focused by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(13.dp)
                    Card(onClick = { selectedSection = tile.key },
                        modifier = Modifier.fillMaxWidth().height(78.dp)
                            .then(if (tile.key == "format") Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged { focused = it.isFocused }
                            .wajedLift(focused, shape, compactMotion = true),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(if (focused) 2.dp else 1.dp, wajedDepthRim(focused))) {
                        Row(Modifier.fillMaxSize().background(wajedDepthFace(focused))
                            .wajedBevel(13.dp, focused).padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            WajedRaisedIcon(tile.icon, 36.dp, focused)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(tile.title, color = WajedInk.text, fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(tile.description, color = if (focused) WajedInk.amber else WajedInk.muted,
                                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            when (selectedSection) {
                "sources" -> SourcesSettings(sources, activeSourceId, onAddSource, onSelectSource, onDeleteSource)
                "player" -> PlayerSettings()
                "subtitles" -> SubtitleSettings()
                "audio" -> AudioSettings()
                "parental" -> ParentalSettings(parentalEnabled, parentalPinSet, onSetPin, onToggleParental)
                "backup" -> BackupSettings(sources, profiles, activeSourceId, activeProfileId, onRestoreBackup)
                "interface" -> InterfaceSettings()
                "general" -> GeneralSettings()
                "hide_live", "hide_movie", "hide_series" -> HiddenCategoriesSettings(
                    catalogue = catalogue, profileId = activeProfileId,
                    kind = when (selectedSection) {
                        "hide_live" -> MediaKind.LIVE
                        "hide_movie" -> MediaKind.MOVIE
                        else -> MediaKind.SERIES
                    }, onDone = { selectedSection = "" }
                )
                "history" -> SelectiveHistorySettings(onClearHistoryKind, historyClearStatus)
                "refresh" -> SettingsPanelCard {
                    Text("تحديث القنوات والأفلام والمسلسلات", color = WajedInk.text, fontWeight = FontWeight.Bold)
                    Text("تظل القائمة الحالية متاحة إذا تعذر الاتصال بالمصدر.", color = WajedInk.muted, fontSize = 12.sp)
                    Button(onClick = onRefreshCatalogue, enabled = !refreshing) {
                        if (refreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (refreshing) "جارٍ التحديث" else "تحديث الآن")
                    }
                    if (!refreshStatus.isNullOrBlank()) Text(refreshStatus, color = WajedInk.violet, fontSize = 12.sp)
                }
            }
        }
    }

    when (selectedSection) {
        "format" -> WajedChoiceDialog(
            "صيغة البث المباشر", "اختيار TS أو HLS حسب دعم السيرفر؛ الروابط المستقلة تبقى كما هي.",
            LiveFormat.values().map { it.name to it.label }, preferences.liveFormat.name,
            { selectedSection = "" }
        ) { value ->
            PlayerPreferences.saveLiveFormat(context, LiveFormat.valueOf(value))
            preferences = PlayerPreferences.read(context); selectedSection = ""
        }
        "external" -> WajedChoiceDialog(
            "المشغلات الخارجية", "اختيار مشغل خارجي يرسل رابط البث إليه وقد يتضمن بيانات الاشتراك. لا يدعم واجد استئناف المشاهدة أو مراقبة التشغيل داخل المشغل الخارجي.",
            ExternalPlayer.values().map { it.name to it.label }, preferences.externalPlayer.name,
            { selectedSection = "" }
        ) { value ->
            PlayerPreferences.saveExternalPlayer(context, ExternalPlayer.valueOf(value))
            preferences = PlayerPreferences.read(context); selectedSection = ""
        }
        "sort" -> WajedChoiceDialog(
            "ترتيب القنوات", "يطبق على قائمة القنوات المباشرة.",
            LiveSort.values().map { it.name to it.label }, preferences.liveSort.name,
            { selectedSection = "" }
        ) { value ->
            PlayerPreferences.saveLiveSort(context, LiveSort.valueOf(value))
            preferences = PlayerPreferences.read(context); selectedSection = ""
        }
        "control" -> WajedChoiceDialog(
            "نوع التحكم", "التلفزيون يفعّل تحديد العناصر تلقائياً؛ اللمس لا يفرض التركيز. تخطيط الشاشة يتأقلم مع حجمها.",
            ControlMode.values().map { it.name to it.label }, preferences.controlMode.name,
            { selectedSection = "" }
        ) { value ->
            PlayerPreferences.saveControlMode(context, ControlMode.valueOf(value))
            preferences = PlayerPreferences.read(context); selectedSection = ""
        }
    }
}

@Composable
private fun WajedChoiceDialog(title: String, description: String, options: List<Pair<String, String>>,
    initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var selection by rememberSaveable(initial) { mutableStateOf(initial) }
    val remote = WajedRemoteMode()
    val initialFocus = remember { FocusRequester() }
    WajedInitialFocus(initialFocus, remote)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WajedInk.raised,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, color = WajedInk.text, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(description, color = WajedInk.muted, fontSize = 12.sp)
                options.forEach { (key, label) ->
                    var focused by remember(key) { mutableStateOf(false) }
                    val shape = RoundedCornerShape(10.dp)
                    Row(Modifier.fillMaxWidth()
                        .then(if (key == initial) Modifier.focusRequester(initialFocus) else Modifier)
                        .onFocusChanged { focused = it.isFocused }
                        .clip(shape).background(wajedDepthFace(focused, selection == key))
                        .border(if (focused) 2.dp else 1.dp, wajedDepthRim(focused, selection == key), shape)
                        .selectable(selected = selection == key, role = Role.RadioButton, onClick = { selection = key })
                        .padding(horizontal = 12.dp).heightIn(min = 45.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selection == key, onClick = null)
                        Spacer(Modifier.width(9.dp))
                        Text(label, color = WajedInk.text, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(selection) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = Color.White) } }
    )
}

@Composable
private fun HiddenCategoriesSettings(catalogue: List<MediaItem>, profileId: String, kind: MediaKind, onDone: () -> Unit) {
    val context = LocalContext.current
    val source = catalogue.firstOrNull()?.sourceKey.orEmpty()
    val categories = remember(catalogue, kind, source) {
        catalogue.asSequence().filter { it.kind == kind && it.sourceKey == source }
            .groupBy { PlayerPreferences.categoryPreferenceKey(it) }
            .map { (key, items) -> Triple(key, items.first().category.trim().ifBlank { "Uncategorized" }, items.size) }
            .sortedBy { it.second.lowercase(java.util.Locale.ROOT) }
    }
    val initial = remember(profileId, source) { PlayerPreferences.hiddenCategories(context, profileId, source) }
    var hidden by remember(initial) { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(categories, query) { categories.filter { it.second.contains(query.trim(), true) } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("حدد الفئات التي تريد إخفاءها. لن تُحذف من المصدر.", color = WajedInk.muted, fontSize = 12.sp)
        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), label = { Text("بحث عن فئة") })
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(filtered, key = { it.first }) { entry ->
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(10.dp)
                Row(Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                    .clip(shape).background(wajedDepthFace(focused, entry.first in hidden))
                    .border(if (focused) 2.dp else 1.dp, wajedDepthRim(focused), shape)
                    .clickable {
                        hidden = if (entry.first in hidden) hidden - entry.first else hidden + entry.first
                    }.heightIn(min = 45.dp).padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = entry.first in hidden, onCheckedChange = null)
                    Spacer(Modifier.width(10.dp))
                    Text(entry.second, color = WajedInk.text, modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        fontSize = 15.sp, lineHeight = 20.sp)
                    Text(entry.third.toString(), color = Color(0xFFDAAAFF), fontSize = 12.sp)
                }
            }
        }
        if (categories.isEmpty()) Text("لا توجد فئات متاحة", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { PlayerPreferences.saveHiddenCategories(context, profileId, source, hidden); onDone() }) { Text("حفظ") }
            OutlinedButton(onClick = { hidden = hidden - categories.map { it.first }.toSet() }) { Text("إظهار الكل") }
            TextButton(onClick = onDone) { Text("إلغاء") }
        }
    }
}

@Composable
private fun SelectiveHistorySettings(onClear: (MediaKind) -> Unit, status: String?) {
    var confirm by remember { mutableStateOf<MediaKind?>(null) }
    val options = listOf(MediaKind.LIVE to "سجل القنوات", MediaKind.MOVIE to "سجل الأفلام", MediaKind.SERIES to "سجل المسلسلات والحلقات")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("المسح يزيل سجل المشاهدة وموضع الاستئناف فقط من الحساب الحالي.", color = WajedInk.muted, fontSize = 12.sp)
        options.forEach { (kind, label) ->
            SettingsPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = WajedInk.text, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { confirm = kind }) { Text("مسح") }
                }
            }
        }
        if (!status.isNullOrBlank()) Text(status, color = Color(0xFFDAB4FF))
    }
    confirm?.let { kind ->
        AlertDialog(onDismissRequest = { confirm = null }, containerColor = WajedInk.raised,
            title = { Text("تأكيد المسح", color = Color.White) },
            text = { Text("هل تريد مسح ${options.first { it.first == kind }.second}؟ لا يمكن التراجع.", color = Color.White) },
            confirmButton = { Button(onClick = { confirm = null; onClear(kind) }) { Text("مسح") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء") } })
    }
}

@Composable
private fun SourcesSettings(
    sources: List<SavedSource>,
    activeSourceId: String,
    onAddSource: () -> Unit,
    onSelectSource: (String) -> Unit,
    onDeleteSource: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.saved_playlists), color = WajedInk.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.source_saved), color = WajedInk.muted, fontSize = 11.sp)
                }
                Button(onClick = onAddSource) { Text(stringResource(R.string.add_source)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sources, key = { it.id }) { source ->
                SettingsPanelCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, color = WajedInk.text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(source.type, color = SettingsGold, fontSize = 11.sp)
                        }
                        if (source.id == activeSourceId) {
                            Text(stringResource(R.string.source_active), color = SettingsGold, fontSize = 11.sp)
                        } else {
                            TextButton(onClick = { onSelectSource(source.id) }) { Text(stringResource(R.string.connect)) }
                        }
                        TextButton(onClick = { onDeleteSource(source.id) }) { Text(stringResource(R.string.remove), color = Color(0xFFFF8C8C)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSettings() {
    val context = LocalContext.current
    var resizeMode by rememberSaveable { mutableStateOf(PlayerPreferences.read(context).resizeMode) }
    val options = listOf(
        "FIT" to R.string.video_fit,
        "FILL" to R.string.video_fill,
        "ZOOM" to R.string.video_zoom,
        "ORIGINAL" to R.string.video_original
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.default_video_size), color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.default_video_size_desc), color = WajedInk.muted, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = resizeMode == key,
                        onClick = { resizeMode = key; PlayerPreferences.saveResizeMode(context, key) },
                        label = { Text(stringResource(label), fontSize = 11.sp) }
                    )
                }
            }
            Text(stringResource(R.string.original_ratio_note), color = WajedInk.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SubtitleSettings() {
    val context = LocalContext.current
    val initial = remember(context) { PlayerPreferences.read(context) }
    var enabled by rememberSaveable { mutableStateOf(initial.subtitlesEnabled) }
    var language by rememberSaveable { mutableStateOf(initial.subtitleLanguage) }
    var saved by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = enabled, onCheckedChange = { enabled = it; saved = false })
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.enable_subtitles), color = WajedInk.text, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.enable_subtitles_desc), color = WajedInk.muted, fontSize = 11.sp)
                }
            }
            OutlinedTextField(
                value = language,
                onValueChange = { language = it; saved = false },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.preferred_subtitle_language)) },
                placeholder = { Text("ar / en / fr") }
            )
            Button(onClick = {
                PlayerPreferences.saveSubtitleSettings(context, enabled, language)
                saved = true
            }) { Text(stringResource(R.string.save_settings)) }
            if (saved) Text(stringResource(R.string.settings_saved), color = SettingsGold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AudioSettings() {
    val context = LocalContext.current
    var language by rememberSaveable { mutableStateOf(PlayerPreferences.read(context).audioLanguage) }
    var saved by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.preferred_audio_language), color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.preferred_audio_language_desc), color = WajedInk.muted, fontSize = 11.sp)
            OutlinedTextField(
                value = language,
                onValueChange = { language = it; saved = false },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.language_code)) },
                placeholder = { Text("ar / en / fr") }
            )
            Button(onClick = { PlayerPreferences.saveAudioLanguage(context, language); saved = true }) {
                Text(stringResource(R.string.save_settings))
            }
            if (saved) Text(stringResource(R.string.settings_saved), color = SettingsGold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ParentalSettings(
    parentalEnabled: Boolean,
    parentalPinSet: Boolean,
    onSetPin: (String) -> Boolean,
    onToggleParental: (Boolean, String) -> Boolean
) {
    var newPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var requestedEnabled by remember(parentalEnabled) { mutableStateOf(parentalEnabled) }
    var feedback by rememberSaveable { mutableStateOf("") }
    val pinSavedText = stringResource(R.string.pin_saved)
    val pinInvalidText = stringResource(R.string.pin_invalid)
    val settingsSavedText = stringResource(R.string.settings_saved)
    val incorrectPinText = stringResource(R.string.incorrect_pin)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Security, null, tint = SettingsGold)
                Text(stringResource(R.string.parental_control), color = WajedInk.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.parental_description), color = WajedInk.muted, fontSize = 11.sp)
            if (!parentalPinSet) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(8) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.new_pin)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                Button(onClick = {
                    feedback = if (onSetPin(newPin)) pinSavedText else pinInvalidText
                    if (feedback == pinSavedText) newPin = ""
                }, enabled = newPin.length in 4..8) { Text(stringResource(R.string.set_pin)) }
            } else {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter(Char::isDigit).take(8) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.enter_pin)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = requestedEnabled, onCheckedChange = { requestedEnabled = it })
                    Text(stringResource(R.string.enable_parental), color = WajedInk.text, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        val ok = onToggleParental(requestedEnabled, currentPin)
                        feedback = if (ok) settingsSavedText else incorrectPinText
                        if (ok) currentPin = ""
                    }, enabled = currentPin.length in 4..8) { Text(stringResource(R.string.confirm)) }
                }
            }
            if (feedback.isNotBlank()) Text(feedback, color = SettingsGold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun BackupSettings(
    sources: List<SavedSource>,
    profiles: List<UserProfile>,
    activeSourceId: String,
    activeProfileId: String,
    onRestoreBackup: (GoldenBackupPayload) -> Unit
) {
    val context = LocalContext.current
    var passphrase by remember { mutableStateOf("") }
    var feedback by rememberSaveable { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val payload = GoldenBackupPayload(sources, profiles, activeSourceId, activeProfileId)
                val encrypted = EncryptedBackup.create(payload, passphrase)
                context.contentResolver.openOutputStream(uri)?.use { it.write(encrypted) }
                    ?: error("Could not write the selected backup file.")
            }.onSuccess {
                feedback = context.getString(R.string.backup_exported)
                passphrase = ""
            }.onFailure {
                feedback = it.message ?: context.getString(R.string.backup_failed)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read the selected backup file.")
                EncryptedBackup.restore(bytes, passphrase)
            }.onSuccess { payload ->
                passphrase = ""
                Toast.makeText(context, context.getString(R.string.backup_restored), Toast.LENGTH_LONG).show()
                onRestoreBackup(payload)
            }.onFailure {
                feedback = it.message ?: context.getString(R.string.backup_failed)
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.backup_encrypted_title), color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_encrypted_desc), color = WajedInk.muted, fontSize = 11.sp)
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it; feedback = "" },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.backup_passphrase)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (passphrase.length < 10) feedback = context.getString(R.string.backup_passphrase_short)
                    else exportLauncher.launch("GOLDEN-IPTV-backup.json")
                }) { Text(stringResource(R.string.export_backup)) }
                OutlinedButton(onClick = {
                    if (passphrase.length < 10) feedback = context.getString(R.string.backup_passphrase_short)
                    else importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                }) { Text(stringResource(R.string.import_backup)) }
            }
            if (feedback.isNotBlank()) Text(feedback, color = SettingsGold, fontSize = 11.sp)
        }
        SettingsPanelCard {
            Text(stringResource(R.string.backup_scope_title), color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_scope_desc), color = WajedInk.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InterfaceSettings() {
    val context = LocalContext.current
    var uiSounds by remember { mutableStateOf(com.goldeniptv.player.UiSoundEffects.enabled(context)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text("أصوات الواجهة", color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text("نغمة الافتتاح وأصوات التنقل بالريموت، دون أصوات أثناء المشاهدة.", color = WajedInk.muted, fontSize = 11.sp)
            OutlinedButton(onClick = {
                uiSounds = !uiSounds
                com.goldeniptv.player.UiSoundEffects.setEnabled(context, uiSounds)
            }) { Text(if (uiSounds) "مفعّلة · إيقاف" else "متوقفة · تفعيل") }
        }
        SettingsPanelCard {
            Text(stringResource(R.string.golden_theme_title), color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.golden_theme_desc), color = WajedInk.muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(WajedInk.canvas, RoundedCornerShape(8.dp)))
                Box(Modifier.size(34.dp).background(SettingsGold, RoundedCornerShape(8.dp)))
                Text("#0D111D  ·  #C1ADFF", color = WajedInk.text, fontSize = 11.sp)
            }
            Button(onClick = {
                val intent = if (Build.VERSION.SDK_INT >= 33) {
                    Intent(Settings.ACTION_APP_LOCALE_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
                }
                runCatching { context.startActivity(intent) }
            }) { Text(stringResource(R.string.app_language_settings)) }
        }
    }
}

@Composable
private fun GeneralSettings() {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = SettingsGold)
                Text(stringResource(R.string.app_information), color = WajedInk.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.app_version_label, BuildConfig.VERSION_NAME), color = WajedInk.muted, fontSize = 11.sp)
            Text(stringResource(R.string.app_security_note), color = WajedInk.muted, fontSize = 11.sp)
            OutlinedButton(onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
                runCatching { context.startActivity(intent) }
            }) { Text(stringResource(R.string.open_android_app_settings)) }
        }
        SettingsPanelCard {
            Text("مصادر بيانات المحتوى", color = WajedInk.text, fontWeight = FontWeight.Bold)
            Text("بيانات الأفلام والمسلسلات: TMDB", color = WajedInk.muted, fontSize = 12.sp)
            Text("بيانات توفر المحتوى على المنصات: JustWatch / TMDB", color = WajedInk.muted, fontSize = 12.sp)
            Text("This product uses the TMDB API but is not endorsed or certified by TMDB.", color = WajedInk.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingsPanelCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, wajedDepthRim())
    ) {
        Column(Modifier.fillMaxWidth().background(wajedDepthFace()).wajedBevel(15.dp).padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            content()
        }
    }
}
