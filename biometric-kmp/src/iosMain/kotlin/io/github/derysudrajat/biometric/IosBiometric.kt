package io.github.derysudrajat.biometric

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSThread
import platform.LocalAuthentication.LABiometryTypeFaceID
import platform.LocalAuthentication.LABiometryTypeOpticID
import platform.LocalAuthentication.LABiometryTypeTouchID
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
 * Creates a [BiometricLauncher] backed by `LAContext` (Face ID / Touch ID / passcode) and native UIKit sheets.
 *
 * The host app's Info.plist must contain `NSFaceIDUsageDescription`.
 * [onResult] is always called on the main thread.
 */
@OptIn(ExperimentalForeignApi::class, InternalBiometricApi::class)
public fun createBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher {
    var isRunning = false

    fun finish(result: BiometricResult) {
        runOnMain {
            if (!isRunning) return@runOnMain
            isRunning = false
            onResult(result)
        }
    }

    return BiometricLauncher { request ->
        runOnMain {
            if (isRunning) return@runOnMain
            isRunning = true

            when {
                request.shouldShowReviewSheet() -> {
                    val presented = presentIosReviewSheet(
                        request = request,
                        onAuthenticate = { onAuthResult -> evaluateDirectBiometric(request, onAuthResult) },
                        onComplete = ::finish,
                    )
                    if (!presented) {
                        evaluateDirectBiometric(request, ::finish)
                    }
                }

                request.fallbacks.isNotEmpty() -> {
                    // Option 1: start biometrics-only so tapping the fallback button raises LAErrorUserFallback.
                    val context = LAContext().apply {
                        localizedCancelTitle = request.cancelText
                        localizedFallbackTitle = request.iosOption1FallbackTitle()
                    }
                    context.evaluatePolicy(
                        LAPolicyDeviceOwnerAuthenticationWithBiometrics,
                        localizedReason = request.iosReason(),
                    ) { success, error ->
                        runOnMain {
                            if (success) {
                                finish(BiometricResult.Success)
                                return@runOnMain
                            }
                            val code = error?.code
                            when {
                                shouldOpenActionSheetOnError(code, request) -> {
                                    val presented = presentIosFallbackActionSheet(
                                        request = request,
                                        onSelectFallback = { finish(BiometricResult.FallbackSelected(it)) },
                                        onUsePasscode = { evaluatePasscodeFallback(request, ::finish) },
                                        onCancel = { finish(BiometricResult.Canceled) },
                                    )
                                    if (!presented) {
                                        val fallback = if (code == LAErrorUserFallback) {
                                            request.fallbacks.first()
                                        } else {
                                            null
                                        }
                                        finish(laErrorToBiometricResult(code, error?.localizedDescription, fallback))
                                    }
                                }

                                code == LAErrorUserFallback &&
                                    request.fallbacks.size == 1 &&
                                    !request.allowDeviceCredential -> {
                                    finish(BiometricResult.FallbackSelected(request.fallbacks.first()))
                                }

                                else -> finish(laErrorToBiometricResult(code, error?.localizedDescription, null))
                            }
                        }
                    }
                }

                else -> evaluateDirectBiometric(request, ::finish)
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun evaluateDirectBiometric(
    request: BiometricRequest,
    onDone: (BiometricResult) -> Unit,
) {
    val context = LAContext().apply {
        localizedCancelTitle = request.cancelText
        // With device credential allowed, iOS offers its own passcode fallback automatically.
        if (!request.allowDeviceCredential) {
            localizedFallbackTitle = ""
        }
    }
    context.evaluatePolicy(
        request.iosDirectPolicy(),
        localizedReason = request.iosReason(),
    ) { success, error ->
        val result = if (success) {
            BiometricResult.Success
        } else {
            laErrorToBiometricResult(error?.code, error?.localizedDescription, null)
        }
        runOnMain { onDone(result) }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun evaluatePasscodeFallback(
    request: BiometricRequest,
    onDone: (BiometricResult) -> Unit,
) {
    val context = LAContext().apply {
        localizedCancelTitle = request.cancelText
    }
    context.evaluatePolicy(
        LAPolicyDeviceOwnerAuthentication,
        localizedReason = request.iosReason(),
    ) { success, error ->
        val result = if (success) {
            BiometricResult.Success
        } else {
            laErrorToBiometricResult(error?.code, error?.localizedDescription, null)
        }
        runOnMain { onDone(result) }
    }
}

private fun runOnMain(block: () -> Unit) {
    if (NSThread.isMainThread) {
        block()
    } else {
        dispatch_async(dispatch_get_main_queue()) { block() }
    }
}

/** The fallback iOS can show inline when biometrics-only and no action sheet is needed. */
internal fun BiometricRequest.iosFallback(): BiometricFallback? =
    if (allowDeviceCredential) null else fallbacks.firstOrNull()

/** Title for the single fallback button on the system prompt in Option 1 (no pre-prompt review sheet). */
internal fun BiometricRequest.iosOption1FallbackTitle(): String = when {
    fallbacks.isEmpty() -> ""
    fallbacks.size == 1 && !allowDeviceCredential -> fallbacks.first().text
    else -> iosOptions.fallbackButtonText
}

/** Whether Option 1 needs an action sheet to list multiple fallbacks or combine custom fallbacks with passcode. */
internal fun BiometricRequest.iosNeedsActionSheet(): Boolean =
    fallbacks.size > 1 || (fallbacks.isNotEmpty() && allowDeviceCredential)

/** Whether an `LAError` in Option 1 should present the native fallback action sheet. */
internal fun shouldOpenActionSheetOnError(code: Long?, request: BiometricRequest): Boolean {
    if (request.fallbacks.isEmpty()) return false
    if (code == LAErrorUserFallback) return request.iosNeedsActionSheet()
    return request.allowDeviceCredential && code in setOf(
        LAErrorBiometryLockout,
        LAErrorBiometryNotEnrolled,
        LAErrorBiometryNotAvailable,
    )
}

/** Direct `LAPolicy` used for simple prompts and when authenticating from the review sheet. */
internal fun BiometricRequest.iosDirectPolicy(): Long =
    if (allowDeviceCredential) LAPolicyDeviceOwnerAuthentication else LAPolicyDeviceOwnerAuthenticationWithBiometrics

/** Default primary button label in the native iOS review sheet for the device's biometry type. */
internal fun defaultConfirmLabel(biometryType: Long): String = when (biometryType) {
    LABiometryTypeFaceID -> "Continue with Face ID"
    LABiometryTypeTouchID -> "Continue with Touch ID"
    LABiometryTypeOpticID -> "Continue with Optic ID"
    else -> "Authenticate"
}

/** SF Symbol name matching the device's biometry type. */
internal fun defaultBiometrySymbol(biometryType: Long): String = when (biometryType) {
    LABiometryTypeFaceID -> "faceid"
    LABiometryTypeTouchID -> "touchid"
    LABiometryTypeOpticID -> "opticid"
    else -> "lock.shield"
}

/** SF Symbol name for a [BiometricFallbackIcon]. */
internal fun BiometricFallbackIcon.toSfSymbolName(): String = when (this) {
    BiometricFallbackIcon.Password -> "key.fill"
    BiometricFallbackIcon.QrCode -> "qrcode"
    BiometricFallbackIcon.Account -> "person.crop.circle"
    BiometricFallbackIcon.Generic -> "ellipsis.circle"
}

internal data class RgbaColor(
    val red: Double,
    val green: Double,
    val blue: Double,
    val alpha: Double,
)

/** Converts an ARGB Long (e.g. `0xFF0066CC`) into normalized RGBA doubles for `UIColor`. */
internal fun Long.toRgbaColor(): RgbaColor = RgbaColor(
    alpha = ((this shr 24) and 0xFF) / 255.0,
    red = ((this shr 16) and 0xFF) / 255.0,
    green = ((this shr 8) and 0xFF) / 255.0,
    blue = (this and 0xFF) / 255.0,
)

internal enum class ReviewAuthAction { DismissAndEmit, KeepSheetOpen }

/** Controls whether the review sheet stays open after an OS prompt result. */
internal fun reviewSheetActionFor(result: BiometricResult): ReviewAuthAction = when (result) {
    BiometricResult.Canceled -> ReviewAuthAction.KeepSheetOpen
    BiometricResult.Success,
    is BiometricResult.Failure,
    is BiometricResult.FallbackSelected,
    -> ReviewAuthAction.DismissAndEmit
}

/** iOS has no prompt body, so the summary is appended to the reason (shown by Touch ID and the passcode screen). */
internal fun BiometricRequest.iosReason(): String {
    val s = summary ?: return reason
    val lines = s.items.map { if (s.bulleted) "• $it" else it }
    return (listOf(reason) + listOfNotNull(s.title) + lines).joinToString("\n")
}

/** Maps an `LAError` code (null when there is no error object) to a [BiometricResult]. */
internal fun laErrorToBiometricResult(
    code: Long?,
    message: String?,
    fallback: BiometricFallback? = null,
): BiometricResult = when (code) {
    LAErrorUserFallback -> fallback?.let { BiometricResult.FallbackSelected(it) } ?: BiometricResult.Canceled
    LAErrorUserCancel, LAErrorSystemCancel, LAErrorAppCancel -> BiometricResult.Canceled
    LAErrorBiometryNotAvailable -> BiometricResult.Failure(BiometricError.NotAvailable, message)
    LAErrorBiometryNotEnrolled -> BiometricResult.Failure(BiometricError.NotEnrolled, message)
    LAErrorBiometryLockout -> BiometricResult.Failure(BiometricError.LockedOut, message)
    LAErrorPasscodeNotSet -> BiometricResult.Failure(BiometricError.NoDeviceCredential, message)
    else -> BiometricResult.Failure(BiometricError.Unknown, message)
}
