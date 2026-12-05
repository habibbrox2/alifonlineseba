package com.aliftools.admin.util

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class BiometricHelper @Inject constructor(@ApplicationContext private val context: Context) {

    fun isBiometricAvailable(): Int {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    }

    fun showPrompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit = {}
    ) {
        try {
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("অথেন্টিকেশন")
                .setSubtitle("এই অপারেশন নিশ্চিত করতে আপনার বায়োমেট্রিক্স ব্যবহার করুন")
                .setNegativeButtonText("বাতিল")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()

            val biometricPrompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onFailure("বায়োমেট্রিক শনাক্তকরণ ব্যর্থ হয়েছে")
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            onFailure(errString.toString())
                        }
                    }
                }
            )

            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            // Never silently proceed; caller decides explicit confirmation fallback.
            onFailure(e.message ?: "বায়োমেট্রিক প্রম্পট দেখাতে ব্যর্থ")
        }
    }

    /**
     * Re-auth gate for sensitive actions. If biometric cannot be shown, call
     * [onFallback] for explicit user confirmation; never call [onSuccess] here.
     * Server-side authorization remains authoritative.
     */
    fun requireReauth(
        activity: FragmentActivity?,
        onSuccess: () -> Unit,
        onFallback: () -> Unit,
        onFailure: (String) -> Unit = {},
    ) {
        val available = try {
            activity != null && BiometricReauth.isAvailable(isBiometricAvailable())
        } catch (e: Exception) {
            false
        }

        when (BiometricReauth.route(activityPresent = activity != null, available = available)) {
            BiometricReauthRoute.Prompt -> showPrompt(
                activity = activity!!,
                onSuccess = onSuccess,
                onFailure = onFailure,
            )
            BiometricReauthRoute.ExplicitConfirmationFallback -> onFallback()
        }
    }
}
