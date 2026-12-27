package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.model.CaptainKyc
import com.example.model.KolkataData
import com.example.model.VehicleType
import com.example.ui.components.Vehicle3DIcon
import com.example.ui.components.vehicleAccentColor
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal
import java.io.File

enum class KycDocSlot(val label: String, val helper: String, val filePrefix: String) {
    LICENSE_FRONT("Driving License (Front)", "Photo, name & DL number visible", "dl_front"),
    LICENSE_BACK("Driving License (Back)", "Address & validity date visible", "dl_back"),
    PAN_CARD("PAN Card", "Clear shot of 10-char PAN & name", "pan_card"),
    VEHICLE_PHOTO("Bike / Vehicle Photo", "Front or side angle showing plate", "vehicle_photo")
}

fun createKycCaptureUri(context: Context, prefix: String): Pair<Uri, String> {
    val dir = File(context.cacheDir, "kyc_captures").apply { mkdirs() }
    val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
    val file = File(dir, fileName)
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    return uri to fileName
}

fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun KycWizardStepper(
    currentStep: Int,
    maxReachedStep: Int,
    stepTitles: List<String>,
    onStepClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = (currentStep + 1f) / stepTitles.size.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "kycProgress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Step ${currentStep + 1} of ${stepTitles.size} • ${stepTitles[currentStep]}",
                style = MaterialTheme.typography.titleSmall,
                color = CabAmber
            )
            Text(
                text = "${((currentStep + 1) * 100) / stepTitles.size}%",
                style = MaterialTheme.typography.labelMedium,
                color = HooghlyTeal
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            color = CabAmber,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            stepTitles.forEachIndexed { index, title ->
                val isCompleted = index < currentStep
                val isActive = index == currentStep
                val isClickable = index <= maxReachedStep

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = isClickable) { onStepClick(index) }
                        .padding(vertical = 6.dp)
                        .testTag("kyc_step_pill_$index")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCompleted -> HooghlyTeal
                                    isActive -> CabAmber
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Completed",
                                tint = Color(0xFF002119),
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) Color(0xFF1A1400) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isActive -> CabAmber
                            isCompleted -> HooghlyTeal
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun KycCaptureSlotCard(
    slot: KycDocSlot,
    fileName: String,
    imageUri: String,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val attached = fileName.isNotBlank()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (attached) HooghlyTeal.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (attached) 1.4.dp else 1.dp,
            color = if (attached) HooghlyTeal else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("kyc_slot_${slot.filePrefix}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (imageUri.isNotBlank()) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = slot.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (attached) Icons.Rounded.CheckCircle else Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = if (attached) HooghlyTeal else CabAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = slot.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (attached) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Attached",
                                tint = HooghlyTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = if (attached) "Ready: $fileName" else slot.helper,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (attached) HooghlyTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCameraClick,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, CabAmber.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CabAmber),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("kyc_camera_${slot.filePrefix}")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attached) "Retake" else "Camera")
                }

                OutlinedButton(
                    onClick = onGalleryClick,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("kyc_gallery_${slot.filePrefix}")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attached) "Replace" else "Gallery")
                }
            }
        }
    }
}

@Composable
fun KycReviewSummaryCard(
    fullName: String,
    phone: String,
    email: String,
    panNumber: String,
    bankAccount: String,
    bankIfsc: String,
    vehicleType: VehicleType,
    vehicleNumber: String,
    dlNumber: String,
    photosReadyCount: Int,
    modifier: Modifier = Modifier
) {
    val maskedPan = if (panNumber.length >= 4) "•••••${panNumber.takeLast(4)}" else panNumber
    val maskedAcc = if (bankAccount.length >= 4) "••••${bankAccount.takeLast(4)}" else bankAccount

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = HooghlyTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Review Summary", style = MaterialTheme.typography.titleSmall)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (photosReadyCount == 4) HooghlyTeal.copy(alpha = 0.2f) else CabAmber.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "$photosReadyCount/4 PHOTOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (photosReadyCount == 4) HooghlyTeal else CabAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            KycDetailRow("Captain", fullName)
            KycDetailRow("Contact", "$phone • $email")
            KycDetailRow("PAN / Bank", "$maskedPan • $maskedAcc ($bankIfsc)")
            KycDetailRow("Vehicle", "${vehicleType.displayName} • $vehicleNumber")
            KycDetailRow("License No.", dlNumber)
        }
    }
}

