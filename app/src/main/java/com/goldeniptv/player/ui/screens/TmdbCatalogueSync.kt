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
import com.goldeniptv.player.data.model.CentralPlatformIndex
import com.goldeniptv.player.data.model.CentralPlatformRow
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import kotlin.random.Random
import com.goldeniptv.player.data.model.PlatformCatalogue
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.notifications.GoldenDeviceRegistrar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray

internal data class TmdbCatalogueState(
    val verified: Map<String, List<String>> = emptyMap(),
    val region: String = "ALL",
    val syncing: Boolean = false,
    val unavailable: Boolean = false,
    val logoPaths: Map<String, String> = emptyMap(),
    val activityDates: Map<String,String> = emptyMap(),
    val manualKeys: Set<String> = emptySet(),
    val groups: Map<String,List<MediaItem>>? = null,
    val listings: Map<String,PlatformCatalogue.RecentListing> = emptyMap(),
    val displayTitles: Map<String,String> = emptyMap(),
    val ratings: Map<String,Double> = emptyMap()
)

private class CentralCache(context:Context):SQLiteOpenHelper(context,"wajed_central_platforms.db",null,3) {
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE rows (id TEXT PRIMARY KEY,kind TEXT NOT NULL,title TEXT NOT NULL,year INTEGER NOT NULL,tmdb INTEGER NOT NULL,imdb TEXT NOT NULL,original TEXT NOT NULL,providers TEXT NOT NULL,added INTEGER NOT NULL,manual INTEGER NOT NULL,display_title TEXT NOT NULL DEFAULT '',rating REAL )")
        db.execSQL("CREATE TABLE cursor (id INTEGER PRIMARY KEY,epoch TEXT NOT NULL,revision INTEGER NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){
        if(oldVersion<2)db.execSQL("ALTER TABLE rows ADD COLUMN display_title TEXT NOT NULL DEFAULT ''")
        if(oldVersion<3){
            db.execSQL("ALTER TABLE rows ADD COLUMN rating REAL")
            // Re-fetch the published rows once: older clients may have advanced past rating revisions.
            db.delete("cursor",null,null)
        }
    }
    fun cursor():Pair<String,Long> = readableDatabase.rawQuery("SELECT epoch,revision FROM cursor WHERE id=1",null).use { if(it.moveToFirst())it.getString(0) to it.getLong(1) else "" to 0L }
    fun rows():List<CentralPlatformRow> = readableDatabase.rawQuery("SELECT id,kind,title,year,tmdb,imdb,original,providers,added,manual,display_title,rating FROM rows",null).use { c ->
        buildList {
            while(c.moveToNext()){
                val p=JSONArray(c.getString(7))
                add(CentralPlatformRow(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4),c.getString(5),c.getString(6),(0 until p.length()).map { p.getString(it) },c.getLong(8),c.getInt(9)!=0,c.getString(10),if(c.isNull(11))null else c.getDouble(11)))
            }
        }
    }
    fun apply(page:PanelMessages.PlatformPage):Boolean {
        val db=writableDatabase;db.beginTransaction()
        try {
            val (oldEpoch,oldRevision)=cursor()
            if(!page.reset && (oldEpoch!=page.epoch || page.next<oldRevision))throw IllegalStateException("Index cursor mismatch")
            var changed=page.reset
            if(page.reset)db.delete("rows",null,null)
            for(r in page.rows) {
                if(r.providers.isEmpty()&&!r.manual) {
                    if(db.delete("rows","id=?",arrayOf(r.id))>0)changed=true
                    continue
                }
                val values=ContentValues().apply {
                    put("id",r.id);put("kind",r.kind);put("title",r.title);put("year",r.year);put("tmdb",r.tmdbId);put("imdb",r.imdbId);put("original",r.originalTitle);put("providers",JSONArray(r.providers).toString());put("added",r.added);put("manual",if(r.manual)1 else 0);put("display_title",r.displayTitle);if(r.rating==null)putNull("rating")else put("rating",r.rating)
                }
                db.insertWithOnConflict("rows",null,values,SQLiteDatabase.CONFLICT_REPLACE);changed=true
            }
            db.insertWithOnConflict("cursor",null,ContentValues().apply {put("id",1);put("epoch",page.epoch);put("revision",page.next)},SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful();return changed
        }finally{db.endTransaction()}
    }
    companion object {
        @Volatile private var instance:CentralCache?=null
        fun get(context:Context):CentralCache=instance?:synchronized(this){instance?:CentralCache(context.applicationContext).also{instance=it}}
    }
}

