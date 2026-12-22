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
import com.goldeniptv.player.notifications.GoldenDeviceRegistrar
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
    val manualKeys: Set<String> = emptySet(),
    val groups: Map<String,List<MediaItem>>? = null,
    val listings: Map<String,PlatformCatalogue.RecentListing> = emptyMap()
)

private data class CachedMatch(val status: String, val providers: List<String>, val latestDate: String = "", val manual: Boolean = false, val expiresAt: Long = 0L, val serverKey: String = "")

private class TmdbMatchCache(context: Context) : SQLiteOpenHelper(context, "wajed_tmdb_v2.db", null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE matches (region TEXT NOT NULL, item_key TEXT NOT NULL, status TEXT NOT NULL, providers TEXT NOT NULL, expires INTEGER NOT NULL, latest_date TEXT NOT NULL DEFAULT '', manual INTEGER NOT NULL DEFAULT 0, server_key TEXT NOT NULL DEFAULT '', PRIMARY KEY(region,item_key))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion < 2) db.execSQL("ALTER TABLE matches ADD COLUMN latest_date TEXT NOT NULL DEFAULT ''")
        if(oldVersion < 3) db.execSQL("ALTER TABLE matches ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
        if(oldVersion < 4) db.execSQL("ALTER TABLE matches ADD COLUMN server_key TEXT NOT NULL DEFAULT ''")
    }
    fun load(region: String): Map<String, CachedMatch> {
        val db = writableDatabase
        return buildMap {
            db.rawQuery("SELECT item_key,status,providers,latest_date,manual,expires,server_key FROM matches WHERE region=?", arrayOf(region)).use { c ->
                while(c.moveToNext()) {
                    val providers = runCatching {
                        val json = JSONArray(c.getString(2))
                        (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
                    }.getOrNull() ?: continue
                    put(c.getString(0), CachedMatch(c.getString(1),providers,c.getString(3),c.getInt(4)!=0,c.getLong(5),c.getString(6)))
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
                    put("server_key",row.serverKey);put("manual",if(row.manual)1 else 0);put("latest_date",row.latestDate);put("providers",JSONArray(row.providers).toString());put("expires",row.expiresAt)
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
    val hex="0123456789abcdef"
    return buildString(64) { for(b in MessageDigest.getInstance("SHA-256").digest(bytes)) { val n=b.toInt() and 255;append(hex[n ushr 4]);append(hex[n and 15]) } }
}

/** Foreground home and platform browsing only; stop all enrichment while video plays. */
@Composable
internal fun rememberTmdbCatalogue(library: List<MediaItem>, enabled: Boolean, profile: String): TmdbCatalogueState {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var state by remember(library,profile) { mutableStateOf(TmdbCatalogueState()) }
    val indexSlot = remember(library,profile) { mutableStateOf<PlatformCatalogue.CategoryIndex?>(null) }
    LaunchedEffect(library,profile) {
        if(library.isNotEmpty()) indexSlot.value=withContext(Dispatchers.Default){PlatformCatalogue.categoryIndex(library)}
    }
    val index = indexSlot.value
    LaunchedEffect(library,profile,enabled,owner,index) {
        if(!enabled || library.isEmpty() || index==null){state=state.copy(syncing=false);return@LaunchedEffect}
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if(state.groups==null) {
                val direct=withContext(Dispatchers.Default){PlatformCatalogue.featuredGroups(index,emptyMap(),emptySet())}
                val listings=withContext(Dispatchers.Default){direct.mapValues{PlatformCatalogue.recentListing(it.value,emptyMap())}}
                state=state.copy(groups=direct,listings=listings)
            }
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
                val verified = withContext(Dispatchers.Default) { verifiedMap(matches) }
                val unchanged=state.groups!=null && state.verified==verified && state.manualKeys==manualKeys && state.activityDates==dates
                val groups=if(unchanged)state.groups!! else withContext(Dispatchers.Default){PlatformCatalogue.featuredGroups(index,verified,manualKeys)}
                val listings=if(unchanged)state.listings else withContext(Dispatchers.Default){groups.mapValues{PlatformCatalogue.recentListing(it.value,dates)}}
                state=TmdbCatalogueState(verified,region,syncing,unavailable,logos.toMap(),dates,manualKeys,groups,listings)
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
                        runCatching { GoldenDeviceRegistrar.ensurePanelEnrollment(context) }
                        publish(false,true);delay(15000);continue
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
                        val sequenceKey="change_sequence_v7:"+profile+":"+region
                        val savedSequence=prefs.getLong(sequenceKey,-1L)
                        val first=savedSequence<0L || savedSequence>info.changeSequence
                        val now=System.currentTimeMillis()
                        suspend fun accept(batch:List<MatchCandidate>, response:PanelMessages.TmdbBatch) {
                            if(response.region!=region) throw IllegalStateException("TMDB scope changed")
                            mergeLogos(response.logos)
                            val newRows=mutableMapOf<String,CachedMatch>()
                            for(result in response.items) {
                                val candidate=batch[result.index]
                                val old=matches[candidate.hash]
                                if(result.status=="matched" || result.status=="unresolved") {
                                    val ttl=if(result.status=="matched") 24L*60*60*1000 else 10L*60*1000
                                    newRows[candidate.hash]=CachedMatch(result.status,result.providers,result.latestDate,result.manual,System.currentTimeMillis()+ttl,result.cacheKey)
                                } else if(result.cacheKey.isNotEmpty()) {
                                    // Persist the queue acknowledgement; never resubmit this title.
                                    newRows[candidate.hash]=CachedMatch("pending",emptyList(),serverKey=result.cacheKey)
                                } else if(old!=null) {
                                    // Server cache reset or invalidated key, requeue once next pass.
                                    newRows[candidate.hash]=old.copy(serverKey="",expiresAt=0L)
                                }
                            }
                            if(newRows.isNotEmpty()){
                                matches.putAll(newRows)
                                withContext(Dispatchers.IO){runCatching{store.save("v4:"+region,newRows)}}
                            }
                        }
                        // Read saved results first in compact hash batches. A freshly installed
                        // TV does not have to upload each title or wait for TMDB.
                        val initial=candidates.filter { first || (matches[it.hash]?.serverKey.isNullOrEmpty() && (matches[it.hash]?.expiresAt ?: 0L)<=now) }
                        var batches=0
                        for(batch in initial.chunked(4000)) {
                            val keys=withContext(Dispatchers.Default){batch.map { matches[it.hash]?.serverKey?.takeIf(String::isNotBlank)
                                ?:PlatformCatalogue.sharedCacheKey(it.identity,region,info.unicodeLower) }}
                            accept(batch,PanelMessages.tmdbMatch(context,emptyList(),keys=keys,fast=true))
                            publish(true)
                        }
                        // Only titles not already in the panel need to be registered now.
                        if(first)prefs.edit().putLong(sequenceKey,info.changeSequence).apply()
                        val unregistered=candidates.filter { matches[it.hash]?.serverKey.isNullOrEmpty() && (first || (matches[it.hash]?.expiresAt ?: 0L)<=now) }
                        for(batch in unregistered.chunked(600)) {
                            accept(batch,PanelMessages.tmdbMatch(context,batch.map{it.identity}))
                            if(++batches==1||batches%8==0)publish(true)
                            delay(750)
                        }
                        var cursor=if(first)info.changeSequence else savedSequence
                        if(!first && cursor<info.changeSequence) {
                            // Only changed keys are delivered; never reload the whole catalogue.
                            val byKey=candidates.groupBy { matches[it.hash]?.serverKey.orEmpty() }
                            do {
                                val delta=PanelMessages.tmdbChanges(context,cursor)
                                if(delta.region!=region||delta.next<cursor)throw IllegalStateException("TMDB scope changed")
                                val changed=delta.keys.flatMap { byKey[it].orEmpty() }
                                for(batch in changed.chunked(1000)) {
                                    accept(batch,PanelMessages.tmdbMatch(context,emptyList(),keys=batch.map{matches.getValue(it.hash).serverKey}))
                                }
                                if(changed.isNotEmpty())publish(true)
                                if(delta.next==cursor)break
                                cursor=delta.next
                            }while(delta.more)
                        }
                        prefs.edit().putLong(sequenceKey,cursor).apply()
                        // Server worker handles the queue independently. This fallback runs at
                        // most once per minute without blocking display on hosts without cron.
                        val pending=candidates.filter { matches[it.hash]?.status=="pending" && !matches[it.hash]?.serverKey.isNullOrEmpty() }.take(40)
                        if(info.serviceEnabled&&!info.workerActive&&!info.backgroundSupported&&pending.isNotEmpty())
                            accept(pending,PanelMessages.tmdbMatch(context,emptyList(),bulk=false,keys=pending.map{matches.getValue(it.hash).serverKey}))
                        publish(candidates.any { matches[it.hash]?.status !in setOf("matched","unresolved") })
                        delay(12_000L)
                    } catch(e: CancellationException){throw e}
                    catch(e: Exception) {
                        if(e.message=="HTTP 401")runCatching{GoldenDeviceRegistrar.ensurePanelEnrollment(context,force=true)}
                        publish(false,true)
                        delay(20_000L)
                    }
                }
            } finally { state=state.copy(syncing=false) }
        }
    }
    return state
}

