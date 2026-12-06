package com.aliftools.admin.ui.screens.permissions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.SectionLabel
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.StatusTone
import com.aliftools.admin.ui.viewmodel.PermissionsMatrixViewModel
import com.aliftools.admin.util.asIntOrNull

@Composable
fun PermissionsMatrixScreen(
    onBack: () -> Unit,
    viewModel: PermissionsMatrixViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val snack by viewModel.snack.collectAsState()

    val roles = (data["roles"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
    val roleLabels = (data["roleLabels"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val roleRanks = (data["roleRanks"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val categoryLabels = (data["categoryLabels"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val actionLabels = (data["actionLabels"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val matrix = (data["matrix"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()

    var selectedRole by remember { mutableStateOf("") }

    LaunchedEffect(roles) {
        if (selectedRole.isBlank() && roles.isNotEmpty()) {
            selectedRole = roles.first()
        }
    }

    AdminScaffold(
        title = "পারমিশন ম্যাট্রিক্স",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = viewModel::load, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (roles.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        roles.forEach { role ->
                            val label = roleLabels[role]?.toString() ?: role
                            val rank = roleRanks[role].asIntOrNull()
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(if (rank != null) "$label ($rank)" else label) },
                                shape = MaterialTheme.shapes.small,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = loading && data.isNotEmpty(),
                onRefresh = viewModel::load,
                modifier = Modifier.weight(1f),
            ) {
                val rolePerms = (matrix[selectedRole] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                when {
                    loading && data.isEmpty() -> ListSkeleton(count = 4)

                    roles.isEmpty() || rolePerms.isEmpty() -> EmptyStateView(
                        title = "কোনো পারমিশন ডেটা নেই",
                        icon = Icons.Default.Security,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = viewModel::load,
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                AdminCard(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        IconTile(icon = Icons.Default.Security, contentDescription = null)
                                        Column {
                                            Text(
                                                text = roleLabels[selectedRole]?.toString() ?: selectedRole,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "সার্ভারের রোল-ভিত্তিক অনুমোদনের তালিকা",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            rolePerms.entries.forEach { (catObj, actionsObj) ->
                                val catKey = catObj?.toString().orEmpty()
                                val actions = (actionsObj as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                                if (catKey.isNotBlank() && actions.isNotEmpty()) {
                                    item(key = "cat-$selectedRole-$catKey") {
                                        SectionLabel(categoryLabels[catKey]?.toString() ?: catKey)
                                        AdminCard {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                val entries = actions.entries.toList()
                                                entries.forEachIndexed { idx, (actionObj, grantedObj) ->
                                                    val actionKey = actionObj?.toString().orEmpty()
                                                    val granted = grantedObj as? Boolean ?: false
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = actionLabels[actionKey]?.toString() ?: actionKey,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                        StatusBadge(
                                                            label = if (granted) "অনুমোদিত" else "নিষিদ্ধ",
                                                            tone = if (granted) StatusTone.Positive else StatusTone.Negative,
                                                        )
                                                    }
                                                    if (idx < entries.lastIndex) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