@Composable
fun CaptainDashboardView(
    kyc: CaptainKyc,
    onToggleOnline: (Boolean) -> Unit,
    onEditKyc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicle = VehicleType.fromRaw(kyc.vehicleType)
    val accent = vehicleAccentColor(vehicle)
    val maskedPan = if (kyc.panNumber.length == 10) "•••••${kyc.panNumber.takeLast(4)}" else kyc.panNumber
    val maskedAcc = if (kyc.bankAccountNumber.length >= 4) "••••${kyc.bankAccountNumber.takeLast(4)}" else kyc.bankAccountNumber
    val requests = remember { KolkataData.sampleDispatchRequests() }

    val docThumbs = listOf(
        Triple("DL Front", kyc.licenseDocName, kyc.licenseDocUri),
        Triple("DL Back", kyc.licenseBackDocName, kyc.licenseBackDocUri),
        Triple("PAN Card", kyc.panDocName, kyc.panDocUri),
        Triple(vehicle.displayName, kyc.bikePhotoName, kyc.bikePhotoUri)
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.5.dp, if (kyc.onlineAvailable) HooghlyTeal else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Vehicle3DIcon(type = vehicle, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = kyc.fullName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${vehicle.displayName} • ${kyc.vehicleNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                        }
                        Switch(
                            checked = kyc.onlineAvailable,
                            onCheckedChange = onToggleOnline,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = HooghlyTeal,
                                checkedThumbColor = Color(0xFF002119)
                            ),
                            modifier = Modifier.testTag("captain_online_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = HooghlyTeal.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HooghlyTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "KYC ${kyc.kycStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HooghlyTeal
                                )
                            }
                        }
                        Text(
                            text = if (kyc.onlineAvailable) "ONLINE • ACCEPTING RIDES" else "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (kyc.onlineAvailable) HooghlyTeal else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Details + 2x2 Thumbnail Gallery
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Submitted KYC Documents (4)", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = onEditKyc,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("edit_kyc_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }

                    KycDetailRow("Phone", kyc.phone)
                    KycDetailRow("Email", kyc.email)
                    KycDetailRow("PAN Card", maskedPan)
                    KycDetailRow("Bank Account", "$maskedAcc (${kyc.bankIfsc})")
                    KycDetailRow("Driving License", kyc.drivingLicenseNumber)

                    // 2x2 Document Grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        docThumbs.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (title, name, uri) ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column {
                                            if (uri.isNotBlank()) {
                                                AsyncImage(
                                                    model = uri,
                                                    contentDescription = title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(4f / 3f)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(4f / 3f)
                                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HooghlyTeal)
                                                }
                                            }
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    text = name.ifBlank { "Attached" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = HooghlyTeal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (kyc.onlineAvailable) "Live Kolkata Dispatch Feed (Sample)" else "Go Online to Preview Kolkata Dispatches",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (kyc.onlineAvailable) {
            items(requests, key = { it.id }) { req ->
                val reqType = VehicleType.fromRaw(req.vehicleType)
                val reqAccent = vehicleAccentColor(reqType)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, reqAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Vehicle3DIcon(type = reqType, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("${req.pickup} → ${req.drop}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${reqType.displayName} • ${req.distanceKm} km • ${req.etaMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text("₹${req.fareInr}", style = MaterialTheme.typography.titleLarge, color = reqAccent)
                    }
                }
            }
        }
    }
}

@Composable
fun KycDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
