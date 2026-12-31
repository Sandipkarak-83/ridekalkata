package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class UserRole(val label: String) {
    RIDER("Rider"),
    CAPTAIN("Captain");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: RIDER
    }
}

enum class VehicleType(
    val displayName: String,
    val subtitle: String,
    val baseFareInr: Int,
    val perKmInr: Double,
    val speedFactor: Double,
    val capacityLabel: String,
    val perkBadge: String,
    val etaMinOffset: Int
) {
    BIKE(
        displayName = "Bike",
        subtitle = "Fastest through Kolkata jams",
        baseFareInr = 25,
        perKmInr = 7.5,
        speedFactor = 0.72,
        capacityLabel = "1 rider",
        perkBadge = "FASTEST",
        etaMinOffset = 2
    ),
    E_RICKSHAW(
        displayName = "E-Rickshaw",
        subtitle = "Eco Toto for short lanes",
        baseFareInr = 15,
        perKmInr = 6.0,
        speedFactor = 1.15,
        capacityLabel = "3 riders",
        perkBadge = "ECO ZERO",
        etaMinOffset = 3
    ),
    AUTO(
        displayName = "Auto",
        subtitle = "Classic yellow-green hop",
        baseFareInr = 28,
        perKmInr = 9.0,
        speedFactor = 0.92,
        capacityLabel = "3 riders",
        perkBadge = "VALUE",
        etaMinOffset = 3
    ),
    CNG(
        displayName = "CNG",
        subtitle = "AC clean-fuel sedan ride",
        baseFareInr = 55,
        perKmInr = 13.5,
        speedFactor = 0.95,
        capacityLabel = "4 riders",
        perkBadge = "BEST PICK",
        etaMinOffset = 4
    ),
    PRIME(
        displayName = "Prime",
        subtitle = "Top-rated comfort sedan",
        baseFareInr = 75,
        perKmInr = 16.5,
        speedFactor = 0.90,
        capacityLabel = "4 riders",
        perkBadge = "COMFORT",
        etaMinOffset = 5
    ),
    PARCEL(
        displayName = "Parcel",
        subtitle = "Shop & doorstep boxes (20kg)",
        baseFareInr = 35,
        perKmInr = 8.5,
        speedFactor = 0.78,
        capacityLabel = "Up to 20kg",
        perkBadge = "SHOP 20KG",
        etaMinOffset = 3
    );

    companion object {
        fun fromRaw(raw: String?): VehicleType {
            val normalized = raw?.uppercase()?.replace("-", "_")?.replace(" ", "_")
            return when (normalized) {
                "TOTO", "ERICKSHAW", "E_RICKSHAW" -> E_RICKSHAW
                else -> entries.firstOrNull { it.name == normalized } ?: CNG
            }
        }
    }
}

enum class ParcelWeightTier(
    val label: String,
    val surchargeInr: Int
) {
    UP_TO_5KG("0–5 kg", 0),
    FIVE_TO_10KG("5–10 kg", 20),
    TEN_TO_15KG("10–15 kg", 45),
    FIFTEEN_TO_20KG("15–20 kg", 75)
}

