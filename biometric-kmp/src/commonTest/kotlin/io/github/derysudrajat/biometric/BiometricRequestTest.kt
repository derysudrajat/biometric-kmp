package io.github.derysudrajat.biometric

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BiometricRequestTest {

    @Test
    fun reasonDefaultsToTitle() {
        val request = BiometricRequest(title = "Unlock")
        assertEquals("Unlock", request.reason)
    }

    @Test
    fun defaultsAreStrongWithDeviceCredential() {
        val request = BiometricRequest(title = "Unlock")
        assertEquals(BiometricStrength.Strong, request.strength)
        assertTrue(request.allowDeviceCredential)
    }

    @Test
    fun blankTitleIsRejected() {
        assertFailsWith<IllegalArgumentException> { BiometricRequest(title = " ") }
    }

    private val pw = BiometricFallback("pw", "Use password", BiometricFallbackIcon.Password)
    private val qr = BiometricFallback("qr", "Scan QR code", BiometricFallbackIcon.QrCode)

    @Test
    fun summaryAndFallbacksAreOptional() {
        val request = BiometricRequest(title = "Unlock")
        assertEquals(null, request.summary)
        assertTrue(request.fallbacks.isEmpty())
    }

    @Test
    fun fallbackLimitCountsDeviceCredential() {
        val four = (1..4).map { BiometricFallback("id$it", "Option $it") }
        BiometricRequest(title = "Pay", allowDeviceCredential = false, fallbacks = four)
        assertFailsWith<IllegalArgumentException> {
            BiometricRequest(title = "Pay", allowDeviceCredential = true, fallbacks = four)
        }
    }

    @Test
    fun duplicateFallbacksAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            BiometricRequest(title = "Pay", fallbacks = listOf(pw, pw.copy(id = "other")))
        }
        assertFailsWith<IllegalArgumentException> {
            BiometricRequest(title = "Pay", fallbacks = listOf(pw, qr.copy(id = "pw")))
        }
    }

    @Test
    fun emptyOrBlankSummaryIsRejected() {
        assertFailsWith<IllegalArgumentException> { BiometricSummary(items = emptyList()) }
        assertFailsWith<IllegalArgumentException> { BiometricSummary(items = listOf("ok", " ")) }
    }

    @OptIn(InternalBiometricApi::class)
    @Test
    fun reviewSheetModeControlsVisibility() {
        val summary = BiometricSummary(items = listOf("Amount: Rp 1"))
        val plain = BiometricRequest(title = "Unlock")
        assertEquals(BiometricReviewSheetMode.WhenNeeded, plain.reviewSheetMode)
        assertEquals(false, plain.shouldShowReviewSheet())
        assertTrue(plain.copy(summary = summary).shouldShowReviewSheet())
        assertTrue(plain.copy(fallbacks = listOf(pw)).shouldShowReviewSheet())

        assertTrue(plain.copy(reviewSheetMode = BiometricReviewSheetMode.Always).shouldShowReviewSheet())
        assertEquals(
            false,
            plain.copy(
                summary = summary,
                fallbacks = listOf(pw),
                reviewSheetMode = BiometricReviewSheetMode.Never,
            ).shouldShowReviewSheet(),
        )
    }

    @OptIn(InternalBiometricApi::class)
    @Test
    fun withoutReviewContentStripsSummaryFallbacksAndDisablesReviewSheet() {
        val request = BiometricRequest(
            title = "Pay",
            subtitle = "Sample Bank",
            reason = "Confirm transfer",
            strength = BiometricStrength.Weak,
            allowDeviceCredential = false,
            cancelText = "Close",
            summary = BiometricSummary(items = listOf("Amount: Rp 1")),
            fallbacks = listOf(pw),
            reviewSheetMode = BiometricReviewSheetMode.Always,
            iosOptions = IosBiometricOptions(confirmButtonText = "Pay now"),
        )
        val stripped = request.withoutReviewContent()
        assertEquals(null, stripped.summary)
        assertTrue(stripped.fallbacks.isEmpty())
        assertEquals(BiometricReviewSheetMode.Never, stripped.reviewSheetMode)
        assertEquals("Pay", stripped.title)
        assertEquals("Sample Bank", stripped.subtitle)
        assertEquals("Confirm transfer", stripped.reason)
        assertEquals(BiometricStrength.Weak, stripped.strength)
        assertEquals(false, stripped.allowDeviceCredential)
        assertEquals("Close", stripped.cancelText)
        assertEquals("Pay now", stripped.iosOptions.confirmButtonText)
    }

    @Test
    fun iosOptionsDefaultsAndValidation() {
        val defaults = IosBiometricOptions()
        assertEquals(null, defaults.confirmButtonText)
        assertEquals("Verify another way", defaults.fallbackButtonText)
        assertEquals("Use passcode", defaults.passcodeButtonText)
        assertEquals(null, defaults.accentColorArgb)

        assertFailsWith<IllegalArgumentException> { IosBiometricOptions(confirmButtonText = " ") }
        assertFailsWith<IllegalArgumentException> { IosBiometricOptions(fallbackButtonText = "") }
        assertFailsWith<IllegalArgumentException> { IosBiometricOptions(passcodeButtonText = "  ") }
    }
}
