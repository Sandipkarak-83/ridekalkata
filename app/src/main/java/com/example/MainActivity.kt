package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.AiRouteAdvisorService
import com.example.data.KolkataRepository
import com.example.data.local.LocalTelemetryWarehouseRepository
import com.example.data.local.PolyglotLocalDatabase
import com.example.data.stores.OtpTtlStore
import com.example.data.stores.PickupSearchIndex
import com.example.data.stores.SpatialDriverIndex
import com.example.data.stores.StoreMetricsRegistry
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.screens.AiAdvisorScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthPortalScreen
import com.example.ui.screens.CaptainPortalScreen
import com.example.ui.screens.RiderHomeScreen
import com.example.ui.screens.TripsAndProfileScreen
import com.example.ui.theme.KolkataRideTheme
import com.example.viewmodel.KolkataViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    RIDE("ride", "Ride", Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar),
    AI("ai", "AI Guide", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    CAPTAIN("captain", "Captain", Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    TRIPS("trips", "Trips", Icons.Rounded.History, Icons.Outlined.History)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge full-bleed layout.
        enableEdgeToEdge()

        setContent {
            KolkataRideTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KolkataRideRoot()
                }
            }
        }
    }
}

@Composable
private fun KolkataRideRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var chosenEntryRole by remember { mutableStateOf(UserRole.RIDER) }
    var enteredPhone by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        AuthPortalScreen(
            selectedRole = chosenEntryRole,
            initialPhone = enteredPhone,
            onPhoneChanged = { enteredPhone = it },
            onRoleSelected = { chosenEntryRole = it },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser?.displayName.orEmpty().ifBlank { "Kolkata Rider" }
        val email = currentUser?.email.orEmpty()
        val phone = currentUser?.phoneNumber.orEmpty().ifBlank { enteredPhone }
        key(uid) {
            AuthenticatedKolkataApp(
                uid = uid,
                displayName = displayName,
                email = email,
                phone = phone,
                initialRole = chosenEntryRole
            )
        }
    }
}

