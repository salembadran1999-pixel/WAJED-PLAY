package com.goldeniptv.player.data.m3u

import com.goldeniptv.player.data.network.WAJED_USER_AGENT
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class M3uClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    private fun parseAddedAt(attributes: Map<String, String>): Long {
        val raw = listOf("added", "date", "tvg-date", "last-modified")
            .firstNotNullOfOrNull { attributes[it]?.trim()?.toLongOrNull()?.takeIf { value -> value > 0L } }
            ?: return 0L
        return if (raw < 100_000_000_000L) raw * 1_000L else raw
    }

    suspend fun load(url: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url.trim())
            .header("User-Agent", WAJED_USER_AGENT)
            .get()
            .build()
        val content = client.newCall(request).consumeCancellable { response ->
            if (!response.isSuccessful) throw IOException("Playlist server returned HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        run {
            if (content.isBlank()) throw IOException("The playlist is empty.")
            if (content.lineSequence().any { it.trim().startsWith("#EXT-X-STREAM-INF") || it.trim().startsWith("#EXT-X-TARGETDURATION") }) {
                return@withContext listOf(MediaItem("hls", "بث مباشر", MediaKind.LIVE, url.trim(),
                    category = "مباشر", extension = "m3u8", sourceKey = url.trim()))
            }
            val parsed = M3uParser.parse(content)
            if (parsed.isEmpty()) throw IOException("No playable entries were found in this M3U playlist.")
            val groupOrder = linkedMapOf<String, Int>()
            parsed.mapIndexed { index, entry ->
                val kind = M3uParser.classify(entry)
                val groupKey = entry.groupTitle.trim().ifBlank { "Uncategorized" }
                val categoryOrder = groupOrder.getOrPut(groupKey) { groupOrder.size }
                MediaItem(
                    id = "m3u-$index-${entry.url.hashCode()}",
                    title = entry.title,
                    kind = kind,
                    streamUrl = entry.url,
                    category = groupKey,
                    posterUrl = entry.logoUrl,
                    logoUrl = entry.logoUrl,
                    epgId = entry.tvgId,
                    sourceKey = url.trim(),
                    categoryId = "m3u:$groupKey",
                    categoryOrder = categoryOrder,
                    catalogueTimestampMs = parseAddedAt(entry.attributes)
                )
            }
        }
    }
}
