package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CaptainKyc
import com.example.model.VehicleType
import com.example.ui.components.Vehicle3DIcon
import com.example.ui.components.vehicleAccentColor
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal

private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
private val BANK_ACC_REGEX = Regex("^[0-9]{9,18}$")
private val STEP_TITLES = listOf("Contact", "PAN & Bank", "Vehicle", "Photos")

@Composable
fun CaptainPortalScreen(
    existingKyc: CaptainKyc?,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhone: String = "",
    submitting: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmitKyc: (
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
        onSubmitted: () -> Unit
    ) -> Unit,
    onToggleOnline: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by remember(existingKyc == null) { mutableStateOf(existingKyc == null) }

    if (existingKyc != null && !editing) {
        CaptainDashboardView(
            kyc = existingKyc,
            onToggleOnline = onToggleOnline,
            onEditKyc = { editing = true },
            modifier = modifier
        )
    } else {
        CaptainKycWizardView(
            existing = existingKyc,
            fallbackName = fallbackName,
            fallbackEmail = fallbackEmail,
            fallbackPhone = fallbackPhone,
            submitting = submitting,
            serverError = errorMessage,
            onClearServerError = onClearError,
            onSubmit = { name, phone, email, pan, holder, acc, ifsc, dl, type, plate, dlFName, dlFUri, dlBName, dlBUri, panName, panUri, bikeName, bikeUri ->
                onSubmitKyc(
                    name, phone, email, pan, holder, acc, ifsc, dl, type, plate,
                    dlFName, dlFUri, dlBName, dlBUri, panName, panUri, bikeName, bikeUri
                ) {
                    editing = false
                }
            },
            onCancelEdit = if (existingKyc != null) { { editing = false } } else null,
            modifier = modifier
        )
    }
}

