package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GoogleSignInButton
import com.example.model.UserRole
import com.example.ui.components.KolkataAsyncDrawable
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal

@Composable
fun RiderLoginDisplay(
    phoneInput: String,
    authError: String?,
    onPhoneChange: (String) -> Unit,
    onOpenPhoneOtp: () -> Unit,
    onSwitchToCaptain: () -> Unit,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    RoleDedicatedLoginScaffold(
        role = UserRole.RIDER,
        badgeText = "RIDER PORTAL",
        badgeIcon = Icons.Rounded.DirectionsCar,
        heroImageRes = R.drawable.img_rider_card_3d,
        heroCd = "KolkataRide Rider portal illustration",
        headline = "Book Kolkata rides in seconds",
        subheadline = "Fast pickups with CNG, Prime, Auto, E-Rickshaw, Bike & Parcel plus AI route shortcuts.",
        accentColor = CabAmber,
        bgTopTint = Color(0xFF1F1605),
        highlights = listOf(
            LoginHighlight(Icons.Rounded.Route, "6 Ride Modes", "CNG, Prime, Auto, E-Rickshaw, Bike & Parcel"),
            LoginHighlight(Icons.Rounded.AutoAwesome, "AI Shortcut Advisor", "Smart fares, routes & traffic bypass tips"),
            LoginHighlight(Icons.Rounded.Shield, "OTP-Verified Trips", "Safe rides from Howrah to Salt Lake & New Town")
        ),
        phoneInput = phoneInput,
        phoneSupportText = "Pre-fills your Rider profile automatically before your first booking.",
        authError = authError,
        googleButtonLabel = "Continue as Rider with Google",
        otpButtonLabel = "Rider Login with Phone OTP",
        switchLabel = "Are you a driver? Switch to Captain Login",
        screenTestTag = "rider_login_display",
        onPhoneChange = onPhoneChange,
        onOpenPhoneOtp = onOpenPhoneOtp,
        onSwitchRole = onSwitchToCaptain,
        onBack = onBack,
        onAuthSuccess = onAuthSuccess,
        onAuthError = onAuthError
    )
}

@Composable
fun CaptainLoginDisplay(
    phoneInput: String,
    authError: String?,
    onPhoneChange: (String) -> Unit,
    onOpenPhoneOtp: () -> Unit,
    onSwitchToRider: () -> Unit,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    RoleDedicatedLoginScaffold(
        role = UserRole.CAPTAIN,
        badgeText = "CAPTAIN PARTNER PORTAL",
        badgeIcon = Icons.Rounded.VerifiedUser,
        heroImageRes = R.drawable.img_captain_card_3d,
        heroCd = "KolkataRide Captain partner illustration",
        headline = "Drive Kolkata & earn daily",
        subheadline = "Complete your 4-step digital KYC once and accept rides or parcel dispatches anytime.",
        accentColor = HooghlyTeal,
        bgTopTint = Color(0xFF041B18),
        highlights = listOf(
            LoginHighlight(Icons.Rounded.Badge, "4-Step Digital KYC", "License front/back, PAN card & vehicle photo"),
            LoginHighlight(Icons.Rounded.AccountBalance, "Direct Bank Payouts", "Verified PAN & IFSC account settlement"),
            LoginHighlight(Icons.Rounded.TwoWheeler, "All Vehicle Categories", "Bike, Auto, CNG, Prime, E-Rickshaw & Parcel")
        ),
        phoneInput = phoneInput,
        phoneSupportText = "Pre-fills Step 1 of your Captain KYC verification form.",
        authError = authError,
        googleButtonLabel = "Continue as Captain with Google",
        otpButtonLabel = "Captain Login with Phone OTP",
        switchLabel = "Need a ride instead? Switch to Rider Login",
        screenTestTag = "captain_login_display",
        onPhoneChange = onPhoneChange,
        onOpenPhoneOtp = onOpenPhoneOtp,
        onSwitchRole = onSwitchToRider,
        onBack = onBack,
        onAuthSuccess = onAuthSuccess,
        onAuthError = onAuthError
    )
}

private data class LoginHighlight(
    val icon: ImageVector,
    val title: String,
    val subtitle: String
)

@Composable
private fun RoleDedicatedLoginScaffold(
    role: UserRole,
    badgeText: String,
    badgeIcon: ImageVector,
    heroImageRes: Int,
    heroCd: String,
    headline: String,
    subheadline: String,
    accentColor: Color,
    bgTopTint: Color,
    highlights: List<LoginHighlight>,
    phoneInput: String,
    phoneSupportText: String,
    authError: String?,
    googleButtonLabel: String,
    otpButtonLabel: String,
    switchLabel: String,
    screenTestTag: String,
    onPhoneChange: (String) -> Unit,
    onOpenPhoneOtp: () -> Unit,
    onSwitchRole: () -> Unit,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        bgTopTint,
                        MaterialTheme.colorScheme.background,
                        Color(0xFF0E131B)
                    )
                )
            )
            .safeDrawingPadding()
            .testTag(screenTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Back to Portal Chooser + Role Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("${role.name.lowercase()}_login_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to role selection",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }

                // Spacer to keep pill visually balanced
                Spacer(modifier = Modifier.width(48.dp))
            }

            // Dedicated 3D Visual Hero Banner for Rider or Captain
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(1.5.dp, accentColor.copy(alpha = 0.5f), MaterialTheme.shapes.extraLarge)
            ) {
                KolkataAsyncDrawable(
                    resId = heroImageRes,
                    contentDescription = heroCd,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0x550E131B),
                                    Color(0xEB0E131B)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subheadline,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5DCE6)
                    )
                }
            }

            // Role-specific feature highlights
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    highlights.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Dedicated Sign-In Action Card
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { raw ->
                            onPhoneChange(raw.filter { it.isDigit() }.take(10))
                        },
                        label = { Text("${role.label} Mobile Number (optional)") },
                        placeholder = { Text("98300 12345") },
                        prefix = {
                            Text(
                                text = "+91 ",
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = accentColor
                            )
                        },
                        supportingText = { Text(phoneSupportText) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${role.name.lowercase()}_phone_input")
                    )

                    GoogleSignInButton(
                        label = googleButtonLabel,
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = onAuthError
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "  OR  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    OutlinedButton(
                        onClick = onOpenPhoneOtp,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("${role.name.lowercase()}_open_otp_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = otpButtonLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }

                    if (authError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = authError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // Switch directly between Rider & Captain login displays
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = onSwitchRole,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${role.name.lowercase()}_switch_role_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = if (role == UserRole.RIDER) HooghlyTeal else CabAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = switchLabel,
                        color = if (role == UserRole.RIDER) HooghlyTeal else CabAmber
                    )
                }
            }
        }
    }
}
