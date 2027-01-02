package io.github.derysudrajat.biometric.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.derysudrajat.biometric.BiometricFallback
import io.github.derysudrajat.biometric.BiometricFallbackIcon
import io.github.derysudrajat.biometric.BiometricLauncher
import io.github.derysudrajat.biometric.BiometricRequest
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.BiometricReviewSheetMode
import io.github.derysudrajat.biometric.BiometricStrength
import io.github.derysudrajat.biometric.BiometricSummary
import io.github.derysudrajat.biometric.InternalBiometricApi
import io.github.derysudrajat.biometric.IosBiometricOptions
import io.github.derysudrajat.biometric.shouldShowReviewSheet
import io.github.derysudrajat.biometric.withoutReviewContent

/**
 * Remembers a [BiometricLauncher] for the current composition.
 *
 * ```
 * val launcher = rememberBiometricLauncher { result -> status = result }
 * Button(onClick = { launcher.launch(BiometricRequest(title = "Unlock")) }) { Text("Unlock") }
 * ```
 *
 * Android: needs a `ComponentActivity` host. iOS: needs `NSFaceIDUsageDescription` in Info.plist.
 */
@Composable
public expect fun rememberBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher

/** Actions and state passed to a custom Compose pre-authentication review sheet. */
public interface BiometricReviewScope {
    /** The active request being reviewed. */
    public val request: BiometricRequest

    /** True while the OS biometric prompt launched from [confirm] is active. */
    public val isAuthenticating: Boolean

    /** Starts the OS biometric prompt without duplicating [BiometricRequest.summary] or [BiometricRequest.fallbacks]. */
    public fun confirm()

    /** Dismisses the review sheet and reports [BiometricResult.FallbackSelected]. */
    public fun selectFallback(fallback: BiometricFallback)

    /** Dismisses the review sheet and reports [BiometricResult.Canceled]. */
    public fun cancel()
}

/**
 * Remembers a [BiometricLauncher] with an optional cross-platform custom Compose [reviewSheet].
 *
 * When [reviewSheet] is `null`, each platform uses its native default: Android shows
 * [BiometricRequest.summary] and [BiometricRequest.fallbacks] inside `BiometricPrompt`, and iOS
 * shows a native UIKit review sheet (or fallback action sheet when
 * [BiometricRequest.reviewSheetMode] is [BiometricReviewSheetMode.Never]).
 *
 * When [reviewSheet] is provided, both Android and iOS render it before invoking the system prompt
 * whenever [BiometricRequest.reviewSheetMode] calls for a review sheet. Note that a custom Compose
 * review sheet is app UI, so on Android it does not carry the OS-level anti-spoofing guarantee of
 * `BiometricPrompt`.
 */
@OptIn(InternalBiometricApi::class)
@Composable
public fun rememberBiometricLauncher(
    reviewSheet: (@Composable (BiometricReviewScope) -> Unit)?,
    onResult: (BiometricResult) -> Unit,
): BiometricLauncher {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentReviewSheet by rememberUpdatedState(reviewSheet)
    var pendingRequest by rememberSaveable(stateSaver = BiometricRequestSaver) {
        mutableStateOf<BiometricRequest?>(null)
    }
    var isAuthenticating by remember { mutableStateOf(false) }

    val platformLauncher = rememberBiometricLauncher { result ->
        isAuthenticating = false
        val activeRequest = pendingRequest
        if (activeRequest != null) {
            if (result != BiometricResult.Canceled) {
                pendingRequest = null
                currentOnResult(result)
            }
        } else {
            currentOnResult(result)
        }
    }

    if (pendingRequest != null && currentReviewSheet == null) {
        SideEffect { pendingRequest = null }
    }

    val activeRequest = pendingRequest
    val activeSheet = currentReviewSheet
    if (activeRequest != null && activeSheet != null) {
        val scope = remember(activeRequest, isAuthenticating, platformLauncher) {
            object : BiometricReviewScope {
                override val request: BiometricRequest = activeRequest
                override val isAuthenticating: Boolean = isAuthenticating

                override fun confirm() {
                    if (isAuthenticating) return
                    isAuthenticating = true
                    platformLauncher.launch(activeRequest.withoutReviewContent())
                }

                override fun selectFallback(fallback: BiometricFallback) {
                    if (isAuthenticating) return
                    pendingRequest = null
                    currentOnResult(BiometricResult.FallbackSelected(fallback))
                }

                override fun cancel() {
                    if (isAuthenticating) return
                    pendingRequest = null
                    currentOnResult(BiometricResult.Canceled)
                }
            }
        }
        activeSheet(scope)
    }

    return remember(platformLauncher) {
        BiometricLauncher { request ->
            if (pendingRequest != null || isAuthenticating) return@BiometricLauncher
            if (currentReviewSheet != null && request.shouldShowReviewSheet()) {
                pendingRequest = request
            } else {
                isAuthenticating = true
                platformLauncher.launch(request)
            }
        }
    }
}

