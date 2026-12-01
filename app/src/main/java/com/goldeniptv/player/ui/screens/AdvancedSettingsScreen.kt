package com.goldeniptv.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.data.model.UserProfile

private val SettingsBackground = Color(0xFF08090D)
private val SettingsPanel = Color(0xFF151922)
private val SettingsGold = Color(0xFFB52CFF)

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
    onRestoreBackup: (GoldenBackupPayload) -> Unit
) {
    var selectedSection by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = selectedSection.isNotBlank()) { selectedSection = "" }

    val tiles = listOf(
        SettingsTile("sources", stringResource(R.string.settings_sources), stringResource(R.string.settings_sources_desc), Icons.Rounded.Dns),
        SettingsTile("player", stringResource(R.string.settings_player), stringResource(R.string.settings_player_desc), Icons.Rounded.PlayCircle),
        SettingsTile("subtitles", stringResource(R.string.settings_subtitles), stringResource(R.string.settings_subtitles_desc), Icons.Rounded.Subtitles),
        SettingsTile("audio", stringResource(R.string.settings_audio), stringResource(R.string.settings_audio_desc), Icons.Rounded.GraphicEq),
        SettingsTile("parental", stringResource(R.string.parental_control), stringResource(R.string.settings_parental_desc), Icons.Rounded.Security),
        SettingsTile("backup", stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_desc), Icons.Rounded.CloudDownload),
        SettingsTile("interface", stringResource(R.string.settings_interface), stringResource(R.string.settings_interface_desc), Icons.Rounded.Palette),
        SettingsTile("general", stringResource(R.string.settings_general), stringResource(R.string.settings_general_desc), Icons.Rounded.Settings)
    )
    val currentTile = tiles.firstOrNull { it.key == selectedSection }

    Column(Modifier.fillMaxSize().background(SettingsBackground).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (selectedSection.isNotBlank()) selectedSection = "" else onBack() }) {
                Icon(Icons.Rounded.ArrowBack, stringResource(R.string.back), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    currentTile?.title ?: stringResource(R.string.settings_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    currentTile?.description ?: stringResource(R.string.settings_hub_subtitle),
                    color = Color(0xFF9DA3AE),
                    fontSize = 10.sp
                )
            }
            Text(stringResource(R.string.app_name), color = SettingsGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
        }
        Spacer(Modifier.height(12.dp))

        if (selectedSection.isBlank()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 205.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tiles, key = { it.key }) { tile ->
                    Card(
                        onClick = { selectedSection = tile.key },
                        modifier = Modifier.fillMaxWidth().height(126.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SettingsPanel)
                    ) {
                        Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.size(38.dp).background(Color(0xFF2A1836), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                                Icon(tile.icon, contentDescription = null, tint = SettingsGold, modifier = Modifier.size(22.dp))
                            }
                            Column {
                                Text(tile.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(tile.description, color = Color(0xFF9DA3AE), fontSize = 9.sp, maxLines = 2)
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
            }
        }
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
                    Text(stringResource(R.string.saved_playlists), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.source_saved), color = Color(0xFF9DA3AE), fontSize = 10.sp)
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
                            Text(source.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(source.type, color = SettingsGold, fontSize = 9.sp)
                        }
                        if (source.id == activeSourceId) {
                            Text(stringResource(R.string.source_active), color = SettingsGold, fontSize = 10.sp)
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.default_video_size), color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.default_video_size_desc), color = Color(0xFF9DA3AE), fontSize = 10.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = resizeMode == key,
                        onClick = { resizeMode = key; PlayerPreferences.saveResizeMode(context, key) },
                        label = { Text(stringResource(label), fontSize = 10.sp) }
                    )
                }
            }
            Text(stringResource(R.string.original_ratio_note), color = Color(0xFF9DA3AE), fontSize = 9.sp)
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = enabled, onCheckedChange = { enabled = it; saved = false })
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.enable_subtitles), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.enable_subtitles_desc), color = Color(0xFF9DA3AE), fontSize = 9.sp)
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
            if (saved) Text(stringResource(R.string.settings_saved), color = SettingsGold, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AudioSettings() {
    val context = LocalContext.current
    var language by rememberSaveable { mutableStateOf(PlayerPreferences.read(context).audioLanguage) }
    var saved by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.preferred_audio_language), color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.preferred_audio_language_desc), color = Color(0xFF9DA3AE), fontSize = 10.sp)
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
            if (saved) Text(stringResource(R.string.settings_saved), color = SettingsGold, fontSize = 10.sp)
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Security, null, tint = SettingsGold)
                Text(stringResource(R.string.parental_control), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.parental_description), color = Color(0xFF9DA3AE), fontSize = 10.sp)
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
                    Text(stringResource(R.string.enable_parental), color = Color.White, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        val ok = onToggleParental(requestedEnabled, currentPin)
                        feedback = if (ok) settingsSavedText else incorrectPinText
                        if (ok) currentPin = ""
                    }, enabled = currentPin.length in 4..8) { Text(stringResource(R.string.confirm)) }
                }
            }
            if (feedback.isNotBlank()) Text(feedback, color = SettingsGold, fontSize = 10.sp)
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.backup_encrypted_title), color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_encrypted_desc), color = Color(0xFF9DA3AE), fontSize = 10.sp)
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
            if (feedback.isNotBlank()) Text(feedback, color = SettingsGold, fontSize = 10.sp)
        }
        SettingsPanelCard {
            Text(stringResource(R.string.backup_scope_title), color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_scope_desc), color = Color(0xFF9DA3AE), fontSize = 10.sp)
        }
    }
}

@Composable
private fun InterfaceSettings() {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Text(stringResource(R.string.golden_theme_title), color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.golden_theme_desc), color = Color(0xFF9DA3AE), fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(Color(0xFF08090D), RoundedCornerShape(8.dp)))
                Box(Modifier.size(34.dp).background(SettingsGold, RoundedCornerShape(8.dp)))
                Text("#08090D  ·  #D7B15A", color = Color.White, fontSize = 10.sp)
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsPanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = SettingsGold)
                Text(stringResource(R.string.app_information), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.app_version_label, BuildConfig.VERSION_NAME), color = Color(0xFFB8BBC3), fontSize = 11.sp)
            Text(stringResource(R.string.app_security_note), color = Color(0xFF9DA3AE), fontSize = 10.sp)
            OutlinedButton(onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
                runCatching { context.startActivity(intent) }
            }) { Text(stringResource(R.string.open_android_app_settings)) }
        }
    }
}

@Composable
private fun SettingsPanelCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = SettingsPanel)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            content()
        }
    }
}
