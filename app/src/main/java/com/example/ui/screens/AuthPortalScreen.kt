package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.attemptAutoSignIn
import com.example.model.UserRole
import com.example.ui.components.KolkataAsyncDrawable
import com.example.ui.components.Tilt3DCard
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal

private enum class AuthScreenStep {
    PORTAL_CHOOSER,
    RIDER_LOGIN,
    CAPTAIN_LOGIN,
    PHONE_OTP
}

@Composable
fun AuthPortalScreen(
    selectedRole: UserRole,
    initialPhone: String = "",
    onPhoneChanged: (String) -> Unit = {},
    onRoleSelected: (UserRole) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var phoneInput by remember { mutableStateOf(initialPhone) }
    var authError by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf(false) }
    var screenStep by remember { mutableStateOf(AuthScreenStep.PORTAL_CHOOSER) }

    LaunchedEffect(Unit) {
        revealed = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    when (screenStep) {
        AuthScreenStep.RIDER_LOGIN -> {
            RiderLoginDisplay(
                phoneInput = phoneInput,
                authError = authError,
                onPhoneChange = {
                    phoneInput = it
                    onPhoneChanged(it)
                },
                onOpenPhoneOtp = {
                    onRoleSelected(UserRole.RIDER)
                    authError = null
                    screenStep = AuthScreenStep.PHONE_OTP
                },
                onSwitchToCaptain = {
                    onRoleSelected(UserRole.CAPTAIN)
                    authError = null
                    screenStep = AuthScreenStep.CAPTAIN_LOGIN
                },
                onBack = {
                    authError = null
                    screenStep = AuthScreenStep.PORTAL_CHOOSER
                },
                onAuthSuccess = {
                    authError = null
                    onAuthSuccess()
                },
                onAuthError = { authError = it }
            )
            return
        }

        AuthScreenStep.CAPTAIN_LOGIN -> {
            CaptainLoginDisplay(
                phoneInput = phoneInput,
                authError = authError,
                onPhoneChange = {
                    phoneInput = it
                    onPhoneChanged(it)
                },
                onOpenPhoneOtp = {
                    onRoleSelected(UserRole.CAPTAIN)
                    authError = null
                    screenStep = AuthScreenStep.PHONE_OTP
                },
                onSwitchToRider = {
                    onRoleSelected(UserRole.RIDER)
                    authError = null
                    screenStep = AuthScreenStep.RIDER_LOGIN
                },
                onBack = {
                    authError = null
                    screenStep = AuthScreenStep.PORTAL_CHOOSER
                },
                onAuthSuccess = {
                    authError = null
                    onAuthSuccess()
                },
                onAuthError = { authError = it }
            )
            return
        }

        AuthScreenStep.PHONE_OTP -> {
            PhoneAuthScreen(
                selectedRole = selectedRole,
                initialPhone = phoneInput,
                onPhoneChanged = {
                    phoneInput = it
                    onPhoneChanged(it)
                },
                onRoleSelected = onRoleSelected,
                onBack = {
                    screenStep = if (selectedRole == UserRole.CAPTAIN) {
                        AuthScreenStep.CAPTAIN_LOGIN
                    } else {
                        AuthScreenStep.RIDER_LOGIN
                    }
                },
                onAuthSuccess = onAuthSuccess
            )
            return
        }

        AuthScreenStep.PORTAL_CHOOSER -> Unit
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A0F17),
                        MaterialTheme.colorScheme.background,
                        Color(0xFF121A26)
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 3D Howrah Bridge Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
            ) {
                KolkataAsyncDrawable(
                    resId = R.drawable.img_kolkata_hero,
                    contentDescription = stringResource(R.string.cd_hero_kolkata),
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0x400E131B),
                                    Color(0xE80E131B)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC0E131B))
                        .border(1.dp, CabAmber.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CabAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "KOLKATA • AI MOBILITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "KolkataRide",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.tagline_kolkata),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Choose your login portal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Two separate login screens tailored for Riders & Captains.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Separate Rider & Captain portal cards that launch their own login displays
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RolePortalCard(
                            title = stringResource(R.string.role_rider_title),
                            subtitle = stringResource(R.string.role_rider_subtitle),
                            imageRes = R.drawable.img_rider_card_3d,
                            imageCd = stringResource(R.string.cd_rider_role),
                            selected = selectedRole == UserRole.RIDER,
                            accentColor = CabAmber,
                            tag = "role_rider_card",
                            onClick = {
                                onRoleSelected(UserRole.RIDER)
                                authError = null
                                screenStep = AuthScreenStep.RIDER_LOGIN
                            },
                            modifier = Modifier.weight(1f)
                        )
                        RolePortalCard(
                            title = stringResource(R.string.role_captain_title),
                            subtitle = stringResource(R.string.role_captain_subtitle),
                            imageRes = R.drawable.img_captain_card_3d,
                            imageCd = stringResource(R.string.cd_captain_role),
                            selected = selectedRole == UserRole.CAPTAIN,
                            accentColor = HooghlyTeal,
                            tag = "role_captain_card",
                            onClick = {
                                onRoleSelected(UserRole.CAPTAIN)
                                authError = null
                                screenStep = AuthScreenStep.CAPTAIN_LOGIN
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Direct launch buttons for unmistakable separation
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onRoleSelected(UserRole.RIDER)
                                authError = null
                                screenStep = AuthScreenStep.RIDER_LOGIN
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CabAmber,
                                contentColor = Color(0xFF1A1400)
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_rider_login_button")
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open Rider Login Display",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }

                        Button(
                            onClick = {
                                onRoleSelected(UserRole.CAPTAIN)
                                authError = null
                                screenStep = AuthScreenStep.CAPTAIN_LOGIN
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HooghlyTeal,
                                contentColor = Color(0xFF002119)
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_captain_login_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open Captain Login Display",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 3D Ride fleet preview pill strip
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KolkataAsyncDrawable(
                                resId = R.drawable.img_ride_fleet_3d,
                                contentDescription = stringResource(R.string.cd_fleet_3d),
                                modifier = Modifier
                                    .width(96.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(MaterialTheme.shapes.small)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "6 Ride Modes + AI Shortcut Guide",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "CNG • Prime • Auto • E-Rickshaw • Bike • Parcel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Switch between Rider & Captain anytime inside the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    }
}

@Composable
private fun RolePortalCard(
    title: String,
    subtitle: String,
    imageRes: Int,
    imageCd: String,
    selected: Boolean,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Tilt3DCard(
        selected = selected,
        onClick = onClick,
        accentColor = accentColor,
        modifier = modifier.testTag(tag)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            KolkataAsyncDrawable(
                resId = imageRes,
                contentDescription = imageCd,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC0E131B))
                    .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2
            )
        }
    }
}
