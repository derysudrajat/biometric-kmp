package io.github.derysudrajat.biometric

/** Minimum biometric strength required to authenticate. */
public enum class BiometricStrength {
    /** Android Class 3 (strong). Face ID / Touch ID on iOS. */
    Strong,

    /** Android Class 2 (weak) or stronger. Face ID / Touch ID on iOS. */
    Weak,
}

/**
 * Describes one authentication prompt.
 *
 * @param title prompt title (Android).
 * @param subtitle optional subtitle (Android).
 * @param reason why the app asks for authentication. Shown by iOS (`localizedReason`).
 * @param strength minimum biometric strength.
 * @param allowDeviceCredential allow PIN / pattern / password (Android) or passcode (iOS) as fallback.
 * @param cancelText label of the cancel button when [allowDeviceCredential] is false.
 */
public data class BiometricRequest(
    val title: String,
    val subtitle: String? = null,
    val reason: String = title,
    val strength: BiometricStrength = BiometricStrength.Strong,
    val allowDeviceCredential: Boolean = true,
    val cancelText: String = "Cancel",
) {
    init {
        require(title.isNotBlank()) { "title must not be blank" }
        require(reason.isNotBlank()) { "reason must not be blank" }
        require(cancelText.isNotBlank()) { "cancelText must not be blank" }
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
