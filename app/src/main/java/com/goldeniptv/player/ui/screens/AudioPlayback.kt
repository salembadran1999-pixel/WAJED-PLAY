package com.goldeniptv.player.ui.screens

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer

/** One local playback configuration for full screen and inline previews. */
@OptIn(UnstableApi::class)
internal fun createWajedLocalPlayer(context: Context, live: Boolean = false): ExoPlayer {
    val app = context.applicationContext
    val renderers = DefaultRenderersFactory(app).setEnableDecoderFallback(true)
    val audio = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    // Start promptly, but keep a useful rolling buffer to absorb short network stalls.
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            if (live) 12_000 else 15_000,
            if (live) 30_000 else 45_000,
            if (live) 1_500 else 1_200,
            3_500
        )
        .build()
    return ExoPlayer.Builder(app, renderers)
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
        audio.none { it.isSupported } -> "ترميز الصوت غير مدعوم على هذا الجهاز"
        audio.none { it.isSelected } -> "لم يتم اختيار مسار صوتي"
        else -> null
    }
}
