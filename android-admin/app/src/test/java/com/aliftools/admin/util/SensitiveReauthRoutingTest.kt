package com.aliftools.admin.util

import android.content.Context
import androidx.biometric.BiometricManager
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure routing for sensitive-action re-auth. onSuccess may only run on
 * biometric success or explicit user confirmation; nothing silently proceeds
 * and no error is swallowed into proceeding.
 */
class SensitiveReauthRoutingTest {

    @Test
    fun `prompt only when activity present and biometric available`() {
        assertEquals(BiometricReauthRoute.Prompt, BiometricReauth.route(activityPresent = true, available = true))
    }

    @Test
    fun `no silently-proceed route exists when biometric unavailable`() {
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
    fun `fallback is a distinct route from prompt and never implies success`() {
        val routes = listOf(
            BiometricReauth.route(activityPresent = true, available = true),
            BiometricReauth.route(activityPresent = true, available = false),
            BiometricReauth.route(activityPresent = false, available = false),
        )
        // Exactly one combination reaches the biometric prompt.
        assertEquals(1, routes.count { it == BiometricReauthRoute.Prompt })
        // Fallback never coincides with the prompt route.
        assertFalse(routes.drop(1).contains(BiometricReauthRoute.Prompt))
    }

    @Test
    fun `isAvailable only on BIOMETRIC_SUCCESS`() {
        assertTrue(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_SUCCESS))
        assertFalse(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED))
        assertFalse(BiometricReauth.isAvailable(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE))
        assertFalse(BiometricReauth.isAvailable(-1))
    }

    @Test
    fun `requireReauth with no activity calls onFallback only, not onSuccess and not swallowed`() {
        val biometric = BiometricHelper(mockk<Context>(relaxed = true))
        var success = 0
        var fallback = 0
        var failure = 0

        biometric.requireReauth(
            activity = null,
            onSuccess = { success++ },
            onFallback = { fallback++ },
            onFailure = { failure++ },
        )

        assertEquals(0, success)
        assertEquals(1, fallback)
        assertEquals(0, failure)
    }

    @Test
    fun `requireReauth routes unavailable biometric to explicit fallback, never silent success`() {
        val biometric = BiometricHelper(mockk<Context>(relaxed = true))
        var success = false
        var fallback = false

        // No activity => not available => explicit fallback; onSuccess untouched.
        biometric.requireReauth(
            activity = null,
            onSuccess = { success = true },
            onFallback = { fallback = true },
        )

        assertFalse(success)
        assertTrue(fallback)
    }
}
