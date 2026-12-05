package com.goldeniptv.player.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.goldeniptv.player.R
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.ui.viewmodel.GoldenViewModel

@Composable
fun GoldenApp(viewModel: GoldenViewModel) {
    val state by viewModel.uiState
    val context = LocalContext.current
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showLoginForNewProfile by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.connected) {
        if (state.connected) showLoginForNewProfile = false
    }

    // When a newly created/selected profile is on the credential screen,
    // Android Back must return to the profile chooser instead of trapping the user.
    BackHandler(enabled = !state.connected && showLoginForNewProfile) {
        showLoginForNewProfile = false
    }

    BackHandler(enabled = state.connected) {
        when {
            state.selectedItem != null -> viewModel.closePlayer()
            state.selectedSeries != null -> viewModel.closeSeries()
            state.activeTab != "HOME" -> viewModel.setTab("HOME")
            else -> showExitDialog = true
        }
    }

    when {
        state.selectedItem != null -> {
            val playingItem = requireNotNull(state.selectedItem)
            val currentEpisodeIndex = if (playingItem.kind == MediaKind.EPISODE) {
                state.episodes.indexOfFirst {
                    it.id == playingItem.id && it.sourceKey == playingItem.sourceKey
                }
            } else {
                -1
            }
            val nextEpisode = state.episodes.getOrNull(currentEpisodeIndex + 1)
                ?.takeIf { currentEpisodeIndex >= 0 }

            PlayerScreen(
                item = playingItem,
                resumePositionMs = state.resumePositionMs,
                onProgress = { position, duration ->
                    viewModel.saveProgress(playingItem, position, duration)
                },
                onBack = viewModel::closePlayer,
                onClearProgress = viewModel::clearProgress,
                onCompleted = viewModel::clearProgress,
                nextEpisode = nextEpisode,
                onPlayNext = viewModel::play
            )
        }
        state.selectedSeries != null -> SeriesScreen(
            series = state.selectedSeries!!,
            episodes = state.episodes,
            loading = state.isLoadingEpisodes,
            onBack = viewModel::closeSeries,
            onPlay = viewModel::play
        )
        state.connected && state.activeTab == "REQUESTS" -> AddContentRequestScreen(
            items = viewModel.visibleItems(),
            onBack = { viewModel.setTab("HOME") },
            onPlayExisting = { item ->
                if (item.kind == MediaKind.SERIES && item.streamUrl.isBlank()) viewModel.openSeries(item)
                else viewModel.play(item)
            }
        )
        state.connected && state.activeTab == "EPG" -> EpgScreen(
            channels = viewModel.visibleLiveChannels(),
            programs = viewModel.visibleEpgPrograms(),
            onBack = { viewModel.setTab("HOME") },
            onRefresh = viewModel::refreshEpg,
            onPlay = viewModel::play
        )
        state.connected && state.activeTab == "HISTORY" -> HistoryScreen(
            history = viewModel.visibleHistory(),
            onBack = { viewModel.setTab("HOME") },
            onPlay = viewModel::play,
            onRemove = viewModel::removeHistory,
            onClear = viewModel::clearHistory
        )
        state.connected && state.activeTab == "PROFILES" -> ProfilesScreen(
            profiles = state.profiles,
            activeProfileId = state.activeProfileId,
            onBack = { viewModel.setTab("HOME") },
            onSelect = viewModel::selectProfile,
            onAdd = viewModel::addProfile,
            onDelete = viewModel::deleteProfile
        )
        state.connected && state.activeTab == "SETTINGS" -> SettingsScreen(
            sources = state.savedSources,
            activeSourceId = state.activeSourceId,
            profiles = state.profiles,
            activeProfileId = state.activeProfileId,
            parentalEnabled = state.parentalEnabled,
            parentalPinSet = state.parentalPinSet,
            onBack = { viewModel.setTab("HOME") },
            onAddSource = viewModel::disconnect,
            onSelectSource = viewModel::selectSavedSource,
            onDeleteSource = viewModel::deleteSavedSource,
            onSetPin = viewModel::setParentalPin,
            onToggleParental = viewModel::setParentalEnabled,
            onRestoreBackup = viewModel::restoreBackup
        )
        !state.connected && state.isLoading -> WajedLoadingScreen(
            message = state.loadingMessage
        )
        state.connected -> HomeScreen(
            state = state,
            epgPrograms = viewModel.visibleEpgPrograms(),
            visibleItems = viewModel.visibleItems(),
            favoriteKey = viewModel::favoriteKey,
            onTab = viewModel::setTab,
            onSelect = { item ->
                if (item.kind == MediaKind.SERIES && item.streamUrl.isBlank()) viewModel.openSeries(item)
                else viewModel.play(item)
            },
            onFavorite = viewModel::toggleFavorite,
            onLogout = viewModel::disconnect,
            history = viewModel.visibleHistory(),
            parentalEnabled = state.parentalEnabled,
            parentalUnlocked = state.parentalUnlocked,
            onUnlockParental = viewModel::unlockParental,
            onLockParental = viewModel::lockParental
        )
        !showLoginForNewProfile && (
            state.profiles.size > 1 || state.profiles.any {
                it.username.isNotBlank() && it.password.isNotBlank() && it.activationCode.isNotBlank()
            }
        ) -> ProfilePickerScreen(
            profiles = state.profiles,
            activeProfileId = state.activeProfileId,
            isLoading = state.isLoading,
            loadingMessage = state.loadingMessage,
            error = state.error,
            onSelect = { id ->
                val selected = state.profiles.firstOrNull { it.id == id }
                if (selected != null) {
                    if (selected.username.isBlank() || selected.password.isBlank() || selected.activationCode.isBlank()) {
                        viewModel.selectProfile(id)
                        showLoginForNewProfile = true
                    } else {
                        showLoginForNewProfile = false
                        viewModel.selectProfile(id)
                    }
                }
            },
            onAdd = { name, avatarId ->
                viewModel.createAndActivateProfile(name, avatarId)
                showLoginForNewProfile = true
            },
            onUpdateAvatar = viewModel::updateProfileAvatar
        )
        else -> LoginScreen(
            isLoading = state.isLoading,
            error = state.error,
            loadingMessage = state.loadingMessage,
            onBack = if (showLoginForNewProfile) {
                { showLoginForNewProfile = false }
            } else {
                null
            },
            onConnectGolden = viewModel::connectGolden
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = Color(0xFF151922),
            titleContentColor = Color(0xFF9E20E8),
            textContentColor = Color(0xFFD7DAE0),
            title = { Text(stringResource(R.string.app_name), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = { Text("هل تريد الخروج من التطبيق؟ ستظل حساباتك وبيانات اشتراكك محفوظة.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    (context as? Activity)?.finish()
                }) { Text("خروج", color = Color(0xFF9E20E8)) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("البقاء في التطبيق", color = Color.White)
                }
            }
        )
    }
}
