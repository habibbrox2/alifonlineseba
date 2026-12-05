package com.aliftools.admin.util

import androidx.biometric.BiometricManager

/** Whether to show the biometric prompt or require explicit confirmation. */
sealed interface BiometricReauthRoute {
    data object Prompt : BiometricReauthRoute
    data object ExplicitConfirmationFallback : BiometricReauthRoute
}

object BiometricReauth {

    const val BIOMETRIC_FALLBACK_TITLE = "বায়োমেট্রিক নেই"
    const val BIOMETRIC_FALLBACK_MESSAGE =
        "ডিভাইসে বায়োমেট্রিক পাওয়া যায়নি বা ব্যবহার করা যাচ্ছে না। " +
            "আপনি নিজে নিশ্চিত করে এগিয়ে যান; সার্ভার চূড়ান্ত অনুমোদন করবে।"
    const val BIOMETRIC_FALLBACK_CONFIRM_LABEL = "নিশ্চিত করুন"

    /** Biometric is only a re-auth gate; the server remains authoritative. */
    fun route(activityPresent: Boolean, available: Boolean): BiometricReauthRoute =
        if (activityPresent && available) {
            BiometricReauthRoute.Prompt
        } else {
            BiometricReauthRoute.ExplicitConfirmationFallback
        }

    /** BiometricManager returns BIOMETRIC_SUCCESS only when prompt can be shown. */
    fun isAvailable(availabilityCode: Int): Boolean =
        availabilityCode == BiometricManager.BIOMETRIC_SUCCESS
}