@Composable
private fun AuthenticatedKolkataApp(
    uid: String,
    displayName: String,
    email: String,
    phone: String,
    initialRole: UserRole
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val metricsRegistry = remember { StoreMetricsRegistry() }
    val otpStore = remember(metricsRegistry) { OtpTtlStore(metricsRegistry) }
    val spatialIndex = remember(metricsRegistry) { SpatialDriverIndex(metricsRegistry) }
    val searchIndex = remember(metricsRegistry) { PickupSearchIndex(metricsRegistry) }
    val localDb = remember(context) { PolyglotLocalDatabase.getInstance(context.applicationContext) }
    val warehouseRepo = remember(localDb, metricsRegistry) {
        LocalTelemetryWarehouseRepository(localDb, metricsRegistry)
    }
    val repository = remember(context, metricsRegistry) {
        KolkataRepository(context.applicationContext, metricsRegistry)
    }
    val aiAdvisor = remember { AiRouteAdvisorService() }
    val vm: KolkataViewModel = viewModel(
        key = uid,
        factory = KolkataViewModel.factory(
            repository = repository,
            aiAdvisor = aiAdvisor,
            initialRole = initialRole,
            metricsRegistry = metricsRegistry,
            otpStore = otpStore,
            spatialIndex = spatialIndex,
            searchIndex = searchIndex,
            warehouseRepo = warehouseRepo
        )
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val kycState by vm.captainKycState.collectAsStateWithLifecycle()
    val ridesState by vm.ridesState.collectAsStateWithLifecycle()
    val paymentsState by vm.paymentsState.collectAsStateWithLifecycle()
    val chatsState by vm.aiChatsState.collectAsStateWithLifecycle()
    val pickup by vm.selectedPickup.collectAsStateWithLifecycle()
    val drop by vm.selectedDrop.collectAsStateWithLifecycle()
    val selectedVehicle by vm.selectedVehicle.collectAsStateWithLifecycle()
    val selectedPaymentMethod by vm.selectedPaymentMethod.collectAsStateWithLifecycle()
    val nearbyDrivers by vm.nearbyDrivers.collectAsStateWithLifecycle()
    val activeOtpEntries by vm.activeOtpEntries.collectAsStateWithLifecycle()
    val storeMetrics by vm.storeMetrics.collectAsStateWithLifecycle()
    val telemetryCount by vm.telemetryCount.collectAsStateWithLifecycle()
    val recentTelemetry by vm.recentTelemetry.collectAsStateWithLifecycle()
    val warehouseReport by vm.warehouseReport.collectAsStateWithLifecycle()
    val parcelNote by vm.parcelNote.collectAsStateWithLifecycle()
    val parcelWeightTier by vm.parcelWeightTier.collectAsStateWithLifecycle()
    val shopPickupPriority by vm.shopPickupPriority.collectAsStateWithLifecycle()
    val activeRole by vm.activeRole.collectAsStateWithLifecycle()
    val aiLoading by vm.aiLoading.collectAsStateWithLifecycle()
    val aiError by vm.aiError.collectAsStateWithLifecycle()
    val latestRec by vm.latestAiRecommendation.collectAsStateWithLifecycle()
    val bookingInProgress by vm.bookingInProgress.collectAsStateWithLifecycle()
    val kycSubmitting by vm.kycSubmitting.collectAsStateWithLifecycle()
    val kycError by vm.kycError.collectAsStateWithLifecycle()
    val actionMessage by vm.actionMessage.collectAsStateWithLifecycle()

    var activeTab by remember(initialRole) {
        mutableStateOf(if (initialRole == UserRole.CAPTAIN) AppTab.CAPTAIN else AppTab.RIDE)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearActionMessage()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val kyc = (kycState as? UiState.Success)?.data
    val activeRide = (ridesState as? UiState.Success)?.data?.firstOrNull {
        it.status == "BOOKED" || it.status == "ARRIVING"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        AppTab.RIDE -> RiderHomeScreen(
                            profile = profile,
                            fallbackName = displayName,
                            fallbackEmail = email,
                            fallbackPhone = profile?.phone?.ifBlank { phone } ?: phone,
                            pickup = pickup,
                            drop = drop,
                            selectedVehicle = selectedVehicle,
                            parcelNote = parcelNote,
                            parcelWeightTier = parcelWeightTier,
                            shopPickupPriority = shopPickupPriority,
                            paymentMethod = selectedPaymentMethod,
                            nearbyDrivers = nearbyDrivers,
                            activeOtpEntry = activeRide?.let { activeOtpEntries[it.id] },
                            searchIndex = vm.searchIndex,
                            bookingInProgress = bookingInProgress,
                            activeRide = activeRide,
                            onPickupChange = vm::selectPickup,
                            onDropChange = vm::selectDrop,
                            onSwapLocations = vm::swapLocations,
                            onSelectVehicle = vm::selectVehicle,
                            onParcelNoteChange = vm::updateParcelNote,
                            onParcelWeightChange = vm::updateParcelWeightTier,
                            onShopPriorityChange = vm::updateShopPickupPriority,
                            onPaymentMethodChange = vm::selectPaymentMethod,
                            onRegenerateOtp = vm::regenerateRideOtp,
                            onRegisterRider = { name, phone, mail, area, done ->
                                vm.registerProfile(UserRole.RIDER, name, phone, mail, area, done)
                            },
                            onBookRide = vm::bookCurrentRide,
                            onUpdateRideStatus = vm::updateRideStatus,
                            onOpenAiGuide = { activeTab = AppTab.AI }
                        )

                        AppTab.AI -> AiAdvisorScreen(
                            chatsState = chatsState,
                            latestRecommendation = latestRec,
                            aiLoading = aiLoading,
                            aiError = aiError,
                            onAskQuestion = vm::askAiAdvisor,
                            onApplyRecommendation = { rec ->
                                vm.applyAiRecommendationToRide(rec)
                                activeTab = AppTab.RIDE
                            },
                            onQuickApplyVehicleRoute = { vehicle, _, _, _, _, _ ->
                                vm.selectVehicle(vehicle)
                                activeTab = AppTab.RIDE
                            }
                        )

                        AppTab.CAPTAIN -> CaptainPortalScreen(
                            existingKyc = kyc,
                            fallbackName = profile?.fullName ?: displayName,
                            fallbackEmail = profile?.email ?: email,
                            fallbackPhone = profile?.phone?.ifBlank { phone } ?: phone,
                            submitting = kycSubmitting,
                            errorMessage = kycError,
                            onClearError = vm::clearKycError,
                            onSubmitKyc = { name, phone, mail, pan, holder, acc, ifsc, dl, vType, plate, dlFName, dlFUri, dlBName, dlBUri, panName, panUri, bikeName, bikeUri, done ->
                                vm.submitCaptainKyc(
                                    fullName = name,
                                    phone = phone,
                                    email = mail,
                                    panNumber = pan,
                                    bankAccountHolder = holder,
                                    bankAccountNumber = acc,
                                    bankIfsc = ifsc,
                                    drivingLicenseNumber = dl,
                                    vehicleType = vType,
                                    vehicleNumber = plate,
                                    licenseDocName = dlFName,
                                    licenseDocUri = dlFUri,
                                    licenseBackDocName = dlBName,
                                    licenseBackDocUri = dlBUri,
                                    panDocName = panName,
                                    panDocUri = panUri,
                                    bikePhotoName = bikeName,
                                    bikePhotoUri = bikeUri,
                                    onSubmitted = done
                                )
                            },
                            onToggleOnline = vm::toggleCaptainOnline
                        )

                        AppTab.ANALYTICS -> AnalyticsScreen(
                            report = warehouseReport,
                            storeMetrics = storeMetrics,
                            telemetryCount = telemetryCount,
                            recentTelemetry = recentTelemetry,
                            paymentsState = paymentsState,
                            onRefreshWarehouse = vm::refreshWarehouseSnapshot
                        )

                        AppTab.TRIPS -> TripsAndProfileScreen(
                            profile = profile,
                            userEmail = email,
                            activeRole = activeRole,
                            ridesState = ridesState,
                            onSwitchRole = { role ->
                                vm.switchRole(role, displayName, email)
                                activeTab = if (role == UserRole.CAPTAIN) AppTab.CAPTAIN else AppTab.RIDE
                            },
                            onSignOut = {
                                signOut(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
