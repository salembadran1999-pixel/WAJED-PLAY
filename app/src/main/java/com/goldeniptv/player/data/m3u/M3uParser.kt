package com.goldeniptv.player.data.m3u

import com.goldeniptv.player.data.model.MediaKind

/** Pure Kotlin parser so playlist parsing can be unit-tested without Android. */
data class ParsedM3uEntry(
    val title: String,
    val url: String,
    val groupTitle: String,
    val logoUrl: String,
    val tvgId: String,
    val attributes: Map<String, String>
)

object M3uParser {
    private val attributeRegex = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")

    fun parse(text: String): List<ParsedM3uEntry> {
        val entries = mutableListOf<ParsedM3uEntry>()
        var pending: PendingEntry? = null

        text.lineSequence().map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                when {
                    line.startsWith("#EXTINF", ignoreCase = true) -> {
                        pending = parseExtInf(line)
                    }
                    line.startsWith("#") -> Unit
                    pending != null && (line.startsWith("http://", true) ||
                        line.startsWith("https://", true) || line.startsWith("rtsp://", true) ||
                        line.startsWith("rtmp://", true) || line.startsWith("rtmps://", true) ||
                        line.startsWith("rtmpt://", true) || line.startsWith("rtsps://", true) ||
                        line.startsWith("udp://", true) || line.startsWith("rtp://", true) ||
                        line.startsWith("srt://", true) || line.startsWith("mms://", true) ||
                        line.startsWith("mmsh://", true)) -> {
                        val p = pending!!
                        entries += ParsedM3uEntry(
                            title = p.title.ifBlank { line.substringAfterLast('/').ifBlank { "Untitled" } },
                            url = line,
                            groupTitle = p.attributes["group-title"].orEmpty().ifBlank { "Uncategorized" },
                            logoUrl = p.attributes["tvg-logo"].orEmpty(),
                            tvgId = p.attributes["tvg-id"].orEmpty(),
                            attributes = p.attributes
                        )
                        pending = null
                    }
                }
            }
        return entries
    }


    fun classify(entry: ParsedM3uEntry): MediaKind {
        val group = entry.groupTitle.lowercase()
        val metadataType = listOf("tvg-type", "type", "content-type")
            .firstNotNullOfOrNull { entry.attributes[it] }
            .orEmpty()
            .lowercase()
        return when {
            listOf("series", "serial", "show", "drama", "مسلسل", "مسلسلات")
                .any { group.contains(it) || metadataType.contains(it) } -> MediaKind.SERIES
            listOf("movie", "movies", "vod", "film", "أفلام", "فيلم")
                .any { group.contains(it) || metadataType.contains(it) } -> MediaKind.MOVIE
            else -> MediaKind.LIVE
        }
    }

    private fun parseExtInf(line: String): PendingEntry {
        val commaIndex = line.indexOf(',')
        val metadata = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val title = if (commaIndex >= 0) line.substring(commaIndex + 1).trim() else ""
        val attrs = attributeRegex.findAll(metadata).associate { match ->
            match.groupValues[1].lowercase() to match.groupValues[2]
        }
        return PendingEntry(title, attrs)
    }

    private data class PendingEntry(val title: String, val attributes: Map<String, String>)
}
