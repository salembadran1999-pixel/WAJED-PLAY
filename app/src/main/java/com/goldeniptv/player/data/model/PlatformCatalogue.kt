package com.goldeniptv.player.data.model

import java.util.Locale

internal data class WajedPlatform(val key: String, val label: String, val aliases: List<String>)

internal object PlatformCatalogue {
    val platforms = listOf(
        WajedPlatform("netflix", "Netflix", listOf("netflix", "نتفليكس", "نت فليكس", "نتفلكس")),
        WajedPlatform("shahid", "شاهد", listOf("shahid", "shahid vip", "shahid vip plus", "شاهد", "شاهد vip")),
        WajedPlatform("osn", "OSN+", listOf("osn", "osnplus", "osn plus")),
        WajedPlatform("disney", "Disney+", listOf("disney+", "disney plus", "disneyplus", "ديزني بلس", "ديزني")),
        WajedPlatform("prime", "Prime Video", listOf("prime video", "amazon prime", "amazon prime video", "primevideo", "امازون برايم", "برايم فيديو")),
        WajedPlatform("apple", "Apple TV+", listOf("apple tv+", "apple tv plus", "appletv+", "apple tv plus", "apple tv", "ابل تي في")),
        WajedPlatform("watchit", "WATCH IT", listOf("watch it", "watchit", "واتش ات", "واتش ايت", "واتشد", "watch it!")),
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
        WajedPlatform("yango", "Yango Play", listOf("yango play", "yangoplay", "يانغو بلاي", "يانجو بلاي", "يناجو بلاي", "يانغو")),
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

    /** Reproduce the panel's exact existing cache key without uploading title metadata. */
    fun sharedCacheKey(id: TmdbIdentity, region:String, unicodeLower:Boolean): String {
        fun normalizeForPanel(value:String):String {
            val stripped=value.replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ى','ي').replace("ـ","")
                .replace(panelDiacritics,"")
            val lower=if(unicodeLower)stripped.lowercase(Locale.ROOT) else buildString(stripped.length) {
                for(ch in stripped)append(if(ch in 'A'..'Z') ch.lowercaseChar() else ch)
            }
            return lower.replace(panelNonWords," ").trim()
        }
        // PHP json_encode default: every non-ASCII UTF-16 unit is escaped.
        val hex="0123456789abcdef"
        fun quoted(value:String)=buildString {
            append('"')
            for(ch in value) {
                val n=ch.code
                if(n>127){append("\\u");append(hex[(n ushr 12) and 15]);append(hex[(n ushr 8) and 15]);append(hex[(n ushr 4) and 15]);append(hex[n and 15])}
                else append(ch)
            }
            append('"')
        }
        val imdb=id.imdbId.takeIf{panelImdb.matches(it)}.orEmpty()
        val json="[${quoted(id.kind)},${quoted(normalizeForPanel(id.title))},${id.year},${quoted(region)},${id.tmdbId.coerceAtLeast(0)},${quoted(imdb)},${quoted(normalizeForPanel(id.originalTitle))}]"
        return buildString(64) {
            for(b in java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray(Charsets.UTF_8))) {
                val n=b.toInt() and 255; append(hex[n ushr 4]);append(hex[n and 15])
            }
        }
    }
    private val panelDiacritics=Regex("[\\u064B-\\u065F]")
    private val panelNonWords=Regex("[^\\p{L}\\p{N}]+")
    private val panelImdb=Regex("tt[0-9]{5,12}")

    fun itemKey(item: MediaItem) = "${item.sourceKey}:${item.kind}:${item.id}"

    private val providerAliases by lazy {
        buildMap<String,String> { for(platform in platforms) for(alias in platform.aliases) put(normalized(alias),platform.key) }
    }
    private val planSuffix = Regex("""\s+(standard with ads|with ads|basic with ads|premium|ads|ad supported)$""")
    fun providerKey(name: String): String {
        val n = normalized(name)
        return providerAliases[n] ?: providerAliases[n.replace(planSuffix,"")] ?: "tmdb:" + n
    }

