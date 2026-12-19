package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SharingSettingsDao {
    @Query("SELECT * FROM cached_sharing_settings WHERE userId = :userId LIMIT 1")
    fun observeByUser(userId: String): Flow<CachedSharingSettingsEntity?>

    @Query("SELECT * FROM cached_sharing_settings WHERE userId = :userId LIMIT 1")
    suspend fun getByUser(userId: String): CachedSharingSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedSharingSettingsEntity)

    @Query("UPDATE cached_sharing_settings SET pendingSync = :pending WHERE userId = :userId")
    suspend fun setPendingSync(userId: String, pending: Boolean)
}

@Dao
interface LocalTelemetryDao {
    @Query("SELECT * FROM local_telemetry_cache WHERE userId = :userId ORDER BY dayKey DESC")
    fun observeByUser(userId: String): Flow<List<LocalTelemetryCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalTelemetryCacheEntity)
}

@Database(
    entities = [CachedSharingSettingsEntity::class, LocalTelemetryCacheEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BandwidthHubDatabase : RoomDatabase() {
    abstract fun sharingSettingsDao(): SharingSettingsDao
    abstract fun localTelemetryDao(): LocalTelemetryDao

    companion object {
        @Volatile
        private var INSTANCE: BandwidthHubDatabase? = null

        fun getInstance(context: Context): BandwidthHubDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BandwidthHubDatabase::class.java,
                    "bandwidthhub_local_cache.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
