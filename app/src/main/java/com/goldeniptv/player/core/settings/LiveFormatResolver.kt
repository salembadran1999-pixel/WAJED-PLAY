package com.goldeniptv.player.core.settings

import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun resolveLiveFormat(item: MediaItem, format: LiveFormat): MediaItem {
    val extension = format.extension ?: return item
    if (item.kind != MediaKind.LIVE || item.streamUrl.isBlank() || '|' !in item.sourceKey) return item
    val base = item.sourceKey.substringBefore('|').toHttpUrlOrNull() ?: return item
    val username = item.sourceKey.substringAfter('|')
    val url = item.streamUrl.toHttpUrlOrNull() ?: return item
    if (base.scheme != url.scheme || base.host != url.host || base.port != url.port) return item
    val prefix = base.pathSegments.dropLastWhile { it.isEmpty() }
    val parts = url.pathSegments
    if (parts.size != prefix.size + 4 || parts.take(prefix.size) != prefix ||
        parts[prefix.size] != "live" || parts[prefix.size + 1] != username) return item
    val file = parts.last()
    if (file != "${item.id}.ts" && file != "${item.id}.m3u8") return item
    val resolved = url.newBuilder().setPathSegment(parts.lastIndex, "${item.id}.$extension").build()
    return item.copy(streamUrl = resolved.toString(), extension = extension)
}
