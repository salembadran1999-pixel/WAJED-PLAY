package com.goldeniptv.player.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaKey: String,
    val title: String,
    val kind: String,
    val streamUrl: String,
    val category: String,
    val posterUrl: String,
    val sourceKey: String,
    @ColumnInfo(defaultValue = "'default'") val profileId: String = "default",
    @ColumnInfo(defaultValue = "''") val itemId: String = ""
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val mediaKey: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "'default'") val profileId: String = "default",
    @ColumnInfo(defaultValue = "''") val itemId: String = "",
    @ColumnInfo(defaultValue = "''") val title: String = "",
    @ColumnInfo(defaultValue = "''") val kind: String = "",
    @ColumnInfo(defaultValue = "''") val streamUrl: String = "",
    @ColumnInfo(defaultValue = "''") val category: String = "",
    @ColumnInfo(defaultValue = "''") val posterUrl: String = "",
    @ColumnInfo(defaultValue = "''") val sourceKey: String = "",
    @ColumnInfo(defaultValue = "''") val parentSeriesId: String = ""
)

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE profileId = :profileId ORDER BY title COLLATE NOCASE")
    fun observeFavorites(profileId: String): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaKey = :key AND profileId = :profileId")
    suspend fun delete(key: String, profileId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaKey = :key AND profileId = :profileId)")
    suspend fun exists(key: String, profileId: String): Boolean
}

@Dao
interface WatchProgressDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(progress: WatchProgressEntity)

    @Query("SELECT * FROM watch_progress WHERE mediaKey = :key AND profileId = :profileId LIMIT 1")
    suspend fun get(key: String, profileId: String): WatchProgressEntity?

    @Query("SELECT mediaKey FROM watch_progress WHERE profileId = :profileId AND kind = 'EPISODE' AND durationMs > 0 AND positionMs >= durationMs * 0.95 AND mediaKey IN (:keys)")
    suspend fun watchedKeys(profileId: String, keys: List<String>): List<String>

    @Query("SELECT * FROM watch_progress WHERE profileId = :profileId AND title != '' ORDER BY updatedAt DESC LIMIT 100")
    suspend fun recent(profileId: String): List<WatchProgressEntity>

    @Query("DELETE FROM watch_progress WHERE mediaKey = :key AND profileId = :profileId")
    suspend fun delete(key: String, profileId: String)

    @Query("DELETE FROM watch_progress WHERE profileId = :profileId")
    suspend fun clear(profileId: String)

    @Query("DELETE FROM watch_progress WHERE profileId = :profileId AND kind IN (:kinds)")
    suspend fun clearKinds(profileId: String, kinds: List<String>)
}

@Database(
    entities = [FavoriteEntity::class, WatchProgressEntity::class],
    version = 4,
    exportSchema = false
)
abstract class GoldenDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchProgressDao(): WatchProgressDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE favorites ADD COLUMN profileId TEXT NOT NULL DEFAULT 'default'")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN profileId TEXT NOT NULL DEFAULT 'default'")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN itemId TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN title TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN kind TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN streamUrl TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN posterUrl TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN sourceKey TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE watch_progress ADD COLUMN parentSeriesId TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE favorites ADD COLUMN itemId TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
