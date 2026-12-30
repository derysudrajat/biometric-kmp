package io.github.derysudrajat.biometric

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSError
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorAppCancel
import platform.LocalAuthentication.LAErrorBiometryLockout
import platform.LocalAuthentication.LAErrorBiometryNotAvailable
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAErrorUserFallback
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Creates a [BiometricLauncher] backed by `LAContext` (Face ID / Touch ID / passcode).
 *
 * The host app's Info.plist must contain `NSFaceIDUsageDescription`.
 * [onResult] is always called on the main thread.
 */
@OptIn(ExperimentalForeignApi::class)
public fun createBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher =
    BiometricLauncher { request ->
        val context = LAContext().apply {
            localizedCancelTitle = request.cancelText
            // Hide the "Enter Password" button when only biometrics are allowed.
            if (!request.allowDeviceCredential) localizedFallbackTitle = ""
        }
        val policy = if (request.allowDeviceCredential) {
            LAPolicyDeviceOwnerAuthentication
        } else {
            LAPolicyDeviceOwnerAuthenticationWithBiometrics
        }
        context.evaluatePolicy(policy, localizedReason = request.reason) { success, error ->
            val result = if (success) BiometricResult.Success else error.toBiometricResult()
            dispatch_async(dispatch_get_main_queue()) { onResult(result) }
        }
    }

private fun NSError?.toBiometricResult(): BiometricResult =
    laErrorToBiometricResult(this?.code, this?.localizedDescription)

/** Maps an `LAError` code (null when there is no error object) to a [BiometricResult]. */
internal fun laErrorToBiometricResult(code: Long?, message: String?): BiometricResult = when (code) {
    LAErrorUserCancel, LAErrorSystemCancel, LAErrorAppCancel, LAErrorUserFallback ->
        BiometricResult.Canceled

    LAErrorBiometryNotAvailable -> BiometricResult.Failure(BiometricError.NotAvailable, message)
    LAErrorBiometryNotEnrolled -> BiometricResult.Failure(BiometricError.NotEnrolled, message)
    LAErrorBiometryLockout -> BiometricResult.Failure(BiometricError.LockedOut, message)
    LAErrorPasscodeNotSet -> BiometricResult.Failure(BiometricError.NoDeviceCredential, message)
    else -> BiometricResult.Failure(BiometricError.Unknown, message)
}
