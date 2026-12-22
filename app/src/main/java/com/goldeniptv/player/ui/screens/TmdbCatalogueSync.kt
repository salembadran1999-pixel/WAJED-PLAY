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
    val activityDates: Map<String,String> = emptyMap(),
    val manualKeys: Set<String> = emptySet()
)

private data class CachedMatch(val status: String, val providers: List<String>, val latestDate: String = "", val manual: Boolean = false, val expiresAt: Long = 0L)

private class TmdbMatchCache(context: Context) : SQLiteOpenHelper(context, "wajed_tmdb_v2.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE matches (region TEXT NOT NULL, item_key TEXT NOT NULL, status TEXT NOT NULL, providers TEXT NOT NULL, expires INTEGER NOT NULL, latest_date TEXT NOT NULL DEFAULT '', manual INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(region,item_key))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion < 2) db.execSQL("ALTER TABLE matches ADD COLUMN latest_date TEXT NOT NULL DEFAULT ''")
        if(oldVersion < 3) db.execSQL("ALTER TABLE matches ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
    }
    fun load(region: String): Map<String, CachedMatch> {
        val db = writableDatabase
        return buildMap {
            db.rawQuery("SELECT item_key,status,providers,latest_date,manual,expires FROM matches WHERE region=?", arrayOf(region)).use { c ->
                while(c.moveToNext()) {
                    val providers = runCatching {
                        val json = JSONArray(c.getString(2))
                        (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
                    }.getOrNull() ?: continue
                    put(c.getString(0), CachedMatch(c.getString(1),providers,c.getString(3),c.getInt(4)!=0,c.getLong(5)))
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
                val values = ContentValues().apply {
                    put("region",region);put("item_key",key);put("status",row.status)
                    put("manual",if(row.manual)1 else 0);put("latest_date",row.latestDate);put("providers",JSONArray(row.providers).toString());put("expires",row.expiresAt)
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
                val manualKeys = withContext(Dispatchers.Default) { buildSet<String> { for(candidate in candidates) if(matches[candidate.hash]?.manual==true) addAll(candidate.items) } }
                state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,syncing,unavailable,logos.toMap(),dates,manualKeys)
            }
            suspend fun mergeLogos(paths: Map<String,String>) {
                if(paths.any { logos[it.key]!=it.value }) {
                    logos.putAll(paths)
                    withContext(Dispatchers.IO) { prefs.edit().putString("logos",JSONObject(logos.toMap()).toString()).apply() }
                }
            }
            publish(candidates.any { matches[it.hash]?.status !in setOf("matched","unresolved") })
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
                        publish(candidates.any { matches[it.hash]?.status !in setOf("matched","unresolved") })
                        val revisionKey="manual_revision:"+region
                        val fullRefresh=prefs.getLong(revisionKey,-1L)!=info.revision
                        val now=System.currentTimeMillis()
                        val needed=candidates.filter { fullRefresh || (matches[it.hash]?.expiresAt ?: 0L)<=now }
                        suspend fun accept(batch:List<MatchCandidate>, response:PanelMessages.TmdbBatch) {
                            if(response.region!=region || response.revision!=info.revision)throw IllegalStateException("TMDB catalogue changed")
                            mergeLogos(response.logos)
                            val newRows=mutableMapOf<String,CachedMatch>()
                            for(result in response.items) {
                                if(result.status=="matched" || result.status=="unresolved") {
                                    val ttl=if(result.status=="matched") 24L*60*60*1000 else 60L*60*1000
                                    newRows[batch[result.index].hash]=CachedMatch(result.status,result.providers,result.latestDate,result.manual,System.currentTimeMillis()+ttl)
                                } else if(result.status=="pending" && matches[batch[result.index].hash]?.manual==true) {
                                    // An administrator explicitly removed a manual assignment.
                                    newRows[batch[result.index].hash]=CachedMatch("pending",emptyList())
                                }
                            }
                            if(newRows.isNotEmpty()){
                                matches.putAll(newRows)
                                withContext(Dispatchers.IO) { runCatching { store.save("v4:"+region,newRows) } }
                            }
                        }
                        // Fast shared database read; no TMDB network calls on this endpoint.
                        var batches=0
                        for(batch in needed.chunked(600)) {
                            accept(batch,PanelMessages.tmdbMatch(context,batch.map { it.identity }))
                            if(++batches==1||batches%4==0)publish(true)
                            delay(750)
                        }
                        prefs.edit().putLong(revisionKey,info.revision).apply()
                        // The scheduled worker processes all queued titles. A small fallback
                        // batch also advances new requests when the worker isn't configured.
                        val pending=candidates.filter { matches[it.hash]?.status !in setOf("matched","unresolved") }.take(40)
                        if(pending.isNotEmpty())accept(pending,PanelMessages.tmdbMatch(context,pending.map { it.identity },bulk=false))
                        publish(candidates.any { matches[it.hash]?.status !in setOf("matched","unresolved") })
                        delay(if(state.syncing) 20_000L else 60_000L)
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

