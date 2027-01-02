package io.github.derysudrajat.biometric

/** Minimum biometric strength required to authenticate. */
public enum class BiometricStrength {
    /** Android Class 3 (strong). Face ID / Touch ID on iOS. */
    Strong,

    /** Android Class 2 (weak) or stronger. Face ID / Touch ID on iOS. */
    Weak,
}

/** Controls when a pre-authentication review sheet is shown before the system biometric prompt. */
public enum class BiometricReviewSheetMode {
    /** Show a review sheet when [BiometricRequest.summary] is non-null or [BiometricRequest.fallbacks] is non-empty. */
    WhenNeeded,

    /** Always show a review sheet before the system biometric prompt. */
    Always,

    /**
     * Never show a pre-authentication review sheet.
     *
     * On Android, summary and fallbacks are shown inside `BiometricPrompt`.
     * On iOS, when [BiometricRequest.fallbacks] is non-empty, tapping the fallback button after a failed
     * biometric attempt opens a native action sheet listing the fallbacks (plus passcode if allowed).
     */
    Never,
}

/**
 * Customization options for native iOS sheets (review sheet and fallback action sheet).
 *
 * @param confirmButtonText label of the primary confirmation button in the native iOS review sheet.
 *   When null, defaults to `"Continue with Face ID"`, `"Continue with Touch ID"`, or `"Authenticate"`.
 * @param fallbackButtonText label for the "verify another way" section header (review sheet) or button (action sheet).
 * @param passcodeButtonText label for the passcode option in the iOS fallback action sheet when
 *   [BiometricRequest.allowDeviceCredential] is true.
 * @param accentColorArgb optional ARGB accent color (e.g. `0xFF0066CC`) for the native iOS review sheet.
 *   When null, inherits the host app's tint color.
 */
public data class IosBiometricOptions(
    val confirmButtonText: String? = null,
    val fallbackButtonText: String = "Verify another way",
    val passcodeButtonText: String = "Use passcode",
    val accentColorArgb: Long? = null,
) {
    init {
        require(confirmButtonText == null || confirmButtonText.isNotBlank()) { "confirmButtonText must not be blank" }
        require(fallbackButtonText.isNotBlank()) { "fallbackButtonText must not be blank" }
        require(passcodeButtonText.isNotBlank()) { "passcodeButtonText must not be blank" }
    }
}

/**
 * Describes one authentication prompt.
 *
 * @param title prompt title (Android system prompt; iOS/custom review sheet).
 * @param subtitle optional subtitle (Android system prompt; iOS/custom review sheet).
 * @param reason why the app asks for authentication. Shown by iOS (`localizedReason`).
 * @param strength minimum biometric strength.
 * @param allowDeviceCredential allow PIN / pattern / password (Android) or passcode (iOS) as fallback.
 * @param cancelText label of the cancel button when [allowDeviceCredential] is false and there are no [fallbacks],
 *   and on iOS / custom review sheets.
 * @param summary optional text summary shown for the request (for example a transaction).
 *   On Android without a custom Compose review sheet, the system draws it in `BiometricPrompt` (OS-level
 *   anti-spoofing protection). On iOS (or when a custom Compose review sheet is supplied on either platform),
 *   it is shown in an app-rendered review sheet before the system prompt, which does not carry OS-level
 *   anti-spoofing protection.
 * @param fallbacks optional "verify another way" buttons. Selecting one returns [BiometricResult.FallbackSelected].
 *   Android shows all of them (max [MAX_FALLBACKS], including the device credential option when
 *   [allowDeviceCredential] is true). On iOS, the review sheet displays all of them upfront; when
 *   [reviewSheetMode] is [BiometricReviewSheetMode.Never], a native action sheet displays all of them
 *   (plus passcode if [allowDeviceCredential] is true) after tapping the fallback button on a failed attempt.
 * @param reviewSheetMode controls when a pre-authentication review sheet is shown on iOS (native UIKit sheet)
 *   or on both platforms when a custom Compose review sheet is provided to `rememberBiometricLauncher`.
 * @param iosOptions customization options for the native iOS review and fallback action sheets.
 */
