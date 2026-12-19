package com.goldeniptv.player.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.goldeniptv.player.core.settings.ExternalPlayer
import com.goldeniptv.player.data.model.MediaItem

internal fun openExternalPlayer(context: Context, item: MediaItem, selection: ExternalPlayer): Boolean {
    val url = Uri.parse(item.streamUrl)
    if (url.scheme !in listOf("https", "http")) return false
    val packages = when (selection) {
        ExternalPlayer.INTERNAL -> return false
        ExternalPlayer.VLC -> listOf("org.videolan.vlc")
        ExternalPlayer.MX -> listOf("com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro")
    }
    for (app in packages) {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(url, "video/*").setPackage(app)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Try another supported MX edition, then let WAJED handle playback.
        } catch (_: SecurityException) {
            // Don't fall back to an arbitrary app with the subscription link.
        } catch (_: IllegalArgumentException) {
            return false
        }
    }
    return false
}
