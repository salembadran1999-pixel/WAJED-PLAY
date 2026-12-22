package com.goldeniptv.player.ui.screens

import android.content.Context
import android.app.ActivityManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.goldeniptv.player.data.network.WAJED_USER_AGENT
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer

/** One local playback configuration for full screen and inline previews. */
@OptIn(UnstableApi::class)
internal fun createWajedLocalPlayer(context: Context, live: Boolean = false): ExoPlayer {
    val app = context.applicationContext
    val renderers = DefaultRenderersFactory(app)
        .setEnableDecoderFallback(true)
        // Native Android audio remains first; the bundled software audio decoder is second.
        // No experimental video extension is included.
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
    val audio = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    // Start promptly, but keep a useful rolling buffer to absorb short network stalls.
    val memory = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val lowRam = memory?.isLowRamDevice == true
    val buffer = UniversalPlaybackPolicy.bufferProfile(lowRam, live, memory?.memoryClass ?: 128)
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(buffer.min, buffer.max, buffer.start, buffer.rebuffer)
        .apply { if (buffer.targetBytes > 0) setTargetBufferBytes(buffer.targetBytes) }
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent(WAJED_USER_AGENT)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)
    val dataSource = DefaultDataSource.Factory(app, http)
    return ExoPlayer.Builder(app, renderers)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .setLoadControl(loadControl)
        .setAudioAttributes(audio, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            volume = 1f
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .build()
        }
}

/** Never describe unavailable metadata as a successful audio track. */
@OptIn(UnstableApi::class)
internal fun currentAudioWarning(player: Player): String? {
    if (player.playbackState != Player.STATE_READY ||
        !player.isCommandAvailable(Player.COMMAND_GET_TRACKS)) return null
    val audio = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    return when {
        audio.isEmpty() -> "لا يحتوي المصدر على مسار صوتي متاح"
        audio.none { it.isSupported } -> {
            val formats = audio.flatMap { group ->
                (0 until group.length).mapNotNull { group.getTrackFormat(it).sampleMimeType }
            }.distinct().joinToString("، ")
            val detail = formats.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            if (FfmpegLibrary.isAvailable()) "لا يدعم محرك الصوت هذا المسار$detail"
            else "ترميز الصوت غير مدعوم على الجهاز ومحرك الصوت الإضافي غير متاح$detail"
        }
        audio.none { it.isSelected } -> "لم يتم اختيار مسار صوتي"
        else -> null
    }
}
