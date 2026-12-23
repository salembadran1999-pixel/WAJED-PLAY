package com.goldeniptv.player.data.model

import java.util.Locale

/** Presentation only: group quality variants without changing subscription IDs or playback URLs. */
internal object PlatformShelfCatalogue {
    private val quality = Regex("""(?i)(?:4k|uhd|fhd|hd|sd|1080p|720p|2160p|hevc|h[ .]?265|h[ .]?264|hdr10\+?|hdr|dolby vision)""")
    private val trailingQuality = Regex("""(?i)(?:\s+|\s*[-|]\s*)(?:4k|uhd|fhd|hd|sd|1080p|720p|2160p|hevc|h[ .]?265|h[ .]?264|hdr10\+?|hdr|dolby vision)$""")
    private val bracketQuality = Regex("""\s*[\[(]([^\])]+)[\])]\s*$""")
    private val yearSuffix = Regex("""\s*[(\[]((?:18|19|20)\d{2})[)\]]\s*$""")
    private val spaces = Regex("\\s+")

    data class Work(
        val primary: MediaItem,
        val versions: List<MediaItem>,
        val title: String,
        val badge: String?,
        val rating: Double? = null
    ) {
        val key: String get() = PlatformCatalogue.itemKey(primary)
        val kind: MediaKind get() = primary.kind
    }
    data class Shelves(val recent:List<Work>,val remaining:List<Work>,val newestFirst:List<Work> = recent+remaining) {
        val empty: Boolean get() = recent.isEmpty() && remaining.isEmpty()
    }
    private data class Identity(val base:String,val year:Int,val tmdb:Int,val imdb:String,val source:String)
    private data class Candidate(val item:MediaItem,val identity:Identity,val display:String,val badge:String?)
    private data class Group(val members:MutableList<Candidate>)

