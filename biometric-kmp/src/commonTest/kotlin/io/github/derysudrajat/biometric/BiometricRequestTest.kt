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
}