    fun verifiedPlatforms(verified: Map<String, List<String>>): List<WajedPlatform> =
        verified.values.flatten().distinctBy(::providerKey).mapNotNull { name ->
            val key = providerKey(name)
            if (key.startsWith("tmdb:")) WajedPlatform(key, name, emptyList()) else null
        }.sortedBy { it.label }

    // Only explicit category labels qualify. Avoid phrases such as "شاهد مؤخراً",
    // "Netflix vs Disney" and arbitrary title similarities.
    private val categoryWords = setOf(
        "ar","en","uk","us","kw","eg","sa","ae","qa","om","bh","tr","fr","de","es","it","in","pk","br","lat","eu","asia","arab","arabic","english","turkish","hindi","korean","indian","foreign","international",
        "movies","movie","films","film","series","tv","shows","show","vod","original","originals","exclusive","exclusives","new","latest","dubbed","subbed","subtitles","multi","hd","fhd","uhd","4k","8k","sd","1080p","720p","2160p","platform","platforms",
        "افلام","فيلم","مسلسلات","مسلسل","محتوى","منصة","منصات","عربي","عربية","العربية","اجنبي","اجنبية","الاجنبية","انجليزي","انجليزية","تركي","تركية","هندي","هندية","كوري","كورية","مترجم","مترجمة","مدبلج","مدبلجة","حصري","حصريات","الجديدة","جديد","جديدة","الاصلية","اصلي","خليجي","خليجية","مصرية","مصري","عالمية","عالمي","اسيوية","اسيوي","اوروبية","اوروبي","امريكية","امريكي"
    )

