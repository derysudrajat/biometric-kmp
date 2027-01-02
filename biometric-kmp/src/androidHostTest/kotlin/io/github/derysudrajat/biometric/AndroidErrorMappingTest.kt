package io.github.derysudrajat.biometric

import androidx.biometric.AuthenticationRequest
import androidx.biometric.BiometricPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidErrorMappingTest {

    @Test
    fun cancelCodesMapToCanceled() {
        listOf(
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
        ).forEach {
            assertEquals(BiometricResult.Canceled, it.toBiometricResult("msg"), "code $it")
        }
    }

    @Test
    fun failureCodesMapToMatchingError() {
        val expected = mapOf(
            BiometricPrompt.ERROR_HW_NOT_PRESENT to BiometricError.NotAvailable,
            BiometricPrompt.ERROR_HW_UNAVAILABLE to BiometricError.NotAvailable,
            BiometricPrompt.ERROR_NO_BIOMETRICS to BiometricError.NotEnrolled,
            BiometricPrompt.ERROR_LOCKOUT to BiometricError.LockedOut,
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT to BiometricError.LockedOut,
            BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL to BiometricError.NoDeviceCredential,
            BiometricPrompt.ERROR_TIMEOUT to BiometricError.Timeout,
        )
        expected.forEach { (code, error) ->
            assertEquals(BiometricResult.Failure(error, "msg"), code.toBiometricResult("msg"), "code $code")
        }
    }

    @Test
    fun otherCodesMapToUnknownAndKeepMessage() {
        assertEquals(
            BiometricResult.Failure(BiometricError.Unknown, "Vendor error"),
            BiometricPrompt.ERROR_VENDOR.toBiometricResult("Vendor error"),
        )
    }

    @Test
    fun customOptionMapsToMatchingFallbackOrCancel() {
        val qr = BiometricFallback("qr", "Scan QR code", BiometricFallbackIcon.QrCode)
        assertEquals(BiometricResult.FallbackSelected(qr), customFallbackToResult("Scan QR code", listOf(qr)))
        // Our own cancel button (cancelText) is not a fallback.
        assertEquals(BiometricResult.Canceled, customFallbackToResult("Cancel", listOf(qr)))
        assertEquals(BiometricResult.Canceled, customFallbackToResult("Cancel", emptyList()))
    }

    @OptIn(InternalBiometricApi::class)
    @Test
    fun withoutReviewContentBuildsCleanAuthenticationRequest() {
        val base = BiometricRequest(
            title = "Confirm transfer",
            subtitle = "Sample Bank",
            cancelText = "Dismiss",
            summary = BiometricSummary(title = "Summary", items = listOf("Amount: Rp 1")),
            fallbacks = listOf(BiometricFallback("qr", "Scan QR code", BiometricFallbackIcon.QrCode)),
        )

        val withCredential = base.copy(allowDeviceCredential = true).withoutReviewContent().toAuthenticationRequest()
        assertTrue(withCredential is AuthenticationRequest.Biometric)
        assertNull(withCredential.content)
        assertEquals(listOf(AuthenticationRequest.Biometric.Fallback.DeviceCredential), withCredential.authFallbacks)

        val biometricsOnly = base.copy(allowDeviceCredential = false).withoutReviewContent().toAuthenticationRequest()
        assertTrue(biometricsOnly is AuthenticationRequest.Biometric)
        assertNull(biometricsOnly.content)
        assertEquals(1, biometricsOnly.authFallbacks.size)
        val fallback = biometricsOnly.authFallbacks.single() as AuthenticationRequest.Biometric.Fallback.CustomOption
        assertEquals("Dismiss", fallback.text)
    }
}
