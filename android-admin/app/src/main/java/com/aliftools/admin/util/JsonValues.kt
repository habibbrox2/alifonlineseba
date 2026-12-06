package com.aliftools.admin.util

/**
 * Reads an integer out of a raw JSON map value.
 *
 * Gson hands JSON numbers back as [Double], but the admin API is backed by
 * PDO/MySQL, which serialises every column as a string (`"id": "12"`,
 * `"sort_order": "1"`). Both shapes must read the same: otherwise an id
 * silently becomes 0 and every row action that depends on it disables itself.
 */
fun Any?.asIntOrNull(): Int? = when (this) {
    is Number -> toInt()
    is String -> toIntOrNull() ?: toDoubleOrNull()?.toInt()
    else -> null
}
