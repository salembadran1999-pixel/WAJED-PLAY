package com.goldeniptv.player.data.model

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Metadata only. The index never supplies a playback URL or credentials. */
internal data class CentralPlatformRow(
    val id: String, val kind: String, val title: String, val year: Int,
    val tmdbId: Int, val imdbId: String, val originalTitle: String,
    val providers: List<String>, val added: Long, val manual: Boolean,
    val displayTitle: String = ""
)

internal object CentralPlatformIndex {
    private val diacritics = Regex("[\\u064B-\\u065F]")
    private val nonWords = Regex("[^\\p{L}\\p{N}]+")
    private val imdb = Regex("tt[0-9]{5,12}")
    fun normalize(value: String): String {
        val normalized = value.replace('أ','ا').replace('إ','ا').replace('آ','ا')
            .replace('ى','ي').replace("ـ","").replace(diacritics,"")
        return buildString(normalized.length) {
            for (c in normalized) append(if(c in 'A'..'Z') c.lowercaseChar() else c)
        }.replace(nonWords," ").trim()
    }
    private fun hash(s:String):String {
        val hex="0123456789abcdef"
        return buildString(64) { for (b in MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))) {
            val n=b.toInt() and 255;append(hex[n ushr 4]);append(hex[n and 15])
        } }
    }
    /** XtreamApi sourceKey is serverURL|username. The username is never hashed or transmitted. */
    fun sameSourceId(item:MediaItem,kind:String):String? {
        val base=item.sourceKey.substringBeforeLast('|',"").trim().trimEnd('/')
        if(!base.startsWith("http://")&&!base.startsWith("https://"))return null
        if(item.id.isBlank())return null
        return hash(hash(base)+"|"+kind+"|"+item.id)
    }
    private fun titleKey(kind:String,title:String,year:Int):String? =
        normalize(title).takeIf { it.isNotBlank()&&year in 1880..2100 }?.let { "$kind|$year|$it" }
    private fun compatible(i:PlatformCatalogue.TmdbIdentity,r:CentralPlatformRow):Boolean {
        if(i.kind!=r.kind)return false
        if(i.year>0&&r.year>0&&i.year!=r.year)return false
        if(i.tmdbId>0&&r.tmdbId>0&&i.tmdbId!=r.tmdbId)return false
        if(imdb.matches(i.imdbId)&&imdb.matches(r.imdbId)&&i.imdbId!=r.imdbId)return false
        return true
    }
    data class Result(val providers:Map<String,List<String>>,val dates:Map<String,String>,val manual:Set<String>,val displayTitles:Map<String,String> = emptyMap())
    fun match(items:List<MediaItem>,rows:Collection<CentralPlatformRow>):Result {
        val byId=rows.associateBy { it.id }
        val byTmdb=rows.filter { it.tmdbId>0 }.groupBy { it.kind+"|"+it.tmdbId }
        val byImdb=rows.filter { imdb.matches(it.imdbId) }.groupBy { it.kind+"|"+it.imdbId }
        val byTitle=HashMap<String,MutableList<CentralPlatformRow>>()
        for(r in rows) for(k in listOfNotNull(titleKey(r.kind,r.title,r.year),titleKey(r.kind,r.originalTitle,r.year)).distinct())
            byTitle.getOrPut(k){mutableListOf()}.add(r)
        val providers=HashMap<String,List<String>>();val dates=HashMap<String,String>();val manual=HashSet<String>();val labels=HashMap<String,String>()
        val dateFormat=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply { timeZone=TimeZone.getTimeZone("UTC") }
        val datesCache=HashMap<Long,String>()
        for(item in items) {
            if(item.kind!=MediaKind.MOVIE&&item.kind!=MediaKind.SERIES)continue
            val identity=PlatformCatalogue.identity(item)
            val same=sameSourceId(item,identity.kind)?.let(byId::get)?.takeIf {
                compatible(identity,it) && normalize(identity.title)==normalize(it.title)
            }
            val ids=(if(identity.tmdbId>0)byTmdb[identity.kind+"|"+identity.tmdbId].orEmpty() else emptyList())+
                (if(imdb.matches(identity.imdbId))byImdb[identity.kind+"|"+identity.imdbId].orEmpty() else emptyList())
            val exact=listOfNotNull(titleKey(identity.kind,identity.title,identity.year),titleKey(identity.kind,identity.originalTitle,identity.year))
                .flatMap { byTitle[it].orEmpty() }
            val matches=if(same!=null)listOf(same) else (if(ids.isNotEmpty())ids else exact).distinctBy { it.id }.filter { compatible(identity,it) }
            if(matches.isEmpty())continue
            // Ambiguous same-title works or conflicting manual decisions are not auto-assigned.
            if(matches.map { it.tmdbId }.filter { it>0 }.distinct().size>1 ||
                matches.map { it.imdbId }.filter { imdb.matches(it) }.distinct().size>1)continue
            val reviewed=matches.filter { it.manual }
            val selected=if(reviewed.isNotEmpty())reviewed else matches
            if(selected.map { it.providers.sorted() }.distinct().size>1)continue
            val row=selected.maxByOrNull { it.added } ?: continue
            val key=PlatformCatalogue.itemKey(item)
            if(row.providers.isNotEmpty())providers[key]=row.providers
            if(row.manual)manual.add(key)
            val localized=selected.map{it.displayTitle.trim()}.filter{it.length in 1..500 && it.any{ch->ch in '\u0600'..'\u06ff'}}.distinct()
            if(localized.size==1)labels[key]=localized.single()
            if(row.added>0&&row.added<=System.currentTimeMillis()/1000)
                dates[key]=datesCache.getOrPut(row.added){dateFormat.format(Date(row.added*1000))}
        }
        return Result(providers,dates,manual,labels)
    }
}
