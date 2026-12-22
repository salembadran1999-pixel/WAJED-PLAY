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
import java.security.MessageDigest

internal data class TmdbCatalogueState(
    val verified: Map<String, List<String>> = emptyMap(),
    val region: String = "",
    val syncing: Boolean = false,
    val unavailable: Boolean = false
)

private data class CachedMatch(val status: String, val providers: List<String>)

private class TmdbMatchCache(context: Context) : SQLiteOpenHelper(context, "wajed_tmdb_v2.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE matches (region TEXT NOT NULL, item_key TEXT NOT NULL, status TEXT NOT NULL, providers TEXT NOT NULL, expires INTEGER NOT NULL, PRIMARY KEY(region,item_key))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    fun load(region: String): Map<String, CachedMatch> {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.delete("matches","expires<=?",arrayOf(now.toString()))
        return buildMap {
            db.rawQuery("SELECT item_key,status,providers FROM matches WHERE region=? AND expires>?", arrayOf(region,now.toString())).use { c ->
                while(c.moveToNext()) {
                    val providers = runCatching {
                        val json = JSONArray(c.getString(2))
                        (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
                    }.getOrNull() ?: continue
                    put(c.getString(0), CachedMatch(c.getString(1),providers))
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
                    put("providers",JSONArray(row.providers).toString());put("expires",System.currentTimeMillis()+duration)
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

private data class MatchCandidate(val identity: PlatformCatalogue.TmdbIdentity, val hash: String, val items: List<String>)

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
                        MatchCandidate(identity,identityHash(identity),items.map(PlatformCatalogue::itemKey))
                    }.filter { it.identity.title.isNotBlank() }
            }
            if(candidates.isEmpty())return@repeatOnLifecycle
            val store = TmdbMatchCache.get(context)
            val prefs = context.getSharedPreferences("wajed_tmdb_v2",Context.MODE_PRIVATE)
            fun verifiedMap(rows: Map<String,CachedMatch>): Map<String,List<String>> = buildMap {
                for (candidate in candidates) {
                    val row=rows[candidate.hash] ?: continue
                    if(row.status=="matched") candidate.items.forEach { put(it,row.providers) }
                    else if(row.status=="unresolved") candidate.items.forEach { put(it,emptyList()) }
                }
            }
            var region = prefs.getString("region","").orEmpty()
            var matches = mutableMapOf<String,CachedMatch>()
            if (region.isNotBlank()) {
                matches = withContext(Dispatchers.IO) { runCatching { store.load(region) }.getOrDefault(emptyMap()) }.toMutableMap()
                state = TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region)
            }
            delay(1500)
            try {
                while(true) {
                    if(!PanelMessages.hasManagedSession(context)) {
                        state=state.copy(syncing=false,unavailable=true);delay(30000);continue
                    }
                    try {
                        val info=PanelMessages.tmdbMatch(context,emptyList())
                        if(info.region!=region) {
                            region=info.region
                            prefs.edit().putString("region",region).apply()
                            matches=withContext(Dispatchers.IO) { runCatching { store.load(region) }.getOrDefault(emptyMap()) }.toMutableMap()
                        }
                        state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,
                            candidates.any { it.hash !in matches })
                        // Submit unseen works first; poll queued works on the following pass.
                        var batches=0
                        for(batch in candidates.asSequence().filter { it.hash !in matches }.chunked(20)) {
                            val response=PanelMessages.tmdbMatch(context,batch.map { it.identity })
                            if(response.region!=region) throw IllegalStateException("TMDB region changed")
                            val newRows=mutableMapOf<String,CachedMatch>()
                            for(result in response.items) {
                                if(result.status=="matched" || result.status=="unresolved") {
                                    newRows[batch[result.index].hash]=CachedMatch(result.status,result.providers)
                                }
                            }
                            if(newRows.isNotEmpty()){
                                matches.putAll(newRows)
                                withContext(Dispatchers.IO) { runCatching { store.save(region,newRows) } }
                            }
                            if(++batches%4==0)state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,true)
                            delay(4500)
                        }
                        state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,
                            candidates.any { it.hash !in matches })
                        delay(if(state.syncing) 25_000L else 120_000L)
                        // Reload persisted, unexpired results so long sessions renew expired matches.
                        matches=withContext(Dispatchers.IO) { runCatching { store.load(region) }.getOrDefault(emptyMap()) }.toMutableMap()
                    } catch(e: CancellationException){throw e}
                    catch(_: Exception) {
                        state=TmdbCatalogueState(withContext(Dispatchers.Default) { verifiedMap(matches) },region,false,true)
                        delay(60_000L)
                    }
                }
            } finally { state=state.copy(syncing=false) }
        }
    }
    return state
}
