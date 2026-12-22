package com.goldeniptv.player.data.model

import java.util.Locale

internal data class WajedPlatform(val key: String, val label: String, val aliases: List<String>)

internal object PlatformCatalogue {
    val platforms = listOf(
        WajedPlatform("netflix", "Netflix", listOf("netflix", "نتفليكس", "نت فليكس", "نتفلكس")),
        WajedPlatform("shahid", "شاهد", listOf("shahid", "shahid vip", "شاهد", "شاهد vip")),
        WajedPlatform("osn", "OSN+", listOf("osn", "osnplus", "osn plus")),
        WajedPlatform("disney", "Disney+", listOf("disney+", "disney plus", "disneyplus", "ديزني بلس")),
        WajedPlatform("prime", "Prime Video", listOf("prime video", "amazon prime", "primevideo", "امازون برايم", "برايم فيديو")),
        WajedPlatform("apple", "Apple TV+", listOf("apple tv+", "apple tv plus", "appletv+", "apple tv", "ابل تي في")),
        WajedPlatform("watchit", "WATCH IT", listOf("watch it", "watchit", "واتش ات", "واتش ايت")),
        WajedPlatform("starz", "STARZPLAY", listOf("starzplay", "starz play", "ستارز بلاي")),
        WajedPlatform("tod", "TOD", listOf("tod", "تود")),
        WajedPlatform("max", "HBO Max", listOf("hbo max", "hbomax", "hbo", "اتش بي او")),
        WajedPlatform("hulu", "Hulu", listOf("hulu", "هولو")),
        WajedPlatform("paramount", "Paramount+", listOf("paramount+", "paramount plus", "paramountplus")),
        WajedPlatform("peacock", "Peacock", listOf("peacock")),
        WajedPlatform("crunchyroll", "Crunchyroll", listOf("crunchyroll", "كرانشي رول")),
        WajedPlatform("viu", "Viu", listOf("viu", "فيو")),
        WajedPlatform("weyyak", "وياك", listOf("weyyak", "وياك")),
        WajedPlatform("jawwy", "جوي TV", listOf("jawwy", "jawwy tv", "جوي تي في")),
        WajedPlatform("stctv", "stc tv", listOf("stc tv", "stctv")),
        WajedPlatform("yango", "Yango Play", listOf("yango play", "yangoplay", "يانغو بلاي")),
        WajedPlatform("discovery", "discovery+", listOf("discovery+", "discovery plus")),
        WajedPlatform("mgm", "MGM+", listOf("mgm+", "mgm plus")),
        WajedPlatform("bbc", "BBC iPlayer", listOf("bbc iplayer", "iplayer")),
        WajedPlatform("mubi", "MUBI", listOf("mubi")),
        WajedPlatform("viki", "Rakuten Viki", listOf("rakuten viki", "viki")),
        WajedPlatform("iqiyi", "iQIYI", listOf("iqiyi")),
        WajedPlatform("wetv", "WeTV", listOf("wetv", "we tv")),
        WajedPlatform("zee5", "ZEE5", listOf("zee5", "zee 5")),
        WajedPlatform("sonyliv", "SonyLIV", listOf("sonyliv", "sony liv")),
        WajedPlatform("hotstar", "JioHotstar", listOf("jiohotstar", "hotstar")),
        WajedPlatform("britbox", "BritBox", listOf("britbox")),
        WajedPlatform("youtube", "YouTube", listOf("youtube", "يوتيوب")),
        WajedPlatform("lionsgate", "Lionsgate Play", listOf("lionsgate play")),
        WajedPlatform("rakuten", "Rakuten TV", listOf("rakuten tv"))
    )
    private fun normalized(s: String) = s.lowercase(Locale.ROOT).replace('أ','ا').replace('إ','ا').replace('آ','ا').replace(Regex("[\\u064B-\\u065F]"), "").replace(Regex("\\s+"), " ").trim()
    private val patterns = platforms.associate { platform -> platform.key to platform.aliases.map {
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(normalized(it)) + "(?![\\p{L}\\p{N}])")
    } }
    /** Accept explicit provider markers; do not infer a platform from a similar title. */
    fun keys(item: MediaItem): Set<String> {
        fun match(values: List<String>): Set<String> {
            val text = values.joinToString(" | ") { normalized(it) }
            return patterns.filterValues { list -> list.any { it.containsMatchIn(text) } }.keys
        }
        // Explicit provider metadata outranks a misfiled category.
        val explicit = match(item.platformHints)
        if (explicit.isNotEmpty()) return explicit
        val markedTitle = Regex("\\[([^]]+)\\]|\\(([^)]+)\\)").findAll(item.title)
            .map { it.groupValues[1].ifBlank { it.groupValues[2] } }.toList()
        val prefix = item.title.substringBefore('|').takeIf { '|' in item.title }.orEmpty()
        val tags = match(markedTitle + prefix)
        if (tags.isNotEmpty()) return tags
        return match(item.secondaryCategories + item.category)
    }
    fun cleanTitle(title: String): String {
        fun knownMarker(value: String) = platforms.any { platform ->
            platform.aliases.any { normalized(it) == normalized(value) }
        }
        var result = title.trim()
        val leading = Regex("""^\[([^]]+)]\s*""").find(result)
        if (leading != null && knownMarker(leading.groupValues[1])) result = result.substring(leading.range.last + 1).trim()
        val trailing = Regex("""\s*\[([^]]+)]$""").find(result)
        if (trailing != null && knownMarker(trailing.groupValues[1])) result = result.substring(0, trailing.range.first).trim()
        if ('|' in result && knownMarker(result.substringBefore('|'))) result = result.substringAfter('|').trim()
        return result
    }

    fun itemKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

    fun providerKey(name: String): String {
        val n = normalized(name)
        return patterns.entries.firstOrNull { (_, rules) -> rules.any { it.containsMatchIn(n) } }?.key
            ?: "tmdb:" + n
    }

    fun verifiedPlatforms(verified: Map<String, List<String>>): List<WajedPlatform> =
        verified.values.flatten().distinctBy(::providerKey).mapNotNull { name ->
            val key = providerKey(name)
            if (key.startsWith("tmdb:")) WajedPlatform(key, name, emptyList()) else null
        }.sortedBy { it.label }

    fun group(items: List<MediaItem>, verified: Map<String, List<String>> = emptyMap()): Map<String, List<MediaItem>> {
        val out = linkedMapOf<String, MutableList<MediaItem>>()
        for (item in items) {
            if (item.kind != MediaKind.MOVIE && item.kind != MediaKind.SERIES) continue
            val keys = verified[itemKey(item)].orEmpty().filter { it.isNotBlank() }.map(::providerKey).toSet().ifEmpty { keys(item) }.ifEmpty { setOf("unknown") }
            keys.forEach { out.getOrPut(it) { mutableListOf() }.add(item) }
        }
        return out
    }
}

