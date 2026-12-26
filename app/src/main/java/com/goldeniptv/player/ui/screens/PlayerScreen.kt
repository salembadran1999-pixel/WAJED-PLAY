package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.data.model.ProviderLinks
import com.goldeniptv.player.ui.theme.WajedInk

import android.app.Activity
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.notifications.LiveRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.MediaRouteButton
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder
import com.goldeniptv.player.R
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.notifications.PlaybackEvidence
import com.goldeniptv.player.notifications.PlaybackReportClient
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.CatalogueSection
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val PlayerGold = WajedInk.amber

internal class PlayerSoundState(var muted: Boolean = false)
private val PlayerPanel = Color(0xE6101422)

@OptIn(UnstableApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerScreen(
    item: MediaItem,
    resumePositionMs: Long,
    onProgress: (Long, Long) -> Unit,
    onBack: () -> Unit,
    onClearProgress: (MediaItem) -> Unit = {},
    onCompleted: (MediaItem) -> Unit = {},
    nextEpisode: MediaItem? = null,
    onPlayNext: (MediaItem) -> Unit = {},
    reportingHostId: Int? = null,
    onZap: (Int) -> Unit = {},
    liveSection: CatalogueSection? = null,
    previousLive: MediaItem? = null,
    channelPrograms: List<EpgProgram> = emptyList(),
    onLivePick: (MediaItem, List<MediaItem>) -> Unit = { _, _ -> },
    onExitLive: () -> Unit = onBack,
    liveBrowserOpen: Boolean = false,
    onLiveBrowserOpen: (Boolean) -> Unit = {},
    favorite: Boolean = false,
    onFavorite: () -> Unit = {},
    ticker: com.goldeniptv.player.notifications.PanelTicker? = null,
    soundState: PlayerSoundState
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val view = LocalView.current
    val tv = WajedRemoteMode()
    val transportFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val resizeFocus = remember { FocusRequester() }
    val timelineFocus = remember { FocusRequester() }
    val topControlsFocus = remember { FocusRequester() }
    val unlockFocus = remember { FocusRequester() }
    var nativePlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var remoteActivity by remember { mutableStateOf(0L) }
    val preferences = remember(context) { PlayerPreferences.read(context) }
    val liveHandoff = LocalLivePlayerHandoff.current
    val isLive = item.kind == MediaKind.LIVE
    val warm = remember(item.sourceKey, item.id, item.streamUrl) { liveHandoff?.take(item) }
    val playback = remember(item.sourceKey, item.id, item.streamUrl) {
        createPlayback(context, warm?.player, isLive)
    }
    val player = playback.player
    val reuseWarm = remember(playback) {
        warm?.player === playback.localPlayer && player.deviceInfo.playbackType == 0 &&
            playback.localPlayer.currentMediaItem?.localConfiguration?.uri?.toString() == ProviderLinks.preferred(item).streamUrl &&
            playback.localPlayer.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING) &&
            playback.localPlayer.playerError == null
    }

    var playbackError by remember(item.streamUrl) { mutableStateOf(false) }
    var muted by remember(player) { mutableStateOf(soundState.muted || (reuseWarm && warm?.muted == true)) }
    var audioWarning by remember(player) { mutableStateOf(currentAudioWarning(player)) }
    var resizeMode by remember(context) { mutableStateOf(preferences.resizeMode) }
    var resizeMenuExpanded by remember { mutableStateOf(false) }
    var resizeNotice by remember { mutableStateOf<String?>(null) }
    var resizeNoticeVersion by remember { mutableStateOf(0) }
    fun cycleResize() {
        resizeMode = PlaybackBufferPolicy.nextResize(resizeMode)
        PlayerPreferences.saveResizeMode(context, resizeMode)
        resizeNotice = PlaybackBufferPolicy.resizeLabel(resizeMode)
        resizeNoticeVersion++
        remoteActivity++
    }
    LaunchedEffect(resizeNoticeVersion) {
        if (resizeNotice != null) { delay(1_500L); resizeNotice = null }
    }
    var fullscreen by remember { mutableStateOf(true) }
    var controlsVisible by remember(player) { mutableStateOf(!isLive && !reuseWarm) }
    var controlsLocked by remember { mutableStateOf(false) }
    val quickMenuOpen = isLive && liveBrowserOpen
    var numberDigits by remember(player) { mutableStateOf("") }
    var programNow by remember(player) { mutableStateOf(System.currentTimeMillis()) }
    val currentQueue = remember(liveSection, item.categoryKey) { liveSection?.category(item.categoryKey).orEmpty() }

    fun showQuickMenu() {
        numberDigits = ""
        controlsVisible = false
        controlsLocked = false
        resizeMenuExpanded = false
        onLiveBrowserOpen(true)
    }
    fun hideQuickMenu() { onLiveBrowserOpen(false) }
    fun backFromLive() {
        if (quickMenuOpen) {
            onLiveBrowserOpen(false)
            onExitLive()
        } else showQuickMenu()
    }
    fun chooseLive(target: MediaItem, queue: List<MediaItem>) {
        numberDigits = ""
        // Preserve the browser across channel changes; selecting the active channel expands it.
        if (sameLiveChannel(target, item)) hideQuickMenu() else onLivePick(target, queue)
    }
    fun confirmNumber() {
        val digits = numberDigits
        numberDigits = ""
        val selected = numberedLiveChannel(currentQueue, digits)
        if (selected != null) chooseLive(selected, currentQueue)
        else Toast.makeText(context, "رقم قناة غير متاح", Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(numberDigits, currentQueue) {
        if (numberDigits.isNotEmpty()) {
            delay(1100L)
            confirmNumber()
        }
    }
    LaunchedEffect(isLive) {
        if (isLive) while (isActive) {
            programNow = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }
    var wantsPlayback by remember(player) { mutableStateOf(player.playWhenReady) }
    var isBuffering by remember(player) {
        mutableStateOf(player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE)
    }
    var positionMs by remember(player) { mutableStateOf(0L) }
    var durationMs by remember(player) { mutableStateOf(0L) }
    var bufferedPositionMs by remember(player) { mutableStateOf(0L) }
    val bufferEndpoint = remember(player) { BufferedEndpointFilter() }
    var timelineFocused by remember(player) { mutableStateOf(false) }
    var liveBufferMs by remember(player) { mutableStateOf(0L) }
    var scrubPosition by remember(player) { mutableStateOf<Long?>(null) }
    val latestNextEpisode by rememberUpdatedState(nextEpisode)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnCompleted by rememberUpdatedState(onCompleted)
    fun togglePlayback() {
        if (player.playWhenReady) player.pause() else player.play()
    }
    fun seekBy(delta: Long) {
        if (!player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) return
        player.seekTo(PlaybackSeekPolicy.relative(player.currentPosition, delta, player.duration))
    }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun readVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return if (muted) 0 else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }
    var volumePercent by remember(player) { mutableStateOf(readVolumePercent()) }
    val originalBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    var brightness by remember(activity) { mutableStateOf(originalBrightness.takeIf { it >= 0f } ?: .5f) }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window -> window.attributes = window.attributes.apply { screenBrightness = originalBrightness } }
        }
    }
    fun adjustBrightness(value: Float) {
        brightness = value.coerceIn(.05f, 1f)
        activity?.window?.let { window -> window.attributes = window.attributes.apply { screenBrightness = brightness } }
    }
    fun setVolumeFraction(value: Float) {
        if (audioManager.isVolumeFixed) return
        runCatching {
            if (muted && value > 0f && player.isCommandAvailable(Player.COMMAND_SET_VOLUME)) {
                muted = false
                soundState.muted = false
                player.volume = 1f
            }
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max + .5f).toInt().coerceIn(0, max), 0)
            volumePercent = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
        }
    }
    var videoSize by remember(player) { mutableStateOf(player.videoSize) }
    LaunchedEffect(controlsVisible) { if (controlsVisible) volumePercent = readVolumePercent() }
    var volumeVisible by remember { mutableStateOf(false) }
    var volumeEvent by remember { mutableStateOf(0L) }
    var channelBanner by remember(item.streamUrl) { mutableStateOf(isLive) }
    fun showVolume() {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volumePercent = if (muted) 0 else (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max)
        volumeVisible = true
        volumeEvent++
    }
    fun setMuted(value: Boolean) {
        if (player.isCommandAvailable(Player.COMMAND_SET_VOLUME)) {
            muted = value
            soundState.muted = value
            player.volume = if (value) 0f else 1f
            showVolume()
        }
    }
    fun changeVolume(direction: Int): Boolean {
        if (audioManager.isVolumeFixed) return false
        return runCatching {
            if (direction > 0 && muted) setMuted(false)
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
            showVolume()
            true
        }.getOrDefault(false)
    }
    fun handleQuickKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || controlsLocked) return false
        if (isLive && !quickMenuOpen) {
            val digit = when (event.keyCode) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> event.keyCode - KeyEvent.KEYCODE_0
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> event.keyCode - KeyEvent.KEYCODE_NUMPAD_0
                else -> null
            }
            if (digit != null && currentQueue.isNotEmpty()) {
                if (event.repeatCount == 0) numberDigits = (if (numberDigits.length >= 5) "" else numberDigits) + digit
                return true
            }
            if (numberDigits.isNotEmpty() && event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                if (event.repeatCount == 0) confirmNumber()
                return true
            }
        }
        if (isLive && event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.repeatCount == 0) {
                backFromLive()
            }
            return true
        }
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> changeVolume(1)
            KeyEvent.KEYCODE_VOLUME_DOWN -> changeVolume(-1)
            KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> {
                if (event.repeatCount == 0 && player.isCommandAvailable(Player.COMMAND_SET_VOLUME)) {
                    setMuted(!muted); true
                } else false
            }
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                if (!isLive) false else {
                    if (event.repeatCount == 0) onZap(if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP) 1 else -1)
                    true
                }
            }
            else -> false
        }
    }
    LaunchedEffect(volumeEvent) {
        if (volumeVisible) { delay(1500); volumeVisible = false }
    }
    LaunchedEffect(item.streamUrl) {
        if (isLive) { delay(2200); channelBanner = false }
    }
    var showResumePrompt by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(resumePositionMs > 5_000L)
    }
    var playbackCompleted by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(false)
    }
    var showNextEpisodePrompt by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(false)
    }
    var nextEpisodeCountdown by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(10)
    }
    var autoPlayCancelled by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(false)
    }

    // First Back opens the live browser; second Back exits to Home. VOD is unchanged.
    BackHandler(enabled = true) {
        when {
            showResumePrompt -> onBack()
            showNextEpisodePrompt -> {
                showNextEpisodePrompt = false
                autoPlayCancelled = true
            }
            isLive -> backFromLive()
            !controlsVisible -> controlsVisible = true
            fullscreen -> fullscreen = false
            else -> onBack()
        }
    }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, player) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP &&
                player.deviceInfo.playbackType == 0) {
                player.pause()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // GoldenApp restores the bar policy after leaving playback. Do not reveal
    // the bars between two live channels (that causes a visible layout flash).
    LaunchedEffect(activity, view, fullscreen) {
        activity?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, view)
            if (fullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(player, item.streamUrl) {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.category)
            .setMediaType(if (item.kind == MediaKind.MOVIE) MediaMetadata.MEDIA_TYPE_MOVIE else MediaMetadata.MEDIA_TYPE_TV_SHOW)
            .apply { if (item.posterUrl.isNotBlank()) setArtworkUri(android.net.Uri.parse(item.posterUrl)) }
            .build()
        val target = ProviderLinks.preferred(item)
        val mediaBuilder = Media3Item.Builder().setUri(target.streamUrl).setMediaMetadata(metadata)
        mimeTypeFor(target.extension, target.streamUrl)?.let(mediaBuilder::setMimeType)
        if (!reuseWarm) player.setMediaItem(mediaBuilder.build())
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(preferences.audioLanguage.ifBlank { null })
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setPreferredTextLanguage(preferences.subtitleLanguage.ifBlank { null })
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !preferences.subtitlesEnabled)
            .build()
        if (player.deviceInfo.playbackType == 0 && player.isCommandAvailable(Player.COMMAND_SET_VOLUME)) {
            player.volume = if (muted) 0f else 1f
        }
        if (!reuseWarm && !isLive && resumePositionMs > 5_000L) player.seekTo(resumePositionMs)
        player.playWhenReady = !showResumePrompt
        if (!reuseWarm) player.prepare()
    }

    // Observe the local ExoPlayer, not the Cast receiver: playback elsewhere
    // must not be used as evidence for this device's network.
    val localPlayer = playback.localPlayer
    val evidence = remember(localPlayer, item.streamUrl, reportingHostId) { PlaybackEvidence() }
    val pilot = remember(localPlayer, reportingHostId) {
        item.kind == MediaKind.LIVE && reportingHostId != null && LiveRoute.pilot(
            BuildConfig.DEBUG, context.getSharedPreferences("golden_fcm_registration", Context.MODE_PRIVATE)
                .getString("device_id", null)
        )
    }
    val route = remember(evidence) { LiveRoute() }
    val scope = rememberCoroutineScope()
    var activeHost by remember(evidence) { mutableStateOf(reportingHostId) }
    var recovery by remember(evidence) { mutableStateOf<Job?>(null) }
    var busy by remember(evidence) { mutableStateOf(false) }
    var generation by remember(evidence) { mutableStateOf(0) }
    fun notifyRoute(ar: String, en: String) {
        Toast.makeText(context, if (java.util.Locale.getDefault().language == "ar") ar else en,
            Toast.LENGTH_SHORT).show()
    }
    fun restart(url: String, id: Int) {
        activeHost = id
        evidence.reset()
        playbackError = false
        busy = false
        val builder = Media3Item.Builder().setUri(url)
        mimeTypeFor(item.extension, url)?.let(builder::setMimeType)
        player.setMediaItem(builder.build())
        player.prepare()
        player.playWhenReady = true
    }
    fun restoreOriginal() {
        val original = reportingHostId ?: return
        if (!route.restore()) return
        notifyRoute("تعذر تشغيل البديل، بنرجع للسيرفر الأصلي", "Backup unavailable. Retrying original server.")
        restart(item.streamUrl, original)
    }
    DisposableEffect(localPlayer, evidence) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { evidence.renderedFrame() }
            override fun onPlayerError(error: PlaybackException) {
                evidence.reset()
                val host = activeHost ?: return
                val networkReason = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "network_unavailable"
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "connection_timeout"
                    else -> null
                }
                val httpStatus = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                val redirectRejected = generateSequence<Throwable>(error) { it.cause }.any { it is MediaRedirectException }
                val diagnosticReason = if (redirectRejected) "media_redirect_rejected" else networkReason ?: when {
                    httpStatus == 401 -> "http_401"
                    httpStatus == 403 -> "http_403"
                    httpStatus == 404 -> "http_404"
                    httpStatus != null && httpStatus in 500..599 -> "http_5xx"
                    else -> "playback_error"
                }
                val mediaKind = when (item.kind) {
                    MediaKind.LIVE -> "live"
                    MediaKind.MOVIE -> "movie"
                    MediaKind.SERIES, MediaKind.EPISODE -> "series"
                }
                if (!localPlayer.playWhenReady) return
                if (!pilot || host != reportingHostId) {
                    PlaybackReportClient.send(context, host, false, diagnosticReason, mediaKind)
                    if (pilot && host != reportingHostId) {
                        recovery?.cancel()
                        recovery = scope.launch {
                            delay(100)
                            if (localPlayer.playWhenReady && player.deviceInfo.playbackType == 0) restoreOriginal()
                        }
                    }
                    return
                }
                if (redirectRejected || networkReason == null || busy) {
                    PlaybackReportClient.send(context, host, false, diagnosticReason, mediaKind)
                    return
                }
                busy = true
                generation++
                val ticket = generation
                recovery = scope.launch {
                    try {
                        val decision = PlaybackReportClient.submit(context, host, false, diagnosticReason, mediaKind)
                        val target = decision?.let {
                            PlaybackReportClient.verifiedUrl(context, host, it, item.sourceKey, item.streamUrl)
                        }
                        if (ticket != generation || !localPlayer.playWhenReady || localPlayer.playerError == null ||
                            player.deviceInfo.playbackType != 0 || !view.isAttachedToWindow) return@launch
                        if (decision != null && target != null && route.begin()) {
                            notifyRoute("جاري اختبار السيرفر الاحتياطي", "Testing backup server")
                            restart(target, decision.id)
                        } else if (route.retry()) {
                            restart(item.streamUrl, host)
                        }
                    } finally {
                        if (ticket == generation) busy = false
                    }
                }
            }
        }
        localPlayer.addListener(listener)
        onDispose {
            generation++
            recovery?.cancel()
            runCatching { localPlayer.removeListener(listener) }
        }
    }

    LaunchedEffect(localPlayer, activeHost, evidence) {
        val id = activeHost ?: return@LaunchedEffect
        val started = android.os.SystemClock.elapsedRealtime()
        while (isActive) {
            delay(1_000L)
            val now = android.os.SystemClock.elapsedRealtime()
            if (player.deviceInfo.playbackType != 0) continue
            if (evidence.sample(now, localPlayer.isPlaying, localPlayer.currentPosition)) {
                if (route.proof()) notifyRoute("تم تشغيل القناة على السيرفر الاحتياطي", "Channel playing on backup server")
                PlaybackReportClient.send(context, id, true, null, when (item.kind) {
                    MediaKind.LIVE -> "live"
                    MediaKind.MOVIE -> "movie"
                    MediaKind.SERIES, MediaKind.EPISODE -> "series"
                })
            } else if (route.waiting() && now - started >= 20_000L && localPlayer.playWhenReady) {
                restoreOriginal()
                return@LaunchedEffect
            }
        }
    }

    // Media3 handles normal load retries first. After exhaustion, allow two
    // reconnects on the same decoder, preserving on-demand playback position.
    // The managed backup-server pilot owns live network recovery.
    DisposableEffect(player, item.id) {
        val formats = LiveFormatRetry(item)
        var reconnectJob: Job? = null
        var stableJob: Job? = null
        var reconnectAttempts = 0
        val started = android.os.SystemClock.elapsedRealtime()
        var firstFrame = 0L
        var bufferStart = 0L
        var bufferMs = 0L
        var bufferCount = 0
        var lastError = 0
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (firstFrame == 0L) firstFrame = android.os.SystemClock.elapsedRealtime() - started
            }
            override fun onPlayerError(error: PlaybackException) {
                lastError = error.errorCode
                com.goldeniptv.player.notifications.ExperienceReports.send(context, "playback_error",
                    org.json.JSONObject().put("kind", item.kind.name).put("error", lastError))
                if (formats.retry(player, error)) {
                    playbackError = false
                    return
                }
                val behindLiveWindow = error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                val transientNetwork = isTransientPlaybackError(error)
                val managedNetworkRecovery = pilot &&
                    (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
                val retryDelay = UniversalPlaybackPolicy.reconnectDelayMs(reconnectAttempts)
                if (player.playWhenReady && player.deviceInfo.playbackType == 0 &&
                    ((isLive && behindLiveWindow) || (transientNetwork && !managedNetworkRecovery)) && retryDelay != null) {
                    reconnectAttempts++
                    reconnectJob?.cancel()
                    playbackError = false
                    isBuffering = true
                    reconnectJob = scope.launch {
                        delay(retryDelay)
                        if (player.playerError != error) return@launch
                        if (!player.playWhenReady || player.deviceInfo.playbackType != 0 ||
                            !view.isAttachedToWindow ||
                            !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                            playbackError = true
                            isBuffering = false
                            return@launch
                        }
                        if (isLive && behindLiveWindow) player.seekToDefaultPosition()
                        // prepare() after an error retains the current media and VOD position.
                        player.prepare()
                    }
                    return
                }
                isBuffering = false
                playbackError = true
                controlsVisible = true
            }
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (!isLive) {
                    val position = newPosition.positionMs.coerceAtLeast(0L)
                    bufferEndpoint.reset(position)
                    bufferedPositionMs = position
                    positionMs = position
                }
            }
            override fun onVideoSizeChanged(size: VideoSize) { videoSize = size }
            override fun onTracksChanged(tracks: Tracks) {
                audioWarning = currentAudioWarning(player)
            }
            override fun onVolumeChanged(volume: Float) { muted = volume <= 0.001f; soundState.muted = muted }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { wantsPlayback = playWhenReady }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                stableJob?.cancel()
                if (playing) {
                    stableJob = scope.launch {
                        delay(25_000L)
                        // Reset the retry allowance only after sustained playback.
                        if (player.isPlaying) {
                            reconnectAttempts = 0
                            if (player.deviceInfo.playbackType == 0) player.currentMediaItem?.localConfiguration?.uri?.toString()?.let { ProviderLinks.recordPlaying(item, it) }
                        }
                    }
                }
                if (!playing && !isLive) controlsVisible = true
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                val now = android.os.SystemClock.elapsedRealtime()
                if (playbackState == Player.STATE_BUFFERING && bufferStart == 0L) {
                    bufferStart = now
                    if (firstFrame > 0L) bufferCount++
                } else if (playbackState != Player.STATE_BUFFERING && bufferStart != 0L) {
                    if (firstFrame > 0L) bufferMs += now - bufferStart
                    bufferStart = 0L
                }
                isBuffering = playbackState == Player.STATE_BUFFERING ||
                    (playbackState == Player.STATE_IDLE && reconnectJob?.isActive == true && !playbackError)
                audioWarning = currentAudioWarning(player)
                if (playbackState == Player.STATE_READY) {
                    if (player.currentPosition < player.duration) playbackCompleted = false
                    playbackError = false
                    autoPlayCancelled = false
                }
                if (playbackState == Player.STATE_ENDED) {
                    playbackCompleted = true
                    latestOnCompleted(item)
                }
                if (
                    playbackState == Player.STATE_ENDED &&
                    latestNextEpisode != null &&
                    !autoPlayCancelled &&
                    !showNextEpisodePrompt
                ) {
                    nextEpisodeCountdown = 10
                    showNextEpisodePrompt = true
                    controlsVisible = true
                }
            }
        }
        player.addListener(listener)
        // Some providers leave a connection open while delivering no bytes. Detect
        // a genuine no-progress buffering stall, not a user pause or an active download.
        val stallWatch = scope.launch {
            var lastProgressAt = android.os.SystemClock.elapsedRealtime()
            var lastPosition = Long.MIN_VALUE
            var lastBuffered = Long.MIN_VALUE
            while (isActive) {
                delay(3_000L)
                val now = android.os.SystemClock.elapsedRealtime()
                val position = player.currentPosition
                val buffered = player.bufferedPosition
                val eligible = !pilot && !busy && player.deviceInfo.playbackType == 0 &&
                    player.playWhenReady && player.playerError == null &&
                    player.playbackState == Player.STATE_BUFFERING && view.isAttachedToWindow &&
                    lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
                if (!eligible || position != lastPosition || buffered != lastBuffered) {
                    lastProgressAt = now
                } else if (now - lastProgressAt >= 24_000L) {
                    lastProgressAt = now
                    if (UniversalPlaybackPolicy.reconnectDelayMs(reconnectAttempts) != null) {
                        reconnectAttempts++
                        player.stop()
                        if (isLive) player.seekToDefaultPosition() else player.seekTo(position.coerceAtLeast(0L))
                        player.prepare()
                    } else {
                        player.stop()
                        isBuffering = false
                        playbackError = true
                        controlsVisible = true
                    }
                }
                lastPosition = position
                lastBuffered = buffered
            }
        }
        onDispose {
            if (firstFrame > 0L || lastError != 0) com.goldeniptv.player.notifications.ExperienceReports.send(context, "playback_summary",
                org.json.JSONObject().put("kind", item.kind.name).put("error", lastError)
                    .put("first_frame_ms", firstFrame).put("buffer_count", bufferCount).put("buffer_ms", bufferMs))
            stallWatch.cancel()
            reconnectJob?.cancel()
            stableJob?.cancel()
            val duration = runCatching { player.duration }.getOrDefault(0L)
            val position = runCatching { player.currentPosition }.getOrDefault(0L)
            if (!isLive && duration > 0L && !playbackCompleted && !showResumePrompt && player.playbackState != Player.STATE_ENDED) {
                runCatching { latestOnProgress(position, duration) }
            }
            runCatching { player.removeListener(listener) }
            runCatching { playback.release() }
        }
    }

    LaunchedEffect(player, item.streamUrl, controlsVisible) {
        // No rapid Compose timeline updates while the user is watching without controls.
        if (!controlsVisible) { scrubPosition = null; return@LaunchedEffect }
        while (isActive) {
            if (scrubPosition == null) positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0L } ?: 0L
            if (isLive) liveBufferMs = player.totalBufferedDuration.coerceAtLeast(0L)
            else bufferedPositionMs = bufferEndpoint.sample(
                player.currentPosition, player.bufferedPosition, durationMs
            )
            delay(if (isLive) 1_000L else 500L)
        }
    }

    LaunchedEffect(player, item.streamUrl) {
        if (isLive) return@LaunchedEffect
        // Save periodically and on exit; avoid rewriting the UI state every five seconds.
        while (isActive) {
            delay(15_000L)
            if (!playbackCompleted && !showResumePrompt && player.playbackState != Player.STATE_ENDED &&
                player.isPlaying && player.duration > 0L) latestOnProgress(player.currentPosition, player.duration)
        }
    }

    LaunchedEffect(showNextEpisodePrompt, item.sourceKey, item.id, nextEpisode?.id) {
        val upcomingEpisode = nextEpisode
        if (showNextEpisodePrompt && upcomingEpisode != null) {
            for (seconds in 10 downTo 1) {
                if (!showNextEpisodePrompt) break
                nextEpisodeCountdown = seconds
                delay(1_000L)
            }
            if (showNextEpisodePrompt) {
                showNextEpisodePrompt = false
                onPlayNext(upcomingEpisode)
            }
        }
    }

    LaunchedEffect(tv, controlsVisible, controlsLocked, showResumePrompt, showNextEpisodePrompt, playbackError, quickMenuOpen) {
        if (tv && !quickMenuOpen && !showResumePrompt && !showNextEpisodePrompt) {
            delay(60L) // Allow the native video view to regain focus after closing the rail.
            when {
                controlsLocked -> runCatching { unlockFocus.requestFocus() }
                playbackError -> runCatching { retryFocus.requestFocus() }
                controlsVisible -> runCatching { transportFocus.requestFocus() }
                else -> nativePlayerView?.requestFocus()
            }
        }
    }
    LaunchedEffect(controlsVisible, isPlaying, controlsLocked, scrubPosition != null, resizeMenuExpanded, remoteActivity) {
        if (controlsVisible && isPlaying && !controlsLocked && scrubPosition == null && !resizeMenuExpanded) {
            delay(if (tv) 15_000L else 5_500L)
            controlsVisible = false
        }
    }

    val selectedResizeMode = resizeModeToMedia3(resizeMode)
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val preview = if (quickMenuOpen) {
                val height = livePreviewHeight(maxWidth, maxHeight)
                if (maxWidth > maxHeight) Modifier.align(AbsoluteAlignment.TopRight).fillMaxWidth(.53f).height(height).padding(start = 6.dp, end = 6.dp, top = 6.dp)
                else Modifier.align(Alignment.TopCenter).fillMaxWidth().height(height).padding(start = 6.dp, end = 6.dp, top = 6.dp)
            } else if (resizeMode == "ORIGINAL" && videoSize.width > 0 && videoSize.height > 0) {
                // Native pixel dimensions when the clip is smaller than the display;
                // downscale proportionally if the original is larger.
                val density = LocalDensity.current
                val nativeWidth = with(density) { videoSize.width.toDp() }
                val nativeHeight = with(density) { videoSize.height.toDp() }
                val scale = minOf(1f, maxWidth.value / nativeWidth.value, maxHeight.value / nativeHeight.value)
                Modifier.align(Alignment.Center).width(nativeWidth * scale).height(nativeHeight * scale)
            } else Modifier.fillMaxSize()
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = playback.player
                        useController = false
                        keepScreenOn = true
                        setResizeMode(selectedResizeMode)
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        isFocusable = true
                        isFocusableInTouchMode = true
                        nativePlayerView = this
                        if (!tv || !controlsVisible) requestFocus()
                    }
                },
                update = { playerView ->
                    playerView.player = playback.player
                    playerView.setResizeMode(if (quickMenuOpen) AspectRatioFrameLayout.RESIZE_MODE_FIT else selectedResizeMode)
                    val videoCanFocus = !quickMenuOpen && (!tv || (!controlsVisible && !controlsLocked && !playbackError && !showResumePrompt && !showNextEpisodePrompt))
                    if (!videoCanFocus && playerView.hasFocus()) playerView.clearFocus()
                    playerView.isFocusableInTouchMode = videoCanFocus
                    playerView.isFocusable = videoCanFocus
                    playerView.descendantFocusability = if (videoCanFocus) android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS else android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    playerView.setOnKeyListener { _, keyCode, event ->
                        if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                        if (quickMenuOpen) return@setOnKeyListener handleQuickKey(event)
                        if (handleQuickKey(event)) return@setOnKeyListener true
                        if (showNextEpisodePrompt) {
                            when (keyCode) {
                                KeyEvent.KEYCODE_DPAD_CENTER,
                                KeyEvent.KEYCODE_ENTER,
                                KeyEvent.KEYCODE_NUMPAD_ENTER,
                                KeyEvent.KEYCODE_MEDIA_PLAY,
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    val upcomingEpisode = nextEpisode
                                    if (upcomingEpisode != null) {
                                        showNextEpisodePrompt = false
                                        onPlayNext(upcomingEpisode)
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_BACK,
                                KeyEvent.KEYCODE_ESCAPE -> {
                                    showNextEpisodePrompt = false
                                    autoPlayCancelled = true
                                    true
                                }
                                else -> true
                            }
                        } else if (controlsLocked) {
                            false
                        } else when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                if (event.repeatCount > 0) return@setOnKeyListener true
                                if ((isLive || tv) && keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                                    // OK in live fullscreen only reveals controls; don't pause the stream.
                                    controlsVisible = true
                                } else {
                                    togglePlayback()
                                    controlsVisible = true
                                }
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); controlsVisible = true; true }
                            KeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); controlsVisible = true; true }
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                                if (isLive) { if (event.repeatCount == 0) onZap(-1) }
                                else { seekBy(-10_000L); controlsVisible = true }
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                                if (isLive) { if (event.repeatCount == 0) onZap(1) }
                                else { seekBy(10_000L); controlsVisible = true }
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                                controlsVisible = true
                                true
                            }
                            else -> false
                        }
                    }
                },
                onRelease = { playerView -> playerView.player = null; playerView.setOnKeyListener(null) },
                modifier = preview.pointerInput(controlsLocked, quickMenuOpen) {
                    detectTapGestures(
                        onTap = { if (quickMenuOpen) hideQuickMenu() else if (!controlsLocked) controlsVisible = !controlsVisible },
                        onLongPress = { controlsVisible = true }
                    )
                }.pointerInput(controlsLocked, player, tv) {
                    if (!tv && !controlsLocked) {
                        var active = false
                        var accumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = { point -> active = point.x >= size.width * .72f; accumulated = 0f },
                            onVerticalDrag = { change, amount ->
                                if (active) {
                                    change.consume()
                                    accumulated -= amount
                                    val step = (size.height / 12f).coerceAtLeast(24f)
                                    if (kotlin.math.abs(accumulated) >= step) {
                                        changeVolume(if (accumulated > 0) 1 else -1)
                                        accumulated = 0f
                                    }
                                }
                            }
                        )
                    }
                }
            )

            if (channelBanner && !controlsVisible && isLive && !quickMenuOpen) {
                Row(Modifier.align(Alignment.TopStart).padding(16.dp)
                    .background(PlayerPanel, RoundedCornerShape(12.dp))
                    .border(1.dp, WajedInk.magenta, RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChannelLogo(item, Modifier.size(52.dp, 40.dp))
                    Column(Modifier.widthIn(max = 300.dp)) {
                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.category, color = WajedInk.amber, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LiveProgramLines(channelPrograms, programNow)
                    }
                }
            }

            if (!quickMenuOpen && (busy || (isBuffering && !playbackError))) {
                Column(Modifier.align(Alignment.Center).background(Color(0xD9140E1E), RoundedCornerShape(14.dp)).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    CircularProgressIndicator(Modifier.size(33.dp), color = PlayerGold, strokeWidth = 3.dp)
                    Text(if (busy) "جارٍ فتح المحتوى" else "جارٍ تحميل البث", color = Color.White, fontSize = 12.sp)
                }
            }

            if (isLive && controlsVisible && !controlsLocked && !quickMenuOpen) {
                LiveStudioControls(
                    item = item, programs = channelPrograms, now = programNow,
                    playing = wantsPlayback, favorite = favorite, bufferedMs = liveBufferMs,
                    resolution = videoSize.takeIf { it.width > 0 && it.height > 0 }?.let { "${it.width}×${it.height}" },
                    volume = if (muted) 0f else volumePercent / 100f, brightness = brightness,
                    volumeEnabled = !audioManager.isVolumeFixed, brightnessEnabled = !tv && activity != null,
                    transportFocus = transportFocus, resizeFocus = resizeFocus,
                    onKey = { event -> if (tv) remoteActivity++; handleQuickKey(event) },
                    onInteraction = { remoteActivity++ },
                    onBrowse = ::showQuickMenu, onFavorite = onFavorite,
                    onLock = { controlsLocked = true; controlsVisible = false },
                    onAudio = { showTrackDialog(context, player, C.TRACK_TYPE_AUDIO, context.getString(R.string.audio_track)) },
                    onQuality = { showTrackDialog(context, player, C.TRACK_TYPE_VIDEO, "جودة الفيديو") },
                    onSubtitles = { showTrackDialog(context, player, C.TRACK_TYPE_TEXT, context.getString(R.string.subtitles)) },
                    onPrevious = { onZap(-1) }, onNext = { onZap(1) }, onToggle = ::togglePlayback,
                    onVolume = ::setVolumeFraction, onBrightness = ::adjustBrightness,
                    warning = audioWarning,
                    moreOpen = resizeMenuExpanded, onMoreOpen = { resizeMenuExpanded = it },
                    resizeMode = resizeMode, onResize = ::cycleResize,
                    onMirror = { openSystemCastSettings(context) },
                    onPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) ({ enterPictureInPicture(activity) }) else null,
                    castButton = { if (playback.castEnabled) MediaRouteButton(modifier = Modifier.size(36.dp)) }
                )
            } else if (controlsVisible && !controlsLocked && !quickMenuOpen) {
                Column(Modifier.fillMaxSize().onPreviewKeyEvent {
                    if (tv) remoteActivity++
                    handleQuickKey(it.nativeKeyEvent)
                }) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xEA080B15), Color.Transparent)))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(modifier = Modifier.focusRequester(topControlsFocus).focusProperties { down = transportFocus }, onClick = { if (isLive) showQuickMenu() else onBack() }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 3)
                            Text(item.category, color = WajedInk.muted, fontSize = 12.sp, maxLines = 2)
                            if (isLive) LiveProgramLines(channelPrograms, programNow)
                            if (videoSize.width > 0) Text("${videoSize.width}×${videoSize.height}  ·  تحميل ${((bufferedPositionMs - positionMs).coerceAtLeast(0L) / 1000L)} ث",
                                fontSize = 10.sp, color = PlayerGold)
                            if (audioWarning != null) Text(audioWarning.orEmpty(), color = Color(0xFFFFC07B), fontSize = 11.sp, maxLines = 2)
                        }
                        if (playback.castEnabled) MediaRouteButton(modifier = Modifier.size(42.dp))
                        IconButton(onClick = { showTrackDialog(context, player, C.TRACK_TYPE_VIDEO, "جودة الفيديو") }) {
                            Icon(Icons.Rounded.HighQuality, contentDescription = "جودة الفيديو", tint = PlayerGold)
                        }
                        IconButton(onClick = { showTrackDialog(context, player, C.TRACK_TYPE_TEXT, context.getString(R.string.subtitles)) }) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = stringResource(R.string.subtitles), tint = PlayerGold)
                        }
                        IconButton(
                            enabled = player.isCommandAvailable(Player.COMMAND_SET_VOLUME),
                            onClick = { setMuted(!muted) }
                        ) {
                            Icon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (muted) "تشغيل الصوت" else "كتم الصوت", tint = PlayerGold)
                        }
                        IconButton(onClick = { showTrackDialog(context, player, C.TRACK_TYPE_AUDIO, context.getString(R.string.audio_track)) }) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.audio_track), tint = PlayerGold)
                        }
                        IconButton(onClick = { openSystemCastSettings(context) }) {
                            Icon(Icons.Rounded.ScreenShare, contentDescription = stringResource(R.string.mirror_screen), tint = PlayerGold)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (isLive) onZap(-1) else seekBy(-10_000L) },
                            enabled = isLive || player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM),
                            modifier = Modifier.size(58.dp).focusProperties { up = topControlsFocus; down = if (durationMs > 0L && player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) timelineFocus else resizeFocus }.transportSurface()
                        ) {
                            Icon(if (isLive) Icons.Rounded.SkipPrevious else Icons.Rounded.FastRewind, contentDescription = if (isLive) "القناة السابقة" else stringResource(R.string.rewind_10), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(34.dp))
                        IconButton(
                            onClick = { togglePlayback() },
                            modifier = Modifier.size(76.dp).focusRequester(transportFocus).focusProperties { up = topControlsFocus; down = if (durationMs > 0L && player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) timelineFocus else resizeFocus }.transportSurface(primary = true)
                        ) {
                            Icon(
                                if (wantsPlayback) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (wantsPlayback) R.string.pause else R.string.play),
                                tint = WajedInk.onAccent,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Spacer(Modifier.width(34.dp))
                        IconButton(
                            onClick = { if (isLive) onZap(1) else seekBy(10_000L) },
                            enabled = isLive || player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM),
                            modifier = Modifier.size(58.dp).focusProperties { up = topControlsFocus; down = if (durationMs > 0L && player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) timelineFocus else resizeFocus }.transportSurface()
                        ) {
                            Icon(if (isLive) Icons.Rounded.SkipNext else Icons.Rounded.FastForward, contentDescription = if (isLive) "القناة التالية" else stringResource(R.string.forward_10), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0070B15))))
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        if (!isLive) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatTime(scrubPosition ?: positionMs), color = Color.White, fontSize = 11.sp)
                            Slider(
                                value = PlaybackBufferPolicy.fraction(scrubPosition ?: positionMs, durationMs),
                                onValueChange = { fraction ->
                                    if (durationMs > 0L) {
                                        val target = (durationMs * fraction).toLong()
                                        scrubPosition = target
                                    }
                                },
                                onValueChangeFinished = {
                                    scrubPosition?.let { target ->
                                        if (player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) {
                                            player.seekTo(target)
                                            positionMs = target
                                            bufferEndpoint.reset(target)
                                            bufferedPositionMs = target
                                        }
                                    }
                                    scrubPosition = null
                                },
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                                    .focusRequester(timelineFocus).focusProperties { up = transportFocus; down = resizeFocus }.onFocusChanged { timelineFocused = it.isFocused },
                                enabled = durationMs > 0L && player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM),
                                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = WajedInk.amber),
                                thumb = {
                                    PlaybackTimelineThumb(timelineFocused)
                                },
                                track = { state ->
                                    PlaybackBufferedTrack(
                                        played = state.value.coerceIn(0f, 1f),
                                        loaded = PlaybackBufferPolicy.fraction(bufferedPositionMs, durationMs)
                                    )
                                }
                            )
                            Text(formatTime(durationMs), color = Color.White, fontSize = 11.sp)
                          }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(onClick = {
                                controlsLocked = !controlsLocked
                                controlsVisible = !controlsLocked
                            }) {
                                Icon(if (controlsLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = stringResource(R.string.lock_controls), tint = PlayerGold)
                            }
                            IconButton(onClick = ::cycleResize, modifier = Modifier.focusRequester(resizeFocus).focusProperties { up = if (durationMs > 0L && player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) timelineFocus else transportFocus }.transportSurface()) {
                                Icon(Icons.Rounded.AspectRatio,
                                    contentDescription = "حجم الشاشة: ${PlaybackBufferPolicy.resizeLabel(resizeMode)}", tint = PlayerGold)
                            }
                            if (!tv) {
                                IconButton(onClick = { changeVolume(-1) }) { Icon(Icons.Rounded.Remove, "خفض الصوت", tint = PlayerGold) }
                                IconButton(onClick = { changeVolume(1) }) { Icon(Icons.Rounded.Add, "رفع الصوت", tint = PlayerGold) }
                            }
                            Spacer(Modifier.weight(1f))
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                IconButton(onClick = { enterPictureInPicture(activity) }) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = stringResource(R.string.picture_in_picture), tint = PlayerGold)
                                }
                            }
                            if (!isLive) IconButton(onClick = { fullscreen = !fullscreen }) {
                                Icon(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, contentDescription = stringResource(if (fullscreen) R.string.exit_fullscreen else R.string.fullscreen), tint = PlayerGold)
                            }
                        }
                    }
                }
            } else if (controlsLocked) {
                IconButton(
                    onClick = { controlsLocked = false; controlsVisible = true },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).focusRequester(unlockFocus).transportSurface()
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = stringResource(R.string.controls_locked), tint = PlayerGold)
                }
            }

            resizeNotice?.let { notice ->
                Text(notice, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 65.dp)
                        .background(Color(0xD921142F), RoundedCornerShape(12.dp))
                        .border(1.dp, WajedInk.amber, RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 9.dp))
            }
            if (volumeVisible && !(isLive && controlsVisible)) {
                Column(Modifier.align(Alignment.CenterEnd).padding(end = 18.dp)
                    .width(124.dp).background(PlayerPanel, RoundedCornerShape(16.dp))
                    .border(1.dp, WajedInk.violet, RoundedCornerShape(16.dp)).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (muted || volumePercent == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        "الصوت", tint = WajedInk.amber)
                    Text(if (muted) "مكتوم" else "$volumePercent%", color = Color.White, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height(5.dp).background(WajedInk.line, RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxWidth(volumePercent / 100f).height(5.dp)
                            .background(Brush.horizontalGradient(listOf(WajedInk.actionViolet, WajedInk.magenta)), RoundedCornerShape(3.dp)))
                    }
                }
            }

            if (playbackError && !busy && !quickMenuOpen) {
                Column(
                    modifier = Modifier.align(Alignment.Center).background(Color(0xF0191F30), RoundedCornerShape(16.dp)).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.playback_failed), color = Color.White)
                    androidx.compose.material3.Button(modifier = Modifier.focusRequester(retryFocus), onClick = {
                        playbackError = false
                        player.prepare()
                        player.playWhenReady = true
                    }) { Text(stringResource(R.string.retry)) }
                    if (UniversalPlaybackPolicy.altFirst(item.streamUrl)) {
                        Text(if (java.util.Locale.getDefault().language == "ar")
                            "بروتوكول البث غير مدعوم في المشغل الخفيف"
                            else "This streaming protocol is not supported by the Lite player.",
                            color = Color.White)
                    }
                }
            }


            if (showResumePrompt && !playbackCompleted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .widthIn(max = 440.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xF2161921)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                "أهلاً بعودتك!",
                                color = PlayerGold,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                item.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                            Text(
                                "آخر مشاهدة: ${formatTime(resumePositionMs)}",
                                color = WajedInk.muted,
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = {
                                    player.seekTo(resumePositionMs)
                                    showResumePrompt = false
                                    player.play()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PlayerGold,
                                    contentColor = WajedInk.panel
                                )
                            ) {
                                Text("استئناف المشاهدة")
                            }
                            OutlinedButton(
                                onClick = {
                                    onClearProgress(item)
                                    player.seekTo(0L)
                                    positionMs = 0L
                                    showResumePrompt = false
                                    player.play()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("ابدأ من البداية", color = Color.White)
                            }
                        }
                    }
                }
            }

            if (showNextEpisodePrompt && nextEpisode != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB8000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .widthIn(max = 460.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xF2161921)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "انتهت الحلقة",
                                color = PlayerGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "الحلقة التالية",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                nextEpisode.title,
                                color = WajedInk.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                            Text(
                                "سيتم التشغيل تلقائيًا خلال $nextEpisodeCountdown ثانية",
                                color = WajedInk.muted,
                                fontSize = 12.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        showNextEpisodePrompt = false
                                        onPlayNext(nextEpisode)
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlayerGold,
                                        contentColor = WajedInk.panel
                                    )
                                ) {
                                    Text("تشغيل الآن", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showNextEpisodePrompt = false
                                        autoPlayCancelled = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("إلغاء", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
            if (isLive && isPlaying && !controlsVisible && !quickMenuOpen && !playbackError) {
                ticker?.let { WajedLiveTicker(it, Modifier.align(Alignment.BottomCenter)) }
            }
            if (numberDigits.isNotEmpty() && !quickMenuOpen) {
                Text("قناة $numberDigits", color = PlayerGold, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopCenter).padding(14.dp)
                        .background(PlayerPanel, RoundedCornerShape(10.dp)).padding(12.dp))
            }
            if (isLive && quickMenuOpen) {
                LiveQuickMenu(
                    section = liveSection, current = item, previous = previousLive,
                    programs = channelPrograms, now = programNow,
                    onClose = ::hideQuickMenu, onExit = onExitLive,
                    onPick = ::chooseLive, onQuickKey = ::handleQuickKey,
                    favorite = favorite, onFavorite = onFavorite, failed = playbackError, buffering = busy || isBuffering,
                    onRetry = { playbackError = false; player.prepare(); player.playWhenReady = true }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun createPlayback(context: Context, warmed: ExoPlayer?, live: Boolean): PlaybackBundle {
    val app = context.applicationContext
    val local = warmed ?: createWajedLocalPlayer(app, live)
    val remote = try {
        RemoteCastPlayer.Builder(app).build()
    } catch (_: Exception) {
        // If Cast isn't present, keep the already-running local decoder.
        return PlaybackBundle(local, local, false) { local.release() }
    }
    return try {
        val cast = CastPlayer.Builder(app).setLocalPlayer(local).setRemotePlayer(remote).build()
        PlaybackBundle(cast, local, true) {
            runCatching { cast.stop() }
            runCatching { remote.release() }
            local.release()
        }
    } catch (_: Exception) {
        runCatching { remote.release() }
        // Fall back to the same local player rather than restart the live connection.
        PlaybackBundle(local, local, false) { local.release() }
    }
}

private data class PlaybackBundle(
    val player: Player,
    val localPlayer: ExoPlayer,
    val castEnabled: Boolean,
    val release: () -> Unit
)

@OptIn(UnstableApi::class)
private fun showTrackDialog(context: Context, player: Player, trackType: Int, title: String) {
    runCatching { TrackSelectionDialogBuilder(context, title, player, trackType).build().show() }
}

private fun resizeModeToMedia3(value: String): Int = when (value) {
    "FILL" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    "ZOOM" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    "ORIGINAL" -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

@OptIn(UnstableApi::class)
internal fun mimeTypeFor(extension: String, url: String): String? {
    if (url.startsWith("rtsp://", true) || url.startsWith("rtsps://", true)) return null
    val ext = UniversalPlaybackPolicy.extension(url, extension)
    return when (ext) {
        "m3u8" -> MimeTypes.APPLICATION_M3U8
        "mpd" -> MimeTypes.APPLICATION_MPD
        "mp4", "m4v" -> MimeTypes.VIDEO_MP4
        "m4a" -> MimeTypes.AUDIO_MP4
        "mov" -> MimeTypes.VIDEO_QUICK_TIME
        "webm" -> MimeTypes.VIDEO_WEBM
        "mkv" -> MimeTypes.VIDEO_MATROSKA
        "avi" -> "video/x-msvideo"
        "mpeg", "mpg", "vob" -> MimeTypes.VIDEO_MPEG
        "ts", "m2ts", "mts", "mpegts" -> MimeTypes.VIDEO_MP2T
        "mp3" -> MimeTypes.AUDIO_MPEG
        "aac" -> MimeTypes.AUDIO_AAC
        "ac3" -> MimeTypes.AUDIO_AC3
        "ec3", "eac3" -> MimeTypes.AUDIO_E_AC3
        "wav" -> MimeTypes.AUDIO_WAV
        "flac" -> MimeTypes.AUDIO_FLAC
        "ogg", "oga", "opus" -> MimeTypes.AUDIO_OGG
        else -> null
    }
}

private fun formatTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"
    val totalSeconds = milliseconds / 1_000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3_600L
    return if (hours > 0L) String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    else String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds)
}

private fun openSystemCastSettings(context: Context) {
    val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(castIntent) }
        .recoverCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun enterPictureInPicture(activity: Activity) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
        activity.enterPictureInPictureMode(params)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun Modifier.transportSurface(primary: Boolean = false): Modifier {
    var focused by remember { mutableStateOf(false) }
    val fill = when {
        primary && focused -> WajedInk.focus
        primary -> WajedInk.violet
        focused -> WajedInk.focusPanel
        else -> PlayerPanel
    }
    return this.onFocusChanged { focused = it.isFocused }
        .background(fill, CircleShape)
        .border(if (focused) 3.dp else 1.dp,
            if (focused) WajedInk.focus else Color.White.copy(alpha = .17f), CircleShape)
}

