package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.goldeniptv.player.R
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.core.settings.ExternalPlayer
import com.goldeniptv.player.core.settings.resolveLiveFormat
import android.widget.Toast
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.ui.viewmodel.GoldenViewModel

@Composable
fun GoldenApp(viewModel: GoldenViewModel) {
    val state by viewModel.uiState
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val tv = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
        (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val playing = state.selectedItem != null
    val startupLoading = !state.startupReady || (!state.connected && state.isLoading)
    val immersive = (state.connected || startupLoading) &&
        (tv || configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
    // The player owns its own system-bar controller. Restore catalogue policy
    // after leaving the player; preserve status/navigation bars in portrait.
    LaunchedEffect(immersive, playing, view) {
        if (!playing) (context as? Activity)?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, view)
            if (immersive) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val catalogueState = key(state.activeProfileId, state.connected) { rememberSaveableStateHolder() }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showLoginForNewProfile by rememberSaveable { mutableStateOf(false) }
    var manualLogin by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.partialNotice) {
        state.partialNotice?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.dismissPartialNotice()
        }
    }
    LaunchedEffect(state.connected) {
        if (state.connected) { showLoginForNewProfile = false; manualLogin = false }
    }

    // When a newly created/selected profile is on the credential screen,
    // Android Back must return to the profile chooser instead of trapping the user.
    BackHandler(enabled = !state.connected && !state.isLoading && (showLoginForNewProfile || manualLogin)) {
        if (manualLogin) manualLogin = false else showLoginForNewProfile = false
    }

    BackHandler(enabled = state.connected) {
        when {
            state.selectedItem != null -> viewModel.closePlayer()
            state.selectedSeries != null -> viewModel.closeSeries()
            state.activeTab != "HOME" -> viewModel.setTab("HOME")
            else -> showExitDialog = true
        }
    }

    val liveHandoff = remember(state.activeProfileId, state.connected) { LivePlayerHandoff() }
    DisposableEffect(liveHandoff) { onDispose { liveHandoff.clear() } }
    CompositionLocalProvider(LocalLivePlayerHandoff provides liveHandoff) {
    Box(Modifier.fillMaxSize().background(wajedStageBrush())
        .then(if (playing || immersive) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))) {
    when {
        (!state.startupReady || (startupLoading && !manualLogin)) -> WajedStartupScreen(
            message = if (!state.startupReady) "جارٍ تجهيز التطبيق" else state.loadingMessage
        )
        state.selectedItem != null -> {
            val originalItem = requireNotNull(state.selectedItem)
            val playerPrefs = remember(originalItem) { PlayerPreferences.read(context) }
            val playingItem = remember(originalItem, playerPrefs.liveFormat) { resolveLiveFormat(originalItem, playerPrefs.liveFormat) }
            var internalPlayback by remember(originalItem) { mutableStateOf(playerPrefs.externalPlayer == ExternalPlayer.INTERNAL) }
            if (!internalPlayback) {
                LaunchedEffect(originalItem, playerPrefs.externalPlayer) {
                    liveHandoff.clear()
                    if (openExternalPlayer(context, playingItem, playerPrefs.externalPlayer)) viewModel.closePlayer()
                    else {
                        Toast.makeText(context, "المشغل الخارجي غير متاح؛ سيتم استخدام مشغل واجد", Toast.LENGTH_LONG).show()
                        internalPlayback = true
                    }
                }
                WajedStartupScreen(message = "فتح المشغل الخارجي")
            } else {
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
                reportingHostId = viewModel.playbackReportHostId(playingItem),
                onProgress = { position, duration ->
                    viewModel.saveProgress(originalItem, position, duration)
                },
                onBack = viewModel::closePlayer,
                onClearProgress = viewModel::clearProgress,
                onCompleted = viewModel::clearProgress,
                nextEpisode = nextEpisode,
                onPlayNext = viewModel::play
            )
            }
        }
        state.selectedSeries != null -> SeriesScreen(
            series = state.selectedSeries!!,
            episodes = state.episodes,
            loading = state.isLoadingEpisodes,
            failure = state.episodeError,
            onRetry = { state.selectedSeries?.let(viewModel::openSeries) },
            onBack = viewModel::closeSeries,
            onPlay = viewModel::play
        )
        state.connected && state.activeTab == "EPG" -> EpgScreen(
            channels = viewModel.visibleLiveChannels(),
            programs = viewModel.visibleEpgPrograms(),
            onBack = { viewModel.setTab("HOME") },
            onRefresh = viewModel::refreshEpg,
            status = state.guideStatus,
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
            onRestoreBackup = viewModel::restoreBackup,
            catalogue = remember(state.items, state.parentalEnabled, state.parentalUnlocked) { viewModel.configurableCategories() },
            onClearHistoryKind = viewModel::clearHistoryForKind,
            onRefreshCatalogue = viewModel::refreshSettingsCatalogue,
            refreshStatus = state.catalogueRefreshStatus,
            historyClearStatus = state.historyClearStatus,
            refreshing = state.isLoading
        )
        state.connected -> catalogueState.SaveableStateProvider(state.activeTab) {
            val visibleCatalogue = remember(state.items, state.activeTab, state.favoriteItems,
                state.parentalEnabled, state.parentalUnlocked) { viewModel.visibleItems() }
            HomeScreen(
            state = state,
            epgPrograms = viewModel.visibleEpgPrograms(),
            visibleItems = visibleCatalogue,
            favoriteKey = viewModel::favoriteKey,
            onTab = viewModel::setTab,
            onSelect = { item ->
                if (item.kind == MediaKind.SERIES && item.streamUrl.isBlank()) viewModel.openSeries(item)
                else viewModel.play(item)
            },
            onFavorite = viewModel::toggleFavorite,
            onLogout = viewModel::disconnect,
            onRestart = viewModel::restartSession,
            history = viewModel.visibleHistory(),
            parentalEnabled = state.parentalEnabled,
            parentalUnlocked = state.parentalUnlocked,
            onUnlockParental = viewModel::unlockParental,
            onLockParental = viewModel::lockParental
        ) }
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
        manualLogin -> LoginScreen(
            isLoading = state.isLoading,
            error = state.error,
            loadingMessage = state.loadingMessage,
            onBack = { manualLogin = false },
            onConnectGolden = viewModel::connectGolden
        )
        else -> ActivationScreen(
            onManual = { manualLogin = true },
            onBack = if (showLoginForNewProfile) ({ showLoginForNewProfile = false }) else null,
            onApproved = viewModel::connectGolden,
            error = state.error
        )
    }

    }

    } // Live player handoff provider

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = WajedInk.panel,
            titleContentColor = WajedInk.violet,
            textContentColor = WajedInk.text,
            title = { Text(stringResource(R.string.app_name), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = { Text("هل تريد الخروج من التطبيق؟ ستظل حساباتك وبيانات اشتراكك محفوظة.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    (context as? Activity)?.finish()
                }) { Text("خروج", color = WajedInk.violet) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("البقاء في التطبيق", color = Color.White)
                }
            }
        )
    }
}