    private val categoryAliases = platforms.flatMap { p -> p.aliases.map { normalized(it) to p.key } }
        .distinct().sortedByDescending { it.first.length }
    private val categorySeparators = Regex("""[|/:;»«•·–—\[\]{}()_-]+""")
    private val categoryTokens = Regex("""[\p{L}\p{N}]+""")
    private val categoryCache = object : LinkedHashMap<String,Set<String>>(2048, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String,Set<String>>?) = size > 2048
    }

    fun categoryKeys(category: String): Set<String> {
        val text=normalized(category)
        if(text.isBlank()) return emptySet()
        synchronized(categoryCache) { categoryCache[text] }?.let { return it }
        fun classify(): Set<String> {
            val found=patterns.filterValues { rules -> rules.any { it.containsMatchIn(text) } }.keys
            if(found.size!=1)return emptySet()
            val key=found.single()
            val aliases=categoryAliases.filter { it.second==key }.map { it.first }
            // A distinct branded segment in a decorated provider category is explicit.
            val segments=text.split(categorySeparators).map { it.trim() }.filter { it.isNotBlank() }
            if(key!="shahid" && segments.size>1 && segments.any { it in aliases })return setOf(key)
            var residual=text
            for(alias in aliases)residual=residual.replace(Regex("(?<![\\p{L}\\p{N}])"+Regex.escape(alias)+"(?![\\p{L}\\p{N}])")," ")
            val tokens=categoryTokens.findAll(residual).map { it.value }.toList()
            if(tokens.all { it in categoryWords || it.toIntOrNull()?.let { year -> year in 1900..2100 }==true })return setOf(key)
            return emptySet()
        }
        return classify().also { synchronized(categoryCache) { categoryCache[text]=it } }
    }

    data class CategoryIndex(val items: List<MediaItem>,val groups: Map<String,List<MediaItem>>)

    /** First pass the primary category; then explicit secondary categories, preserving order. */
    fun categoryIndex(items: List<MediaItem>): CategoryIndex {
        val vod=items.filter { it.kind==MediaKind.MOVIE || it.kind==MediaKind.SERIES }.distinctBy(::itemKey)
        val groups=linkedMapOf<String,LinkedHashMap<String,MediaItem>>()
        fun add(item:MediaItem,keys:Set<String>){keys.forEach { key -> groups.getOrPut(key){linkedMapOf()}.getOrPut(itemKey(item)){item} }}
        vod.forEach { item -> add(item,categoryKeys(item.category)) }
        vod.forEach { item -> add(item,item.secondaryCategories.flatMap(::categoryKeys).toSet()) }
        return CategoryIndex(vod,groups.mapValues { it.value.values.toList() })
    }

    /** Verified external data supplements direct category assignments; never drops a direct assignment. */
    fun categoryFirst(index: CategoryIndex,verified: Map<String,List<String>>, manualKeys: Set<String> = emptySet()): Map<String,List<MediaItem>> {
        val out=linkedMapOf<String,LinkedHashMap<String,MediaItem>>()
        index.groups.forEach { (key,items) -> out[key]=LinkedHashMap<String,MediaItem>().apply { items.filterNot { itemKey(it) in manualKeys }.forEach { put(itemKey(it),it) } } }
        index.items.forEach { item ->
            verified[itemKey(item)].orEmpty().filter { it.isNotBlank() }.map(::providerKey).distinct().forEach { key ->
                out.getOrPut(key){linkedMapOf()}.getOrPut(itemKey(item)){item}
            }
        }
        return out.mapValues { it.value.values.toList() }
    }

    fun availablePlatforms(grouped: Map<String,List<MediaItem>>, verified: Map<String,List<String>>): List<WajedPlatform> =
        (platforms + verifiedPlatforms(verified)).filter { grouped[it.key]?.isNotEmpty() == true }
            .sortedBy { listOf("shahid","osn","netflix","watchit","starz","apple","disney","prime").indexOf(it.key).let { rank -> if(rank < 0) Int.MAX_VALUE else rank } }

    private val featuredKeys = listOf("shahid","netflix","watchit","starz","disney","yango")

    fun featuredPlatforms(grouped: Map<String,List<MediaItem>>): List<WajedPlatform> =
        featuredKeys.mapNotNull { key -> platforms.firstOrNull { it.key == key && grouped[key]?.isNotEmpty() == true } }

    // Build only the six requested groups, never allocate unrelated providers' lists.
    fun featuredGroups(index: CategoryIndex, verified: Map<String,List<String>>, manualKeys: Set<String>): Map<String,List<MediaItem>> {
        val out=linkedMapOf<String,LinkedHashMap<String,MediaItem>>()
        val featured=featuredKeys.toSet()
        for(key in featuredKeys) {
            val group=linkedMapOf<String,MediaItem>()
            for(item in index.groups[key].orEmpty()) { val id=itemKey(item);if(id !in manualKeys)group[id]=item }
            if(group.isNotEmpty())out[key]=group
        }
        val mapped=HashMap<String,String>()
        for(item in index.items) {
            val id=itemKey(item)
            for(name in verified[id].orEmpty()) {
                val key=mapped.getOrPut(name){providerKey(name)}
                if(key in featured)out.getOrPut(key){linkedMapOf()}[id]=item
            }
        }
        return out.mapValues { it.value.values.toList() }
    }

    data class RecentListing(val recent: List<MediaItem>, val remaining: List<MediaItem>, val badges: Map<String,String>)

    /** New releases/episodes (90 days) and recent local library updates (30 days). */
    fun recentListing(items: List<MediaItem>, activityDates: Map<String,String>, now: Long = System.currentTimeMillis()): RecentListing {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val day = 86_400_000L
        val dates = mutableMapOf<String,Long>()
        val badges = linkedMapOf<String,String>()
        val unique = items.distinctBy(::itemKey)
        val parsedDates = HashMap<String,Long>()
        val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        for (item in unique) {
            val key = itemKey(item)
            val date = activityDates[key].orEmpty()
            val release = parsedDates.getOrPut(date) { if (datePattern.matches(date))
                runCatching { formatter.parse(date)?.time ?: 0L }.getOrDefault(0L) else 0L }
            val local = item.catalogueTimestampMs.takeIf { it in 1..now } ?: 0L
            val recentRelease = release in (now - 90*day)..now
            val recentLocal = local in (now - 30*day)..now
            if (recentRelease || recentLocal) {
                dates[key] = maxOf(if(recentRelease) release else 0L, if(recentLocal) local else 0L)
                badges[key] = if (recentRelease) (if(item.kind==MediaKind.SERIES) "عرض حديث" else "إصدار حديث") else "تحديث حديث"
            }
        }
        return RecentListing(unique.filter { itemKey(it) in dates }.sortedByDescending { dates[itemKey(it)] ?: 0L },
            unique.filter { itemKey(it) !in dates }, badges)
    }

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


