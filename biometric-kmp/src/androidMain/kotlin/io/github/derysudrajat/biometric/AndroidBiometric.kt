package io.github.derysudrajat.biometric

import androidx.activity.ComponentActivity
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.BiometricPrompt
import androidx.biometric.PromptContentItemBulletedText
import androidx.biometric.PromptContentItemPlainText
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
    var fallbacks = emptyList<BiometricFallback>()
    val launcher = registerForAuthenticationResult { result ->
        onResult(result.toBiometricResult(fallbacks))
    }
    return BiometricLauncher { request ->
        fallbacks = request.fallbacks
        launcher.launch(request.toAuthenticationRequest())
    }
}

/** Maps a [BiometricRequest] to an androidx.biometric 1.4 request. */
@InternalBiometricApi
public fun BiometricRequest.toAuthenticationRequest(): AuthenticationRequest {
    val options = buildList {
        fallbacks.forEach { add(it.toCustomOption()) }
        if (allowDeviceCredential) {
            add(AuthenticationRequest.Biometric.Fallback.DeviceCredential)
        } else if (fallbacks.isEmpty()) {
            add(AuthenticationRequest.Biometric.Fallback.CustomOption(cancelText))
        }
    }
    return biometricRequest(title, *options.toTypedArray()) {
        subtitle?.let { setSubtitle(it) }
        summary?.let { setContent(it.toBodyContent()) }
        setMinStrength(
            when (strength) {
                BiometricStrength.Strong -> AuthenticationRequest.Biometric.Strength.Class3()
                BiometricStrength.Weak -> AuthenticationRequest.Biometric.Strength.Class2
            },
        )
    }
}

private fun BiometricSummary.toBodyContent(): AuthenticationRequest.BodyContent =
    AuthenticationRequest.BodyContent.VerticalList(
        title.orEmpty(),
        items.map { if (bulleted) PromptContentItemBulletedText(it) else PromptContentItemPlainText(it) },
    )

private fun BiometricFallback.toCustomOption() = AuthenticationRequest.Biometric.Fallback.CustomOption(
    text,
    when (icon) {
        BiometricFallbackIcon.Password -> AuthenticationRequest.Biometric.Fallback.ICON_TYPE_PASSWORD
        BiometricFallbackIcon.QrCode -> AuthenticationRequest.Biometric.Fallback.ICON_TYPE_QR_CODE
        BiometricFallbackIcon.Account -> AuthenticationRequest.Biometric.Fallback.ICON_TYPE_ACCOUNT
        BiometricFallbackIcon.Generic -> AuthenticationRequest.Biometric.Fallback.ICON_TYPE_GENERIC
    },
)

/**
 * Maps an androidx.biometric 1.4 result to a [BiometricResult].
 *
 * @param fallbacks the fallbacks of the request that produced this result.
 */
@InternalBiometricApi
public fun AuthenticationResult.toBiometricResult(fallbacks: List<BiometricFallback>): BiometricResult = when (this) {
    is AuthenticationResult.Success -> BiometricResult.Success
    is AuthenticationResult.CustomFallbackSelected -> customFallbackToResult(fallback.text, fallbacks)
    is AuthenticationResult.Error -> errorCode.toBiometricResult(errString.toString())
}

/** A custom option is one of [fallbacks] (matched by unique text) or our own cancel button. */
internal fun customFallbackToResult(text: String, fallbacks: List<BiometricFallback>): BiometricResult =
    fallbacks.firstOrNull { it.text == text }?.let { BiometricResult.FallbackSelected(it) }
        ?: BiometricResult.Canceled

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
