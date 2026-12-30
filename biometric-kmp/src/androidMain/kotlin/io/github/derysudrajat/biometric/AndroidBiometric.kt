package io.github.derysudrajat.biometric

import androidx.activity.ComponentActivity
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.BiometricPrompt
import androidx.biometric.registerForAuthenticationResult

/**
 * Registers a [BiometricLauncher] on this activity.
 *
 * Call it unconditionally while the activity is initializing (e.g. as a property initializer),
 * the same rule as `registerForActivityResult`.
 */
@OptIn(InternalBiometricApi::class)
public fun ComponentActivity.registerBiometricLauncher(
    onResult: (BiometricResult) -> Unit,
): BiometricLauncher {
    val launcher = registerForAuthenticationResult { result ->
        onResult(result.toBiometricResult())
    }
    return BiometricLauncher { request -> launcher.launch(request.toAuthenticationRequest()) }
}

/** Maps a [BiometricRequest] to an androidx.biometric 1.4 request. */
@InternalBiometricApi
public fun BiometricRequest.toAuthenticationRequest(): AuthenticationRequest {
    val fallback = if (allowDeviceCredential) {
        AuthenticationRequest.Biometric.Fallback.DeviceCredential
    } else {
        AuthenticationRequest.Biometric.Fallback.CustomOption(cancelText)
    }
    return biometricRequest(title, fallback) {
        subtitle?.let { setSubtitle(it) }
        setMinStrength(
            when (strength) {
                BiometricStrength.Strong -> AuthenticationRequest.Biometric.Strength.Class3()
                BiometricStrength.Weak -> AuthenticationRequest.Biometric.Strength.Class2
            },
        )
    }
}

/** Maps an androidx.biometric 1.4 result to a [BiometricResult]. */
@InternalBiometricApi
public fun AuthenticationResult.toBiometricResult(): BiometricResult = when (this) {
    is AuthenticationResult.Success -> BiometricResult.Success
    // The only custom fallback we add is the cancel button.
    is AuthenticationResult.CustomFallbackSelected -> BiometricResult.Canceled
    is AuthenticationResult.Error -> errorCode.toBiometricResult(errString.toString())
}

internal fun Int.toBiometricResult(message: String?): BiometricResult = when (this) {
    BiometricPrompt.ERROR_USER_CANCELED,
    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
    BiometricPrompt.ERROR_CANCELED,
    -> BiometricResult.Canceled

    BiometricPrompt.ERROR_HW_NOT_PRESENT,
    BiometricPrompt.ERROR_HW_UNAVAILABLE,
    -> BiometricResult.Failure(BiometricError.NotAvailable, message)

    BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricResult.Failure(BiometricError.NotEnrolled, message)

    BiometricPrompt.ERROR_LOCKOUT,
    BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
    -> BiometricResult.Failure(BiometricError.LockedOut, message)

    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricResult.Failure(BiometricError.NoDeviceCredential, message)

    BiometricPrompt.ERROR_TIMEOUT -> BiometricResult.Failure(BiometricError.Timeout, message)

    else -> BiometricResult.Failure(BiometricError.Unknown, message)
}
