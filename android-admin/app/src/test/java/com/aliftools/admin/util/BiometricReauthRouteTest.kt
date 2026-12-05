package com.aliftools.admin.util

import androidx.biometric.BiometricManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricReauthRouteTest {

    @Test
    fun `prompt only when activity present and biometric available`() {
        assertEquals(BiometricReauthRoute.Prompt, BiometricReauth.route(activityPresent = true, available = true))
    }

    @Test
    fun `unavailable biometric routes to explicit confirmation fallback not silent proceed`() {
        assertEquals(
            BiometricReauthRoute.ExplicitConfirmationFallback,
            BiometricReauth.route(activityPresent = true, available = false),
        )
    }

    @Test
    fun `missing FragmentActivity routes to explicit confirmation fallback`() {
        assertEquals(
            BiometricReauthRoute.ExplicitConfirmationFallback,
            BiometricReauth.route(activityPresent = false, available = true),
        )
        assertEquals(
            BiometricReauthRoute.ExplicitConfirmationFallback,
            BiometricReauth.route(activityPresent = false, available = false),
        )
    }

    @Test
    fun `isAvailable only BIOMETRIC_SUCCESS`() {
        assertTrue(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_SUCCESS))
        assertFalse(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED))
        assertFalse(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE))
        assertFalse(BiometricReauth.isAvailable(-1))
    }
}
