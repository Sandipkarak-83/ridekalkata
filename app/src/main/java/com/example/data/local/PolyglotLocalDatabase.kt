package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Cassandra-pattern append-only high-write time-series table for ride location history.
 * Intentionally avoids joins/foreign keys so sequential writes stay fast and isolated from bookings.
 */
@Entity(
    tableName = "ride_telemetry_log",
    indices = [Index(value = ["rideId", "recordedAtMs"])]
)
data class RideTelemetryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rideId: String,
    val sequenceIndex: Int,
    val lat: Double,
    val lng: Double,
    val speedKmh: Float,
    val label: String,
    val recordedAtMs: Long = System.currentTimeMillis()
)

/**
 * Snowflake-pattern isolated OLAP rollup table storing pre-aggregated demand & revenue summaries.
 * Heavy analytics queries read exclusively from this warehouse snapshot, never the booking DB.
 */
@Entity(tableName = "analytics_rollup")
data class AnalyticsRollupEntity(
    @PrimaryKey val bucketKey: String, // e.g. "HOUR|18" or "AREA|Park Street" or "VEHICLE|CNG"
    val dimension: String,             // "HOUR", "AREA", "VEHICLE"
    val label: String,
    val tripCount: Int,
    val totalFareInr: Long,
    val totalDistanceKm: Double,
    val refreshedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface RideTelemetryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendPoint(point: RideTelemetryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendBatch(points: List<RideTelemetryEntity>)

    @Query("SELECT * FROM ride_telemetry_log WHERE rideId = :rideId ORDER BY sequenceIndex ASC, recordedAtMs ASC")
    fun observeByRide(rideId: String): Flow<List<RideTelemetryEntity>>

    @Query("SELECT * FROM ride_telemetry_log ORDER BY recordedAtMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<RideTelemetryEntity>>

    @Query("SELECT COUNT(*) FROM ride_telemetry_log")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ride_telemetry_log WHERE rideId = :rideId")
    suspend fun countForRide(rideId: String): Int
}

@Dao
interface AnalyticsRollupDao {
    @Query("DELETE FROM analytics_rollup")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<AnalyticsRollupEntity>)

    @Query("SELECT * FROM analytics_rollup ORDER BY dimension ASC, tripCount DESC, totalFareInr DESC")
    fun observeAll(): Flow<List<AnalyticsRollupEntity>>

    @Query("SELECT COUNT(*) FROM analytics_rollup")
    fun observeBucketCount(): Flow<Int>
}

@Database(
    entities = [RideTelemetryEntity::class, AnalyticsRollupEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PolyglotLocalDatabase : RoomDatabase() {
    abstract fun telemetryDao(): RideTelemetryDao
    abstract fun analyticsDao(): AnalyticsRollupDao

    companion object {
        @Volatile
        private var INSTANCE: PolyglotLocalDatabase? = null

        fun getInstance(context: Context): PolyglotLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PolyglotLocalDatabase::class.java,
                    "kolkata_ride_polyglot.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
