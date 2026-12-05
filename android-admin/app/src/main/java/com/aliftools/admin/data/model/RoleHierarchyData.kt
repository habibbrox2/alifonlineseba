package com.aliftools.admin.data.model

/** `GET /api/admin/role-hierarchy` — sorted rank map plus the server defaults. */
data class RoleHierarchyData(
    val ranks: Map<String, Int> = emptyMap(),
    val defaultRanks: Map<String, Int> = emptyMap(),
)

/** `GET /api/admin/permissions-matrix`. */
data class PermissionsMatrixData(
    /** role -> permission category -> action -> granted. */
    val matrix: Map<String, Map<String, Map<String, Boolean>>> = emptyMap(),
    val ranks: Map<String, Int> = emptyMap(),
    /** permission category key -> Bengali label. */
    val categories: Map<String, String> = emptyMap(),
)
