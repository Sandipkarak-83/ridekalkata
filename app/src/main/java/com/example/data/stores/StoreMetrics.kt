package com.example.data.stores

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class StoreKind(
    val displayTitle: String,
    val serverPattern: String,
    val androidEngine: String,
    val whyChosen: String
) {
    OTP_TTL(
        displayTitle = "Ride OTP",
        serverPattern = "Redis (60s TTL)",
        androidEngine = "In-Memory TTL Cache",
        whyChosen = "Sub-ms RAM reads; OTP auto-expires in 60s with zero DB cleanup."
    ),
    SPATIAL_GEO(
        displayTitle = "Driver Locations",
        serverPattern = "PostGIS Spatial",
        androidEngine = "Grid Bucket + Haversine",
        whyChosen = "Single spatial index lookup finds nearest online Kolkata captains."
    ),
    PICKUP_SEARCH(
        displayTitle = "Pickup Search",
        serverPattern = "Search Index",
        androidEngine = "Prefix + Substring Index",
        whyChosen = "Fast deterministic prefix & substring lookup across spots and pins."
    ),
    RIDE_TELEMETRY(
        displayTitle = "Location History",
        serverPattern = "Cassandra (Log)",
        androidEngine = "Room Append-Only SQLite",
        whyChosen = "High-write time-series log kept isolated from booking transactions."
    ),
    BOOKING_PAYMENT(
        displayTitle = "Booking & Payment",
        serverPattern = "PostgreSQL (ACID)",
        androidEngine = "Firestore Transaction",
        whyChosen = "Atomic commit: ride booking & payment ledger succeed or roll back together."
    ),
    ANALYTICS_OLAP(
        displayTitle = "Demand Reports",
        serverPattern = "Snowflake (OLAP)",
        androidEngine = "Isolated Room Rollup",
        whyChosen = "Heavy peak-hour & area queries never slow down live ride bookings."
    )
}

data class StoreHealthMetric(
    val kind: StoreKind,
    val recordCount: Int = 0,
    val lastLatencyMicros: Long = 0L,
    val lastOperation: String = "Ready"
)

class StoreMetricsRegistry {
    private val _metrics = MutableStateFlow(
        StoreKind.entries.associateWith { StoreHealthMetric(kind = it) }
    )
    val metrics: StateFlow<Map<StoreKind, StoreHealthMetric>> = _metrics.asStateFlow()

    fun record(
        kind: StoreKind,
        recordCount: Int,
        latencyMicros: Long,
        operation: String
    ) {
        _metrics.update { current ->
            current + (
                kind to StoreHealthMetric(
                    kind = kind,
                    recordCount = recordCount,
                    lastLatencyMicros = latencyMicros.coerceAtLeast(1L),
                    lastOperation = operation
                )
            )
        }
    }

    inline fun <T> measure(
        kind: StoreKind,
        operation: String,
        crossinline countProvider: (T) -> Int,
        block: () -> T
    ): T {
        val start = System.nanoTime()
        val result = block()
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        record(kind, countProvider(result), micros, operation)
        return result
    }
}
