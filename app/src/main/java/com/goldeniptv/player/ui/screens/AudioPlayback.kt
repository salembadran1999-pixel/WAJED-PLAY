package com.goldeniptv.player.ui.screens

import android.content.Context
import android.app.ActivityManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.goldeniptv.player.data.network.WAJED_USER_AGENT
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer

/** Shared socket pool, with explicit bounded HTTP redirects. Preserve range requests,
 * never downgrade HTTPS, never forward authorization/cookies to another origin. */
private val playbackHttp = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
    .retryOnConnectionFailure(true)
    // No disk response cache: authenticated live manifests and VOD segments must not replay stale bytes.
    .followRedirects(false).followSslRedirects(false)
    .addInterceptor { chain ->
        // Force one app identity and bypass intermediary caches for authenticated live/VOD bytes.
        var request = chain.request().newBuilder()
            .header("User-Agent", WAJED_USER_AGENT)
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .build()
        var response = chain.proceed(request)
        var hops = 0
        while (response.code in setOf(301, 302, 303, 307, 308)) {
            val location = response.header("Location")
            val target = location?.let { PlaybackRedirectPolicy.resolve(request.url, it) }
            response.close()
            if (++hops > 5 || target == null) throw IOException("Unsafe or excessive media redirect.")
            val builder = request.newBuilder().url(target)
            if (request.url.scheme != target.scheme || request.url.port != target.port) {
                builder.removeHeader("Authorization").removeHeader("Cookie").removeHeader("Proxy-Authorization")
            }
            if (response.code == 303 && request.method != "HEAD") builder.get()
            request = builder.build()
            response = chain.proceed(request)
        }
        response
    }.build()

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
    val http = OkHttpDataSource.Factory(playbackHttp).setUserAgent(WAJED_USER_AGENT)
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

