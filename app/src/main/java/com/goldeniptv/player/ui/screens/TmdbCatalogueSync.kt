package com.goldeniptv.player.ui.screens

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.goldeniptv.player.core.security.CredentialVault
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
import com.goldeniptv.player.data.model.PlatformShelfCatalogue
import org.json.JSONObject
import java.security.MessageDigest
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
    val ratings: Map<String,Double> = emptyMap(),
    val shelves: Map<String,PlatformShelfCatalogue.Shelves> = emptyMap()
)

private class CentralCache(context:Context):SQLiteOpenHelper(context,"wajed_central_platforms.db",null,4) {
    private val vault=CredentialVault(context.applicationContext)
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE rows (id TEXT PRIMARY KEY,kind TEXT NOT NULL,title TEXT NOT NULL,year INTEGER NOT NULL,tmdb INTEGER NOT NULL,imdb TEXT NOT NULL,original TEXT NOT NULL,providers TEXT NOT NULL,added INTEGER NOT NULL,manual INTEGER NOT NULL,display_title TEXT NOT NULL DEFAULT '',rating REAL )")
        db.execSQL("CREATE TABLE cursor (id INTEGER PRIMARY KEY,epoch TEXT NOT NULL,revision INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE projection (id INTEGER PRIMARY KEY,signature TEXT NOT NULL,epoch TEXT NOT NULL,revision INTEGER NOT NULL,payload TEXT NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){
        if(oldVersion<2)db.execSQL("ALTER TABLE rows ADD COLUMN display_title TEXT NOT NULL DEFAULT ''")
        if(oldVersion<3){
            db.execSQL("ALTER TABLE rows ADD COLUMN rating REAL")
            // Re-fetch the published rows once: older clients may have advanced past rating revisions.
            db.delete("cursor",null,null)
        }
        if(oldVersion<4)db.execSQL("CREATE TABLE projection (id INTEGER PRIMARY KEY,signature TEXT NOT NULL,epoch TEXT NOT NULL,revision INTEGER NOT NULL,payload TEXT NOT NULL)")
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
    // Projection only contains derived metadata (no stream URLs or credentials).
    fun readProjection(signature:String,cursor:Pair<String,Long>):CentralPlatformIndex.Result? {
        if(cursor.first.isBlank())return null
        return runCatching {
            readableDatabase.rawQuery("SELECT payload FROM projection WHERE id=1 AND signature=? AND epoch=? AND revision=?",
                arrayOf(signature,cursor.first,cursor.second.toString())).use { c ->
                if(!c.moveToFirst())return null
                val j=JSONObject(vault.decryptFromStorage(c.getString(0)))
                val p=j.getJSONObject("providers");val providers=p.keys().asSequence().associateWith { k-> val arr=p.getJSONArray(k);(0 until arr.length()).map{arr.getString(it)} }
                fun values(name:String):Map<String,String>{val obj=j.getJSONObject(name);return obj.keys().asSequence().associateWith{obj.getString(it)}}
                val ma=j.getJSONArray("manual");val manual=(0 until ma.length()).mapTo(HashSet()){ma.getString(it)}
                val r=j.getJSONObject("ratings");val ratings=r.keys().asSequence().associateWith{r.getDouble(it)}
                CentralPlatformIndex.Result(providers,values("dates"),manual,values("titles"),ratings)
            }
        }.getOrNull()
    }
    fun saveProjection(signature:String,cursor:Pair<String,Long>,result:CentralPlatformIndex.Result){
        if(cursor.first.isBlank())return
        runCatching {
            val payload=JSONObject().put("providers",JSONObject(result.providers)).put("dates",JSONObject(result.dates))
                .put("manual",JSONArray(result.manual.toList())).put("titles",JSONObject(result.displayTitles)).put("ratings",JSONObject(result.ratings))
            writableDatabase.insertWithOnConflict("projection",null,ContentValues().apply {
                put("id",1);put("signature",signature);put("epoch",cursor.first);put("revision",cursor.second);put("payload",vault.encryptForStorage(payload.toString()))
            },SQLiteDatabase.CONFLICT_REPLACE)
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
    visibilityScope:Any=profile,fastSync:Boolean=false,onRefreshSubscription:()->Boolean={false}):TmdbCatalogueState {
    val context=LocalContext.current.applicationContext
    val owner=LocalLifecycleOwner.current
    var state by remember(profile,visibilityScope){mutableStateOf(TmdbCatalogueState())}
    val fast by rememberUpdatedState(fastSync)
    val refreshSubscription by rememberUpdatedState(onRefreshSubscription)
    var refreshPending by remember(profile,visibilityScope){mutableStateOf(false)}
    var lastRefreshAt by remember(profile,visibilityScope){mutableStateOf(-120_000L)}
    LaunchedEffect(library,profile,enabled,owner,visibilityScope){
        if(library.isEmpty()||!enabled){state=TmdbCatalogueState();return@LaunchedEffect}
        var published=false
        var changed=false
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
            val signature=withContext(Dispatchers.Default){
                val digest=MessageDigest.getInstance("SHA-256")
                fun field(value:String){digest.update(value.toByteArray(Charsets.UTF_8));digest.update(0.toByte())}
                field(profile)
                for(item in index.items){
                    field(PlatformCatalogue.itemKey(item));field(item.title);field(item.category);field(item.details.year)
                    field(item.details.tmdbId.toString());field(item.details.imdbId);field(item.details.originalTitle)
                }
                digest.digest().joinToString(""){"%02x".format(it)}
            }
            suspend fun publish(unavailable:Boolean=false){
                val cursor=withContext(Dispatchers.IO){cache.cursor()}
                val existing=withContext(Dispatchers.IO){cache.readProjection(signature,cursor)}
                val match=existing ?: run {
                    val rows=withContext(Dispatchers.IO){cache.rows()}
                    withContext(Dispatchers.Default){CentralPlatformIndex.match(index.items,rows)}.also { result->
                        withContext(Dispatchers.IO){cache.saveProjection(signature,cursor,result)}
                    }
                }
                val updated=withContext(Dispatchers.Default){
                    val groups=PlatformCatalogue.featuredGroups(index,match.providers,match.manual)
                    val lists=groups.mapValues { PlatformCatalogue.recentListing(it.value,match.dates) }
                    val shelves=lists.mapValues { PlatformShelfCatalogue.build(it.value,match.displayTitles,match.ratings,match.dates) }
                    TmdbCatalogueState(verified=match.providers,activityDates=match.dates,manualKeys=match.manual,groups=groups,listings=lists,unavailable=unavailable,displayTitles=match.displayTitles,ratings=match.ratings,shelves=shelves)
                }
                state=updated
                published=true
            }
            if(!published)try{publish()}catch(e:CancellationException){throw e}catch(_:Exception){
                if(state.groups==null){
                    val groups=withContext(Dispatchers.Default){PlatformCatalogue.featuredGroups(index,emptyMap(),emptySet())}
                    state=withContext(Dispatchers.Default){
                        val lists=groups.mapValues{PlatformCatalogue.recentListing(it.value,emptyMap())}
                        TmdbCatalogueState(groups=groups,listings=lists,unavailable=true,shelves=lists.mapValues{PlatformShelfCatalogue.build(it.value)})
                    }
                }
            }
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
                        if(hadCursor&&!page.reset&&page.rows.any { it.providers.isNotEmpty()&&it.added>0L&&now-it.added in 0L..86400L&&it.id !in knownIds }) {
                            refreshPending=true
                        }
                        if(more)delay(80)
                    }while(more)
                    if(changed||!published){publish();changed=false}
                    if(state.unavailable)state=state.copy(unavailable=false)
                    // While the app is active, refresh the customer's own subscription
                    // when a newly published work is not present locally. Bound full downloads.
                    val elapsed=android.os.SystemClock.elapsedRealtime()
                    if(refreshPending&&elapsed-lastRefreshAt>=120_000L&&refreshSubscription()){
                        refreshPending=false;lastRefreshAt=elapsed
                    }
                    // Read deltas quickly on the platform screen and keep a slower pace elsewhere.
                    // Random jitter avoids synchronized requests from many devices.
                    val fastDelay=Random.nextLong(5_000L,8_001L)
                    var waited=0L
                    while(waited < (if(fast)fastDelay else 15_000L + fastDelay)){delay(1_000L);waited+=1_000L}
                }catch(e:CancellationException){throw e}catch(e:Exception){
                    if(e.message=="HTTP 401")try{GoldenDeviceRegistrar.ensurePanelEnrollment(context,force=true)}catch(c:CancellationException){throw c}catch(_:Exception){}
                    state=state.copy(unavailable=true,syncing=false);delay(20_000)
                }
            }
        }
    }
    return state
}
