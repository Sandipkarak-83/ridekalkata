package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val TAG = "PhoneAuth"

sealed interface PhoneAuthUiState {
    data object Idle : PhoneAuthUiState
    data object SendingOtp : PhoneAuthUiState
    data class CodeSent(
        val verificationId: String,
        val phoneE164: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    ) : PhoneAuthUiState
    data object Verifying : PhoneAuthUiState
    data class Error(
        val message: String,
        val needsConsoleSetup: Boolean = false
    ) : PhoneAuthUiState
}

fun formatIndianE164(rawPhone: String, countryCode: String = "+91"): String {
    val digits = rawPhone.filter { it.isDigit() }
    val trimmed = rawPhone.trim()
    return when {
        trimmed.startsWith("+") && digits.length in 10..15 -> "+$digits"
        countryCode == "+91" && digits.length == 12 && digits.startsWith("91") -> "+$digits"
        else -> "$countryCode$digits"
    }
}

fun startPhoneVerification(
    context: Context,
    rawPhone: String,
    countryCode: String = "+91",
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onStateChange: (PhoneAuthUiState) -> Unit,
    onInstantSignedIn: () -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onStateChange(PhoneAuthUiState.Error("Unable to start Phone OTP without an active screen."))
        return
    }

    val digits = rawPhone.filter { it.isDigit() }
    if (countryCode == "+91" && digits.length != 10) {
        onStateChange(PhoneAuthUiState.Error("Enter a valid 10-digit Indian mobile number."))
        return
    } else if (digits.length < 7) {
        onStateChange(PhoneAuthUiState.Error("Enter a valid mobile number."))
        return
    }

    val phoneE164 = formatIndianE164(rawPhone, countryCode)
    onStateChange(PhoneAuthUiState.SendingOtp)

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            onStateChange(PhoneAuthUiState.Verifying)
            Firebase.auth.signInWithCredential(credential)
                .addOnSuccessListener { onInstantSignedIn() }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Auto phone sign-in failed", e)
                    onStateChange(mapPhoneAuthError(e))
                }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            val mapped = mapPhoneAuthError(e)
            if (mapped.needsConsoleSetup) {
                Log.w(TAG, "Phone provider disabled in Firebase Console for $phoneE164 (enable in Auth → Sign-in method).")
            } else {
                Log.e(TAG, "Phone verification failed for $phoneE164", e)
            }
            onStateChange(mapped)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onStateChange(
                PhoneAuthUiState.CodeSent(
                    verificationId = verificationId,
                    phoneE164 = phoneE164,
                    resendToken = token
                )
            )
        }
    }

    try {
        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(phoneE164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: Exception) {
        Log.e(TAG, "verifyPhoneNumber threw", e)
        onStateChange(mapPhoneAuthError(e))
    }
}

suspend fun verifyOtpCode(
    verificationId: String,
    smsCode: String
): Result<Unit> {
    return try {
        val cleanCode = smsCode.filter { it.isDigit() }
        require(cleanCode.length == 6) { "Enter the 6-digit OTP code sent to your phone." }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        Firebase.auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "OTP verification failed", e)
        Result.failure(e)
    }
}

fun mapPhoneAuthError(e: Exception): PhoneAuthUiState.Error {
    val msg = e.localizedMessage.orEmpty()
    val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val isDisabled = errorCode in setOf("ERROR_OPERATION_NOT_ALLOWED", "ERROR_INTERNAL_ERROR") ||
        msg.contains("17006", ignoreCase = true) ||
        msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
        msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
        msg.contains("not allowed", ignoreCase = true) ||
        msg.contains("not enabled", ignoreCase = true) ||
        msg.contains("BILLING_NOT_ENABLED", ignoreCase = true)

    val friendly = when {
        isDisabled ->
            "Phone OTP is currently disabled on Firebase project gen-lang-client-0576005811. Enable Phone under Authentication → Sign-in method (and add test numbers if needed), or sign in with Google below."
        e is FirebaseAuthInvalidCredentialsException ->
            "Invalid phone number or OTP code. Double-check and try again."
        e is FirebaseTooManyRequestsException ->
            "Too many SMS requests. Please wait a minute before retrying."
        e is FirebaseAuthMissingActivityForRecaptchaException ->
            "Could not launch reCAPTCHA verification. Please try again or use Google Sign-In."
        else -> msg.ifBlank { "Phone verification failed. Try again or use Google Sign-In." }
    }
    return PhoneAuthUiState.Error(friendly, needsConsoleSetup = isDisabled)
}
