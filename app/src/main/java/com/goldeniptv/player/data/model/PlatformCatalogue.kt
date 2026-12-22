package com.goldeniptv.player.data.model

import java.util.Locale

internal data class WajedPlatform(val key: String, val label: String, val aliases: List<String>)

internal object PlatformCatalogue {
    val platforms = listOf(
        WajedPlatform("netflix", "Netflix", listOf("netflix", "نتفليكس", "نت فليكس", "نتفلكس")),
        WajedPlatform("shahid", "شاهد", listOf("shahid", "shahid vip", "shahid vip plus", "شاهد", "شاهد vip")),
        WajedPlatform("osn", "OSN+", listOf("osn", "osnplus", "osn plus")),
        WajedPlatform("disney", "Disney+", listOf("disney+", "disney plus", "disneyplus", "ديزني بلس")),
        WajedPlatform("prime", "Prime Video", listOf("prime video", "amazon prime", "amazon prime video", "primevideo", "امازون برايم", "برايم فيديو")),
        WajedPlatform("apple", "Apple TV+", listOf("apple tv+", "apple tv plus", "appletv+", "apple tv plus", "apple tv", "ابل تي في")),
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
        } || normalized(value) in setOf("4k", "uhd", "fhd", "hd", "sd", "1080p", "720p", "2160p", "hevc")
        var result = title.trim()
        repeat(5) {
            val leading = Regex("""^\[([^]]+)]\s*""").find(result)
            if (leading != null && knownMarker(leading.groupValues[1])) result = result.substring(leading.range.last + 1).trim()
            val trailing = Regex("""\s*\[([^]]+)]$""").find(result)
            if (trailing != null && knownMarker(trailing.groupValues[1])) result = result.substring(0, trailing.range.first).trim()
            if ('|' in result && knownMarker(result.substringBefore('|'))) result = result.substringAfter('|').trim()
            if ('|' in result && knownMarker(result.substringAfterLast('|'))) result = result.substringBeforeLast('|').trim()
        }
        return result
    }

    data class TmdbIdentity(val title: String, val year: Int, val kind: String, val tmdbId: Int, val imdbId: String, val originalTitle: String)
    fun identity(item: MediaItem): TmdbIdentity {
        val cleaned = cleanTitle(item.title)
        val suffix = Regex("""\s*[(\[]((?:18|19|20)\d{2})[)\]]\s*$""").find(cleaned)
        val year = (item.details.year.take(4).toIntOrNull() ?: suffix?.groupValues?.get(1)?.toIntOrNull() ?: 0).takeIf { it in 1880..2100 } ?: 0
        val title = if (suffix == null) cleaned else cleaned.substring(0,suffix.range.first).trim()
        return TmdbIdentity(title.takeIf { it.toByteArray(Charsets.UTF_8).size <= 480 }.orEmpty(),year,
            if (item.kind == MediaKind.MOVIE) "movie" else "tv",item.details.tmdbId ?: 0,item.details.imdbId,
            item.details.originalTitle.takeIf { it.toByteArray(Charsets.UTF_8).size <= 480 }.orEmpty())
    }

    fun itemKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

    fun providerKey(name: String): String {
        val n = normalized(name)
        val exact = platforms.firstOrNull { p -> p.aliases.any { normalized(it) == n } }
        if (exact != null) return exact.key
        val plan = n.replace(Regex("""\s+(standard with ads|with ads|basic with ads|premium|ads|ad supported)$"""), "")
        return platforms.firstOrNull { p -> p.aliases.any { normalized(it) == plan } }?.key ?: "tmdb:" + n
    }

    fun verifiedPlatforms(verified: Map<String, List<String>>): List<WajedPlatform> =
        verified.values.flatten().distinctBy(::providerKey).mapNotNull { name ->
            val key = providerKey(name)
            if (key.startsWith("tmdb:")) WajedPlatform(key, name, emptyList()) else null
        }.sortedBy { it.label }

    fun availablePlatforms(grouped: Map<String,List<MediaItem>>, verified: Map<String,List<String>>): List<WajedPlatform> =
        (platforms + verifiedPlatforms(verified)).filter { grouped[it.key]?.isNotEmpty() == true }

    fun logoPathsByPlatform(logos: Map<String,String>): Map<String,String> = buildMap {
        val knownLabels=platforms.associate { it.key to normalized(it.label) }
        // Prefer a logo whose provider label is exactly the brand rather than a plan variant.
        logos.entries.sortedBy { (name,_) -> normalized(name) == knownLabels[providerKey(name)] }.forEach { (name,path) ->
            if(Regex("""/[A-Za-z0-9_-]{1,128}\.(?:png|jpg|jpeg|webp)""", RegexOption.IGNORE_CASE).matches(path))
                put(providerKey(name),path)
        }
    }

    fun group(items: List<MediaItem>, verified: Map<String, List<String>> = emptyMap(), strict: Boolean = false): Map<String, List<MediaItem>> {
        val out = linkedMapOf<String, MutableList<MediaItem>>()
        for (item in items) {
            if (item.kind != MediaKind.MOVIE && item.kind != MediaKind.SERIES) continue
            val confirmed = verified[itemKey(item)]
            val keys = if (confirmed != null) confirmed.filter { it.isNotBlank() }.map(::providerKey).toSet().ifEmpty { setOf("unknown") }
                else if (strict) setOf("unknown") else keys(item).ifEmpty { setOf("unknown") }
            keys.forEach { out.getOrPut(it) { mutableListOf() }.add(item) }
        }
        return out
    }
}

