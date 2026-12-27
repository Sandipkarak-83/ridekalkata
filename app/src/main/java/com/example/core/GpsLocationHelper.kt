package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.model.KolkataData
import com.example.model.KolkataSpot
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface GpsPickupState {
    data object Idle : GpsPickupState
    data object Locating : GpsPickupState
    data class Live(
        val lat: Double,
        val lng: Double,
        val spot: KolkataSpot,
        val accuracyMeters: Float
    ) : GpsPickupState
    data class DemoFallback(
        val lat: Double,
        val lng: Double,
        val spot: KolkataSpot,
        val reason: String
    ) : GpsPickupState
}

private data class GeoAnchor(
    val spotName: String,
    val lat: Double,
    val lng: Double
)

private val KOLKATA_GEO_ANCHORS = listOf(
    GeoAnchor("Howrah Junction", 22.5839, 88.3426),
    GeoAnchor("Esplanade", 22.5646, 88.3516),
    GeoAnchor("Park Street", 22.5535, 88.3506),
    GeoAnchor("Sealdah Station", 22.5677, 88.3712),
    GeoAnchor("Ballygunge Phari", 22.5262, 88.3660),
    GeoAnchor("Kalighat Temple", 22.5200, 88.3420),
    GeoAnchor("Jadavpur 8B", 22.4969, 88.3709),
    GeoAnchor("Science City", 22.5396, 88.3958),
    GeoAnchor("Salt Lake Sector V", 22.5735, 88.4331),
    GeoAnchor("New Town Eco Park", 22.6041, 88.4671),
    GeoAnchor("NSCBI Airport", 22.6547, 88.4467),
    GeoAnchor("Dakshineswar", 22.6550, 88.3578)
)

const val DEMO_KOLKATA_LAT = 22.5535
const val DEMO_KOLKATA_LNG = 88.3506
const val DEMO_KOLKATA_SPOT_NAME = "Park Street"

fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

fun demoFallbackGps(reason: String): GpsPickupState.DemoFallback = GpsPickupState.DemoFallback(
    lat = DEMO_KOLKATA_LAT,
    lng = DEMO_KOLKATA_LNG,
    spot = KolkataData.spotByName(DEMO_KOLKATA_SPOT_NAME),
    reason = reason
)

fun formatCoordsShort(lat: Double, lng: Double): String {
    val latDir = if (lat >= 0) "N" else "S"
    val lngDir = if (lng >= 0) "E" else "W"
    return String.format("%.4f°%s, %.4f°%s", abs(lat), latDir, abs(lng), lngDir)
}

fun nearestKolkataSpot(lat: Double, lng: Double): KolkataSpot {
    val closest = KOLKATA_GEO_ANCHORS.minByOrNull { haversineKm(lat, lng, it.lat, it.lng) }
    // If emulator coordinates are outside West Bengal (>80 km away), keep Park Street landmark name while still preserving real coords
    val distKm = closest?.let { haversineKm(lat, lng, it.lat, it.lng) } ?: Double.MAX_VALUE
    val spotName = if (closest != null && distKm <= 80.0) closest.spotName else DEMO_KOLKATA_SPOT_NAME
    return KolkataData.spotByName(spotName)
}

@SuppressLint("MissingPermission")
suspend fun fetchCurrentGpsOrFallback(context: Context): GpsPickupState {
    if (!hasLocationPermission(context)) {
        return demoFallbackGps("Location permission blocked — using demo Kolkata GPS pin.")
    }

    val manager = context.getSystemService(LocationManager::class.java)
        ?: return demoFallbackGps("Location service unavailable — using demo Kolkata GPS pin.")

    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER
    ).filter { provider ->
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
    }

    if (providers.isEmpty()) {
        return demoFallbackGps("GPS turned off — using demo Kolkata GPS pin.")
    }

    val bestLastKnown: Location? = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.minByOrNull { it.accuracy }

    val freshLocation: Location? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        withTimeoutOrNull(4500L) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    manager.getCurrentLocation(
                        providers.first(),
                        signal,
                        context.mainExecutor
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    } else {
        bestLastKnown
    }

    val resolved = freshLocation ?: bestLastKnown
    return if (resolved != null) {
        GpsPickupState.Live(
            lat = resolved.latitude,
            lng = resolved.longitude,
            spot = nearestKolkataSpot(resolved.latitude, resolved.longitude),
            accuracyMeters = resolved.accuracy
        )
    } else {
        demoFallbackGps("No live GPS fix in preview — using demo Kolkata GPS pin.")
    }
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2.0) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}
