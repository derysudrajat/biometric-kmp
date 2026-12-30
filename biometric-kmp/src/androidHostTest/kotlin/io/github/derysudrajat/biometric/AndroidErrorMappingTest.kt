package io.github.derysudrajat.biometric

import androidx.biometric.BiometricPrompt
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
