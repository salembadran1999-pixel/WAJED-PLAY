package com.goldeniptv.player.ui.screens

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import com.goldeniptv.player.data.model.MediaItem as Channel
import com.goldeniptv.player.data.model.ProviderLinks

@OptIn(UnstableApi::class)
internal class LiveFormatRetry(private val channel: Channel) {
    private val initial = ProviderLinks.preferred(channel)
    private val alternatives = ProviderLinks.alternatives(initial)
    private var next = 0

    fun retry(player: Player, error: PlaybackException): Boolean {
        if (next >= alternatives.size || !player.playWhenReady || player.deviceInfo.playbackType != 0) return false
        val current = player.currentMediaItem ?: return false
        val playing = current.localConfiguration?.uri?.toString()
        if (playing != initial.streamUrl && playing !in alternatives) return false
        val code = generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
        if (code != null) {
            if (code !in listOf(404, 405, 410, 415)) return false
        } else if (error.errorCode !in listOf(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE)) return false
        val url = alternatives[next++]
        val media = MediaItem.Builder().setUri(url).setMediaMetadata(current.mediaMetadata)
        mimeTypeFor("", url)?.let(media::setMimeType)
        val position = player.currentPosition.coerceAtLeast(0L)
        if (channel.kind == com.goldeniptv.player.data.model.MediaKind.LIVE) player.setMediaItem(media.build())
        else player.setMediaItem(media.build(), position)
        player.prepare()
        return true
    }
}

/** Connectivity and transient upstream failures; no retry loop for expired or invalid subscriptions. */
@OptIn(UnstableApi::class)
internal fun isTransientPlaybackError(error: PlaybackException): Boolean {
    if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT) return true
    val status = generateSequence<Throwable>(error) { it.cause }
        .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
    return status != null && UniversalPlaybackPolicy.transientHttpStatus(status)
}

