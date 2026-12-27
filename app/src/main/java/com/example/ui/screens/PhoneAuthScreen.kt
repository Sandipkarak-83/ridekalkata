package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.GoogleSignInButton
import com.example.core.PhoneAuthUiState
import com.example.core.startPhoneVerification
import com.example.core.verifyOtpCode
import com.example.model.UserRole
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PhoneAuthScreen(
    selectedRole: UserRole,
    initialPhone: String,
    onPhoneChanged: (String) -> Unit,
    onRoleSelected: (UserRole) -> Unit,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phoneInput by remember { mutableStateOf(initialPhone) }
    var otpInput by remember { mutableStateOf("") }
    var phoneState by remember { mutableStateOf<PhoneAuthUiState>(PhoneAuthUiState.Idle) }
    var lastVerificationId by remember { mutableStateOf("") }
    var lastPhoneE164 by remember { mutableStateOf("") }
    var lastResendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var googleError by remember { mutableStateOf<String?>(null) }

    val otpStageActive = phoneState is PhoneAuthUiState.CodeSent ||
        phoneState is PhoneAuthUiState.Verifying ||
        (lastVerificationId.isNotBlank() && phoneState is PhoneAuthUiState.Error)

    val accent = if (selectedRole == UserRole.RIDER) CabAmber else HooghlyTeal

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    fun sendOtp(resend: Boolean) {
        googleError = null
        startPhoneVerification(
            context = context,
            rawPhone = phoneInput,
            countryCode = "+91",
            resendToken = if (resend) lastResendToken else null,
            onStateChange = { newState ->
                phoneState = newState
                if (newState is PhoneAuthUiState.CodeSent) {
                    lastVerificationId = newState.verificationId
                    lastPhoneE164 = newState.phoneE164
                    lastResendToken = newState.resendToken
                    resendSeconds = 30
                    otpInput = ""
                }
            },
            onInstantSignedIn = onAuthSuccess
        )
    }

    fun submitOtp() {
        val vId = lastVerificationId
        if (vId.isBlank()) {
            phoneState = PhoneAuthUiState.Error("Request an OTP code first.")
            return
        }
        val cleanOtp = otpInput.filter { it.isDigit() }
        if (cleanOtp.length != 6) {
            phoneState = PhoneAuthUiState.Error("Enter all 6 digits of your SMS OTP.")
            return
        }
        phoneState = PhoneAuthUiState.Verifying
        scope.launch {
            verifyOtpCode(vId, cleanOtp)
                .onSuccess {
                    phoneState = PhoneAuthUiState.Idle
                    onAuthSuccess()
                }
                .onFailure { e ->
                    phoneState = PhoneAuthUiState.Error(
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Incorrect OTP code. Please check and try again."
                    )
                }
        }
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
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top bar with accessible back navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("phone_auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to login options",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Phone OTP Sign-In",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rider vs Captain quick role selector pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoleSwitchChip(
                        label = "Rider",
                        icon = Icons.Rounded.DirectionsCar,
                        selected = selectedRole == UserRole.RIDER,
                        accent = CabAmber,
                        tag = "phone_role_rider",
                        onClick = { onRoleSelected(UserRole.RIDER) },
                        modifier = Modifier.weight(1f)
                    )
                    RoleSwitchChip(
                        label = "Captain",
                        icon = Icons.Rounded.VerifiedUser,
                        selected = selectedRole == UserRole.CAPTAIN,
                        accent = HooghlyTeal,
                        tag = "phone_role_captain",
                        onClick = { onRoleSelected(UserRole.CAPTAIN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Main step card with smooth slide transition
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (otpStageActive) Icons.Rounded.Sms else Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (otpStageActive) "Verify your OTP" else "${selectedRole.label} Mobile Login",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (otpStageActive) {
                                    "Enter the 6-digit SMS code sent to ${lastPhoneE164.ifBlank { "+91$phoneInput" }}"
                                } else {
                                    "Verify your Kolkata number with a one-time password."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = otpStageActive,
                        transitionSpec = {
                            val dir = if (targetState) 1 else -1
                            (slideInHorizontally { it * dir / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it * dir / 3 } + fadeOut())
                        },
                        label = "phoneOtpStage"
                    ) { isOtpStage ->
                        if (!isOtpStage) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(10)
                                        phoneInput = digits
                                        onPhoneChanged(digits)
                                        if (phoneState is PhoneAuthUiState.Error) {
                                            phoneState = PhoneAuthUiState.Idle
                                        }
                                    },
                                    label = { Text("10-Digit Mobile Number") },
                                    placeholder = { Text("98300 12345") },
                                    prefix = {
                                        Text(
                                            text = "+91 ",
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    },
                                    supportingText = {
                                        Text(
                                            text = if (selectedRole == UserRole.CAPTAIN) {
                                                "Also pre-fills Captain KYC Step 1 automatically."
                                            } else {
                                                "Also pre-fills your Rider profile for bookings."
                                            }
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    enabled = phoneState !is PhoneAuthUiState.SendingOtp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_number_input")
                                )

                                Button(
                                    onClick = { sendOtp(resend = false) },
                                    enabled = phoneState !is PhoneAuthUiState.SendingOtp && phoneInput.length == 10,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color(0xFF0E131B)
                                    ),
                                    shape = MaterialTheme.shapes.large,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("send_otp_button")
                                ) {
                                    if (phoneState is PhoneAuthUiState.SendingOtp) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color(0xFF0E131B),
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Sending OTP...")
                                    } else {
                                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Send OTP as ${selectedRole.label}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                OtpSixBoxInput(
                                    code = otpInput,
                                    accentColor = accent,
                                    enabled = phoneState !is PhoneAuthUiState.Verifying,
                                    onCodeChange = { next ->
                                        otpInput = next
                                        if (phoneState is PhoneAuthUiState.Error) {
                                            phoneState = PhoneAuthUiState.Idle
                                        }
                                    }
                                )

                                Button(
                                    onClick = { submitOtp() },
                                    enabled = phoneState !is PhoneAuthUiState.Verifying && otpInput.length == 6,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color(0xFF0E131B)
                                    ),
                                    shape = MaterialTheme.shapes.large,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("verify_otp_button")
                                ) {
                                    if (phoneState is PhoneAuthUiState.Verifying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color(0xFF0E131B),
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Verifying OTP...")
                                    } else {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Verify & Continue",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            lastVerificationId = ""
                                            otpInput = ""
                                            resendSeconds = 0
                                            phoneState = PhoneAuthUiState.Idle
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("change_phone_button")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Change Number")
                                    }

                                    TextButton(
                                        onClick = { sendOtp(resend = true) },
                                        enabled = resendSeconds == 0 && phoneState !is PhoneAuthUiState.Verifying,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("resend_otp_button")
                                    ) {
                                        Text(
                                            text = if (resendSeconds > 0) "Resend in ${resendSeconds}s" else "Resend OTP"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Error or Firebase Console setup instructions
                    val pErr = phoneState as? PhoneAuthUiState.Error
                    if (pErr != null) {
                        Surface(
                            color = if (pErr.needsConsoleSetup) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = MaterialTheme.shapes.medium,
                            border = if (pErr.needsConsoleSetup) {
                                BorderStroke(1.dp, CabAmber.copy(alpha = 0.6f))
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_auth_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (pErr.needsConsoleSetup) Icons.Rounded.Info else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (pErr.needsConsoleSetup) CabAmber else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (pErr.needsConsoleSetup) "Firebase Console Setup Required" else "Verification Error",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (pErr.needsConsoleSetup) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        }
                                    )
                                    Text(
                                        text = pErr.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (pErr.needsConsoleSetup) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        }
                                    )
                                }
                            }
                        }
                    }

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

                    GoogleSignInButton(
                        label = "Continue as ${selectedRole.label} with Google",
                        onAuthSuccess = {
                            googleError = null
                            onAuthSuccess()
                        },
                        onAuthError = { googleError = it }
                    )

                    if (googleError != null) {
                        Text(
                            text = googleError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Helpful Firebase Console configuration checklist card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "SMS OTP Setup Tip",
                        style = MaterialTheme.typography.labelLarge,
                        color = CabAmber
                    )
                    Text(
                        text = "In Firebase Console (gen-lang-client-0576005811), open Authentication → Sign-in method → Phone, toggle Enable, and optionally add test phone numbers (e.g. +91 98300 12345) for instant OTP testing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RoleSwitchChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.65f)) else null,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OtpSixBoxInput(
    code: String,
    accentColor: Color,
    enabled: Boolean,
    onCodeChange: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BasicTextField(
        value = code,
        onValueChange = { raw ->
            onCodeChange(raw.filter { it.isDigit() }.take(6))
        },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("otp_code_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(6) { index ->
                    val char = code.getOrNull(index)?.toString().orEmpty()
                    val isActive = index == code.length && enabled
                    val isFilled = char.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isFilled) accentColor.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = when {
                                    isActive -> accentColor
                                    isFilled -> accentColor.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    )
}
