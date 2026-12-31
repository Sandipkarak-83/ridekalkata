package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FavoritesStore
import com.example.core.GpsPickupState
import com.example.core.demoFallbackGps
import com.example.core.fetchCurrentGpsOrFallback
import com.example.core.formatCoordsShort
import com.example.core.hasLocationPermission
import com.example.data.stores.NearbyDriverMatch
import com.example.data.stores.OtpCacheEntry
import com.example.data.stores.PickupSearchIndex
import com.example.model.KolkataData
import com.example.model.ParcelWeightTier
import com.example.model.PaymentMethod
import kotlinx.coroutines.launch
import com.example.model.RideBooking
import com.example.model.RideStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VehicleType
import com.example.ui.components.Animated3DKolkataMap
import com.example.ui.components.LocationSearchAndPasteCard
import com.example.ui.components.ParcelOptionsCard
import com.example.ui.components.Tilt3DCard
import com.example.ui.components.Vehicle3DIcon
import com.example.ui.components.vehicleAccentColor
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal

@Composable
fun RiderHomeScreen(
    profile: UserProfile?,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhone: String = "",
    pickup: String,
    drop: String,
    selectedVehicle: VehicleType,
    parcelNote: String,
    parcelWeightTier: ParcelWeightTier = ParcelWeightTier.UP_TO_5KG,
    shopPickupPriority: Boolean = false,
    paymentMethod: PaymentMethod = PaymentMethod.UPI,
    nearbyDrivers: List<NearbyDriverMatch> = emptyList(),
    activeOtpEntry: OtpCacheEntry? = null,
    searchIndex: PickupSearchIndex? = null,
    bookingInProgress: Boolean,
    activeRide: RideBooking?,
    onPickupChange: (String) -> Unit,
    onDropChange: (String) -> Unit,
    onSwapLocations: () -> Unit,
    onSelectVehicle: (VehicleType) -> Unit,
    onParcelNoteChange: (String) -> Unit,
    onParcelWeightChange: (ParcelWeightTier) -> Unit = {},
    onShopPriorityChange: (Boolean) -> Unit = {},
    onPaymentMethodChange: (PaymentMethod) -> Unit = {},
    onRegenerateOtp: (String) -> Unit = {},
    onRegisterRider: (name: String, phone: String, email: String, area: String, onDone: () -> Unit) -> Unit,
    onBookRide: () -> Unit,
    onUpdateRideStatus: (String, RideStatus) -> Unit,
    onOpenAiGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val route = remember(pickup, drop) { KolkataData.estimateRoute(pickup, drop) }
    val selectedFare = remember(route, selectedVehicle, parcelWeightTier, shopPickupPriority) {
        KolkataData.calculateFare(route, selectedVehicle, parcelWeightTier, shopPickupPriority)
    }
    val selectedEta = remember(route, selectedVehicle) { KolkataData.calculateEta(route, selectedVehicle) }
    val accent = vehicleAccentColor(selectedVehicle)

    var favorites by remember(context) { mutableStateOf(FavoritesStore.loadFavorites(context)) }
    fun toggleFavorite(spot: com.example.model.KolkataSpot) {
        val exists = favorites.any { it.name.equals(spot.name, ignoreCase = true) }
        val updated = if (exists) {
            favorites.filterNot { it.name.equals(spot.name, ignoreCase = true) }
        } else {
            listOf(spot) + favorites
        }
        favorites = updated
        FavoritesStore.saveFavorites(context, updated)
    }

    var showRegisterDialog by remember { mutableStateOf(false) }
    var gpsState by remember { mutableStateOf<GpsPickupState>(GpsPickupState.Idle) }
    var highlightDropStep by remember { mutableStateOf(false) }
    var autoExpandDrop by remember { mutableStateOf(false) }

    fun applyGpsResult(result: GpsPickupState) {
        gpsState = result
        when (result) {
            is GpsPickupState.Live -> {
                onPickupChange(result.spot.name)
                highlightDropStep = true
                autoExpandDrop = true
            }
            is GpsPickupState.DemoFallback -> {
                onPickupChange(result.spot.name)
                highlightDropStep = true
                autoExpandDrop = true
            }
            else -> Unit
        }
    }

    fun startLocatingGps() {
        gpsState = GpsPickupState.Locating
        scope.launch {
            val result = fetchCurrentGpsOrFallback(context)
            applyGpsResult(result)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startLocatingGps()
        } else {
            applyGpsResult(demoFallbackGps("Permission blocked — using demo Kolkata GPS pin."))
        }
    }

    fun onGpsButtonClick() {
        if (hasLocationPermission(context)) {
            startLocatingGps()
        } else {
            gpsState = GpsPickupState.Locating
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val gpsStatusText = when (gpsState) {
        GpsPickupState.Idle -> "GPS Idle"
        GpsPickupState.Locating -> "Locating…"
        is GpsPickupState.Live -> "GPS Live"
        is GpsPickupState.DemoFallback -> "GPS Demo Pin"
    }
    val gpsDotColor = when (gpsState) {
        GpsPickupState.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
        GpsPickupState.Locating -> CabAmber
        is GpsPickupState.Live -> HooghlyTeal
        is GpsPickupState.DemoFallback -> CabAmber
    }
    val mapGpsLabel = when (val st = gpsState) {
        GpsPickupState.Idle -> "3D LIVE ROUTE"
        GpsPickupState.Locating -> "LOCATING GPS…"
        is GpsPickupState.Live -> "GPS LIVE • ${st.spot.name.uppercase()}"
        is GpsPickupState.DemoFallback -> "GPS DEMO PIN • ${st.spot.name.uppercase()}"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header greeting + AI quick launcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kemon acho, ${(profile?.fullName ?: fallbackName).substringBefore(" ").ifBlank { "Rider" }}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Kolkata smart dispatch • Best fare & bridge shortcuts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, CabAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenAiGuide)
                        .testTag("open_ai_advisor_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Ask AI route guide",
                            tint = CabAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI Route",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Active booked ride ticket card
        if (activeRide != null && activeRide.status !in listOf(RideStatus.COMPLETED.name, RideStatus.CANCELLED.name)) {
            item {
                ActiveRideTicketCard(
                    ride = activeRide,
                    otpEntry = activeOtpEntry,
                    onRegenerateOtp = { onRegenerateOtp(activeRide.id) },
                    onComplete = { onUpdateRideStatus(activeRide.id, RideStatus.COMPLETED) },
                    onCancel = { onUpdateRideStatus(activeRide.id, RideStatus.CANCELLED) }
                )
            }
        }

        // Animated 3D Kolkata Route Map with pulsing GPS pin
        item {
            Animated3DKolkataMap(
                pickupName = pickup,
                dropName = drop,
                selectedVehicle = selectedVehicle,
                shortcutName = route.shortcutName,
                etaMinutes = selectedEta,
                gpsStatusLabel = mapGpsLabel,
                gpsIsLive = gpsState is GpsPickupState.Live,
                gpsIsDemo = gpsState is GpsPickupState.DemoFallback
            )
        }

        // GPS-first 1. Pickup (Start) -> 2. Drop Location selector card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header row: GPS-first workflow label + live status pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. Pickup → 2. Drop",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = gpsDotColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, gpsDotColor.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("gps_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(gpsDotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = gpsStatusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = gpsDotColor
                                )
                            }
                        }
                    }

                    // Step 1: Pickup (Start) + GPS detect button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LandmarkDropdownField(
                            label = "1. PICKUP (START)",
                            value = pickup,
                            iconTint = HooghlyTeal,
                            isPickup = true,
                            testTag = "pickup_dropdown",
                            onSelected = { spot ->
                                onPickupChange(spot)
                                highlightDropStep = true
                                autoExpandDrop = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (gpsState is GpsPickupState.Live) {
                                HooghlyTeal.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            border = BorderStroke(
                                1.2.dp,
                                if (gpsState is GpsPickupState.Live) HooghlyTeal else CabAmber.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = gpsState !is GpsPickupState.Locating) {
                                    onGpsButtonClick()
                                }
                                .testTag("gps_pickup_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (gpsState is GpsPickupState.Locating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = CabAmber,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.GpsFixed,
                                        contentDescription = "Detect pickup with GPS",
                                        tint = if (gpsState is GpsPickupState.Live) HooghlyTeal else CabAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "GPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (gpsState is GpsPickupState.Live) HooghlyTeal else CabAmber
                                )
                            }
                        }
                    }

                    // GPS coordinate confirmation or clear demo fallback banner
                    when (val st = gpsState) {
                        is GpsPickupState.Live -> Text(
                            text = "Pinned via GPS: ${st.spot.name} (${formatCoordsShort(st.lat, st.lng)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = HooghlyTeal,
                            modifier = Modifier.testTag("gps_coords_text")
                        )
                        is GpsPickupState.DemoFallback -> Text(
                            text = "${st.reason} (${st.spot.name}: ${formatCoordsShort(st.lat, st.lng)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CabAmber,
                            modifier = Modifier.testTag("gps_demo_notice")
                        )
                        else -> Unit
                    }

                    // Step 2: Drop Location + Swap button (auto-focused after GPS locks)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LandmarkDropdownField(
                            label = if (highlightDropStep) "2. DROP LOCATION • NEXT STEP" else "2. DROP LOCATION",
                            value = drop,
                            iconTint = CabAmber,
                            isPickup = false,
                            highlighted = highlightDropStep,
                            autoExpand = autoExpandDrop,
                            onAutoExpandConsumed = { autoExpandDrop = false },
                            testTag = "drop_dropdown",
                            onSelected = { spot ->
                                onDropChange(spot)
                                highlightDropStep = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onSwapLocations,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("swap_locations_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Swap pickup and drop",
                                tint = CabAmber
                            )
                        }
                    }
                }
            }
        }

        // Instant Search, Copy/Paste Google Maps URL, and persistent Favorites
        item {
            LocationSearchAndPasteCard(
                favorites = favorites,
                pickupName = pickup,
                dropName = drop,
                searchIndex = searchIndex,
                onSetPickup = { spot ->
                    KolkataData.registerCustomSpot(spot)
                    onPickupChange(spot.name)
                    highlightDropStep = true
                },
                onSetDrop = { spot ->
                    KolkataData.registerCustomSpot(spot)
                    onDropChange(spot.name)
                    highlightDropStep = false
                },
                onToggleFavorite = ::toggleFavorite,
                onCustomPinned = { spot, asPickup ->
                    if (asPickup) {
                        onPickupChange(spot.name)
                        highlightDropStep = true
                    } else {
                        onDropChange(spot.name)
                        highlightDropStep = false
                    }
                }
            )
        }

        // Route distance & bridge shortcut insight row
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = route.bridgeNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${route.distanceKm} km via ${route.shortcutName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${route.distanceKm} KM",
                        style = MaterialTheme.typography.labelMedium,
                        color = HooghlyTeal
                    )
                }
            }
        }

        // Spatial Index: Nearest 3 online Kolkata captains around Pickup
        if (nearbyDrivers.isNotEmpty()) {
            item {
                NearbyCaptainsSpatialStrip(matches = nearbyDrivers)
            }
        }

        // 3D Ride options header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Choose Ride Mode (6 Options)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Swipe →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3D Animated Fleet Carousel: CNG, Prime, Auto, E-Rickshaw, Bike, Parcel
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(VehicleType.entries) { type ->
                    val fare = KolkataData.calculateFare(route, type, parcelWeightTier, shopPickupPriority)
                    val eta = KolkataData.calculateEta(route, type)
                    val typeAccent = vehicleAccentColor(type)
                    val isSelected = type == selectedVehicle

                    Tilt3DCard(
                        selected = isSelected,
                        onClick = { onSelectVehicle(type) },
                        accentColor = typeAccent,
                        modifier = Modifier
                            .width(156.dp)
                            .testTag("vehicle_card_${type.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Vehicle3DIcon(type = type, size = 46.dp)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = typeAccent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = type.perkBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = typeAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = type.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = "₹$fare",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (isSelected) typeAccent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$eta min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upgraded Parcel options (up to 20 kg tiered pricing + Shop/Store Pickup priority toggle)
        item {
            AnimatedVisibility(visible = selectedVehicle == VehicleType.PARCEL) {
                ParcelOptionsCard(
                    selectedWeight = parcelWeightTier,
                    shopPickupPriority = shopPickupPriority,
                    parcelNote = parcelNote,
                    onWeightSelected = onParcelWeightChange,
                    onShopPriorityChange = onShopPriorityChange,
                    onParcelNoteChange = onParcelNoteChange
                )
            }
        }

        // Primary Ride Now / Register Rider CTA
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Vehicle3DIcon(type = selectedVehicle, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${selectedVehicle.displayName} • ${selectedVehicle.capacityLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ETA $selectedEta min • Arrives in ${selectedVehicle.etaMinOffset} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "₹$selectedFare",
                            style = MaterialTheme.typography.headlineSmall,
                            color = accent
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    // Payment Method selector (atomic Firestore ACID ledger: UPI or Cash)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            val selected = method == paymentMethod
                            val icon = if (method == PaymentMethod.UPI) {
                                Icons.Rounded.AccountBalanceWallet
                            } else {
                                Icons.Rounded.Payments
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onPaymentMethodChange(method) }
                                    .testTag("pay_method_${method.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = method.label,
                                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (method == PaymentMethod.UPI) "Pay UPI" else "Pay Cash",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (profile == null) {
                                showRegisterDialog = true
                            } else {
                                onBookRide()
                            }
                        },
                        enabled = !bookingInProgress,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0C1219)
                        ),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("ride_now_button")
                    ) {
                        if (bookingInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color(0xFF0C1219),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Finding Kolkata Captain...")
                        } else {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    profile == null -> "Register & Ride ${selectedVehicle.displayName}"
                                    selectedVehicle == VehicleType.PARCEL -> "Send Parcel Now • ₹$selectedFare"
                                    else -> "Ride Now • ${selectedVehicle.displayName} ₹$selectedFare"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showRegisterDialog) {
        RiderRegistrationDialog(
            initialName = fallbackName,
            initialPhone = fallbackPhone,
            initialEmail = fallbackEmail,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { name, phone, email, area ->
                onRegisterRider(name, phone, email, area) {
                    showRegisterDialog = false
                    onBookRide()
                }
            }
        )
    }
}

@Composable
private fun LandmarkDropdownField(
    label: String,
    value: String,
    iconTint: Color,
    isPickup: Boolean,
    testTag: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    autoExpand: Boolean = false,
    onAutoExpandConsumed: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(autoExpand) {
        if (autoExpand) {
            expanded = true
            onAutoExpandConsumed()
        }
    }

    Box(modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (highlighted) {
                iconTint.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) iconTint else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable { expanded = true }
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isPickup) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = iconTint
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            KolkataData.spots.forEach { spot ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(spot.name, style = MaterialTheme.typography.bodyLarge)
                            Text(spot.zone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = {
                        onSelected(spot.name)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun NearbyCaptainsSpatialStrip(matches: List<NearbyDriverMatch>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, HooghlyTeal.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nearby_captains_strip")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GpsFixed,
                        contentDescription = null,
                        tint = HooghlyTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Nearby Captains (Spatial Index)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${matches.size} nearest",
                    style = MaterialTheme.typography.labelSmall,
                    color = HooghlyTeal
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(matches, key = { it.driver.driverId }) { match ->
                    val typeAccent = vehicleAccentColor(match.driver.vehicleType)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = match.driver.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "• ${match.driver.vehicleType.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = typeAccent
                                )
                            }
                            Text(
                                text = "${match.distanceKm} km • ${match.etaMinutes} min • Cell ${match.gridBucket}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = match.driver.plate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRideTicketCard(
    ride: RideBooking,
    otpEntry: OtpCacheEntry?,
    onRegenerateOtp: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit
) {
    val vehicle = VehicleType.fromRaw(ride.vehicleType)
    val accent = vehicleAccentColor(vehicle)

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(otpEntry?.expiresAtMs, ride.id) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val effectiveOtp = otpEntry?.code ?: ride.otpCode
    val remainingSec = otpEntry?.remainingSeconds(nowMs) ?: 0
    val isOtpExpired = otpEntry == null || otpEntry.isExpired(nowMs)
    val progress = if (otpEntry != null && !isOtpExpired) {
        (remainingSec / 60f).coerceIn(0f, 1f)
    } else 0f
    val payMethod = PaymentMethod.fromRaw(ride.paymentMethod)

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.5.dp, accent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_ride_ticket")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Vehicle3DIcon(type = vehicle, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RIDE CONFIRMED • ${vehicle.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = "${ride.captainName} • ${ride.vehicleNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOtpExpired) MaterialTheme.colorScheme.errorContainer else accent,
                    contentColor = if (isOtpExpired) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF0E131B),
                    modifier = Modifier.testTag("active_otp_badge")
                ) {
                    Text(
                        text = if (isOtpExpired) "OTP EXPIRED" else "OTP $effectiveOtp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            // 60-second Redis-pattern OTP TTL bar
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isOtpExpired) MaterialTheme.colorScheme.error.copy(alpha = 0.55f) else HooghlyTeal.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (isOtpExpired) MaterialTheme.colorScheme.error else HooghlyTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOtpExpired) {
                                    "60s OTP cache expired (auto-evicted)"
                                } else {
                                    "EXPIRES IN ${remainingSec}s • RAM TTL"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isOtpExpired) MaterialTheme.colorScheme.error else HooghlyTeal,
                                modifier = Modifier.testTag("otp_ttl_countdown")
                            )
                        }
                        if (isOtpExpired || remainingSec <= 15) {
                            TextButton(
                                onClick = onRegenerateOtp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("regenerate_otp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Regenerate OTP",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Regenerate")
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (isOtpExpired) MaterialTheme.colorScheme.error else HooghlyTeal,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${ride.pickup} → ${ride.drop}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shortcut: ${ride.routeShortcut} • ${ride.etaMinutes} min • ₹${ride.fareInr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HooghlyTeal.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, HooghlyTeal.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${payMethod.label} • ACID",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = HooghlyTeal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (ride.parcelNote.isNotBlank()) {
                Text(
                    text = "Parcel: ${ride.parcelNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("cancel_ride_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel")
                }
                Button(
                    onClick = onComplete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HooghlyTeal,
                        contentColor = Color(0xFF002119)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("complete_ride_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Complete")
                }
            }
        }
    }
}

@Composable
private fun RiderRegistrationDialog(
    initialName: String,
    initialPhone: String = "",
    initialEmail: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String, email: String, area: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var email by remember { mutableStateOf(initialEmail) }
    var area by remember { mutableStateOf("Park Street") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Rider Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick one-time setup before your first KolkataRide booking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rider_reg_name")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(14) },
                    label = { Text("Mobile Number") },
                    placeholder = { Text("9830012345") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rider_reg_phone")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rider_reg_email")
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Preferred Kolkata Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().isEmpty() -> error = "Enter your full name."
                        phone.trim().length < 8 -> error = "Enter a valid mobile number."
                        !email.contains("@") -> error = "Enter a valid email ID."
                        else -> {
                            error = null
                            onConfirm(name, phone, email, area)
                        }
                    }
                },
                modifier = Modifier.testTag("rider_reg_submit")
            ) {
                Text("Save & Ride Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
