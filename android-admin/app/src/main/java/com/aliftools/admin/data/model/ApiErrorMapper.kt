package com.aliftools.admin.data.model

import org.json.JSONArray
import org.json.JSONObject

/** Backend `{success,message,data,errors}` error envelope reduced to a message + field errors. */
data class ApiErrorInfo(
    val message: String?,
    val errors: Map<String, List<String>> = emptyMap(),
)

object ApiErrorMapper {

    /** Parse a raw error body. Returns empty info on blank or non-JSON input. */
    fun parse(errorBody: String?): ApiErrorInfo {
        if (errorBody.isNullOrBlank()) return ApiErrorInfo(message = null)
        return try {
            val json = JSONObject(errorBody)
            ApiErrorInfo(
                message = json.optString("message").takeIf { it.isNotBlank() },
                errors = parseErrors(json.optJSONObject("errors")),
            )
        } catch (_: Exception) {
            ApiErrorInfo(message = null)
        }
    }

    /** Map backend `errors` into a single readable Bengali-friendly line list. */
    fun errorsToMessage(errors: Map<String, List<String>>?, fallback: String? = null): String? {
        val list = errors.orEmpty().entries
            .flatMap { (field, messages) ->
                messages.filter { it.isNotBlank() }.map { message -> "$field: $message" }
            }
        if (list.isNotEmpty()) return list.joinToString("\n")
        return fallback?.takeIf { it.isNotBlank() }
    }

    private fun parseErrors(errors: JSONObject?): Map<String, List<String>> {
        if (errors == null) return emptyMap()
        val result = mutableMapOf<String, List<String>>()
        val keys = errors.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = errors.opt(key)
            val messages = when (value) {
                is JSONArray -> buildList {
                    for (i in 0 until value.length()) {
                        value.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                is String -> if (value.isNotBlank()) listOf(value) else emptyList()
                is Number -> listOf(value.toString())
                is Boolean -> listOf(value.toString())
                else -> emptyList()
            }
            if (messages.isNotEmpty()) result[key] = messages
        }
        return result
    }
}
