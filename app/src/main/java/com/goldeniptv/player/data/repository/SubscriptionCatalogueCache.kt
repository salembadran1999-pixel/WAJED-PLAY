package com.goldeniptv.player.data.repository

import android.content.Context
import android.util.AtomicFile
import com.goldeniptv.player.core.security.CredentialVault
import com.goldeniptv.player.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Private, encrypted, atomic last-good catalogue. Never used to bypass authentication. */
internal class SubscriptionCatalogueCache(context:Context) {
    private val directory=File(context.noBackupFilesDir,"subscription-catalogues")
    private val vault=CredentialVault(context.applicationContext)
    private val lock=Mutex()
    data class Snapshot(val items:List<MediaItem>,val savedAt:Long)
    companion object {
        private fun digest(value:String)=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        fun identity(profile:String,credentials:XtreamCredentials?,playlist:String="")=digest(
            listOf(profile,credentials?.serverUrl.orEmpty().trimEnd('/'),credentials?.username.orEmpty(),
                credentials?.password.orEmpty(),credentials?.preferredLiveExtension.orEmpty(),playlist).joinToString("\u0000"))
        private fun fileName(profile:String)=digest(profile)+".snapshot"
    }
    private fun file(profile:String)=AtomicFile(File(directory,fileName(profile)))
    suspend fun read(profile:String,key:String):Snapshot?=withContext(Dispatchers.IO){ lock.withLock {
        try {
            val target=file(profile)
            if(!target.baseFile.isFile || target.baseFile.length()>160L*1024*1024)return@withContext null
            target.openRead().bufferedReader().use { input ->
                val header=JSONObject(vault.decryptFromStorage(input.readLine()?:return@withContext null))
                if(header.optInt("version")!=1||header.optString("key")!=key)return@withContext null
                val expected=header.optInt("count")
                if(expected !in 1..500_000)return@withContext null
                val items=ArrayList<MediaItem>(expected)
                while(true){
                    val line=input.readLine()?:break
                    val chunk=JSONArray(vault.decryptFromStorage(line))
                    for(i in 0 until chunk.length())items.add(decode(chunk.getJSONObject(i)))
                    if(items.size>expected)return@withContext null
                }
                if(items.size==expected)Snapshot(items,header.optLong("savedAt")) else null
            }
        }catch(e:CancellationException){throw e}catch(_:Exception){null}
    } }
    suspend fun write(profile:String,key:String,items:List<MediaItem>,savedAt:Long):Unit=withContext(Dispatchers.IO){ lock.withLock {
        if(items.isEmpty()||items.size>500_000)return@withContext
        try{
            directory.mkdirs()
            val target=file(profile)
            val output=target.startWrite()
            try{
                val writer=output.bufferedWriter()
                fun record(value:String){writer.write(vault.encryptForStorage(value));writer.newLine()}
                record(JSONObject().put("version",1).put("key",key).put("count",items.size).put("savedAt",savedAt).toString())
                for(start in items.indices step 256){
                    val chunk=JSONArray()
                    for(i in start until minOf(start+256,items.size))chunk.put(encode(items[i]))
                    record(chunk.toString())
                }
                writer.flush()
                target.finishWrite(output)
            }catch(e:Throwable){target.failWrite(output);throw e}
        }catch(e:CancellationException){throw e}catch(_:Exception){}
    } }
    private fun encode(m:MediaItem):JSONObject=JSONObject()
        .put("id",m.id).put("title",m.title).put("kind",m.kind.name).put("stream",m.streamUrl)
        .put("category",m.category).put("poster",m.posterUrl).put("logo",m.logoUrl).put("epg",m.epgId)
        .put("ext",m.extension).put("source",m.sourceKey).put("cid",m.categoryId).put("order",m.categoryOrder)
        .put("time",m.catalogueTimestampMs).put("season",m.seasonNumber?:JSONObject.NULL).put("episode",m.episodeNumber?:JSONObject.NULL)
        .put("platforms",JSONArray(m.platformHints)).put("categories",JSONArray(m.secondaryCategories))
        .put("details",JSONObject().put("plot",m.details.plot).put("cast",m.details.cast).put("genre",m.details.genre)
            .put("year",m.details.year).put("rating",m.details.rating).put("duration",m.details.duration)
            .put("poster",m.details.poster).put("tmdb",m.details.tmdbId?:JSONObject.NULL)
            .put("imdb",m.details.imdbId).put("original",m.details.originalTitle))
    private fun decode(j:JSONObject):MediaItem {
        fun strings(name:String):List<String>{val a=j.optJSONArray(name)?:return emptyList();return (0 until a.length()).map{a.getString(it)}}
        fun JSONObject.nullableInt(name:String)=if(isNull(name))null else getInt(name)
        val d=j.getJSONObject("details")
        return MediaItem(j.getString("id"),j.getString("title"),MediaKind.valueOf(j.getString("kind")),
            j.getString("stream"),j.getString("category"),j.getString("poster"),j.getString("logo"),j.getString("epg"),
            j.getString("ext"),j.getString("source"),j.getString("cid"),j.getInt("order"),j.getLong("time"),
            j.nullableInt("season"),j.nullableInt("episode"),strings("platforms"),strings("categories"),
            MediaDetails(d.getString("plot"),d.getString("cast"),d.getString("genre"),d.getString("year"),
                d.getString("rating"),d.getString("duration"),d.getString("poster"),d.nullableInt("tmdb"),
                d.getString("imdb"),d.getString("original")))
    }
}
