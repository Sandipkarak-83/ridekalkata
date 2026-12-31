package com.example.data.local

import com.example.data.stores.StoreKind
import com.example.data.stores.StoreMetricsRegistry
import com.example.model.KolkataData
import com.example.model.RideBooking
import com.example.model.VehicleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import java.util.Calendar

data class WarehouseReport(
    val totalTrips: Int = 0,
    val completedTrips: Int = 0,
    val cancelledTrips: Int = 0,
    val grossRevenueInr: Long = 0L,
    val totalDistanceKm: Double = 0.0,
    val hourlyBuckets: List<AnalyticsRollupEntity> = emptyList(),
    val areaHotspots: List<AnalyticsRollupEntity> = emptyList(),
    val vehicleMix: List<AnalyticsRollupEntity> = emptyList(),
    val lastRefreshedMs: Long = 0L
) {
    companion object {
        fun fromRows(rows: List<AnalyticsRollupEntity>): WarehouseReport {
            val hours = rows.filter { it.dimension == "HOUR" }.sortedBy { it.label }
            val areas = rows.filter { it.dimension == "AREA" }.sortedByDescending { it.tripCount }
            val vehicles = rows.filter { it.dimension == "VEHICLE" }.sortedByDescending { it.totalFareInr }
            val summary = rows.firstOrNull { it.dimension == "META" }
            val refreshed = rows.maxOfOrNull { it.refreshedAtMs } ?: 0L
            return WarehouseReport(
                totalTrips = summary?.tripCount ?: vehicles.sumOf { it.tripCount },
                completedTrips = summary?.totalDistanceKm?.toInt() ?: vehicles.sumOf { it.tripCount },
                cancelledTrips = (summary?.tripCount ?: 0) - (summary?.totalDistanceKm?.toInt() ?: 0),
                grossRevenueInr = vehicles.sumOf { it.totalFareInr },
                totalDistanceKm = vehicles.sumOf { it.totalDistanceKm },
                hourlyBuckets = hours,
                areaHotspots = areas,
                vehicleMix = vehicles,
                lastRefreshedMs = refreshed
            )
        }
    }
}

/**
 * Coordinates the two strictly device-local analytical/log stores:
 * 1) Append-only ride location history log (Cassandra pattern)
 * 2) Isolated read-only analytics rollup warehouse (Snowflake pattern)
 */
class LocalTelemetryWarehouseRepository(
    private val db: PolyglotLocalDatabase,
    private val metrics: StoreMetricsRegistry
) {
    private val telemetryDao = db.telemetryDao()
    private val analyticsDao = db.analyticsDao()

    fun observeTelemetryCount(): Flow<Int> = telemetryDao.observeTotalCount().onEach { count ->
        metrics.record(StoreKind.RIDE_TELEMETRY, count, 120L, "LOG SIZE")
    }

    fun observeRecentTelemetry(): Flow<List<RideTelemetryEntity>> = telemetryDao.observeRecent()

    fun observeTelemetryForRide(rideId: String): Flow<List<RideTelemetryEntity>> =
        telemetryDao.observeByRide(rideId)

    fun observeAnalyticsRows(): Flow<List<AnalyticsRollupEntity>> =
        analyticsDao.observeAll().onEach { rows ->
            metrics.record(StoreKind.ANALYTICS_OLAP, rows.size, 180L, "OLAP READ")
        }

    /**
     * Generates and appends interpolated Kolkata route GPS waypoints into the append-only Room log.
     */
    suspend fun appendRouteTelemetry(rideId: String, pickupName: String, dropName: String) {
        val start = System.nanoTime()
        val existing = telemetryDao.countForRide(rideId)
        val p = KolkataData.spotByName(pickupName)
        val d = KolkataData.spotByName(dropName)
        val steps = listOf(0.0, 0.25, 0.5, 0.75, 1.0)
        val now = System.currentTimeMillis()
        val labels = listOf(
            "Pickup • ${p.name}",
            "Bridge / Corridor Entry",
            "Mid-Route Enroute",
            "Approaching ${d.zone}",
            "Drop • ${d.name}"
        )
        val points = steps.mapIndexed { idx, t ->
            RideTelemetryEntity(
                rideId = rideId,
                sequenceIndex = existing + idx + 1,
                lat = p.lat + (d.lat - p.lat) * t,
                lng = p.lng + (d.lng - p.lng) * t,
                speedKmh = when (idx) {
                    0 -> 0f
                    4 -> 4f
                    else -> (24f + idx * 5f)
                },
                label = labels[idx],
                recordedAtMs = now + (idx * 1000L)
            )
        }
        telemetryDao.appendBatch(points)
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.RIDE_TELEMETRY, existing + points.size, micros, "APPEND(${points.size})")
    }

    /**
     * Materializes an isolated Snowflake-style OLAP snapshot from rides without blocking booking writes.
     */
    suspend fun rebuildWarehouseSnapshot(rides: List<RideBooking>) {
        val start = System.nanoTime()
        val now = System.currentTimeMillis()
        val rows = mutableListOf<AnalyticsRollupEntity>()

        val completed = rides.count { it.status == "COMPLETED" }
        rows.add(
            AnalyticsRollupEntity(
                bucketKey = "META|SUMMARY",
                dimension = "META",
                label = "Summary",
                tripCount = rides.size,
                totalFareInr = rides.sumOf { it.fareInr },
                totalDistanceKm = completed.toDouble(),
                refreshedAtMs = now
            )
        )

        // Hourly peak demand buckets
        val byHour = mutableMapOf<Int, MutableList<RideBooking>>()
        val cal = Calendar.getInstance()
        rides.forEach { ride ->
            val millis = ride.createdAt?.toDate()?.time ?: now
            cal.timeInMillis = millis
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            byHour.getOrPut(hour) { mutableListOf() }.add(ride)
        }
        byHour.forEach { (hour, list) ->
            val label = String.format("%02d:00", hour)
            rows.add(
                AnalyticsRollupEntity(
                    bucketKey = "HOUR|$label",
                    dimension = "HOUR",
                    label = label,
                    tripCount = list.size,
                    totalFareInr = list.sumOf { it.fareInr },
                    totalDistanceKm = list.sumOf { it.distanceKm },
                    refreshedAtMs = now
                )
            )
        }

        // Top Kolkata area hotspots
        rides.groupBy { it.pickup.ifBlank { "Central" } }.forEach { (area, list) ->
            rows.add(
                AnalyticsRollupEntity(
                    bucketKey = "AREA|$area",
                    dimension = "AREA",
                    label = area,
                    tripCount = list.size,
                    totalFareInr = list.sumOf { it.fareInr },
                    totalDistanceKm = list.sumOf { it.distanceKm },
                    refreshedAtMs = now
                )
            )
        }

        // Revenue & trips by vehicle type
        rides.groupBy { VehicleType.fromRaw(it.vehicleType).displayName }.forEach { (veh, list) ->
            rows.add(
                AnalyticsRollupEntity(
                    bucketKey = "VEHICLE|$veh",
                    dimension = "VEHICLE",
                    label = veh,
                    tripCount = list.size,
                    totalFareInr = list.sumOf { it.fareInr },
                    totalDistanceKm = list.sumOf { it.distanceKm },
                    refreshedAtMs = now
                )
            )
        }

        analyticsDao.clearAll()
        if (rows.isNotEmpty()) {
            analyticsDao.upsertAll(rows)
        }
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.ANALYTICS_OLAP, rows.size, micros, "ETL(${rides.size} trips)")
    }
}
