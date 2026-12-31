package com.example.data.stores

import com.example.model.KolkataData
import com.example.model.VehicleType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DriverPresence(
    val driverId: String,
    val name: String,
    val plate: String,
    val vehicleType: VehicleType,
    val lat: Double,
    val lng: Double,
    val areaName: String,
    val rating: Double,
    val online: Boolean = true
)

data class NearbyDriverMatch(
    val driver: DriverPresence,
    val distanceKm: Double,
    val etaMinutes: Int,
    val gridBucket: String
)

/**
 * PostGIS-pattern spatial driver index using quantized grid buckets + Haversine distance sorting
 * so nearest online Kolkata captains are retrieved in a single indexed lookup.
 */
class SpatialDriverIndex(private val metrics: StoreMetricsRegistry) {

    private val buckets = mutableMapOf<String, MutableList<DriverPresence>>()
    private val allDrivers = mutableListOf<DriverPresence>()

    init {
        seedKolkataFleet()
    }

    private fun bucketKey(lat: Double, lng: Double): String {
        // ~2.2 km grid cell resolution
        val latCell = (lat * 50.0).toInt()
        val lngCell = (lng * 50.0).toInt()
        return "${latCell}_$lngCell"
    }

    private fun seedKolkataFleet() {
        val fleet = listOf(
            DriverPresence("drv_1", "Rakesh Das", "WB 04 H 3190", VehicleType.CNG, 22.5825, 88.3448, "Howrah Bridge", 4.9),
            DriverPresence("drv_2", "Sourav Mondal", "WB 02 AN 7742", VehicleType.PRIME, 22.5620, 88.3532, "Esplanade", 4.8),
            DriverPresence("drv_3", "Imran Sheikh", "WB 06 K 5521", VehicleType.BIKE, 22.5542, 88.3519, "Park Street", 4.9),
            DriverPresence("drv_4", "Pritam Banerjee", "WB 08 C 9014", VehicleType.AUTO, 22.5690, 88.3700, "Sealdah", 4.7),
            DriverPresence("drv_5", "Biplab Ghosh", "WB 04 J 8291", VehicleType.BIKE, 22.5740, 88.4310, "Salt Lake Sec V", 4.8),
            DriverPresence("drv_6", "Arghya Dutta", "WB 01 U 4487", VehicleType.E_RICKSHAW, 22.5250, 88.3652, "Ballygunge", 4.9),
            DriverPresence("drv_7", "Tanmoy Saha", "WB 05 M 2104", VehicleType.PARCEL, 22.5405, 88.3941, "Science City", 4.8),
            DriverPresence("drv_8", "Dipak Halder", "WB 03 E 6630", VehicleType.CNG, 22.5194, 88.3435, "Kalighat", 4.7),
            DriverPresence("drv_9", "Subhajit Pal", "WB 07 B 1185", VehicleType.PRIME, 22.6525, 88.4450, "NSCBI Airport", 4.9),
            DriverPresence("drv_10", "Anirban Roy", "WB 09 P 7322", VehicleType.AUTO, 22.4981, 88.3724, "Jadavpur 8B", 4.8),
            DriverPresence("drv_11", "Sayan Paul", "WB 04 L 5092", VehicleType.PARCEL, 22.5561, 88.3540, "Park St Market", 4.9),
            DriverPresence("drv_12", "Kartik Bose", "WB 02 T 8810", VehicleType.E_RICKSHAW, 22.6032, 88.4650, "Eco Park", 4.8)
        )
        allDrivers.clear()
        buckets.clear()
        fleet.forEach { d ->
            allDrivers.add(d)
            buckets.getOrPut(bucketKey(d.lat, d.lng)) { mutableListOf() }.add(d)
        }
        metrics.record(StoreKind.SPATIAL_GEO, allDrivers.size, 12L, "SPATIAL SEED")
    }

    fun findNearest(
        pickupName: String,
        preferredVehicle: VehicleType? = null,
        limit: Int = 3
    ): List<NearbyDriverMatch> {
        val spot = KolkataData.spotByName(pickupName)
        return findNearest(spot.lat, spot.lng, preferredVehicle, limit)
    }

    fun findNearest(
        lat: Double,
        lng: Double,
        preferredVehicle: VehicleType? = null,
        limit: Int = 3
    ): List<NearbyDriverMatch> {
        val start = System.nanoTime()
        val baseLat = (lat * 50.0).toInt()
        val baseLng = (lng * 50.0).toInt()

        // Query 3x3 neighboring spatial grid cells first (PostGIS ST_DWithin analogy)
        val candidates = mutableListOf<DriverPresence>()
        for (dy in -2..2) {
            for (dx in -2..2) {
                buckets["${baseLat + dy}_${baseLng + dx}"]?.let { cellDrivers ->
                    candidates.addAll(cellDrivers.filter { it.online })
                }
            }
        }
        val pool = if (candidates.size >= limit) candidates else allDrivers.filter { it.online }

        val ranked = pool.map { driver ->
            val km = haversineKm(lat, lng, driver.lat, driver.lng)
            val roundedKm = ((km * 10.0).roundToInt() / 10.0).coerceAtLeast(0.2)
            val eta = ((roundedKm * 3.1 + 1.5) * driver.vehicleType.speedFactor)
                .roundToInt()
                .coerceIn(2, 25)
            NearbyDriverMatch(
                driver = driver,
                distanceKm = roundedKm,
                etaMinutes = eta,
                gridBucket = bucketKey(driver.lat, driver.lng)
            )
        }.sortedWith(
            compareBy<NearbyDriverMatch>(
                { if (preferredVehicle != null && it.driver.vehicleType == preferredVehicle) 0 else 1 },
                { it.distanceKm }
            )
        ).take(limit)

        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.SPATIAL_GEO, allDrivers.size, micros, "NEAREST(${ranked.size})")
        return ranked
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
