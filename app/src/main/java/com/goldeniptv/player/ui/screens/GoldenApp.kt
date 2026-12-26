package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.ui.theme.WajedInk
import com.goldeniptv.player.ui.presentation.LoginRoute
import com.goldeniptv.player.ui.presentation.LoginLayoutPolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.goldeniptv.player.ui.presentation.EntryLoading
import com.goldeniptv.player.ui.presentation.entryLoading

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.goldeniptv.player.notifications.PanelNotice
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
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
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaRecency
import com.goldeniptv.player.data.model.CatalogueIndex
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.notifications.PanelInterface
import com.goldeniptv.player.notifications.PanelTicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.goldeniptv.player.ui.viewmodel.GoldenViewModel

@Composable
fun GoldenApp(viewModel: GoldenViewModel, pendingNoticeId: Int = 0, pendingWatch: Boolean = false, onNoticeConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var panelInterface by remember { mutableStateOf(PanelMessages.cachedInterface(context)) }
    var retrySignal by remember { mutableStateOf(0) }
    var checking by remember { mutableStateOf(false) }
    var firstCheckDone by remember { mutableStateOf(false) }
    // Check from app startup including the activation screen, independent of Xtream or a managed login.
    LaunchedEffect(lifecycle, retrySignal) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                checking = true
                var received = false
                try {
                    // A bounded first check avoids flashing the catalogue during an active mode,
                    // without adding a long network timeout to normal or offline startup.
                    val next = if (!firstCheckDone) withTimeoutOrNull(1500L) {
                        PanelMessages.refreshInterface(context)
                    } else PanelMessages.refreshInterface(context)
                    if (next != null) { panelInterface = next; received = true }
                }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Retain last verified status while the panel is unavailable. */ }
                finally { checking = false; firstCheckDone = true }
                val current = panelInterface.serviceStatus
                delay(if (current.active) {
                    if (current.remainingSeconds() == 0L) 3000L else 5000L
                } else if (!received) 5000L else 15000L)
            }
        }
    }
    val service = panelInterface.serviceStatus
    if (service.active) {
        // Uncompose the entire player/catalogue, rather than drawing a bypassable overlay.
        LaunchedEffect(Unit) {
            val current = viewModel.uiState.value
            if (current.selectedItem != null) viewModel.closePlayer()
            if (current.selectedSeries != null) viewModel.closeSeries()
            if (current.activeTab != "HOME") viewModel.setTab("HOME")
        }
        WajedServiceModeScreen(service, checking,
            onRetry = { if (!checking) retrySignal++ },
            onExit = { (context as? Activity)?.finish() })
    } else if (!firstCheckDone) {
        WajedStartupScreen(message = "جارٍ الاتصال باللوحة…", starting = true)
    } else {
        GoldenAppContent(viewModel, pendingNoticeId, pendingWatch, onNoticeConsumed, panelInterface)
    }
}