private val BiometricRequestSaver: Saver<BiometricRequest?, Any> = listSaver(
    save = { request ->
        if (request == null) {
            emptyList()
        } else {
            buildList<Any?> {
                add(request.title)
                add(request.subtitle)
                add(request.reason)
                add(request.strength.name)
                add(request.allowDeviceCredential)
                add(request.cancelText)
                add(request.reviewSheetMode.name)
                add(request.iosOptions.confirmButtonText)
                add(request.iosOptions.fallbackButtonText)
                add(request.iosOptions.passcodeButtonText)
                add(request.iosOptions.accentColorArgb)
                val summary = request.summary
                if (summary == null) {
                    add(false)
                } else {
                    add(true)
                    add(summary.title)
                    add(summary.bulleted)
                    add(summary.items.size)
                    addAll(summary.items)
                }
                add(request.fallbacks.size)
                request.fallbacks.forEach { fallback ->
                    add(fallback.id)
                    add(fallback.text)
                    add(fallback.icon.name)
                }
            }
        }
    },
    restore = { saved ->
        if (saved.isEmpty()) {
            null
        } else {
            var i = 0
            val title = saved[i++] as String
            val subtitle = saved[i++] as String?
            val reason = saved[i++] as String
            val strength = BiometricStrength.valueOf(saved[i++] as String)
            val allowDeviceCredential = saved[i++] as Boolean
            val cancelText = saved[i++] as String
            val reviewSheetMode = BiometricReviewSheetMode.valueOf(saved[i++] as String)
            val iosConfirmButtonText = saved[i++] as String?
            val iosFallbackButtonText = saved[i++] as String
            val iosPasscodeButtonText = saved[i++] as String
            val iosAccentColorArgb = saved[i++] as Long?
            val hasSummary = saved[i++] as Boolean
            val summary = if (hasSummary) {
                val summaryTitle = saved[i++] as String?
                val bulleted = saved[i++] as Boolean
                val itemCount = saved[i++] as Int
                val items = List(itemCount) { saved[i++] as String }
                BiometricSummary(items = items, title = summaryTitle, bulleted = bulleted)
            } else {
                null
            }
            val fallbackCount = saved[i++] as Int
            val fallbacks = List(fallbackCount) {
                val id = saved[i++] as String
                val text = saved[i++] as String
                val icon = BiometricFallbackIcon.valueOf(saved[i++] as String)
                BiometricFallback(id = id, text = text, icon = icon)
            }
            BiometricRequest(
                title = title,
                subtitle = subtitle,
                reason = reason,
                strength = strength,
                allowDeviceCredential = allowDeviceCredential,
                cancelText = cancelText,
                summary = summary,
                fallbacks = fallbacks,
                reviewSheetMode = reviewSheetMode,
                iosOptions = IosBiometricOptions(
                    confirmButtonText = iosConfirmButtonText,
                    fallbackButtonText = iosFallbackButtonText,
                    passcodeButtonText = iosPasscodeButtonText,
                    accentColorArgb = iosAccentColorArgb,
                ),
            )
        }
    },
)