public data class BiometricRequest(
    val title: String,
    val subtitle: String? = null,
    val reason: String = title,
    val strength: BiometricStrength = BiometricStrength.Strong,
    val allowDeviceCredential: Boolean = true,
    val cancelText: String = "Cancel",
    val summary: BiometricSummary? = null,
    val fallbacks: List<BiometricFallback> = emptyList(),
    val reviewSheetMode: BiometricReviewSheetMode = BiometricReviewSheetMode.WhenNeeded,
    val iosOptions: IosBiometricOptions = IosBiometricOptions(),
) {
    init {
        require(title.isNotBlank()) { "title must not be blank" }
        require(reason.isNotBlank()) { "reason must not be blank" }
        require(cancelText.isNotBlank()) { "cancelText must not be blank" }
        val slots = fallbacks.size + if (allowDeviceCredential) 1 else 0
        require(slots <= MAX_FALLBACKS) {
            "at most $MAX_FALLBACKS fallback options, including the device credential option (got $slots)"
        }
        require(fallbacks.map { it.id }.toSet().size == fallbacks.size) { "fallback ids must be unique" }
        require(fallbacks.map { it.text }.toSet().size == fallbacks.size) { "fallback texts must be unique" }
    }

    public companion object {
        /** Maximum number of fallback options on Android, including the device credential option. */
        public const val MAX_FALLBACKS: Int = 4
    }
}

/** Returns whether a pre-authentication review sheet should be shown for this request. */
@InternalBiometricApi
public fun BiometricRequest.shouldShowReviewSheet(): Boolean = when (reviewSheetMode) {
    BiometricReviewSheetMode.Always -> true
    BiometricReviewSheetMode.Never -> false
    BiometricReviewSheetMode.WhenNeeded -> summary != null || fallbacks.isNotEmpty()
}

/** Returns a copy with review content stripped so the OS prompt does not duplicate a custom review sheet. */
@InternalBiometricApi
public fun BiometricRequest.withoutReviewContent(): BiometricRequest = copy(
    summary = null,
    fallbacks = emptyList(),
    reviewSheetMode = BiometricReviewSheetMode.Never,
)

/**
 * Plain-text summary shown in the prompt body. The system draws it; custom layouts are not possible.
 *
 * @param items one line each, for example `"Amount: Rp 1.500.000"`.
 * @param title optional heading above the items.
 * @param bulleted show a bullet before each item (Android).
 */
public data class BiometricSummary(
    val items: List<String>,
    val title: String? = null,
    val bulleted: Boolean = true,
) {
    init {
        require(items.isNotEmpty()) { "summary needs at least one item" }
        require(items.none { it.isBlank() }) { "summary items must not be blank" }
    }
}

/** Icon of a [BiometricFallback] button (Android). */
public enum class BiometricFallbackIcon { Password, QrCode, Account, Generic }

/**
 * A custom "verify another way" option, for example "Use password" or "Scan QR code".
 *
 * @param id your identifier, returned in [BiometricResult.FallbackSelected].
 * @param text button label.
 * @param icon button icon (Android).
 */
public data class BiometricFallback(
    val id: String,
    val text: String,
    val icon: BiometricFallbackIcon = BiometricFallbackIcon.Generic,
) {
    init {
        require(id.isNotBlank()) { "fallback id must not be blank" }
        require(text.isNotBlank()) { "fallback text must not be blank" }
    }
}

/** Why authentication could not succeed. */
public enum class BiometricError {
    /** No biometric hardware, or it is unavailable right now. */
    NotAvailable,

    /** Hardware exists but no biometric is enrolled. */
    NotEnrolled,

    /** Too many failed attempts. */
    LockedOut,

    /** Device credential fallback requested but no PIN / passcode is set. */
    NoDeviceCredential,

    /** The prompt timed out. */
    Timeout,

    /** Any other platform error. */
    Unknown,
}

/** Final result of one authentication prompt. */
public sealed interface BiometricResult {
    /** The user authenticated successfully. */
    public data object Success : BiometricResult

    /** The user, the system or the app dismissed the prompt. */
    public data object Canceled : BiometricResult

    /** The user chose one of the request's [BiometricRequest.fallbacks]. */
    public data class FallbackSelected(val fallback: BiometricFallback) : BiometricResult

    /**
     * Authentication could not complete.
     *
     * @property error platform-independent reason.
     * @property message platform message, suitable for logging; may be localized.
     */
    public data class Failure(
        val error: BiometricError,
        val message: String? = null,
    ) : BiometricResult
}

/** Starts an authentication prompt. Results arrive in the callback given when the launcher was created. */
public fun interface BiometricLauncher {
    public fun launch(request: BiometricRequest)
}

/** Marks API that is public only so the companion modules can share it. Do not use from apps. */
@RequiresOptIn(level = RequiresOptIn.Level.ERROR, message = "Internal biometric-kmp API.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
public annotation class InternalBiometricApi
