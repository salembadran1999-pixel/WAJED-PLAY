package com.goldeniptv.player.ui.screens

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.PlatformCatalogue
import com.goldeniptv.player.notifications.PanelMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal data class TmdbCatalogueState(
    val verified: Map<String, List<String>> = emptyMap(),
    val region: String = "",
    val syncing: Boolean = false,
    val unavailable: Boolean = false,
    val logoPaths: Map<String, String> = emptyMap(),
    val activityDates: Map<String,String> = emptyMap()
)

private data class CachedMatch(val status: String, val providers: List<String>, val latestDate: String = "")

private class TmdbMatchCache(context: Context) : SQLiteOpenHelper(context, "wajed_tmdb_v2.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE matches (region TEXT NOT NULL, item_key TEXT NOT NULL, status TEXT NOT NULL, providers TEXT NOT NULL, expires INTEGER NOT NULL, latest_date TEXT NOT NULL DEFAULT '', PRIMARY KEY(region,item_key))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion < 2) db.execSQL("ALTER TABLE matches ADD COLUMN latest_date TEXT NOT NULL DEFAULT ''")
    }
    fun load(region: String): Map<String, CachedMatch> {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.delete("matches","expires<=?",arrayOf(now.toString()))
        return buildMap {
            db.rawQuery("SELECT item_key,status,providers,latest_date FROM matches WHERE region=? AND expires>?", arrayOf(region,now.toString())).use { c ->
                while(c.moveToNext()) {
                    val providers = runCatching {
                        val json = JSONArray(c.getString(2))
                        (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
                    }.getOrNull() ?: continue
                    put(c.getString(0), CachedMatch(c.getString(1),providers,c.getString(3)))
                }
            }
        }
    }
    fun save(region: String, rows: Map<String, CachedMatch>) {
        if (rows.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((key,row) in rows) {
                val duration = if(row.status=="matched") 6L * 24*60*60*1000 else 20L * 60*60*1000
                val values = ContentValues().apply {
                    put("region",region);put("item_key",key);put("status",row.status)
                    put("latest_date",row.latestDate);put("providers",JSONArray(row.providers).toString());put("expires",System.currentTimeMillis()+duration)
                }
                db.insertWithOnConflict("matches",null,values,SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {db.endTransaction()}
    }
    companion object {
        @Volatile private var instance: TmdbMatchCache? = null
        fun get(context: Context): TmdbMatchCache = instance ?: synchronized(this) {
            instance ?: TmdbMatchCache(context.applicationContext).also { instance=it }
        }
    }
}

private data class MatchCandidate(val identity: PlatformCatalogue.TmdbIdentity, val hash: String, val items: List<String>, val newest: Long)

private fun identityHash(id: PlatformCatalogue.TmdbIdentity): String {
    val bytes = JSONArray(listOf(id.kind,id.title,id.year,id.tmdbId,id.imdbId,id.originalTitle)).toString().toByteArray(Charsets.UTF_8)
    return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

/** Foreground home and platform browsing only; stop all enrichment while video plays. */
@Composable
internal fun rememberTmdbCatalogue(library: List<MediaItem>, enabled: Boolean, profile: String): TmdbCatalogueState {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var state by remember(library,profile) { mutableStateOf(TmdbCatalogueState()) }
    LaunchedEffect(library,profile,enabled,owner) {
        if(!enabled || library.isEmpty()){state=state.copy(syncing=false);return@LaunchedEffect}
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val candidates = withContext(Dispatchers.Default) {
                library.asSequence().filter { it.kind==MediaKind.MOVIE || it.kind==MediaKind.SERIES }
                    .sortedByDescending { it.catalogueTimestampMs }
                    .groupBy(PlatformCatalogue::identity).map { (identity,items) ->
                        MatchCandidate(identity,identityHash(identity),items.map(PlatformCatalogue::itemKey),items.maxOf { it.catalogueTimestampMs })
                    }.filter { it.identity.title.isNotBlank() }.sortedWith(compareByDescending<MatchCandidate> { it.identity.year }.thenByDescending { it.newest })
            }
            if(candidates.isEmpty())return@repeatOnLifecycle
            val store = TmdbMatchCache.get(context)
            val prefs = context.getSharedPreferences("wajed_tmdb_v3",Context.MODE_PRIVATE)
            val previousPrefs = context.getSharedPreferences("wajed_tmdb_v2",Context.MODE_PRIVATE)
            var region = prefs.getString("region","ALL").orEmpty().ifBlank { "ALL" }
            var logos = withContext(Dispatchers.IO) {
                runCatching {
                    val json = JSONObject(prefs.getString("logos","{}").orEmpty())
                    buildMap { val iter=json.keys();while(iter.hasNext()){val name=iter.next();put(name,json.optString(name))} }
                }.getOrDefault(emptyMap<String,String>())
            }.toMutableMap()
            var legacy = emptyMap<String,CachedMatch>()
            fun verifiedMap(rows: Map<String,CachedMatch>): Map<String,List<String>> = buildMap {
                for (candidate in candidates) {
                    val row=rows[candidate.hash] ?: legacy[candidate.hash] ?: continue
                    if(row.status=="matched") candidate.items.forEach { put(it,row.providers) }
                    else if(row.status=="unresolved") candidate.items.forEach { put(it,emptyList()) }
                }
            }
            suspend fun loadScope(scope: String): MutableMap<String,CachedMatch> = withContext(Dispatchers.IO) {
                val previous = if(scope=="ALL") previousPrefs.getString("region","").orEmpty() else scope
                legacy = if(previous.isNotBlank()) runCatching { store.load(previous).filterValues { it.status=="matched" && it.providers.isNotEmpty() } }.getOrDefault(emptyMap()) else emptyMap()
                legacy = legacy + runCatching { store.load("v3:"+scope).filterValues { it.status=="matched" && it.providers.isNotEmpty() } }.getOrDefault(emptyMap())
                runCatching { store.load("v4:"+scope) }.getOrDefault(emptyMap()).toMutableMap()
            }
            var matches = loadScope(region)
            suspend fun publish(syncing: Boolean, unavailable: Boolean = false) {
                val dates = withContext(Dispatchers.Default) { buildMap<String,String> {
                    for(candidate in candidates) { val row=matches[candidate.hash] ?: continue
                        if(row.status=="matched" && row.latestDate.isNotBlank()) candidate.items.forEach { put(it,row.latestDate) }
                    }
                } }
                state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,syncing,unavailable,logos.toMap(),dates)
            }
            suspend fun mergeLogos(paths: Map<String,String>) {
                if(paths.any { logos[it.key]!=it.value }) {
                    logos.putAll(paths)
                    withContext(Dispatchers.IO) { prefs.edit().putString("logos",JSONObject(logos.toMap()).toString()).apply() }
                }
            }
            publish(candidates.any { it.hash !in matches })
            delay(600)
            try {
                while(true) {
                    if(!PanelMessages.hasManagedSession(context)) {
                        publish(false,true);delay(30000);continue
                    }
                    try {
                        val info=PanelMessages.tmdbMatch(context,emptyList())
                        if(info.region!=region) {
                            region=info.region
                            prefs.edit().putString("region",region).apply()
                            matches=loadScope(region)
                        }
                        mergeLogos(info.logos)
                        publish(candidates.any { it.hash !in matches })
                        // Submit larger batches to make the server queue fill sooner.
                        var batches=0
                        for(batch in candidates.asSequence().filter { it.hash !in matches }.chunked(40)) {
                            val response=PanelMessages.tmdbMatch(context,batch.map { it.identity })
                            if(response.region!=region) throw IllegalStateException("TMDB region changed")
                            mergeLogos(response.logos)
                            val newRows=mutableMapOf<String,CachedMatch>()
                            for(result in response.items) {
                                if(result.status=="matched" || result.status=="unresolved") {
                                    newRows[batch[result.index].hash]=CachedMatch(result.status,result.providers,result.latestDate)
                                }
                            }
                            if(newRows.isNotEmpty()){
                                matches.putAll(newRows)
                                withContext(Dispatchers.IO) { runCatching { store.save("v4:"+region,newRows) } }
                            }
                            if(++batches==1||batches%2==0)publish(true)
                            delay(3500) // below the panel's per-device 20 requests/minute limit
                        }
                        publish(candidates.any { it.hash !in matches })
                        delay(if(state.syncing) 12_000L else 120_000L)
                        matches=loadScope(region)
                    } catch(e: CancellationException){throw e}
                    catch(_: Exception) {
                        publish(false,true)
                        delay(60_000L)
                    }
                }
            } finally { state=state.copy(syncing=false) }
        }
    }
    return state
}