const val SHOP_PICKUP_PRIORITY_SURCHARGE_INR = 15

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PaymentStatus {
    PENDING,
    SETTLED,
    REFUNDED;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RideStatus {
    BOOKED,
    ARRIVING,
    COMPLETED,
    CANCELLED;

    companion object {
        fun fromRaw(raw: String?): RideStatus =
            entries.firstOrNull { it.name == raw } ?: BOOKED
    }
}

enum class KycStatus {
    SUBMITTED,
    UNDER_REVIEW,
    VERIFIED;

    companion object {
        fun fromRaw(raw: String?): KycStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

data class KolkataSpot(
    val name: String,
    val zone: String,
    val xNorm: Float, // 0..1 on stylized Kolkata map canvas
    val yNorm: Float, // 0..1 on stylized Kolkata map canvas
    val lat: Double = 22.5535,
    val lng: Double = 88.3506,
    val isCustom: Boolean = false
)

data class KolkataRouteEstimate(
    val pickup: String,
    val drop: String,
    val distanceKm: Double,
    val baseMinutes: Int,
    val shortcutName: String,
    val bridgeNote: String
)

object KolkataData {
    val spots: List<KolkataSpot> = listOf(
        KolkataSpot("Howrah Junction", "Howrah", 0.14f, 0.36f, 22.5839, 88.3426),
        KolkataSpot("Esplanade", "Central", 0.38f, 0.44f, 22.5646, 88.3516),
        KolkataSpot("Park Street", "Central", 0.45f, 0.56f, 22.5535, 88.3506),
        KolkataSpot("Sealdah Station", "North-Central", 0.54f, 0.38f, 22.5677, 88.3712),
        KolkataSpot("Ballygunge Phari", "South", 0.56f, 0.72f, 22.5262, 88.3660),
        KolkataSpot("Kalighat Temple", "South", 0.39f, 0.78f, 22.5200, 88.3420),
        KolkataSpot("Jadavpur 8B", "South", 0.62f, 0.87f, 22.4969, 88.3709),
        KolkataSpot("Science City", "East", 0.73f, 0.58f, 22.5396, 88.3958),
        KolkataSpot("Salt Lake Sector V", "East", 0.81f, 0.32f, 22.5735, 88.4331),
        KolkataSpot("New Town Eco Park", "North-East", 0.88f, 0.19f, 22.6041, 88.4671),
        KolkataSpot("NSCBI Airport", "North", 0.72f, 0.12f, 22.6547, 88.4467),
        KolkataSpot("Dakshineswar", "North", 0.28f, 0.13f, 22.6550, 88.3578),
    )

    private val customSpotsMap = linkedMapOf<String, KolkataSpot>()

    private val captains = listOf(
        "Rakesh Das" to "WB 04 H 3190",
        "Sourav Mondal" to "WB 02 AN 7742",
        "Imran Sheikh" to "WB 06 K 5521",
        "Pritam Banerjee" to "WB 08 C 9014",
        "Biplab Ghosh" to "WB 04 J 8291",
        "Arghya Dutta" to "WB 01 U 4487"
    )

    fun allSpots(): List<KolkataSpot> = spots + customSpotsMap.values.toList()

    fun registerCustomSpot(spot: KolkataSpot) {
        if (spots.none { it.name.equals(spot.name, ignoreCase = true) }) {
            customSpotsMap[spot.name.lowercase()] = spot
        }
    }

    fun spotByName(name: String): KolkataSpot =
        spots.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: customSpotsMap[name.lowercase()]
            ?: customSpotsMap.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: spots[1]

    fun googleMapsUrl(spot: KolkataSpot): String =
        "https://www.google.com/maps?q=${String.format("%.5f", spot.lat)},${String.format("%.5f", spot.lng)}"

    fun parseCoordinatesFromInput(raw: String): Pair<Double, Double>? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val patterns = listOf(
            Regex("@(-?\\d+\\.\\d+),\\s*(-?\\d+\\.\\d+)"),
            Regex("[?&](?:q|ll|query|destination)=(-?\\d+\\.\\d+)(?:,|%2C)\\s*(-?\\d+\\.\\d+)", RegexOption.IGNORE_CASE),
            Regex("!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)"),
            Regex("^(-?\\d{1,2}\\.\\d+)\\s*,\\s*(-?\\d{1,3}\\.\\d+)$")
        )
        for (regex in patterns) {
            val match = regex.find(text) ?: continue
            val lat = match.groupValues[1].toDoubleOrNull() ?: continue
            val lng = match.groupValues[2].toDoubleOrNull() ?: continue
            if (lat in -90.0..90.0 && lng in -180.0..180.0) {
                return lat to lng
            }
        }
        return null
    }

    fun createCustomSpotFromLatLng(lat: Double, lng: Double, label: String? = null): KolkataSpot {
        // Project Kolkata bbox (lat 22.46..22.68, lng 88.30..88.49) onto 0.08..0.92 canvas coords
        val xNorm = (((lng - 88.30) / (88.49 - 88.30)).toFloat()).coerceIn(0.08f, 0.92f)
        val yNorm = (1f - ((lat - 22.46) / (22.68 - 22.46)).toFloat()).coerceIn(0.08f, 0.92f)
        val cleanName = label?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Pin (${String.format("%.3f", lat)}, ${String.format("%.3f", lng)})"
        val spot = KolkataSpot(
            name = cleanName,
            zone = "Custom Pin",
            xNorm = xNorm,
            yNorm = yNorm,
            lat = lat,
            lng = lng,
            isCustom = true
        )
        registerCustomSpot(spot)
        return spot
    }

    fun estimateRoute(pickupName: String, dropName: String): KolkataRouteEstimate {
        val p = spotByName(pickupName)
        val d = spotByName(dropName)
        val dx = (p.xNorm - d.xNorm).toDouble()
        val dy = (p.yNorm - d.yNorm).toDouble()
        val rawDist = (hypot(dx, dy) * 26.5).coerceIn(1.8, 28.0)
        val roundedDist = (rawDist * 10.0).roundToInt() / 10.0
        val baseMinutes = (roundedDist * 2.9 + 5).roundToInt().coerceIn(8, 75)

        val crossesRiver = (p.xNorm < 0.24f && d.xNorm >= 0.24f) || (d.xNorm < 0.24f && p.xNorm >= 0.24f)
        val goingEast = d.xNorm > 0.68f || p.xNorm > 0.68f
        val goingSouth = d.yNorm > 0.65f || p.yNorm > 0.65f
        val goingAirport = p.name.contains("Airport") || d.name.contains("Airport")

        val (shortcut, note) = when {
            crossesRiver && goingSouth ->
                "Vidyasagar Setu -> AJC Bose Flyover" to "Skips Burrabazar & Brabourne Rd traffic"
            crossesRiver ->
                "Howrah Bridge -> Strand Rd Connector" to "Fastest river crossing right now"
            goingAirport && goingEast ->
                "New Town Biswa Bangla Sarani -> VIP Rd" to "Signal-free IT corridor stretch"
            goingAirport ->
                "EM Bypass -> Ultadanga Flyover -> VIP Rd" to "Saves ~11 min vs Shyambazar"
            goingEast && goingSouth ->
                "Maa Flyover -> EM Bypass" to "Fastest South-to-Sector V elevated link"
            goingEast ->
                "Park Circus Connector -> EM Bypass" to "Bypasses Sealdah rush hour"
            goingSouth ->
                "AJC Bose Flyover -> Gariahat Rd" to "Avoids Esplanade tram congestion"
            abs(p.yNorm - d.yNorm) < 0.25f ->
                "CR Avenue -> Park St Loop" to "Direct central arterial corridor"
            else ->
                "Strand Rd -> Red Rd -> Maidan" to "Smooth green-belt express stretch"
        }

        return KolkataRouteEstimate(
            pickup = p.name,
            drop = d.name,
            distanceKm = roundedDist,
            baseMinutes = baseMinutes,
            shortcutName = shortcut,
            bridgeNote = note
        )
    }

    fun calculateFare(
        route: KolkataRouteEstimate,
        type: VehicleType,
        parcelWeightTier: ParcelWeightTier = ParcelWeightTier.UP_TO_5KG,
        shopPickupPriority: Boolean = false
    ): Int {
        val parcelExtras = if (type == VehicleType.PARCEL) {
            parcelWeightTier.surchargeInr + if (shopPickupPriority) SHOP_PICKUP_PRIORITY_SURCHARGE_INR else 0
        } else 0
        val raw = type.baseFareInr + (route.distanceKm * type.perKmInr) + parcelExtras
        return ((raw / 5.0).roundToInt() * 5).coerceAtLeast(20)
    }

    fun calculateEta(route: KolkataRouteEstimate, type: VehicleType): Int =
        (route.baseMinutes * type.speedFactor).roundToInt().coerceIn(5, 95)

    fun assignCaptain(seed: Int): Pair<String, String> =
        captains[abs(seed) % captains.size]

    fun sampleDispatchRequests(): List<CaptainDispatchRequest> = listOf(
        CaptainDispatchRequest("req_1", "Park Street Metro", "Salt Lake Sector V", "BIKE", 88, 9.2, 21),
        CaptainDispatchRequest("req_2", "Howrah Junction", "Esplanade", "CNG", 115, 4.1, 14),
        CaptainDispatchRequest("req_3", "Ballygunge Phari", "Science City", "PARCEL", 75, 5.4, 15),
    )
}

data class CaptainDispatchRequest(
    val id: String,
    val pickup: String,
    val drop: String,
    val vehicleType: String,
    val fareInr: Int,
    val distanceKm: Double,
    val etaMinutes: Int
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val role: String = UserRole.RIDER.name,
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val preferredArea: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaptainKyc(
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val panNumber: String = "",
    val bankAccountHolder: String = "",
    val bankAccountNumber: String = "",
    val bankIfsc: String = "",
    val drivingLicenseNumber: String = "",
    val vehicleType: String = VehicleType.BIKE.name,
    val vehicleNumber: String = "",
    val licenseDocName: String = "",
    val licenseDocUri: String = "",
    val licenseBackDocName: String = "",
    val licenseBackDocUri: String = "",
    val panDocName: String = "",
    val panDocUri: String = "",
    val bikePhotoName: String = "",
    val bikePhotoUri: String = "",
    val kycStatus: String = KycStatus.SUBMITTED.name,
    val onlineAvailable: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideBooking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pickup: String = "",
    val drop: String = "",
    val vehicleType: String = VehicleType.CNG.name,
    val fareInr: Long = 0L,
    val distanceKm: Double = 0.0,
    val etaMinutes: Long = 0L,
    val routeShortcut: String = "",
    val captainName: String = "",
    val vehicleNumber: String = "",
    val otpCode: String = "",
    val parcelNote: String = "",
    val paymentId: String = "",
    val paymentMethod: String = PaymentMethod.UPI.name,
    val status: String = RideStatus.BOOKED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentLedgerRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rideId: String = "",
    val amountInr: Long = 0L,
    val method: String = PaymentMethod.UPI.name,
    val status: String = PaymentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiChatRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val recommendedVehicle: String = "",
    val bestRoute: String = "",
    val estimatedMinutes: Long = 0L,
    val estimatedFareInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AiRouteRecommendation(
    val summary: String,
    val recommendedVehicle: VehicleType,
    val suggestedPickup: String,
    val suggestedDrop: String,
    val bestRouteShortcut: String,
    val estimatedMinutes: Int,
    val estimatedFareInr: Int,
    val comparisonTip: String
)
