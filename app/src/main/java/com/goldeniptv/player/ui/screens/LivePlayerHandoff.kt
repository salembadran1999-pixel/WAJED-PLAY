package com.goldeniptv.player.ui.screens

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind

internal val LocalLivePlayerHandoff = staticCompositionLocalOf<LivePlayerHandoff?> { null }

internal data class WarmLivePlayer(val item: MediaItem, val player: ExoPlayer, val muted: Boolean)

internal fun MediaItem.sameLiveStream(other: MediaItem): Boolean =
    kind == MediaKind.LIVE && other.kind == MediaKind.LIVE &&
        sourceKey == other.sourceKey && id == other.id && streamUrl == other.streamUrl

/** Main-thread, one-shot ownership transfer; never open a second connection just to enlarge. */
@OptIn(UnstableApi::class)
internal class LivePlayerHandoff {
    private val handler = Handler(Looper.getMainLooper())
    private var pending: WarmLivePlayer? = null
    private val expire = Runnable { clear() }

    fun offer(item: MediaItem, player: ExoPlayer, muted: Boolean): Boolean {
        if (item.kind != MediaKind.LIVE || item.streamUrl.isBlank() ||
            player.playerError != null ||
            (player.playbackState != Player.STATE_READY && player.playbackState != Player.STATE_BUFFERING) ||
            player.currentMediaItem?.localConfiguration?.uri?.toString() != item.streamUrl) return false
        clear()
        pending = WarmLivePlayer(item, player, muted)
        handler.postDelayed(expire, 5_000L)
        return true
    }

    fun take(item: MediaItem): WarmLivePlayer? {
        val candidate = pending ?: return null
        pending = null
        handler.removeCallbacks(expire)
        if (!candidate.item.sameLiveStream(item) || candidate.player.playerError != null ||
            candidate.player.playbackState == Player.STATE_IDLE ||
            candidate.player.playbackState == Player.STATE_ENDED) {
            candidate.player.release()
            return null
        }
        return candidate
    }

    fun clear() {
        handler.removeCallbacks(expire)
        val old = pending
        pending = null
        old?.player?.release()
    }
}
