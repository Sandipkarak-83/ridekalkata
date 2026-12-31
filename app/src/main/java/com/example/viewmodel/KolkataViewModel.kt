package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AiRouteAdvisorService
import com.example.data.KolkataRepository
import com.example.data.local.LocalTelemetryWarehouseRepository
import com.example.data.local.RideTelemetryEntity
import com.example.data.local.WarehouseReport
import com.example.data.stores.NearbyDriverMatch
import com.example.data.stores.OtpCacheEntry
import com.example.data.stores.OtpTtlStore
import com.example.data.stores.PickupSearchIndex
import com.example.data.stores.SpatialDriverIndex
import com.example.data.stores.StoreHealthMetric
import com.example.data.stores.StoreKind
import com.example.data.stores.StoreMetricsRegistry
import com.example.model.AiChatRecord
import com.example.model.AiRouteRecommendation
import com.example.model.CaptainKyc
import com.example.model.KolkataData
import com.example.model.KolkataSpot
import com.example.model.ParcelWeightTier
import com.example.model.PaymentLedgerRecord
import com.example.model.PaymentMethod
import com.example.model.RideBooking
import com.example.model.RideStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VehicleType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "KolkataViewModel"

class KolkataViewModel(
    private val repository: KolkataRepository,
    private val aiAdvisor: AiRouteAdvisorService,
    private val initialRole: UserRole,
    val metricsRegistry: StoreMetricsRegistry,
    val otpStore: OtpTtlStore,
    val spatialIndex: SpatialDriverIndex,
    val searchIndex: PickupSearchIndex,
    val warehouseRepo: LocalTelemetryWarehouseRepository
) : ViewModel() {

    private val _selectedPickup = MutableStateFlow("Howrah Junction")
    val selectedPickup: StateFlow<String> = _selectedPickup.asStateFlow()

    private val _selectedDrop = MutableStateFlow("Salt Lake Sector V")
    val selectedDrop: StateFlow<String> = _selectedDrop.asStateFlow()

    private val _selectedVehicle = MutableStateFlow(VehicleType.CNG)
    val selectedVehicle: StateFlow<VehicleType> = _selectedVehicle.asStateFlow()

    private val _parcelNote = MutableStateFlow("")
    val parcelNote: StateFlow<String> = _parcelNote.asStateFlow()

    private val _parcelWeightTier = MutableStateFlow(ParcelWeightTier.UP_TO_5KG)
    val parcelWeightTier: StateFlow<ParcelWeightTier> = _parcelWeightTier.asStateFlow()

    private val _shopPickupPriority = MutableStateFlow(false)
    val shopPickupPriority: StateFlow<Boolean> = _shopPickupPriority.asStateFlow()

    private val _selectedPaymentMethod = MutableStateFlow(PaymentMethod.UPI)
    val selectedPaymentMethod: StateFlow<PaymentMethod> = _selectedPaymentMethod.asStateFlow()

    private val _nearbyDrivers = MutableStateFlow<List<NearbyDriverMatch>>(emptyList())
    val nearbyDrivers: StateFlow<List<NearbyDriverMatch>> = _nearbyDrivers.asStateFlow()

    private val _activeRoleOverride = MutableStateFlow(initialRole)
    val activeRole: StateFlow<UserRole> = _activeRoleOverride.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _latestAiRecommendation = MutableStateFlow<AiRouteRecommendation?>(null)
    val latestAiRecommendation: StateFlow<AiRouteRecommendation?> = _latestAiRecommendation.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _bookingInProgress = MutableStateFlow(false)
    val bookingInProgress: StateFlow<Boolean> = _bookingInProgress.asStateFlow()

    private val _kycSubmitting = MutableStateFlow(false)
    val kycSubmitting: StateFlow<Boolean> = _kycSubmitting.asStateFlow()

    private val _kycError = MutableStateFlow<String?>(null)
    val kycError: StateFlow<String?> = _kycError.asStateFlow()

    private val _latestBookedRideId = MutableStateFlow<String?>(null)
    val latestBookedRideId: StateFlow<String?> = _latestBookedRideId.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            emit(unwrapStreamError(error, "Unable to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val captainKycState: StateFlow<UiState<CaptainKyc?>> = repository.observeCaptainKyc()
        .map<CaptainKyc?, UiState<CaptainKyc?>> { UiState.Success(it) }
        .catch { error ->
            emit(unwrapStreamError(error, "Unable to load Captain KYC"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ridesState: StateFlow<UiState<List<RideBooking>>> = repository.observeRides()
        .map<List<RideBooking>, UiState<List<RideBooking>>> { UiState.Success(it) }
        .catch { error ->
            emit(unwrapStreamError(error, "Unable to load rides"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<PaymentLedgerRecord>>> = repository.observePayments()
        .map<List<PaymentLedgerRecord>, UiState<List<PaymentLedgerRecord>>> { UiState.Success(it) }
        .catch { error ->
            emit(unwrapStreamError(error, "Unable to load payment ledger"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val aiChatsState: StateFlow<UiState<List<AiChatRecord>>> = repository.observeAiChats()
        .map<List<AiChatRecord>, UiState<List<AiChatRecord>>> { UiState.Success(it) }
        .catch { error ->
            emit(unwrapStreamError(error, "Unable to load AI chat history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storeMetrics: StateFlow<Map<StoreKind, StoreHealthMetric>> = metricsRegistry.metrics
    val activeOtpEntries: StateFlow<Map<String, OtpCacheEntry>> = otpStore.activeEntries

    val telemetryCount: StateFlow<Int> = warehouseRepo.observeTelemetryCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val recentTelemetry: StateFlow<List<RideTelemetryEntity>> = warehouseRepo.observeRecentTelemetry()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val warehouseReport: StateFlow<WarehouseReport> = warehouseRepo.observeAnalyticsRows()
        .map { WarehouseReport.fromRows(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WarehouseReport())

    init {
        searchIndex.rebuild(KolkataData.allSpots())
        refreshNearbyDrivers()
        viewModelScope.launch {
            ridesState.collect { state ->
                if (state is UiState.Success) {
                    warehouseRepo.rebuildWarehouseSnapshot(state.data)
                }
            }
        }
    }

    private fun refreshNearbyDrivers() {
        _nearbyDrivers.value = spatialIndex.findNearest(
            pickupName = _selectedPickup.value,
            preferredVehicle = _selectedVehicle.value,
            limit = 3
        )
    }

    private fun unwrapStreamError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        val root = firestoreError ?: error
        return UiState.Error(root.localizedMessage ?: fallback)
    }

    fun selectPickup(spot: String) {
        _selectedPickup.value = spot
        refreshNearbyDrivers()
    }

    fun selectDrop(spot: String) {
        _selectedDrop.value = spot
    }

    fun swapLocations() {
        val oldPickup = _selectedPickup.value
        _selectedPickup.value = _selectedDrop.value
        _selectedDrop.value = oldPickup
        refreshNearbyDrivers()
    }

    fun selectVehicle(type: VehicleType) {
        _selectedVehicle.value = type
        refreshNearbyDrivers()
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _selectedPaymentMethod.value = method
    }

    fun rebuildSearchIndex(spots: List<KolkataSpot>) {
        searchIndex.rebuild(spots)
    }

    fun searchLocations(query: String): List<KolkataSpot> = searchIndex.search(query, limit = 5)

    fun regenerateRideOtp(rideId: String) {
        val entry = otpStore.issueOtp(rideId)
        _actionMessage.value = "New 60s OTP issued: ${entry.code}"
    }

    fun refreshWarehouseSnapshot() {
        val rides = (ridesState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            warehouseRepo.rebuildWarehouseSnapshot(rides)
            _actionMessage.value = "Warehouse rollup refreshed (${rides.size} trips)."
        }
    }

    fun updateParcelNote(note: String) {
        _parcelNote.value = note.take(160)
    }

    fun updateParcelWeightTier(tier: ParcelWeightTier) {
        _parcelWeightTier.value = tier
    }

    fun updateShopPickupPriority(enabled: Boolean) {
        _shopPickupPriority.value = enabled
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun clearKycError() {
        _kycError.value = null
    }

    fun dismissActiveTicket() {
        _latestBookedRideId.value = null
    }

    fun applyAiRecommendationToRide(recommendation: AiRouteRecommendation) {
        _selectedPickup.value = recommendation.suggestedPickup
        _selectedDrop.value = recommendation.suggestedDrop
        _selectedVehicle.value = recommendation.recommendedVehicle
        _actionMessage.value = "Applied AI pick: ${recommendation.recommendedVehicle.displayName} via ${recommendation.bestRouteShortcut}"
    }

    fun switchRole(role: UserRole, fallbackName: String, fallbackEmail: String) {
        _activeRoleOverride.value = role
        viewModelScope.launch {
            val exists = (profileState.value as? UiState.Success)?.data != null
            val result = repository.switchRole(role, exists, fallbackName, fallbackEmail)
            if (result.isFailure) {
                _actionMessage.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to switch role."
            }
        }
    }

    fun registerProfile(
        role: UserRole,
        fullName: String,
        phone: String,
        email: String,
        preferredArea: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val exists = (profileState.value as? UiState.Success)?.data != null
            val result = repository.saveProfile(role, fullName, phone, email, preferredArea, exists)
            result.fold(
                onSuccess = {
                    _activeRoleOverride.value = role
                    _actionMessage.value = "${role.label} profile registered successfully!"
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not save profile."
                }
            )
        }
    }

    fun bookCurrentRide() {
        val pickup = _selectedPickup.value
        val drop = _selectedDrop.value
        if (pickup == drop) {
            _actionMessage.value = "Choose two different Kolkata landmarks for pickup and drop."
            return
        }
        val vehicle = _selectedVehicle.value
        val weightTier = _parcelWeightTier.value
        val shopPriority = _shopPickupPriority.value
        val route = KolkataData.estimateRoute(pickup, drop)
        val fare = KolkataData.calculateFare(route, vehicle, weightTier, shopPriority)
        val eta = KolkataData.calculateEta(route, vehicle)
        val nearest = _nearbyDrivers.value.firstOrNull()?.driver
        val seed = (pickup.hashCode() * 31 + drop.hashCode() + vehicle.ordinal)
        val (captainName, plate) = if (nearest != null) {
            nearest.name to nearest.plate
        } else {
            KolkataData.assignCaptain(seed)
        }
        val paymentMethod = _selectedPaymentMethod.value
        val otp = (1000 + ((System.currentTimeMillis() % 9000).toInt())).toString()
        val combinedParcelNote = if (vehicle == VehicleType.PARCEL) {
            buildList {
                add(weightTier.label)
                if (shopPriority) add("Shop/Store Pickup Priority")
                if (_parcelNote.value.isNotBlank()) add(_parcelNote.value.trim())
            }.joinToString(" • ").take(160)
        } else ""

        viewModelScope.launch {
            _bookingInProgress.value = true
            val result = repository.bookRide(
                pickup = route.pickup,
                drop = route.drop,
                vehicleType = vehicle,
                fareInr = fare,
                distanceKm = route.distanceKm,
                etaMinutes = eta,
                routeShortcut = route.shortcutName,
                captainName = captainName,
                vehicleNumber = plate,
                otpCode = otp,
                parcelNote = combinedParcelNote,
                paymentMethod = paymentMethod
            )
            _bookingInProgress.value = false
            result.fold(
                onSuccess = { id ->
                    _latestBookedRideId.value = id
                    otpStore.issueOtp(id, otp)
                    viewModelScope.launch {
                        warehouseRepo.appendRouteTelemetry(id, route.pickup, route.drop)
                    }
                    _parcelNote.value = ""
                    _shopPickupPriority.value = false
                    _parcelWeightTier.value = ParcelWeightTier.UP_TO_5KG
                    _actionMessage.value = "${vehicle.displayName} booked (${paymentMethod.label})! 60s OTP: $otp"
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not book ride."
                }
            )
        }
    }

    fun updateRideStatus(rideId: String, status: RideStatus) {
        viewModelScope.launch {
            val result = repository.updateRideStatus(rideId, status)
            result.fold(
                onSuccess = {
                    if (status == RideStatus.COMPLETED || status == RideStatus.CANCELLED) {
                        if (_latestBookedRideId.value == rideId) _latestBookedRideId.value = null
                    }
                    _actionMessage.value = "Ride marked ${status.name.lowercase().replaceFirstChar { it.uppercase() }}."
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not update ride status."
                }
            )
        }
    }

    fun submitCaptainKyc(
        fullName: String,
        phone: String,
        email: String,
        panNumber: String,
        bankAccountHolder: String,
        bankAccountNumber: String,
        bankIfsc: String,
        drivingLicenseNumber: String,
        vehicleType: VehicleType,
        vehicleNumber: String,
        licenseDocName: String,
        licenseDocUri: String,
        licenseBackDocName: String,
        licenseBackDocUri: String,
        panDocName: String,
        panDocUri: String,
        bikePhotoName: String,
        bikePhotoUri: String,
        onSubmitted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _kycSubmitting.value = true
            _kycError.value = null
            val exists = (captainKycState.value as? UiState.Success)?.data != null
            val result = repository.submitCaptainKyc(
                fullName = fullName,
                phone = phone,
                email = email,
                panNumber = panNumber,
                bankAccountHolder = bankAccountHolder,
                bankAccountNumber = bankAccountNumber,
                bankIfsc = bankIfsc,
                drivingLicenseNumber = drivingLicenseNumber,
                vehicleType = vehicleType,
                vehicleNumber = vehicleNumber,
                licenseDocName = licenseDocName,
                licenseDocUri = licenseDocUri,
                licenseBackDocName = licenseBackDocName,
                licenseBackDocUri = licenseBackDocUri,
                panDocName = panDocName,
                panDocUri = panDocUri,
                bikePhotoName = bikePhotoName,
                bikePhotoUri = bikePhotoUri,
                existsAlready = exists
            )
            _kycSubmitting.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Captain KYC submitted for verification!"
                    onSubmitted()
                },
                onFailure = { err ->
                    _kycError.value = err.localizedMessage ?: "Please check all KYC fields."
                }
            )
        }
    }

    fun toggleCaptainOnline(online: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleCaptainOnline(online)
            result.fold(
                onSuccess = {
                    _actionMessage.value = if (online) "You're online for Kolkata dispatches." else "You're now offline."
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not update availability."
                }
            )
        }
    }

    fun askAiAdvisor(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _aiLoading.value) return
        viewModelScope.launch {
            _aiLoading.value = true
            _aiError.value = null
            repository.saveUserChatMessage(trimmed)
            try {
                val recommendation = aiAdvisor.askRouteAdvice(
                    question = trimmed,
                    currentPickup = _selectedPickup.value,
                    currentDrop = _selectedDrop.value
                )
                _latestAiRecommendation.value = recommendation
                repository.saveAiChatMessage(recommendation)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI advisor timed out", e)
                _aiError.value = "Route AI timed out. Please tap send to retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI advisor failed", e)
                _aiError.value = e.localizedMessage ?: "AI Route Advisor encountered an error."
            } finally {
                _aiLoading.value = false
            }
        }
    }

    companion object {
        fun factory(
            repository: KolkataRepository,
            aiAdvisor: AiRouteAdvisorService,
            initialRole: UserRole,
            metricsRegistry: StoreMetricsRegistry,
            otpStore: OtpTtlStore,
            spatialIndex: SpatialDriverIndex,
            searchIndex: PickupSearchIndex,
            warehouseRepo: LocalTelemetryWarehouseRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KolkataViewModel(
                    repository = repository,
                    aiAdvisor = aiAdvisor,
                    initialRole = initialRole,
                    metricsRegistry = metricsRegistry,
                    otpStore = otpStore,
                    spatialIndex = spatialIndex,
                    searchIndex = searchIndex,
                    warehouseRepo = warehouseRepo
                ) as T
            }
        }
    }
}
