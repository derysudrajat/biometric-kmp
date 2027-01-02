package io.github.derysudrajat.biometric

import platform.LocalAuthentication.LABiometryTypeFaceID
import platform.LocalAuthentication.LABiometryTypeNone
import platform.LocalAuthentication.LABiometryTypeOpticID
import platform.LocalAuthentication.LABiometryTypeTouchID
import platform.LocalAuthentication.LAErrorAppCancel
import platform.LocalAuthentication.LAErrorAuthenticationFailed
import platform.LocalAuthentication.LAErrorBiometryLockout
import platform.LocalAuthentication.LAErrorBiometryNotAvailable
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAErrorUserFallback
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    private val pw = BiometricFallback("pw", "Use password", BiometricFallbackIcon.Password)
    private val qr = BiometricFallback("qr", "Scan QR code", BiometricFallbackIcon.QrCode)

    @Test
    fun userFallbackMapsToFirstFallbackWhenBiometricsOnly() {
        val request = BiometricRequest(title = "Pay", allowDeviceCredential = false, fallbacks = listOf(pw))
        assertEquals(pw, request.iosFallback())
        assertEquals(
            BiometricResult.FallbackSelected(pw),
            laErrorToBiometricResult(LAErrorUserFallback, "msg", request.iosFallback()),
        )
    }

    @Test
    fun noIosFallbackWhenDeviceCredentialAllowed() {
        val request = BiometricRequest(title = "Pay", allowDeviceCredential = true, fallbacks = listOf(pw))
        assertEquals(null, request.iosFallback())
    }

    @Test
    fun summaryIsAppendedToReason() {
        val request = BiometricRequest(
            title = "Pay",
            reason = "Confirm transfer",
            summary = BiometricSummary(items = listOf("Amount: Rp 1", "To: Budi"), title = "Summary"),
        )
        assertEquals("Confirm transfer\nSummary\n• Amount: Rp 1\n• To: Budi", request.iosReason())
        assertEquals("Confirm transfer", request.copy(summary = null).iosReason())
    }

    @Test
    fun option1FallbackTitleAndActionSheetDecision() {
        val none = BiometricRequest(title = "Unlock")
        assertEquals("", none.iosOption1FallbackTitle())
        assertFalse(none.iosNeedsActionSheet())

        val singleBiometricsOnly = BiometricRequest(title = "Pay", allowDeviceCredential = false, fallbacks = listOf(pw))
        assertEquals("Use password", singleBiometricsOnly.iosOption1FallbackTitle())
        assertFalse(singleBiometricsOnly.iosNeedsActionSheet())
        assertFalse(shouldOpenActionSheetOnError(LAErrorUserFallback, singleBiometricsOnly))

        val singleWithPasscode = BiometricRequest(title = "Pay", allowDeviceCredential = true, fallbacks = listOf(pw))
        assertEquals("Verify another way", singleWithPasscode.iosOption1FallbackTitle())
        assertTrue(singleWithPasscode.iosNeedsActionSheet())
        assertTrue(shouldOpenActionSheetOnError(LAErrorUserFallback, singleWithPasscode))

        val customLabel = singleWithPasscode.copy(iosOptions = IosBiometricOptions(fallbackButtonText = "More options"))
        assertEquals("More options", customLabel.iosOption1FallbackTitle())

        val multiBiometricsOnly = BiometricRequest(
            title = "Pay",
            allowDeviceCredential = false,
            fallbacks = listOf(pw, qr),
        )
        assertEquals("Verify another way", multiBiometricsOnly.iosOption1FallbackTitle())
        assertTrue(multiBiometricsOnly.iosNeedsActionSheet())
        assertTrue(shouldOpenActionSheetOnError(LAErrorUserFallback, multiBiometricsOnly))
    }

    @Test
    fun actionSheetOpensOnUnavailableBiometryOnlyWhenPasscodeAllowed() {
        val withPasscode = BiometricRequest(title = "Pay", allowDeviceCredential = true, fallbacks = listOf(pw))
        val withoutPasscode = withPasscode.copy(allowDeviceCredential = false)
        val noFallbacks = BiometricRequest(title = "Pay", allowDeviceCredential = true)

        listOf(LAErrorBiometryLockout, LAErrorBiometryNotEnrolled, LAErrorBiometryNotAvailable).forEach { code ->
            assertTrue(shouldOpenActionSheetOnError(code, withPasscode), "expected action sheet for $code")
            assertFalse(shouldOpenActionSheetOnError(code, withoutPasscode), "unexpected for biometrics-only $code")
            assertFalse(shouldOpenActionSheetOnError(code, noFallbacks), "unexpected without fallbacks $code")
        }
        assertFalse(shouldOpenActionSheetOnError(LAErrorUserCancel, withPasscode))
    }

    @Test
    fun directPolicyMatchesAllowDeviceCredential() {
        assertEquals(
            LAPolicyDeviceOwnerAuthentication,
            BiometricRequest(title = "Unlock", allowDeviceCredential = true).iosDirectPolicy(),
        )
        assertEquals(
            LAPolicyDeviceOwnerAuthenticationWithBiometrics,
            BiometricRequest(title = "Unlock", allowDeviceCredential = false).iosDirectPolicy(),
        )
    }

    @Test
    fun biometryLabelsSymbolsAndIconsMapCorrectly() {
        assertEquals("Continue with Face ID", defaultConfirmLabel(LABiometryTypeFaceID))
        assertEquals("Continue with Touch ID", defaultConfirmLabel(LABiometryTypeTouchID))
        assertEquals("Continue with Optic ID", defaultConfirmLabel(LABiometryTypeOpticID))
        assertEquals("Authenticate", defaultConfirmLabel(LABiometryTypeNone))

        assertEquals("faceid", defaultBiometrySymbol(LABiometryTypeFaceID))
        assertEquals("touchid", defaultBiometrySymbol(LABiometryTypeTouchID))
        assertEquals("opticid", defaultBiometrySymbol(LABiometryTypeOpticID))
        assertEquals("lock.shield", defaultBiometrySymbol(LABiometryTypeNone))

        assertEquals("key.fill", BiometricFallbackIcon.Password.toSfSymbolName())
        assertEquals("qrcode", BiometricFallbackIcon.QrCode.toSfSymbolName())
        assertEquals("person.crop.circle", BiometricFallbackIcon.Account.toSfSymbolName())
        assertEquals("ellipsis.circle", BiometricFallbackIcon.Generic.toSfSymbolName())
    }

    @Test
    fun argbColorConversionExtractsChannels() {
        val color = 0x803366CCL.toRgbaColor()
        assertEquals(0x80 / 255.0, color.alpha, 0.0001)
        assertEquals(0x33 / 255.0, color.red, 0.0001)
        assertEquals(0x66 / 255.0, color.green, 0.0001)
        assertEquals(0xCC / 255.0, color.blue, 0.0001)
    }

    @Test
    fun reviewSheetActionKeepsOpenOnCancelAndDismissesOtherwise() {
        assertEquals(ReviewAuthAction.KeepSheetOpen, reviewSheetActionFor(BiometricResult.Canceled))
        assertEquals(ReviewAuthAction.DismissAndEmit, reviewSheetActionFor(BiometricResult.Success))
        assertEquals(
            ReviewAuthAction.DismissAndEmit,
            reviewSheetActionFor(BiometricResult.Failure(BiometricError.LockedOut)),
        )
        assertEquals(
            ReviewAuthAction.DismissAndEmit,
            reviewSheetActionFor(BiometricResult.FallbackSelected(pw)),
        )
    }
}