/** Download the central index once and update by revision; no library identities are uploaded. */
@Composable
internal fun rememberTmdbCatalogue(library:List<MediaItem>,enabled:Boolean,profile:String,
    fastSync:Boolean=false,onRefreshSubscription:()->Unit={}):TmdbCatalogueState {
    val context=LocalContext.current.applicationContext
    val owner=LocalLifecycleOwner.current
    var state by remember(library,profile){mutableStateOf(TmdbCatalogueState())}
    val fast by rememberUpdatedState(fastSync)
    val refreshSubscription by rememberUpdatedState(onRefreshSubscription)
    var refreshPending by remember(profile){mutableStateOf(false)}
    var lastRefreshAt by remember(profile){mutableStateOf(-120_000L)}
    LaunchedEffect(library,profile,enabled,owner){
        if(library.isEmpty()||!enabled){state=state.copy(syncing=false);return@LaunchedEffect}
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
            val cache=CentralCache.get(context)
            val index=withContext(Dispatchers.Default){PlatformCatalogue.categoryIndex(library)}
            // Avoid reloading the subscription for items already present.
            val knownIds=withContext(Dispatchers.Default){ index.items.mapNotNull { item ->
                when(item.kind){
                    MediaKind.MOVIE->CentralPlatformIndex.sameSourceId(item,"movie")
                    MediaKind.SERIES->CentralPlatformIndex.sameSourceId(item,"tv")
                    else->null
                }
            }.toHashSet() }
            suspend fun publish(unavailable:Boolean=false){
                val rows=withContext(Dispatchers.IO){cache.rows()}
                val updated=withContext(Dispatchers.Default){
                    val match=CentralPlatformIndex.match(index.items,rows)
                    val groups=PlatformCatalogue.featuredGroups(index,match.providers,match.manual)
                    val lists=groups.mapValues { PlatformCatalogue.recentListing(it.value,match.dates) }
                    TmdbCatalogueState(verified=match.providers,activityDates=match.dates,manualKeys=match.manual,groups=groups,listings=lists,unavailable=unavailable,displayTitles=match.displayTitles,ratings=match.ratings)
                }
                state=updated
            }
            try{publish()}catch(e:CancellationException){throw e}catch(_:Exception){
                val groups=withContext(Dispatchers.Default){PlatformCatalogue.featuredGroups(index,emptyMap(),emptySet())}
                state=TmdbCatalogueState(groups=groups,listings=withContext(Dispatchers.Default){groups.mapValues{PlatformCatalogue.recentListing(it.value,emptyMap())}},unavailable=true)
            }
            var changed=false
            while(true){
                if(!PanelMessages.hasManagedSession(context)){
                    try{GoldenDeviceRegistrar.ensurePanelEnrollment(context)}catch(e:CancellationException){throw e}catch(_:Exception){}
                    state=state.copy(unavailable=true);delay(15_000);continue
                }
                try{
                    var more:Boolean
                    val hadCursor=withContext(Dispatchers.IO){cache.cursor().first.isNotEmpty()}
                    do {
                        val (epoch,revision)=withContext(Dispatchers.IO){cache.cursor()}
                        val page=PanelMessages.platformIndex(context,epoch,revision)
                        more=page.more
                        if(more&&!page.reset&&page.next<=revision)throw IllegalStateException("Index cursor did not advance")
                        changed=withContext(Dispatchers.IO){cache.apply(page)}||changed
                        val now=System.currentTimeMillis()/1000L
                        if(hadCursor&&!page.reset&&page.rows.any { it.providers.isNotEmpty()&&it.added>0L&&now-it.added in 0L..3600L&&it.id !in knownIds }) {
                            refreshPending=true
                        }
                        if(more)delay(80)
                    }while(more)
                    if(changed){publish();changed=false}
                    if(state.unavailable)state=state.copy(unavailable=false)
                    // Only while browsing platforms, refresh the customer's own subscription
                    // when a newly published work is not present locally. Bound full downloads.
                    val elapsed=android.os.SystemClock.elapsedRealtime()
                    if(fast&&refreshPending&&elapsed-lastRefreshAt>=120_000L){
                        refreshPending=false;lastRefreshAt=elapsed
                        refreshSubscription()
                    }
                    // Read deltas quickly on the platform screen and keep a slower pace elsewhere.
                    // Random jitter avoids synchronized requests from many devices.
                    val fastDelay=Random.nextLong(5_000L,8_001L)
                    var waited=0L
                    while(waited < (if(fast)fastDelay else 15_000L)){delay(1_000L);waited+=1_000L}
                }catch(e:CancellationException){throw e}catch(e:Exception){
                    if(e.message=="HTTP 401")try{GoldenDeviceRegistrar.ensurePanelEnrollment(context,force=true)}catch(c:CancellationException){throw c}catch(_:Exception){}
                    state=state.copy(unavailable=true,syncing=false);delay(20_000)
                }
            }
        }
    }
    return state
}
