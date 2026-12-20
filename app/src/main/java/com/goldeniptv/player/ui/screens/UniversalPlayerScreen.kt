package com.goldeniptv.player.ui.screens

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.core.settings.PlayerPreferences
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/** One engine per playback. Entered only for non-DRM decoder/container failures or alternative protocols. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UniversalPlayerScreen(
    item: MediaItem,
    resumePositionMs: Long,
    onProgress: (Long, Long) -> Unit,
    onBack: () -> Unit,
    onCompleted: (MediaItem) -> Unit,
    nextEpisode: MediaItem?,
    onPlayNext: (MediaItem) -> Unit,
    onZap: (Int) -> Unit,
    soundState: PlayerSoundState
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext?.takeUnless { base -> base === it } }
            .filterIsInstance<Activity>().firstOrNull()
    }
    LaunchedEffect(activity, view) {
        activity?.window?.let {
            WindowInsetsControllerCompat(it, view).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val live = item.kind == MediaKind.LIVE
    var software by remember(item.streamUrl) { mutableStateOf(false) }
    var attempt by remember(item.streamUrl) { mutableIntStateOf(0) }
    var resume by remember(item.streamUrl) { mutableLongStateOf(if (live) 0L else resumePositionMs.coerceAtLeast(0L)) }
    var position by remember(item.streamUrl) { mutableLongStateOf(resume) }
    var duration by remember(item.streamUrl) { mutableLongStateOf(0L) }
    var ended by remember(item.streamUrl) { mutableStateOf(false) }
    var failed by remember(item.streamUrl, attempt) { mutableStateOf(false) }
    var buffering by remember(item.streamUrl, attempt) { mutableStateOf(true) }
    var playing by remember(item.streamUrl, attempt) { mutableStateOf(false) }
    var controls by remember(item.streamUrl) { mutableStateOf(true) }
    var activityTick by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(soundState.muted) }
    var attached by remember(item.streamUrl, attempt) { mutableStateOf(false) }
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    var started by remember(item.streamUrl, attempt) { mutableStateOf(false) }
    val progress by rememberUpdatedState(onProgress)
    val complete by rememberUpdatedState(onCompleted)
    val prefs = remember(context) { PlayerPreferences.read(context) }
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val focus = remember { FocusRequester() }
    val tv = WajedRemoteMode()
    val handoff = LocalLivePlayerHandoff.current
    LaunchedEffect(item.streamUrl) { handoff?.clear() }
    val engine = remember(item.streamUrl, attempt) {
        runCatching { VlcSession(context.applicationContext, live) }.getOrNull()
    }
    val player = engine?.player
    fun reveal() { controls = true; activityTick++ }
    fun seek(delta: Long) {
        if (!live && player?.isSeekable == true && duration > 0) {
            position = (position + delta).coerceIn(0L, duration)
            player.setTime(position)
        }
        reveal()
    }
    fun toggle() {
        if (player?.isPlaying == true) player.pause() else player?.play()
        reveal()
    }
    fun mute() {
        muted = !muted
        soundState.muted = muted
        player?.setVolume(if (muted) 0 else 100)
        reveal()
    }
    fun volume(up: Boolean) {
        if (up && muted) mute()
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
    }
    fun retry(forceSoftware: Boolean) {
        if (!live) resume = player?.time?.takeIf { it >= 0 } ?: position
        software = forceSoftware
        ended = false
        attempt++
        reveal()
    }
    fun handleKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> { volume(true); true }
            KeyEvent.KEYCODE_VOLUME_DOWN -> { volume(false); true }
            KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> { if (event.repeatCount == 0) mute(); true }
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                if (!live) false else { if (event.repeatCount == 0) onZap(if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP) 1 else -1); true }
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { if (event.repeatCount == 0) toggle(); true }
            KeyEvent.KEYCODE_MEDIA_PLAY -> { player?.play(); reveal(); true }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> { player?.pause(); reveal(); true }
            KeyEvent.KEYCODE_MEDIA_REWIND -> { if (live) onZap(-1) else seek(-10_000); true }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { if (live) onZap(1) else seek(10_000); true }
            else -> false
        }
    }
    BackHandler { onBack() }
    DisposableEffect(lifecycle, engine) {
        val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) player?.pause()
        }
        if (player != null) audio.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP -> {
                    foreground = false
                    runCatching { player?.pause() }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (player != null) audio.abandonAudioFocus(focusListener)
        }
    }
    DisposableEffect(engine) {
        var alive = true
        val handler = Handler(Looper.getMainLooper())
        if (player == null) {
            failed = true
            buffering = false
        } else {
            var pendingSeek = resume
            player.setEventListener { event ->
                val type = event.type
                val percent = if (type == MediaPlayer.Event.Buffering) event.buffering else 0f
                handler.post {
                    if (!alive) return@post
                    when (type) {
                        MediaPlayer.Event.Buffering -> buffering = percent < 99f
                        MediaPlayer.Event.Playing -> {
                            if (!foreground) { player.pause(); return@post }
                            playing = true; buffering = false; failed = false
                            player.setVolume(if (muted) 0 else 100)
                            if (pendingSeek > 0 && player.isSeekable) { player.setTime(pendingSeek); pendingSeek = 0 }
                        }
                        MediaPlayer.Event.Paused -> { playing = false; reveal() }
                        MediaPlayer.Event.EncounteredError -> {
                            playing = false
                            buffering = false
                            if (!software) retry(true) else { failed = true; reveal() }
                        }
                        MediaPlayer.Event.EndReached -> {
                            playing = false; buffering = false; ended = true; reveal()
                            if (!live) complete(item)
                        }
                        MediaPlayer.Event.SeekableChanged -> {
                            if (pendingSeek > 0 && player.isSeekable) { player.setTime(pendingSeek); pendingSeek = 0 }
                        }
                    }
                }
            }
        }
        onDispose {
            alive = false
            if (!live && !ended) {
                val total = runCatching { player?.length ?: 0L }.getOrDefault(0L)
                val current = runCatching { player?.time ?: 0L }.getOrDefault(0L)
                if (total > 0 && current > 0) progress(current, total)
            }
            engine?.close()
        }
    }
    LaunchedEffect(engine, attached, foreground) {
        if (engine == null || !attached || !foreground || started) return@LaunchedEffect
        started = true
        runCatching {
            engine.start(item.streamUrl, software, prefs.audioLanguage, prefs.subtitleLanguage, prefs.subtitlesEnabled)
            player?.setVolume(if (muted) 0 else 100)
        }.onFailure { buffering = false; failed = true }
    }
    LaunchedEffect(engine, buffering, playing, foreground, started) {
        if (foreground && started && buffering && !playing && !failed) {
            delay(25_000)
            player?.pause()
            buffering = false
            failed = true
            reveal()
        }
    }
    LaunchedEffect(engine, playing, controls) {
        if (player == null || !playing || live || !controls) return@LaunchedEffect
        while (true) {
            position = player.time.coerceAtLeast(0L)
            duration = player.length.coerceAtLeast(0L)
            delay(500)
        }
    }
    LaunchedEffect(engine, playing) {
        if (player == null || !playing || live) return@LaunchedEffect
        while (true) {
            delay(5_000)
            val total = player.length
            val current = player.time
            if (total > 0 && current >= 0 && !ended) progress(current, total)
        }
    }
    LaunchedEffect(controls, playing, activityTick) {
        if (controls && playing) { delay(if (tv) 8000 else 5500); controls = false }
    }
    LaunchedEffect(controls, tv, engine) {
        if (controls && tv) runCatching { focus.requestFocus() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).onPreviewKeyEvent { handleKey(it.nativeKeyEvent) }) {
        if (player != null) key(engine) {
            AndroidView(factory = { ctx ->
                VLCVideoLayout(ctx).apply {
                    keepScreenOn = true
                    isFocusable = true
                    isFocusableInTouchMode = true
                    player.attachViews(this, null, true, false)
                    attached = true
                }
            }, update = { layout ->
                layout.setOnKeyListener { _, keyCode, event ->
                    if (handleKey(event)) true
                    else if (event.action != KeyEvent.ACTION_DOWN) false
                    else when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> { if (live) onZap(-1) else seek(-10_000); true }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> { if (live) onZap(1) else seek(10_000); true }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> { reveal(); true }
                        else -> false
                    }
                }
                if (!controls && tv) layout.requestFocus()
            }, onRelease = { layout -> layout.setOnKeyListener(null) },
                modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { reveal() } })
        }
        if (buffering && !failed) CircularProgressIndicator(Modifier.align(Alignment.Center))
        if (controls || failed || ended) {
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color(0xD9141020)).padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("رجوع") }
                    Text(item.title, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(if (software) "VLC • SW" else "VLC • HW", color = Color(0xFFFFD36D))
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xE0141020), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (failed) Text("تعذر تشغيل المصدر بالمحرك البديل", color = Color.White)
                if (!live && duration > 0) {
                    Slider(value = (position.toDouble() / duration).toFloat().coerceIn(0f, 1f),
                        onValueChange = { fraction -> if (player?.isSeekable == true) { position = (fraction * duration).toLong(); player.setTime(position); reveal() } })
                }
                FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (live) TextButton(onClick = { onZap(-1) }) { Text("السابق") }
                    else TextButton(onClick = { seek(-10_000) }) { Text("−10 ث") }
                    Button(onClick = { if (failed || ended) retry(software) else toggle() }, modifier = Modifier.focusRequester(focus)) {
                        Text(if (failed || ended) "إعادة المحاولة" else if (playing) "إيقاف مؤقت" else "تشغيل")
                    }
                    if (live) TextButton(onClick = { onZap(1) }) { Text("التالي") }
                    else TextButton(onClick = { seek(10_000) }) { Text("+10 ث") }
                    TextButton(onClick = { mute() }) { Text(if (muted) "الصوت" else "كتم") }
                    TextButton(onClick = { volume(false) }) { Text("−") }
                    TextButton(onClick = { volume(true) }) { Text("+") }
                }
                FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { retry(!software) }) { Text(if (software) "هارد وير" else "سوفت وير") }
                    if (player != null) VlcTracks(player, reveal = { reveal() })
                    if (ended && nextEpisode != null) TextButton(onClick = { onPlayNext(nextEpisode) }) { Text("الحلقة التالية") }
                }
            }
        }
    }
}

@Composable
private fun VlcTracks(player: MediaPlayer, reveal: () -> Unit) {
    var audioOpen by remember { mutableStateOf(false) }
    var subtitlesOpen by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { reveal(); audioOpen = true }) { Text("مسارات الصوت") }
        DropdownMenu(expanded = audioOpen, onDismissRequest = { audioOpen = false }) {
            player.audioTracks.orEmpty().forEach { track ->
                DropdownMenuItem(text = { Text(track.name.orEmpty()) }, onClick = { player.setAudioTrack(track.id); audioOpen = false; reveal() })
            }
        }
    }
    Box {
        TextButton(onClick = { reveal(); subtitlesOpen = true }) { Text("الترجمة") }
        DropdownMenu(expanded = subtitlesOpen, onDismissRequest = { subtitlesOpen = false }) {
            player.spuTracks.orEmpty().forEach { track ->
                DropdownMenuItem(text = { Text(track.name.orEmpty()) }, onClick = { player.setSpuTrack(track.id); subtitlesOpen = false; reveal() })
            }
        }
    }
}

private class VlcSession(context: Context, live: Boolean) {
    private val lib = LibVLC(context, arrayListOf("--network-caching=${if (live) 1200 else 1800}", "--no-video-title-show"))
    val player = try { MediaPlayer(lib) } catch (e: Throwable) { lib.release(); throw e }
    fun start(url: String, software: Boolean, audioLanguage: String, subtitleLanguage: String, subtitles: Boolean) {
        require(UniversalPlaybackPolicy.allowed(url))
        val media = Media(lib, Uri.parse(url))
        try {
            media.setHWDecoderEnabled(!software, false)
            if (audioLanguage.isNotBlank()) media.addOption(":audio-language=$audioLanguage")
            if (subtitleLanguage.isNotBlank()) media.addOption(":sub-language=$subtitleLanguage")
            if (!subtitles) media.addOption(":no-spu")
            player.media = media
        } finally { media.release() }
        player.play()
    }
    fun close() {
        runCatching { player.setEventListener(null) }
        runCatching { player.stop() }
        runCatching { player.detachViews() }
        runCatching { player.release() }
        runCatching { lib.release() }
    }
}