@Composable
private fun CaptainKycWizardView(
    existing: CaptainKyc?,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhone: String = "",
    submitting: Boolean,
    serverError: String?,
    onClearServerError: () -> Unit,
    onSubmit: (
        String, String, String, String, String, String, String,
        String, VehicleType, String,
        String, String, String, String, String, String, String, String
    ) -> Unit,
    onCancelEdit: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var maxReachedStep by rememberSaveable { mutableIntStateOf(if (existing != null) 3 else 0) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Draft form state persisted across rotation and step switching
    var fullName by rememberSaveable(existing) { mutableStateOf(existing?.fullName ?: fallbackName) }
    var phone by rememberSaveable(existing) {
        mutableStateOf(existing?.phone?.ifBlank { fallbackPhone } ?: fallbackPhone)
    }
    var email by rememberSaveable(existing) { mutableStateOf(existing?.email ?: fallbackEmail) }
    var panNumber by rememberSaveable(existing) { mutableStateOf(existing?.panNumber ?: "") }
    var bankHolder by rememberSaveable(existing) { mutableStateOf(existing?.bankAccountHolder ?: fallbackName) }
    var bankAccount by rememberSaveable(existing) { mutableStateOf(existing?.bankAccountNumber ?: "") }
    var bankIfsc by rememberSaveable(existing) { mutableStateOf(existing?.bankIfsc ?: "") }
    var dlNumber by rememberSaveable(existing) { mutableStateOf(existing?.drivingLicenseNumber ?: "") }
    var vehicleTypeName by rememberSaveable(existing) { mutableStateOf(existing?.vehicleType ?: VehicleType.BIKE.name) }
    var vehicleNumber by rememberSaveable(existing) { mutableStateOf(existing?.vehicleNumber ?: "") }

    // 4 required document & vehicle images
    var dlFrontName by rememberSaveable(existing) { mutableStateOf(existing?.licenseDocName ?: "") }
    var dlFrontUri by rememberSaveable(existing) { mutableStateOf(existing?.licenseDocUri ?: "") }
    var dlBackName by rememberSaveable(existing) { mutableStateOf(existing?.licenseBackDocName ?: "") }
    var dlBackUri by rememberSaveable(existing) { mutableStateOf(existing?.licenseBackDocUri ?: "") }
    var panDocName by rememberSaveable(existing) { mutableStateOf(existing?.panDocName ?: "") }
    var panDocUri by rememberSaveable(existing) { mutableStateOf(existing?.panDocUri ?: "") }
    var bikePhotoName by rememberSaveable(existing) { mutableStateOf(existing?.bikePhotoName ?: "") }
    var bikePhotoUri by rememberSaveable(existing) { mutableStateOf(existing?.bikePhotoUri ?: "") }

    // Pending capture metadata for camera & gallery callbacks
    var activeSlot by remember { mutableStateOf<KycDocSlot?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFileName by remember { mutableStateOf("") }

    val vehicleType = VehicleType.fromRaw(vehicleTypeName)

    fun assignDocument(slot: KycDocSlot, name: String, uri: String) {
        when (slot) {
            KycDocSlot.LICENSE_FRONT -> {
                dlFrontName = name
                dlFrontUri = uri
            }
            KycDocSlot.LICENSE_BACK -> {
                dlBackName = name
                dlBackUri = uri
            }
            KycDocSlot.PAN_CARD -> {
                panDocName = name
                panDocUri = uri
            }
            KycDocSlot.VEHICLE_PHOTO -> {
                bikePhotoName = name
                bikePhotoUri = uri
            }
        }
        localError = null
        onClearServerError()
    }

    // Full-resolution live Camera capture via FileProvider
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val slot = activeSlot
        val uri = pendingCaptureUri
        if (success && slot != null && uri != null) {
            assignDocument(slot, pendingCaptureFileName, uri.toString())
        }
    }

    // Runtime CAMERA permission launcher with graceful fallback notice
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val slot = activeSlot
        if (granted && slot != null) {
            val (uri, name) = createKycCaptureUri(context, slot.filePrefix)
            pendingCaptureUri = uri
            pendingCaptureFileName = name
            takePictureLauncher.launch(uri)
        } else if (!granted) {
            localError = "Camera permission denied. Tap Gallery to attach the photo instead."
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activeSlot
        if (uri != null && slot != null) {
            val name = queryDisplayName(context, uri) ?: "${slot.filePrefix}.jpg"
            assignDocument(slot, name, uri.toString())
        }
    }

    fun launchCameraFor(slot: KycDocSlot) {
        activeSlot = slot
        localError = null
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            val (uri, name) = createKycCaptureUri(context, slot.filePrefix)
            pendingCaptureUri = uri
            pendingCaptureFileName = name
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGalleryFor(slot: KycDocSlot) {
        activeSlot = slot
        localError = null
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun validateStep(step: Int): String? = when (step) {
        0 -> when {
            fullName.trim().length < 2 -> "Enter your full legal name as on your driving license."
            phone.trim().length !in 8..20 -> "Enter a valid mobile number (8–20 digits)."
            !email.contains("@") || email.trim().length < 5 -> "Enter a valid email address."
            else -> null
        }
        1 -> when {
            !PAN_REGEX.matches(panNumber.trim().uppercase()) -> "PAN format must be 5 letters, 4 digits, 1 letter (e.g. ABCDE1234F)."
            bankHolder.trim().length < 2 -> "Enter the bank account holder name."
            !BANK_ACC_REGEX.matches(bankAccount.filter { it.isDigit() }) -> "Bank account number must be 9 to 18 digits."
            !IFSC_REGEX.matches(bankIfsc.trim().uppercase()) -> "IFSC must match e.g. SBIN0001234."
            else -> null
        }
        2 -> when {
            vehicleNumber.trim().length < 6 -> "Enter your vehicle/bike registration plate (e.g. WB 04 J 8291)."
            dlNumber.trim().length < 8 -> "Enter a valid driving license number (at least 8 characters)."
            else -> null
        }
        3 -> when {
            dlFrontName.isBlank() -> "Capture or select the front of your driving license."
            dlBackName.isBlank() -> "Capture or select the back of your driving license."
            panDocName.isBlank() -> "Capture or select your PAN card photo."
            bikePhotoName.isBlank() -> "Capture or select a clear photo of your ${vehicleType.displayName}."
            else -> null
        }
        else -> null
    }

    val photosReadyCount = listOf(dlFrontName, dlBackName, panDocName, bikePhotoName).count { it.isNotBlank() }
    val displayError = localError ?: serverError

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header banner
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, HooghlyTeal.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = HooghlyTeal,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Captain KYC Verification",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Complete 4 quick steps to unlock KolkataRide Captain dispatches.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Animated 4-step progress bar & clickable pills
            KycWizardStepper(
                currentStep = currentStep,
                maxReachedStep = maxReachedStep,
                stepTitles = STEP_TITLES,
                onStepClick = { target ->
                    localError = null
                    currentStep = target
                }
            )

            // Animated Step Body
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    val direction = if (targetState >= initialState) 1 else -1
                    (slideInHorizontally { it * direction / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it * direction / 3 } + fadeOut())
                },
                label = "kycStepContent"
            ) { step ->
                when (step) {
                    0 -> StepCard(title = "Contact Identity", icon = Icons.Rounded.Badge) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; localError = null; onClearServerError() },
                            label = { Text("Full Name (as on License)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_name_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(14)
                                localError = null
                                onClearServerError()
                            },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("9830012345") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_phone_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null; onClearServerError() },
                            label = { Text("Email ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_email_input")
                        )
                    }

                    1 -> StepCard(title = "PAN & Banking Details", icon = Icons.Rounded.AccountBalance) {
                        val panValid = PAN_REGEX.matches(panNumber.trim().uppercase())
                        val ifscValid = IFSC_REGEX.matches(bankIfsc.trim().uppercase())

                        OutlinedTextField(
                            value = panNumber,
                            onValueChange = { panNumber = it.uppercase().take(10); localError = null; onClearServerError() },
                            label = { Text("PAN Card Number") },
                            placeholder = { Text("ABCDE1234F") },
                            supportingText = {
                                Text(
                                    text = if (panValid) "Valid PAN format" else "Format: 5 letters, 4 digits, 1 letter",
                                    color = if (panValid) HooghlyTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = if (panValid) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = "Valid", tint = HooghlyTeal) }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_pan_input")
                        )
                        OutlinedTextField(
                            value = bankHolder,
                            onValueChange = { bankHolder = it; localError = null; onClearServerError() },
                            label = { Text("Bank Account Holder Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_bank_holder_input")
                        )
                        OutlinedTextField(
                            value = bankAccount,
                            onValueChange = {
                                bankAccount = it.filter { ch -> ch.isDigit() }.take(18)
                                localError = null
                                onClearServerError()
                            },
                            label = { Text("Bank Account Number") },
                            placeholder = { Text("9 to 18 digits") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_bank_account_input")
                        )
                        OutlinedTextField(
                            value = bankIfsc,
                            onValueChange = { bankIfsc = it.uppercase().take(11); localError = null; onClearServerError() },
                            label = { Text("IFSC Code") },
                            placeholder = { Text("SBIN0001234") },
                            supportingText = {
                                Text(
                                    text = if (ifscValid) "Valid IFSC code" else "e.g. SBIN0001234 or HDFC0000123",
                                    color = if (ifscValid) HooghlyTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = if (ifscValid) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = "Valid", tint = HooghlyTeal) }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_ifsc_input")
                        )
                    }

                    2 -> StepCard(title = "Vehicle & Driving License", icon = Icons.Rounded.TwoWheeler) {
                        Text(
                            text = "Select Vehicle Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(VehicleType.entries) { type ->
                                val selected = type == vehicleType
                                val accent = vehicleAccentColor(type)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            vehicleTypeName = type.name
                                            localError = null
                                        }
                                        .testTag("kyc_vehicle_${type.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Vehicle3DIcon(type = type, size = 28.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = type.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = vehicleNumber,
                            onValueChange = { vehicleNumber = it.uppercase().take(18); localError = null; onClearServerError() },
                            label = { Text("${vehicleType.displayName} Number Plate") },
                            placeholder = { Text("WB 04 J 8291") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_plate_input")
                        )
                        OutlinedTextField(
                            value = dlNumber,
                            onValueChange = { dlNumber = it.uppercase().take(24); localError = null; onClearServerError() },
                            label = { Text("Driving License Number") },
                            placeholder = { Text("WB0420220012345") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("kyc_dl_input")
                        )
                    }

                    else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = CabAmber, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Capture or Select 4 Required Photos",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        KycCaptureSlotCard(
                            slot = KycDocSlot.LICENSE_FRONT,
                            fileName = dlFrontName,
                            imageUri = dlFrontUri,
                            onCameraClick = { launchCameraFor(KycDocSlot.LICENSE_FRONT) },
                            onGalleryClick = { launchGalleryFor(KycDocSlot.LICENSE_FRONT) }
                        )
                        KycCaptureSlotCard(
                            slot = KycDocSlot.LICENSE_BACK,
                            fileName = dlBackName,
                            imageUri = dlBackUri,
                            onCameraClick = { launchCameraFor(KycDocSlot.LICENSE_BACK) },
                            onGalleryClick = { launchGalleryFor(KycDocSlot.LICENSE_BACK) }
                        )
                        KycCaptureSlotCard(
                            slot = KycDocSlot.PAN_CARD,
                            fileName = panDocName,
                            imageUri = panDocUri,
                            onCameraClick = { launchCameraFor(KycDocSlot.PAN_CARD) },
                            onGalleryClick = { launchGalleryFor(KycDocSlot.PAN_CARD) }
                        )
                        KycCaptureSlotCard(
                            slot = KycDocSlot.VEHICLE_PHOTO,
                            fileName = bikePhotoName,
                            imageUri = bikePhotoUri,
                            onCameraClick = { launchCameraFor(KycDocSlot.VEHICLE_PHOTO) },
                            onGalleryClick = { launchGalleryFor(KycDocSlot.VEHICLE_PHOTO) }
                        )

                        KycReviewSummaryCard(
                            fullName = fullName,
                            phone = phone,
                            email = email,
                            panNumber = panNumber,
                            bankAccount = bankAccount,
                            bankIfsc = bankIfsc,
                            vehicleType = vehicleType,
                            vehicleNumber = vehicleNumber,
                            dlNumber = dlNumber,
                            photosReadyCount = photosReadyCount
                        )

                        Text(
                            text = "Only document filenames and verification metadata sync to Firestore; your captured photos stay private on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (displayError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = displayError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Navigation Footer: Back / Next or Submit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = {
                            localError = null
                            currentStep -= 1
                        },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(0.42f)
                            .height(54.dp)
                            .testTag("kyc_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back")
                    }
                } else if (onCancelEdit != null) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(0.42f)
                            .height(54.dp)
                    ) {
                        Text("Cancel")
                    }
                }

                if (currentStep < STEP_TITLES.lastIndex) {
                    Button(
                        onClick = {
                            val err = validateStep(currentStep)
                            if (err != null) {
                                localError = err
                            } else {
                                localError = null
                                currentStep += 1
                                if (currentStep > maxReachedStep) maxReachedStep = currentStep
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CabAmber,
                            contentColor = Color(0xFF1A1400)
                        ),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("kyc_next_button")
                    ) {
                        Text("Continue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            val err = validateStep(0) ?: validateStep(1) ?: validateStep(2) ?: validateStep(3)
                            if (err != null) {
                                localError = err
                            } else {
                                localError = null
                                onSubmit(
                                    fullName, phone, email, panNumber,
                                    bankHolder, bankAccount, bankIfsc,
                                    dlNumber, vehicleType, vehicleNumber,
                                    dlFrontName, dlFrontUri,
                                    dlBackName, dlBackUri,
                                    panDocName, panDocUri,
                                    bikePhotoName, bikePhotoUri
                                )
                            }
                        },
                        enabled = !submitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HooghlyTeal,
                            contentColor = Color(0xFF002119)
                        ),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("submit_kyc_button")
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color(0xFF002119),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Submitting...")
                        } else {
                            Text(
                                text = if (existing != null) "Update KYC" else "Submit KYC Verification",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun StepCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = CabAmber, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            content()
        }
    }
}
