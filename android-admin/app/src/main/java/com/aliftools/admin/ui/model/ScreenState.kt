package com.aliftools.admin.ui.model

import com.aliftools.admin.data.repository.HttpException
import retrofit2.HttpException as RetrofitHttpException
import java.io.IOException

/**
 * Uniform screen state for Phase-A screens. Server remains authoritative; this
 * only chooses which placeholder to render. `errors` from the backend envelope
 * are folded into [Error.message] by `ApiErrorMapper`.
 */
sealed interface ScreenState {
    data object Loading : ScreenState

    data class Empty(
        val message: String = DEFAULT_EMPTY_MESSAGE,
        val actionLabel: String? = null,
    ) : ScreenState

    data class Error(val message: String) : ScreenState

    data object Offline : ScreenState

    data object Forbidden : ScreenState

    data object Unauthorized : ScreenState

    companion object {
        const val DEFAULT_EMPTY_MESSAGE = "কোনো ডেটা পাওয়া যায়নি"
        const val DEFAULT_ERROR_MESSAGE = "লোড ব্যর্থ হয়েছে"
        const val OFFLINE_MESSAGE = "অফলাইন। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"
        const val FORBIDDEN_MESSAGE = "এই কাজের অনুমতি নেই। আপনার ভূমিকায় প্রবেশাধিকার নেই।"
        const val UNAUTHORIZED_MESSAGE = "সেশন শেষ হয়েছে। আবার লগইন করুন।"
        const val RETRY_LABEL = "আবার চেষ্টা করুন"
        const val LOGIN_LABEL = "লগইন করুন"

        /** Map a thrown error to a renderable [ScreenState]. */
        fun ofThrowable(error: Throwable?, fallbackMessage: String = DEFAULT_ERROR_MESSAGE): ScreenState {
            if (error == null) return Error(fallbackMessage)
            if (error is HttpException) {
                return when (error.code) {
                    HTTP_UNAUTHORIZED -> Unauthorized
                    HTTP_FORBIDDEN -> Forbidden
                    else -> Error(error.message?.takeIf { it.isNotBlank() } ?: fallbackMessage)
                }
            }
            // Retrofit's own HttpException (raw service errors) maps the same way.
            if (error is RetrofitHttpException) {
                return when (error.code()) {
                    HTTP_UNAUTHORIZED -> Unauthorized
                    HTTP_FORBIDDEN -> Forbidden
                    else -> Error(error.message?.takeIf { it.isNotBlank() } ?: fallbackMessage)
                }
            }
            if (error is IOException) return Offline
            return Error(error.message?.takeIf { it.isNotBlank() } ?: fallbackMessage)
        }

        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
    }
}