    private fun stripQuality(value:String):String {
        var result=PlatformCatalogue.cleanTitle(value)
        repeat(6) {
            val b=bracketQuality.find(result)
            result=if(b!=null && quality.matches(b.groupValues[1].trim()))result.substring(0,b.range.first).trim()
                else result.replace(trailingQuality,"").trim()
        }
        return result
    }
    private fun candidate(item:MediaItem,badge:String?):Candidate {
        // Strip quality before and after the year; keep parts, seasons and named editions.
        val title=stripQuality(item.title)
        val suffix=yearSuffix.find(title)
        val base=stripQuality(if(suffix!=null)title.substring(0,suffix.range.first) else title)
        val identity=PlatformCatalogue.identity(item)
        val year=identity.year.takeIf { it>0 } ?: suffix?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val key=base.lowercase(Locale.ROOT).replace(spaces," ").trim()
        val display=if(suffix!=null)base+" ("+suffix.groupValues[1]+")" else base
        return Candidate(item,Identity(key,year,identity.tmdbId,identity.imdbId,item.sourceKey),display.ifBlank{item.title},badge)
    }
    private fun compatible(a:Identity,b:Identity):Boolean {
        if(a.base.isBlank()||a.base!=b.base)return false
        if(a.year>0&&b.year>0&&a.year!=b.year)return false
        if(a.tmdb>0&&b.tmdb>0&&a.tmdb!=b.tmdb)return false
        if(a.imdb.isNotBlank()&&b.imdb.isNotBlank()&&a.imdb!=b.imdb)return false
        // Never guess across unrelated sources without the same year or authoritative ID.
        return a.source==b.source || (a.year>0&&a.year==b.year) ||
            (a.tmdb>0&&a.tmdb==b.tmdb) || (a.imdb.isNotBlank()&&a.imdb==b.imdb)
    }
    fun qualityLabel(item:MediaItem):String? {
        val match=Regex("""(?i)(?<![\p{L}\p{N}])(?:2160p|4k|uhd|1080p|fhd|720p|hd|sd)(?![\p{L}\p{N}])""").find(item.title)
        return when(match?.value?.uppercase(Locale.ROOT)) {
            "2160P","4K","UHD" -> "4K"
            "1080P","FHD" -> "FHD"
            "720P","HD" -> "HD"
            "SD" -> "SD"
            else -> null
        }
    }
    fun build(listing:PlatformCatalogue.RecentListing,displayTitles:Map<String,String> = emptyMap(),ratings:Map<String,Double> = emptyMap(),activityDates:Map<String,String> = emptyMap(),now:Long = System.currentTimeMillis()):Shelves {
        val original=listing.recent+listing.remaining
        val seen=HashSet<String>()
        val buckets=linkedMapOf<Pair<MediaKind,String>,MutableList<Group>>()
        val ordered=mutableListOf<Group>()
        for(item in original) {
            if(item.kind!=MediaKind.MOVIE&&item.kind!=MediaKind.SERIES)continue
            if(!seen.add(PlatformCatalogue.itemKey(item)))continue
            val c=candidate(item,listing.badges[PlatformCatalogue.itemKey(item)])
            val bucket=buckets.getOrPut(item.kind to c.identity.base){mutableListOf()}
            // Every version must agree, preventing an unknown-year item bridging remakes.
            val group=bucket.firstOrNull { g->g.members.all { compatible(it.identity,c.identity) } }
                ?: Group(mutableListOf()).also{bucket.add(it);ordered.add(it)}
            group.members.add(c)
        }
        val recent=mutableListOf<Work>();val remaining=mutableListOf<Work>()
        val recentIds=listing.recent.mapTo(HashSet(),PlatformCatalogue::itemKey)
        for(g in ordered) {
            val first=g.members.first()
            val best=g.members.firstOrNull { it.item.posterUrl.isNotBlank() } ?: first
            val badge=g.members.firstNotNullOfOrNull { it.badge }
            val labels=g.members.mapNotNull { m->displayTitles[PlatformCatalogue.itemKey(m.item)]?.trim()?.takeIf { it.isNotBlank() } }.distinct()
            val original=g.members.map{it.item.details.originalTitle.trim()}.filter{it.isNotBlank() && it.any{ch->ch in '\u0600'..'\u06ff'}}.distinct()
            val label=labels.singleOrNull() ?: original.singleOrNull()
            val shown=if(first.display.any{it in '\u0600'..'\u06ff'} || label==null)first.display
                else if(first.identity.year>0 && yearSuffix.find(label)==null) "$label (${first.identity.year})" else label
            val scores=g.members.mapNotNull{ratings[PlatformCatalogue.itemKey(it.item)]?.takeIf{v->v.isFinite()&&v in 0.0..10.0}}.distinct()
            val score=scores.singleOrNull()
            val work=Work(best.item,g.members.map{it.item},shown,badge,score)
            if(g.members.any { PlatformCatalogue.itemKey(it.item) in recentIds })recent.add(work) else remaining.add(work)
        }
        return Shelves(recent,remaining,sortNewest(recent+remaining,activityDates,now))
    }

    /** Sort the whole shelf independently of badges, source category and manual assignment.
     * TMDB release/last-air date > production year > local addition date when unknown.
     * Precompute keys once so the comparator never parses dates or walks variants.
     */
    private fun sortNewest(works:List<Work>,activityDates:Map<String,String>,now:Long):List<Work> {
        val formatter=java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply {
            isLenient=false
            timeZone=java.util.TimeZone.getTimeZone("UTC")
        }
        val pattern=Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        val parsed=HashMap<String,Long?>()
        fun date(value:String):Long?=parsed.getOrPut(value){
            if(!pattern.matches(value)) null else runCatching { formatter.parse(value)?.time }.getOrNull()?.takeIf { it<=now }
        }
        data class Ranked(val work:Work,val release:Long,val added:Long)
        return works.map { work ->
            val known=work.versions.mapNotNull { item ->
                date(activityDates[PlatformCatalogue.itemKey(item)].orEmpty())
            }.maxOrNull()
            val year=work.versions.map { candidate(it,null).identity.year }.filter { it>0 }.maxOrNull()
            val yearDate=year?.let { date("$it-01-01") }
            val local=work.versions.maxOfOrNull { it.catalogueTimestampMs.takeIf { stamp->stamp in 1..now } ?: 0L } ?: 0L
            Ranked(work,known?:yearDate?:local.takeIf{it>0L}?:Long.MIN_VALUE,local)
        }.sortedWith(compareByDescending<Ranked>{it.release}
            .thenByDescending{it.added}.thenBy{it.work.title.lowercase(Locale.ROOT)}.thenBy{it.work.key})
            .map{it.work}
    }
}
