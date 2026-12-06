package com.aliftools.admin.util

/**
 * Parse numeric API values that may arrive as JSON numbers or as PDO/MySQL
 * numeric strings. Returns null when the value is absent or not numeric.
 */
fun Any?.asIntOrNull(): Int? = when (this) {
    is Number -> this.toInt()
    is String -> this.trim().toDoubleOrNull()?.toInt()
    else -> null
}

fun Any?.asLongOrNull(): Long? = when (this) {
    is Number -> this.toLong()
    is String -> this.trim().toDoubleOrNull()?.toLong()
    else -> null
}
