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
    val displayTitle: String = "", val rating: Double? = null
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
    // Name-only keys are used only for explicitly reviewed items, not automatic matches.
    private fun nameKey(kind:String,title:String):String? =
        normalize(title).takeIf { it.isNotBlank() }?.let { "$kind|$it" }
    private fun names(i:PlatformCatalogue.TmdbIdentity):List<String> =
        listOfNotNull(nameKey(i.kind,i.title),nameKey(i.kind,i.originalTitle)).distinct()
    private fun names(r:CentralPlatformRow):List<String> =
        listOfNotNull(nameKey(r.kind,r.title),nameKey(r.kind,r.originalTitle),nameKey(r.kind,r.displayTitle)).distinct()
    private fun sharesAuthoritativeId(i:PlatformCatalogue.TmdbIdentity,r:CentralPlatformRow):Boolean =
        (i.tmdbId>0&&i.tmdbId==r.tmdbId)||(imdb.matches(i.imdbId)&&i.imdbId==r.imdbId)
    private fun conflicts(rows:List<CentralPlatformRow>):Boolean =
        rows.map{it.year}.filter{it>0}.distinct().size>1 ||
        rows.map{it.tmdbId}.filter{it>0}.distinct().size>1 ||
        rows.map{it.imdbId}.filter{imdb.matches(it)}.distinct().size>1
    private fun compatibleRows(a:CentralPlatformRow,b:CentralPlatformRow):Boolean =
        a.kind==b.kind&&!conflicts(listOf(a,b))
    private fun compatible(i:PlatformCatalogue.TmdbIdentity,r:CentralPlatformRow):Boolean {
        if(i.kind!=r.kind)return false
        if(i.year>0&&r.year>0&&i.year!=r.year)return false
        if(i.tmdbId>0&&r.tmdbId>0&&i.tmdbId!=r.tmdbId)return false
        if(imdb.matches(i.imdbId)&&imdb.matches(r.imdbId)&&i.imdbId!=r.imdbId)return false
        return true
    }
    data class Result(val providers:Map<String,List<String>>,val dates:Map<String,String>,val manual:Set<String>,val displayTitles:Map<String,String> = emptyMap(),val ratings:Map<String,Double> = emptyMap())
    fun match(items:List<MediaItem>,rows:Collection<CentralPlatformRow>):Result {
        val byId=rows.associateBy { it.id }
        val byTmdb=rows.filter { it.tmdbId>0 }.groupBy { it.kind+"|"+it.tmdbId }
        val byImdb=rows.filter { imdb.matches(it.imdbId) }.groupBy { it.kind+"|"+it.imdbId }
        val byTitle=HashMap<String,MutableList<CentralPlatformRow>>()
        for(r in rows) for(k in listOfNotNull(titleKey(r.kind,r.title,r.year),titleKey(r.kind,r.originalTitle,r.year),if(r.manual)titleKey(r.kind,r.displayTitle,r.year) else null).distinct())
            byTitle.getOrPut(k){mutableListOf()}.add(r)
        val byName=HashMap<String,MutableList<CentralPlatformRow>>()
        for(r in rows) for(k in names(r))byName.getOrPut(k){mutableListOf()}.add(r)
        val local=items.filter{it.kind==MediaKind.MOVIE||it.kind==MediaKind.SERIES}
            .distinctBy(PlatformCatalogue::itemKey).map{it to PlatformCatalogue.identity(it)}
        val localByName=HashMap<String,MutableSet<String>>()
        for((item,identity) in local)for(k in names(identity))localByName.getOrPut(k){linkedSetOf()}.add(PlatformCatalogue.itemKey(item))
        val providers=HashMap<String,List<String>>();val dates=HashMap<String,String>();val manual=HashSet<String>();val labels=HashMap<String,String>();val ratings=HashMap<String,Double>()
        val dateFormat=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply { timeZone=TimeZone.getTimeZone("UTC") }
        val datesCache=HashMap<Long,String>()
        for((item,identity) in local) {
            val itemNames=names(identity)
            val same=sameSourceId(item,identity.kind)?.let(byId::get)?.takeIf {
                compatible(identity,it) && (itemNames.any { key->key in names(it) } || sharesAuthoritativeId(identity,it))
            }
            val ids=((if(identity.tmdbId>0)byTmdb[identity.kind+"|"+identity.tmdbId].orEmpty() else emptyList())+
                (if(imdb.matches(identity.imdbId))byImdb[identity.kind+"|"+identity.imdbId].orEmpty() else emptyList()))
                .distinctBy { it.id }.filter { compatible(identity,it) }
            val exact=listOfNotNull(titleKey(identity.kind,identity.title,identity.year),titleKey(identity.kind,identity.originalTitle,identity.year))
                .flatMap { byTitle[it].orEmpty() }.distinctBy { it.id }.filter { compatible(identity,it) }
            val nameRows=itemNames.flatMap { byName[it].orEmpty() }.distinctBy { it.id }
            val strictManual=(ids+exact).distinctBy{it.id}.filter{it.manual&&(same==null||compatibleRows(same,it))}
            // In the manual-only fallback require exact full title equality, the same media kind,
            // a single local work under that title, and no known conflicting year or IDs.
            // Never fuzzy-match films/series or guess a remake when evidence conflicts.
            val uniqueLocal=itemNames.flatMap{localByName[it].orEmpty()}.distinct().size==1
            val manualByName=if(strictManual.isEmpty()&&uniqueLocal&&
                !conflicts(nameRows)&&nameRows.all{compatible(identity,it)}) {
                nameRows.filter{it.manual&&(identity.year==0||it.year==0)&&
                    (same==null||compatibleRows(same,it))}
            } else emptyList()
            val reviewed=if(strictManual.isNotEmpty())strictManual else manualByName
            val selected=when {
                same?.manual==true->listOf(same)
                reviewed.isNotEmpty()->reviewed
                same!=null->listOf(same)
                ids.isNotEmpty()->ids
                else->exact
            }
            if(selected.isEmpty()||conflicts(selected))continue
            // Explicit assignments take precedence over automatic rows, but conflicting manual
            // choices remain unresolved to avoid moving the wrong work to a platform.
            if(selected.map { it.providers.sorted() }.distinct().size>1)continue
            val row=selected.maxByOrNull { it.added } ?: continue
            val key=PlatformCatalogue.itemKey(item)
            if(row.providers.isNotEmpty())providers[key]=row.providers
            if(row.manual)manual.add(key)
            val rating=row.rating?.takeIf{it.isFinite()&&it in 0.0..10.0}
                ?:selected.mapNotNull{it.rating?.takeIf{value->value.isFinite()&&value in 0.0..10.0}}.distinct().singleOrNull()
            if(rating!=null&&row.providers.isNotEmpty())ratings[key]=rating
            val localized=selected.map{it.displayTitle.trim()}.filter{it.length in 1..500 && it.any{ch->ch in '\u0600'..'\u06ff'}}.distinct()
            if(localized.size==1)labels[key]=localized.single()
            if(row.added>0&&row.added<=System.currentTimeMillis()/1000)
                dates[key]=datesCache.getOrPut(row.added){dateFormat.format(Date(row.added*1000))}
        }
        return Result(providers,dates,manual,labels,ratings)
    }
}
