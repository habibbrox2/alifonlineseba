package com.aliftools.admin.ui.screens.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sensitive-key detection drives masked read-only rendering; secrets never render raw. */
class SensitiveKeyMaskingTest {

    @Test
    fun `secret-looking keys are sensitive`() {
        listOf(
            "secret",
            "app_secret",
            "api_key",
            "apikey",
            "client_secret",
            "access_key",
            "token",
            "access_token",
            "password",
            "admin_password",
            "private",
            "private_key",
            "merchant",
            "merchant_id",
            "KEY",
            "Api_Key",
        ).forEach { key ->
            assertTrue("expected sensitive: $key", isSensitiveKey(key))
        }
    }

    @Test
    fun `ordinary keys are not sensitive`() {
        listOf(
            "site_name",
            "topup_min_amount",
            "currency",
            "support_phone",
            "maintenance_mode",
            "",
        ).forEach { key ->
            assertFalse("expected not sensitive: $key", isSensitiveKey(key))
        }
    }
}
