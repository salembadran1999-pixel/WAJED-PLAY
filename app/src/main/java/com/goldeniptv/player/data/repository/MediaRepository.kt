package com.goldeniptv.player.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.goldeniptv.player.core.security.CredentialVault
import com.goldeniptv.player.data.epg.XmlTvClient
import com.goldeniptv.player.data.local.FavoriteEntity
import com.goldeniptv.player.data.local.GoldenDatabase
import com.goldeniptv.player.data.local.WatchProgressEntity
import com.goldeniptv.player.data.m3u.M3uClient
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.XtreamAccount
import com.goldeniptv.player.data.model.XtreamCredentials
import com.goldeniptv.player.data.xtream.XtreamApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import java.security.MessageDigest

data class FavoriteSnapshot(
    val items: List<MediaItem>,
    val keys: Set<String>
)

class MediaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val vault = CredentialVault(appContext)
    private val xtreamApi = XtreamApi()
    private val m3uClient = M3uClient()
    private val xmlTvClient = XmlTvClient()
    private val database = Room.databaseBuilder(
        appContext,
        GoldenDatabase::class.java,
        "golden_iptv.db"
    ).addMigrations(GoldenDatabase.MIGRATION_1_2, GoldenDatabase.MIGRATION_2_3, GoldenDatabase.MIGRATION_3_4).build()

    /** Emits only saved favorites, avoiding a full-library scan on the UI thread. */
    fun favoriteItems(profileId: String): Flow<FavoriteSnapshot> =
        database.favoriteDao().observeFavorites(profileId).map { rows ->
            val items = rows.mapNotNull { row ->
                runCatching {
                    MediaItem(
                        id = row.itemId.ifBlank { row.mediaKey },
                        title = row.title,
                        kind = MediaKind.valueOf(row.kind),
                        streamUrl = vault.decryptFromStorage(row.streamUrl),
                        category = row.category,
                        posterUrl = row.posterUrl,
                        sourceKey = vault.decryptFromStorage(row.sourceKey)
                    )
                }.getOrNull()
            }
            FavoriteSnapshot(items = items, keys = rows.mapTo(HashSet(rows.size)) { it.mediaKey })
        }.flowOn(Dispatchers.IO)

    suspend fun testXtream(credentials: XtreamCredentials, requireExplicitAuth: Boolean = false): XtreamAccount =
        xtreamApi.authenticate(credentials, requireExplicitAuth)

    suspend fun connectXtream(credentials: XtreamCredentials): List<MediaItem> {
        xtreamApi.authenticate(credentials)
        return xtreamApi.loadLibrary(credentials)
    }

    /**
     * Use only after GOLDEN Host Manager's resolve endpoint has authenticated
     * these exact Xtream credentials against the selected assigned host.
     * This avoids a second player_api.php authentication request on every login.
     */
    suspend fun loadXtreamLibraryAfterPanelAuthentication(
        credentials: XtreamCredentials,
        onPartial: (List<MediaKind>) -> Unit = {}
    ): List<MediaItem> = xtreamApi.loadLibrary(credentials, allowPartial = true, onPartial = onPartial)

    suspend fun connectM3u(url: String): List<MediaItem> = m3uClient.load(url)

    suspend fun loadEpg(url: String): List<EpgProgram> = xmlTvClient.load(url)

    suspend fun loadMediaDetails(credentials: XtreamCredentials, item: MediaItem) = xtreamApi.loadMediaDetails(credentials, item)

    suspend fun loadSeriesEpisodes(credentials: XtreamCredentials, seriesId: String): List<MediaItem> =
        xtreamApi.loadSeriesEpisodes(credentials, seriesId)

    suspend fun setFavorite(item: MediaItem, profileId: String, shouldBeFavorite: Boolean) {
        val key = mediaKey(item, profileId)
        val dao = database.favoriteDao()
        database.withTransaction {
            val exists = dao.exists(key, profileId)
            if (shouldBeFavorite && !exists) {
                dao.insert(
                    FavoriteEntity(
                        mediaKey = key,
                        title = item.title,
                        kind = item.kind.name,
                        streamUrl = vault.encryptForStorage(item.streamUrl),
                        category = item.category,
                        posterUrl = item.posterUrl,
                        sourceKey = vault.encryptForStorage(item.sourceKey),
                        profileId = profileId,
                        itemId = item.id
                    )
                )
            } else if (!shouldBeFavorite && exists) {
                dao.delete(key, profileId)
            }
        }
    }

    suspend fun saveProgress(item: MediaItem, positionMs: Long, durationMs: Long, profileId: String) {
        if (durationMs <= 0L || positionMs < 0L) return
        database.watchProgressDao().save(
            WatchProgressEntity(
                mediaKey = mediaKey(item, profileId),
                positionMs = positionMs,
                durationMs = durationMs,
                updatedAt = System.currentTimeMillis(),
                profileId = profileId,
                itemId = item.id,
                title = item.title,
                kind = item.kind.name,
                streamUrl = vault.encryptForStorage(item.streamUrl),
                category = item.category,
                posterUrl = item.posterUrl,
                sourceKey = vault.encryptForStorage(item.sourceKey),
                parentSeriesId = item.parentSeriesId
            )
        )
    }

    suspend fun getProgress(item: MediaItem, profileId: String): Long =
        database.watchProgressDao().get(mediaKey(item, profileId), profileId)?.takeIf {
            com.goldeniptv.player.data.model.shouldOfferResume(item.kind, it.positionMs, it.durationMs)
        }?.positionMs ?: 0L

    suspend fun getHistory(profileId: String): List<WatchHistoryEntry> =
        database.watchProgressDao().recent(profileId).mapNotNull { row ->
            try {
                val kind = runCatching { MediaKind.valueOf(row.kind) }.getOrDefault(MediaKind.MOVIE)
                val item = MediaItem(
                    id = row.itemId,
                    title = row.title,
                    kind = kind,
                    streamUrl = vault.decryptFromStorage(row.streamUrl),
                    category = row.category,
                    posterUrl = row.posterUrl,
                    sourceKey = vault.decryptFromStorage(row.sourceKey),
                    parentSeriesId = row.parentSeriesId
                )
                WatchHistoryEntry(item, row.positionMs, row.durationMs, row.updatedAt)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun watchedEpisodeIds(episodes: List<MediaItem>, profileId: String): Set<String> {
        val keys = episodes.associateBy { mediaKey(it, profileId) }
        val completed = keys.keys.chunked(400).flatMap { database.watchProgressDao().watchedKeys(profileId, it) }
        return completed.mapNotNull { keys[it]?.id }.toSet()
    }

    suspend fun markWatched(item: MediaItem, profileId: String) {
        val duration = database.watchProgressDao().get(mediaKey(item, profileId), profileId)?.durationMs?.coerceAtLeast(1L) ?: 1L
        saveProgress(item, duration, duration, profileId)
    }

    suspend fun removeHistory(item: MediaItem, profileId: String) {
        database.watchProgressDao().delete(mediaKey(item, profileId), profileId)
    }

    suspend fun clearHistory(profileId: String) {
        database.watchProgressDao().clear(profileId)
    }

    suspend fun clearHistoryKinds(profileId: String, kinds: List<String>) {
        database.watchProgressDao().clearKinds(profileId, kinds)
    }

    private fun mediaKey(item: MediaItem, profileId: String): String {
        val raw = if (profileId == "default") {
            "${item.sourceKey}|${item.kind}|${item.id}"
        } else {
            "$profileId|${item.sourceKey}|${item.kind}|${item.id}"
        }
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }
    }
}