@Composable
private fun GoldenAppContent(viewModel: GoldenViewModel, pendingNoticeId: Int, pendingWatch: Boolean, onNoticeConsumed: () -> Unit, panelInterface: PanelInterface) {
    val state by viewModel.uiState
    val context = LocalContext.current
    val entryStarted = remember(state.activeProfileId) { android.os.SystemClock.elapsedRealtime() }
    LaunchedEffect(state.error, state.connected) {
        if (state.connected && state.error != null) {
            Toast.makeText(context, state.error.orEmpty(), Toast.LENGTH_LONG).show()
            viewModel.clearLoginError()
        }
    }
    val expiryLifecycle=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(expiryLifecycle,state.connected,state.activeProfileId,state.sourceName,state.xtreamUsername) {
        if(state.connected) expiryLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while(isActive) {
                viewModel.syncXtreamExpiry()
                delay(60_000L)
            }
        }
    }
    var movieDetails by remember(state.activeProfileId, state.connected) { mutableStateOf<com.goldeniptv.player.data.model.MediaItem?>(null) }
    var detailPlatform by rememberSaveable(state.activeProfileId, state.connected) { mutableStateOf("") }
    var detailPlatformRating by rememberSaveable(state.activeProfileId, state.connected) { mutableStateOf<Double?>(null) }
    LaunchedEffect(pendingNoticeId, state.connected, state.activeTab, state.selectedItem, state.selectedSeries) {
        if (pendingNoticeId > 0 && state.connected) {
            movieDetails = null
            detailPlatform = ""
            detailPlatformRating = null
            if (state.selectedItem != null) viewModel.closePlayer()
            if (state.selectedSeries != null) viewModel.closeSeries()
            if (state.activeTab != "HOME") viewModel.setTab("HOME")
        }
    }
    val tickerLifecycle = LocalLifecycleOwner.current.lifecycle
    val tickerLive = state.connected && state.selectedItem?.kind == MediaKind.LIVE
    var ticker by remember(state.activeProfileId, tickerLive) { mutableStateOf<PanelTicker?>(null) }
    var tickerVisible by remember(state.activeProfileId, tickerLive) { mutableStateOf(false) }
    var tickerIndex by remember(state.activeProfileId, tickerLive) { mutableStateOf(0) }
    LaunchedEffect(tickerLive, state.activeProfileId, tickerLifecycle) {
        if (tickerLive) tickerLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    ticker = try { PanelMessages.ticker(context) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { null }
                    delay(15_000L)
                }
            } finally { ticker = null }
        }
    }
    LaunchedEffect(ticker) {
        tickerVisible = false
        val campaign = ticker ?: return@LaunchedEffect
        tickerIndex = 0
        while (true) {
            tickerVisible = true
            delay(campaign.visibleSeconds * 1000L)
            if (campaign.gapSeconds > 0) {
                tickerVisible = false
                delay(campaign.gapSeconds * 1000L)
            }
            tickerIndex = (tickerIndex + 1) % campaign.messages.size
        }
    }
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val tv = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
        (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val playing = state.selectedItem != null
    // TV firmware may not render Android system notification banners. Keep the
    // authenticated inbox available even while the player or settings is open.
    val outsideHome = playing || state.selectedSeries != null ||
        state.activeTab in setOf("EPG", "HISTORY", "PROFILES", "SETTINGS")
    var tvNotice by remember(state.activeProfileId) { mutableStateOf<PanelNotice?>(null) }
    val noticeLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(tv, state.connected, outsideHome, state.activeProfileId, noticeLifecycle) {
        tvNotice = null
        if (!tv || !state.connected || !outsideHome) return@LaunchedEffect
        val seen = context.getSharedPreferences("wajed_panel_seen_" + state.activeProfileId, android.content.Context.MODE_PRIVATE)
        noticeLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                try {
                    val notice = PanelMessages.notices(context).firstOrNull {
                        (it.popup || it.requestFulfilled) && !seen.getBoolean("notice_" + it.id, false) &&
                            !seen.getBoolean("tv_preview_" + it.id, false)
                    }
                    if (notice != null) {
                        seen.edit().putBoolean("tv_preview_" + notice.id, true).apply()
                        tvNotice = notice
                        delay(6_000L)
                        tvNotice = null
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Network failure: retry without interrupting playback. */ }
                delay(15_000L)
            }
        }
    }
    var refreshBanner by remember(state.activeProfileId) { mutableStateOf<String?>(null) }
    LaunchedEffect(state.catalogueRefreshStatus, state.activeTab, state.connected, state.fullscreenCatalogueRefresh, state.isLoading) {
        refreshBanner = null
        if (state.connected && state.activeTab == "HOME" && !state.fullscreenCatalogueRefresh) {
            refreshBanner = state.catalogueRefreshStatus
            if (refreshBanner != null && !state.isLoading) {
                delay(5_000L)
                refreshBanner = null
            }
        }
    }
    val entry = entryLoading(state.startupReady, state.connected, state.isLoading)
    val startupLoading = entry != EntryLoading.NONE
    val restarting = state.connected && state.fullscreenCatalogueRefresh
    val catalogueState = key(state.activeProfileId, state.connected) { rememberSaveableStateHolder() }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showLoginForNewProfile by rememberSaveable { mutableStateOf(false) }
    var loginRoute by rememberSaveable { mutableStateOf(LoginRoute.CHOICE) }
    val loginDraft = remember(state.activeProfileId) { LoginDraft() }
    val picking = !showLoginForNewProfile && (state.profiles.size > 1 || state.profiles.any {
        it.username.isNotBlank() && it.password.isNotBlank() && it.activationCode.isNotBlank()
    })
    val loginVisible = !state.connected && !startupLoading && !picking
    val pickerVisible = !state.connected && !startupLoading && picking
    val immersive = (state.connected || startupLoading || loginVisible || pickerVisible) &&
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
    val owner = LocalLifecycleOwner.current
    val watching = loginRoute.shouldWatchPairing(state.startupReady, state.connected, state.remoteSession, picking)
    val connectedNow by rememberUpdatedState(state.connected)
    var pairingStatus by remember { mutableStateOf("جارٍ الاتصال باللوحة…") }
    var pairingCheck by remember { mutableStateOf("") }
    LaunchedEffect(owner, watching, state.activeProfileId) {
        if (!watching) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var waitMs = 3000L
            while (isActive) {
                try {
                    val reply = DeviceEnrollment.poll(context.applicationContext)
                    pairingCheck = reply.check
                    pairingStatus = when (reply.state) {
                        "ready" -> "وصلت قائمة جديدة"
                        "waiting" -> "متصل · في انتظار القائمة"
                        "conflict" -> "اطلب فك الربط القديم من اللوحة"
                        "unavailable" -> "خدمة التفعيل غير مهيّأة على اللوحة"
                        "busy" -> "الخدمة مشغولة · سنعيد الاتصال"
                        else -> "تعذّر الاتصال باللوحة"
                    }
                    if (reply.state == "ready") viewModel.receiveDelivery(reply)
                    waitMs = when (reply.state) {
                        "ready" -> 800L
                        "waiting" -> if (connectedNow) 10000L else 3000L
                        else -> 15000L
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    pairingStatus = "تعذّر الاتصال · سنحاول مجددًا"
                    waitMs = (waitMs * 2).coerceIn(5000L,30000L)
                }
                delay(waitMs)
            }
        }
    }
    LaunchedEffect(state.partialNotice) {
        state.partialNotice?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.dismissPartialNotice()
        }
    }
    LaunchedEffect(state.connected) {
        if (state.connected) { loginDraft.clear(); showLoginForNewProfile = false; loginRoute = LoginRoute.CHOICE }
    }

    // When a newly created/selected profile is on the credential screen,
    // Android Back must return to the profile chooser instead of trapping the user.
    BackHandler(enabled = !state.connected && !state.isLoading && (showLoginForNewProfile || loginRoute != LoginRoute.CHOICE)) {
        if (loginRoute != LoginRoute.CHOICE) {
            loginRoute = LoginRoute.CHOICE
            viewModel.clearLoginError()
        } else showLoginForNewProfile = false
    }

    BackHandler(enabled = state.connected) {
        when {
            restarting -> Unit
            state.selectedItem != null -> viewModel.closePlayer()
            state.selectedSeries != null -> viewModel.closeSeries()
            movieDetails != null -> movieDetails = null
            state.activeTab != "HOME" -> viewModel.setTab("HOME")
            else -> showExitDialog = true
        }
    }

    // This cache lives above the tab state holder. It is not keyed by tab, favorites or history.
    // Leaving Settings re-reads hidden categories and the provider sort preference.
    val snapshot = state
    val indexing = snapshot.connected
    val locked = snapshot.parentalEnabled && !snapshot.parentalUnlocked
    val source = snapshot.items.firstOrNull()?.sourceKey.orEmpty()
    // Keep the index while Settings is open, and invalidate only when an actual
    // visibility/sort input changes. No full rebuild on a visit to Settings alone.
    val cataloguePreferences = remember(snapshot.activeTab == "SETTINGS", snapshot.activeProfileId, source, indexing) {
        PlayerPreferences.read(context).liveSort to
            PlayerPreferences.hiddenCategories(context, snapshot.activeProfileId, source)
    }
    // Keep the last prepared catalogue during a background refresh; clear only on account/filter changes.
    val catalogueSlot = remember(snapshot.activeProfileId,source,locked,indexing,cataloguePreferences) {
        mutableStateOf<CatalogueIndex?>(null)
    }
    var preparedFor by remember(catalogueSlot){mutableStateOf<List<com.goldeniptv.player.data.model.MediaItem>?>(null)}
    LaunchedEffect(catalogueSlot,snapshot.items) {
        if (indexing) {
            catalogueSlot.value = withContext(Dispatchers.Default) {
                viewModel.prepareCatalogue(snapshot, cataloguePreferences.first)
            }
            preparedFor=snapshot.items
        }
    }
    val prepared = catalogueSlot.value
    var reportedEntry by remember(state.activeProfileId, state.connected) { mutableStateOf(false) }
    LaunchedEffect(prepared != null, state.connected) {
        if (state.connected && prepared != null && !reportedEntry) {
            reportedEntry = true
            com.goldeniptv.player.notifications.ExperienceReports.send(context, "startup",
                org.json.JSONObject().put("startup_ms", android.os.SystemClock.elapsedRealtime() - entryStarted))
        }
    }
    LaunchedEffect(restarting, state.isLoading, preparedFor, snapshot.items) {
        if (restarting && !state.isLoading && prepared != null && preparedFor==snapshot.items) viewModel.finishRestartRefresh()
    }
    val tmdb = rememberTmdbCatalogue(prepared?.visible.orEmpty(),
        state.connected && prepared!=null,
        state.activeProfileId,
        visibilityScope = catalogueSlot,
        fastSync = state.activeTab == "PLATFORMS",
        onRefreshSubscription = viewModel::refreshAutomaticCatalogue)
    LaunchedEffect(state.connected,tickerLifecycle,state.activeProfileId) {
        if(state.connected)tickerLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(8_000L)
            while(isActive){
                com.goldeniptv.player.notifications.ExperienceReports.send(context, "heartbeat")
                viewModel.refreshAutomaticIfStale()
                delay(60_000L + kotlin.random.Random.nextLong(0L, 8000L))
            }
        }
    }
    val liveHandoff = remember(state.activeProfileId, state.connected) { LivePlayerHandoff() }
    val liveSound = remember(state.activeProfileId, state.connected) { PlayerSoundState() }
    DisposableEffect(liveHandoff) { onDispose { liveHandoff.clear() } }
    CompositionLocalProvider(LocalLivePlayerHandoff provides liveHandoff, LocalContentCounts provides panelInterface.contentCounts) {
    // The login screen owns IME accommodation. safeDrawing also contains IME,
    // which can retain keyboard insets during a tab switch and crush the remote form.
    val drawingInsets = if (loginVisible || pickerVisible) {
        val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val horizontal = LoginLayoutPolicy.symmetricHorizontalInset(
            safe.getLeft(density, direction), safe.getRight(density, direction)
        )
        WindowInsets(left = horizontal, right = horizontal,
            top = safe.getTop(density), bottom = safe.getBottom(density))
    } else WindowInsets.safeDrawing
    Box(Modifier.fillMaxSize().background(if (!state.connected || startupLoading || restarting) wajedPremiumBrush() else wajedStageBrush())) {
        // Keep the artwork outside the safe-area container so it reaches every edge.
        if (loginVisible || pickerVisible) Image(painterResource(
            if (pickerVisible) R.drawable.wajed_premium_profile_backdrop else R.drawable.wajed_gulf_login_background), null,
            Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter)
        Box(Modifier.fillMaxSize().then(
            if (loginVisible || pickerVisible || (!playing && !immersive)) Modifier.windowInsetsPadding(drawingInsets) else Modifier
        )) {
    when {
        restarting -> WajedStartupScreen(message = state.loadingMessage ?: "جارٍ تجهيز المحتوى للعرض…", starting = false)
        startupLoading -> WajedStartupScreen(
            message = state.loadingMessage,
            starting = entry == EntryLoading.STARTUP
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
                WajedStartupScreen(message = "فتح المشغل الخارجي", contentLoading = false)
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

            val liveSection = if (playingItem.kind == MediaKind.LIVE) prepared?.get("LIVE") else null
            val channelPrograms = remember(snapshot.epgPrograms, originalItem.epgId, originalItem.kind, locked) {
                mutableStateOf<List<EpgProgram>>(emptyList())
            }
            LaunchedEffect(channelPrograms) {
                if (playingItem.kind == MediaKind.LIVE && originalItem.epgId.isNotBlank()) {
                    channelPrograms.value = withContext(Dispatchers.Default) {
                        viewModel.playbackEpg(snapshot, originalItem.epgId)
                    }
                }
            }
            var liveBrowserOpen by remember { mutableStateOf(false) }
            key(playingItem.sourceKey, playingItem.id, playingItem.streamUrl) {
                PlayerScreen(
                    item = playingItem,
                    resumePositionMs = state.resumePositionMs,
                    reportingHostId = viewModel.playbackReportHostId(playingItem),
                    onProgress = { position, duration ->
                        viewModel.saveProgress(originalItem, position, duration)
                    },
                    onBack = viewModel::closePlayer,
                    onClearProgress = viewModel::clearProgress,
                    onCompleted = viewModel::completePlayback,
                    nextEpisode = nextEpisode,
                    onPlayNext = viewModel::play,
                    onZap = viewModel::zapLive,
                    liveSection = liveSection,
                    previousLive = snapshot.previousLiveItem?.let { liveSection?.current(it) },
                    channelPrograms = channelPrograms.value,
                    onLivePick = viewModel::playLive,
                    onExitLive = { viewModel.closePlayer(); viewModel.setTab("HOME") },
                    liveBrowserOpen = liveBrowserOpen,
                    onLiveBrowserOpen = { liveBrowserOpen = it },
                    favorite = viewModel.favoriteKey(originalItem) in snapshot.favoriteKeys,
                    onFavorite = { viewModel.toggleFavorite(originalItem) },
                    ticker = ticker?.takeIf { tickerVisible }?.let { campaign ->
                        campaign.messages.getOrNull(tickerIndex)?.let { campaign.copy(messages = listOf(it)) }
                    },
                    soundState = liveSound
                )
            }
            }
        }
        state.connected && movieDetails != null -> {
            val item = requireNotNull(movieDetails)
            MediaDetailsScreen(item, viewModel::mediaDetails, viewModel.favoriteKey(item) in state.favoriteKeys,
                { viewModel.toggleFavorite(item) }, { viewModel.play(item) }, { movieDetails = null }, platformKey = if (state.activeTab == "PLATFORMS") detailPlatform else "",
                platformRating = if (state.activeTab == "PLATFORMS") detailPlatformRating else null)
        }
        state.selectedSeries != null -> SeriesScreen(
            series = state.selectedSeries!!,
            loadDetails = viewModel::mediaDetails,
            episodes = state.episodes,
            watchedEpisodeIds = state.watchedEpisodeIds,
            loading = state.isLoadingEpisodes,
            failure = state.episodeError,
            onRetry = { state.selectedSeries?.let(viewModel::openSeries) },
            onBack = viewModel::closeSeries,
            onPlay = viewModel::play,
            platformKey = if (state.activeTab == "PLATFORMS") detailPlatform else "",
            platformRating = if (state.activeTab == "PLATFORMS") detailPlatformRating else null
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
            history = remember(snapshot.history, catalogueSlot) { viewModel.visibleHistory() },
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
            onEdit = viewModel::updateProfileDetails,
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
        state.connected && state.activeTab == "PLATFORMS" -> {
            if (prepared == null) WajedStartupScreen(message = null)
            else catalogueState.SaveableStateProvider("PLATFORMS") {
                PlatformsScreen(prepared.visible, tmdb, onOpen = { item, platform, rating ->
                    detailPlatform = platform
                    detailPlatformRating = rating
                    if (item.kind == MediaKind.SERIES && item.streamUrl.isBlank()) viewModel.openSeries(item)
                    else if (item.kind == MediaKind.MOVIE) movieDetails = item
                    else viewModel.play(item)
                }, onBack = { viewModel.setTab("HOME") })
            }
        }
        state.connected -> catalogueState.SaveableStateProvider(state.activeTab) {
            val tab = snapshot.activeTab
            val section = prepared?.get(tab)
            val latestSlot = remember(prepared) {
                mutableStateOf<List<com.goldeniptv.player.data.model.MediaItem>?>(null)
            }
            if (tab == "LATEST" && prepared != null) {
                LaunchedEffect(prepared) {
                    latestSlot.value = withContext(Dispatchers.Default) {
                        MediaRecency.newestFirst(prepared.visible.filter {
                            (it.kind == MediaKind.MOVIE || it.kind == MediaKind.SERIES) && it.catalogueTimestampMs > 0L
                        })
                    }
                }
            }
            if ((prepared == null && tab in listOf("LIVE", "MOVIES", "SERIES", "LATEST")) ||
                (tab == "LATEST" && latestSlot.value == null)) {
                WajedStartupScreen(message = null)
                return@SaveableStateProvider
            }
            val visibleCatalogue = when (tab) {
                "HOME", "REQUESTS" -> prepared?.visible.orEmpty()
                "LATEST" -> latestSlot.value.orEmpty()
                "FAVORITES" -> remember(snapshot.favoriteItems, catalogueSlot) { viewModel.visibleFavorites(snapshot) }
                else -> section?.items.orEmpty()
            }
            HomeScreen(
            state = state,
            panelInterface = panelInterface,
            section = section,
            epgPrograms = if (tab == "LIVE" || tab == "FAVORITES") remember(snapshot.epgPrograms, locked) {
                viewModel.visibleEpgPrograms()
            } else emptyList(),
            visibleItems = visibleCatalogue,
            favoriteKey = viewModel::favoriteKey,
            onTab = viewModel::setTab,
            onSelect = { item ->
                detailPlatform = ""
                detailPlatformRating = null
                if (item.kind == MediaKind.SERIES && item.streamUrl.isBlank()) viewModel.openSeries(item)
                else if (item.kind == MediaKind.MOVIE && tab != "REQUESTS") movieDetails = item
                else viewModel.play(item)
            },
            onLiveOpen = viewModel::playLive,
            onResume = viewModel::play,
            onFavorite = viewModel::toggleFavorite,
            onLogout = viewModel::disconnect,
            onRestart = viewModel::restartSession,
            onManagedPlaylist = viewModel::loadManagedPlaylist,
            noticeCatalogue = prepared?.visible.orEmpty(),
            pendingNoticeId = if (tab == "HOME") pendingNoticeId else 0,
            pendingWatch = pendingWatch,
            onNoticeWatch = { item, season, episode ->
                if (item.kind == MediaKind.SERIES) viewModel.openSeriesForNotice(item, season, episode)
                else viewModel.play(item)
            },
            onNoticeConsumed = onNoticeConsumed,
            onRefreshCatalogue = viewModel::refreshSettingsCatalogue,
            history = remember(snapshot.history, catalogueSlot) { viewModel.visibleHistory() },
            parentalEnabled = state.parentalEnabled,
            parentalUnlocked = state.parentalUnlocked,
            onUnlockParental = viewModel::unlockParental,
            onLockParental = viewModel::lockParental
        ) }
        picking -> ProfilePickerScreen(
            profiles = state.profiles,
            activeProfileId = state.activeProfileId,
            isLoading = state.isLoading,
            loadingMessage = state.loadingMessage,
            error = state.error,
            onBack = {
                loginRoute = LoginRoute.CHOICE
                showLoginForNewProfile = true
                viewModel.clearLoginError()
            },
            onSelect = { id ->
                val selected = state.profiles.firstOrNull { it.id == id }
                if (selected != null) {
                    if (selected.username.isBlank() || selected.password.isBlank() || selected.activationCode.isBlank()) {
                        viewModel.selectProfile(id)
                        loginRoute = LoginRoute.CHOICE
                        showLoginForNewProfile = true
                    } else {
                        showLoginForNewProfile = false
                        viewModel.selectProfile(id)
                    }
                }
            },
            onAdd = { name, avatarId ->
                viewModel.createAndActivateProfile(name, avatarId)
                loginRoute = LoginRoute.CHOICE
                showLoginForNewProfile = true
            },
            onUpdateProfile = viewModel::updateProfileDetails
        )
        else -> Crossfade(targetState = loginRoute, animationSpec = tween(140), label = "login-entry") { route ->
            if (route == LoginRoute.CHOICE) {
                LoginChoiceScreen(error = state.error, onDismissError = viewModel::clearLoginError, onChoose = { if (loginRoute == route) {
                    viewModel.clearLoginError()
                    loginRoute = it
                } })
            } else {
                LoginScreen(
                    draft = loginDraft,
                    manual = route == LoginRoute.MANUAL,
                    onBack = { if (loginRoute == route) {
                        loginRoute = LoginRoute.CHOICE
                        viewModel.clearLoginError()
                    } },
                    status = pairingStatus,
                    checkCode = pairingCheck,
                    error = state.error,
                    onSaved = { if (loginRoute == route) viewModel.reopenDelivery() },
                    onConnectGolden = { name, password, activation ->
                        if (loginRoute == route) viewModel.connectGolden(name, password, activation)
                    }
                )
            }
        }
    }

    }
        refreshBanner?.takeIf { !playing && !restarting && state.activeTab == "HOME" }?.let { message ->
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp).widthIn(max = 440.dp),
                color = Color(0xF0261636), shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.amber)
            ) {
                androidx.compose.foundation.layout.Row(
                    Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isLoading) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.padding(end = 10.dp), color = WajedInk.amber, strokeWidth = 2.dp
                        )
                    }
                    Text(message, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
        tvNotice?.takeUnless { restarting }?.let { notice ->
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(20.dp).widthIn(max = 360.dp),
                color = Color(0xF0261636), shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, WajedInk.amber)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("WAJED PLAY · إشعار جديد", color = WajedInk.amber, fontSize = 12.sp)
                    Text(notice.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2)
                    Text(notice.body, color = Color.White.copy(alpha = .85f), fontSize = 13.sp, maxLines = 3)
                }
            }
        }
    }
    } // Live player handoff provider

    if (showExitDialog) {
        PremiumHomeConfirmation(
            action = HomeConfirmationAction.EXIT,
            onDismiss = { showExitDialog = false },
            onConfirm = {
                showExitDialog = false
                (context as? Activity)?.finish()
            }
        )
    }
}



