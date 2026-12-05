package com.aliftools.admin.ui.screens.permissions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.model.PermissionsMatrixData
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.design.ErrorState
import com.aliftools.admin.ui.viewmodel.PermissionsMatrixUiState
import com.aliftools.admin.ui.viewmodel.PermissionsMatrixViewModel

private val ROLE_LABELS = mapOf(
    "superadmin" to "সুপারএডমিন",
    "admin" to "এডমিন",
    "staff" to "স্টাফ",
    "user" to "ইউজার",
)

@Composable
fun PermissionsMatrixScreen(
    onBack: () -> Unit,
    viewModel: PermissionsMatrixViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snack by viewModel.snack.collectAsState()

    AdminScaffold(
        title = "পারমিশন ম্যাট্রিক্স",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
    ) { padding ->
        when (val s = state) {
            is PermissionsMatrixUiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }
            }

            is PermissionsMatrixUiState.Error -> {
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    ErrorState(message = s.message, onRetry = viewModel::load)
                }
            }

            is PermissionsMatrixUiState.Success -> {
                PermissionsMatrixContent(
                    data = s.data,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
}

@Composable
private fun PermissionsMatrixContent(data: PermissionsMatrixData, modifier: Modifier = Modifier) {
    val categories = data.categories.entries.sortedBy { it.key }
    val roles = data.matrix.keys.sortedByDescending { data.ranks[it] ?: 0 }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(roles, key = { it }) { role ->
            RolePermissionsCard(
                roleLabel = ROLE_LABELS[role] ?: role,
                rank = data.ranks[role],
                permissions = data.matrix[role].orEmpty(),
                categories = categories,
            )
        }
    }
}

@Composable
private fun RolePermissionsCard(
    roleLabel: String,
    rank: Int?,
    permissions: Map<String, Map<String, Boolean>>,
    categories: List<Map.Entry<String, String>>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "পদক্ষেপ ${rank ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            categories.forEach { (categoryKey, categoryLabel) ->
                val actions = permissions[categoryKey].orEmpty()
                if (actions.isNotEmpty()) {
                    CategoryPermissions(
                        categoryLabel = categoryLabel,
                        actions = actions,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPermissions(
    categoryLabel: String,
    actions: Map<String, Boolean>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = categoryLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .semantics(mergeDescendants = true) { contentDescription = "$categoryLabel পারমিশন" },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            actions.entries.sortedBy { it.key }.forEach { (action, granted) ->
                PermissionCell(
                    label = actionLabel(action),
                    granted = granted,
                )
            }
        }
    }
}

@Composable
private fun PermissionCell(label: String, granted: Boolean) {
    val ink = if (granted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Box(
        modifier = Modifier
            .width(96.dp)
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: " + if (granted) "অনুমোদিত" else "অনুমোদিত নয়"
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.Remove,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else ink,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (granted) "হ্যাঁ" else "না",
                style = MaterialTheme.typography.labelSmall,
                color = ink,
            )
        }
    }
}

private fun actionLabel(action: String): String = action.replace('_', ' ')
