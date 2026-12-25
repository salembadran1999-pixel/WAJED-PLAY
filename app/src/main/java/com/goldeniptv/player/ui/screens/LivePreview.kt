package com.goldeniptv.player.ui.screens

import com.goldeniptv.player.data.model.ProviderLinks
import com.goldeniptv.player.ui.theme.WajedInk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as PlayerMediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.core.settings.resolveLiveFormat

private val Panel = WajedInk.panel
private val Violet = WajedInk.violet
private val Orange = WajedInk.amber

@Composable
internal fun LiveBrowser(
    channels: List<MediaItem>,
    epgByChannel: Map<String, List<EpgProgram>>,
    now: Long,
    favorites: Set<String>,
    favoriteKey: (MediaItem) -> String,
    onFavorite: (MediaItem) -> Unit,
    onFullScreen: (MediaItem) -> Unit
) {
    var selected by remember { mutableStateOf<String?>(null) }
    fun key(item: MediaItem) = "${item.sourceKey}:${item.id}"
    val channel = channels.firstOrNull { key(it) == selected }
    fun current(item: MediaItem) = epgByChannel[item.epgId].orEmpty().firstOrNull { it.startEpochMs <= now && it.endEpochMs > now }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyColumn(Modifier.weight(.44f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 8.dp)) {
            items(channels, key = { key(it) }) { item ->
                var focused by remember { mutableStateOf(false) }
                val active = key(item) == selected
                Card(onClick = { if (active) { selected = null; onFullScreen(item) } else selected = key(item) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).onFocusChanged { focused = it.isFocused },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = if (active) WajedInk.selected else Panel),
                    border = androidx.compose.foundation.BorderStroke(if (focused) 2.dp else 1.dp,
                        if (focused) Color.White else if (active) Violet else WajedInk.line)) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChannelLogo(item, Modifier.size(42.dp, 34.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                            Text(current(item)?.title ?: item.category, color = WajedInk.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                        }
                        if (favoriteKey(item) in favorites) Icon(Icons.Rounded.Favorite, null, tint = Violet, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        Column(Modifier.weight(.56f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(15.dp))
                .background(Color.Black).border(1.dp, WajedInk.line, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                if (channel != null && channel.streamUrl.isNotBlank()) StreamPreview(channel)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.LiveTv, null, tint = Violet, modifier = Modifier.size(40.dp))
                    Text("اختر قناة للمعاينة", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            if (channel != null) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Panel).padding(12.dp)) {
                    Text(channel.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(current(channel)?.title ?: "لا توجد معلومات للبرنامج الحالي", color = Violet, fontSize = 12.sp, maxLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { selected = null; onFullScreen(channel) }, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Color.Black)) {
                            Icon(Icons.Rounded.Fullscreen, null); Spacer(Modifier.width(4.dp)); Text("ملء الشاشة", maxLines = 1)
                        }
                        IconButton(onClick = { onFavorite(channel) }) {
                            Icon(if (favoriteKey(channel) in favorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                "المفضلة", tint = Violet)
                        }
                    }
                }
            }
        }
    }
}

/** The preview owns its decoder until the matching fullscreen route accepts it. */
@OptIn(UnstableApi::class)
internal class PreviewSlot {
    var player: ExoPlayer? = null
        private set
    private var item: MediaItem? = null
    private var view: PlayerView? = null
    private var transferred: ExoPlayer? = null

    fun bind(channel: MediaItem, decoder: ExoPlayer) {
        item = channel
        player = decoder
    }

    fun attachView(decoder: ExoPlayer, target: PlayerView) {
        if (player === decoder) view = target
    }

    fun handoff(channel: MediaItem, bridge: LivePlayerHandoff?, muted: Boolean): Boolean {
        val decoder = player ?: return false
        if (item?.sameLiveStream(channel) != true) return false
        if (bridge?.offer(channel, decoder, muted) != true) return false
        view?.player = null
        view = null
        transferred = decoder
        player = null
        item = null
        return true
    }

    // True means ownership has already moved; the old composition must not release it.
    fun dispose(decoder: ExoPlayer): Boolean {
        if (transferred === decoder) {
            transferred = null
            return true
        }
        if (player === decoder) {
            view?.player = null
            view = null
            player = null
            item = null
        }
        return false
    }

    private var leaving = false

    fun leaveTab() {
        leaving = true
        player?.pause()
    }

    fun releaseAfterDetach(decoder: ExoPlayer) {
        if (dispose(decoder)) return
        if (!leaving) {
            decoder.release()
            return
        }
        // Post after the tab's composition has detached the surface. Keep Media3 on its own looper.
        android.os.Handler(decoder.applicationLooper).post { decoder.release() }
    }

    fun stop() { player?.stop() }
}

@OptIn(UnstableApi::class)
@Composable
internal fun StreamPreview(
    originalChannel: MediaItem, muted: Boolean = false, slot: PreviewSlot? = null, onOpen: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val channel = remember(originalChannel) { resolveLiveFormat(originalChannel, PlayerPreferences.read(context).liveFormat) }
    val owner = LocalLifecycleOwner.current
    val player = remember(channel.sourceKey, channel.id, channel.streamUrl) { createWajedLocalPlayer(context, live = true) }
    var failed by remember(player) { mutableStateOf(false) }
    var buffering by remember(player) { mutableStateOf(true) }
    var audioWarning by remember(player) { mutableStateOf<String?>(null) }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    val scope = rememberCoroutineScope()
    DisposableEffect(player, owner, slot) {
        val formats = LiveFormatRetry(channel)
        var reconnect: Job? = null
        var stable: Job? = null
        var attempts = 0
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (formats.retry(player, error)) {
                    failed = false
                    buffering = true
                    return
                }
                val behind = error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                val wait = UniversalPlaybackPolicy.reconnectDelayMs(attempts)
                if (wait != null && player.playWhenReady && (behind || isTransientPlaybackError(error))) {
                    attempts++
                    failed = false
                    buffering = true
                    reconnect?.cancel()
                    reconnect = scope.launch {
                        delay(wait)
                        if (player.playerError != error) return@launch
                        if (!player.playWhenReady || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            failed = true
                            buffering = false
                            return@launch
                        }
                        if (behind) player.seekToDefaultPosition()
                        player.prepare()
                    }
                } else {
                    failed = true
                    buffering = false
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                stable?.cancel()
                if (isPlaying) stable = scope.launch {
                    delay(15_000L)
                    if (player.isPlaying) attempts = 0
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING ||
                    (playbackState == Player.STATE_IDLE && reconnect?.isActive == true && !failed)
                if (playbackState == Player.STATE_READY) failed = false
                audioWarning = currentAudioWarning(player)
            }
            override fun onTracksChanged(tracks: Tracks) { audioWarning = currentAudioWarning(player) }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> player.play()
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        slot?.bind(channel, player)
        player.addListener(listener)
        val metadata = MediaMetadata.Builder().setTitle(channel.title).setArtist(channel.category)
            .setMediaType(MediaMetadata.MEDIA_TYPE_TV_SHOW).build()
        val target = ProviderLinks.preferred(channel)
        val media = PlayerMediaItem.Builder().setUri(target.streamUrl).setMediaMetadata(metadata)
        mimeTypeFor(target.extension, target.streamUrl)?.let(media::setMimeType)
        player.setMediaItem(media.build())
        val prefs = PlayerPreferences.read(context)
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(prefs.audioLanguage.ifBlank { null })
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, false)
            .build()
        player.volume = if (muted) 0f else 1f
        player.prepare()
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) player.play()
        owner.lifecycle.addObserver(observer)
        onDispose {
            reconnect?.cancel()
            stable?.cancel()
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            if (slot == null) player.release() else slot.releaseAfterDetach(player)
        }
    }
    AndroidView(factory = { PlayerView(it).apply {
            useController = false
            keepScreenOn = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
        } },
        update = { target ->
            target.player = player
            slot?.attachView(player, target)
            target.setOnClickListener(if (onOpen == null) null else android.view.View.OnClickListener { onOpen() })
            target.isFocusable = false
            target.isFocusableInTouchMode = false
        }, modifier = Modifier.fillMaxSize())
    if (failed) Box(Modifier.fillMaxSize().background(Color(0xEE0D111D)), contentAlignment = Alignment.Center) {
        Text("تعذرت المعاينة • جرّب ملء الشاشة", color = Color.White)
    } else if (buffering) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Violet, modifier = Modifier.size(32.dp))
    } else if (audioWarning != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Text(audioWarning.orEmpty(), color = Color.White, fontSize = 11.sp,
                modifier = Modifier.background(Color(0xCC000000)).padding(6.dp))
        }
    }
}

