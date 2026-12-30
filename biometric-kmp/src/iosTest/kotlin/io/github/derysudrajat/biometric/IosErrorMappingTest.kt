package io.github.derysudrajat.biometric

import platform.LocalAuthentication.LAErrorAppCancel
import platform.LocalAuthentication.LAErrorAuthenticationFailed
import platform.LocalAuthentication.LAErrorBiometryLockout
import platform.LocalAuthentication.LAErrorBiometryNotAvailable
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAErrorUserFallback
import kotlin.test.Test
import kotlin.test.assertEquals

class IosErrorMappingTest {

    @Test
    fun cancelCodesMapToCanceled() {
        listOf(LAErrorUserCancel, LAErrorSystemCancel, LAErrorAppCancel, LAErrorUserFallback).forEach {
            assertEquals(BiometricResult.Canceled, laErrorToBiometricResult(it, "msg"), "code $it")
        }
    }

    @Test
    fun failureCodesMapToMatchingError() {
        val expected = mapOf(
            LAErrorBiometryNotAvailable to BiometricError.NotAvailable,
            LAErrorBiometryNotEnrolled to BiometricError.NotEnrolled,
            LAErrorBiometryLockout to BiometricError.LockedOut,
            LAErrorPasscodeNotSet to BiometricError.NoDeviceCredential,
        )
        expected.forEach { (code, error) ->
            assertEquals(BiometricResult.Failure(error, "msg"), laErrorToBiometricResult(code, "msg"), "code $code")
        }
    }

    @Test
    fun otherCodesMapToUnknownAndKeepMessage() {
        assertEquals(
            BiometricResult.Failure(BiometricError.Unknown, "Authentication failed"),
            laErrorToBiometricResult(LAErrorAuthenticationFailed, "Authentication failed"),
        )
        assertEquals(BiometricResult.Failure(BiometricError.Unknown, null), laErrorToBiometricResult(null, null))
    }
}
