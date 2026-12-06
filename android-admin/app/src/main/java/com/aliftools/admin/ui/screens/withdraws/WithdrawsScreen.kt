package com.aliftools.admin.ui.screens.withdraws

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.model.AdminWithdraw
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.WithdrawsViewModel
import com.aliftools.admin.util.BiometricHelper

private val STATUS_CHIPS = listOf(
    "" to "সব",
    "pending" to "পেন্ডিং",
    "review" to "রিভিউ",
    "approved" to "অনুমোদিত",
    "rejected" to "বাতিল",
)

@Composable
fun WithdrawsScreen(
    onBack: () -> Unit,
    viewModel: WithdrawsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val detail by viewModel.detail.collectAsState()

    PagedListView(
        title = "উত্তোলন",
        state = state,
        onBack = onBack,
        onRefresh = viewModel::reload,
        onLoadMore = viewModel::loadMore,
        onSearch = viewModel::search,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::retry,
        busy = busy,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        onFilterChange = viewModel::onFilterChange,
        filters = STATUS_CHIPS,
        searchPlaceholder = "ইউজারনেম বা ফোন খুঁজুন…",
        itemKey = { it.id },
    ) { row ->
        WithdrawRow(row = row, onClick = { viewModel.openDetail(row) })
    }

    detail?.let { row ->
        val context2 = LocalContext.current
        val biometric = remember { BiometricHelper(context2.applicationContext) }
        WithdrawDetailDialog(
            row = row,
            busy = busy,
            onDismiss = viewModel::closeDetail,
            onApprove = {
                val activity = context2 as? FragmentActivity
                if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
                    biometric.showPrompt(activity, onSuccess = { viewModel.approve(row) }, onFailure = {})
                } else {
                    viewModel.approve(row)
                }
            },
            onReject = { reason -> viewModel.reject(row, reason) },
            onClaim = { viewModel.claim(row) },
            onRelease = { viewModel.release(row) },
        )
    }
}

@Composable
private fun WithdrawRow(row: AdminWithdraw, onClick: () -> Unit) {
    AdminCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = Icons.Default.Payments,
                contentDescription = null,
                size = 42.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "৳${row.amount}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    StatusBadge(
                        label = bengaliStatusLabel(row.status),
                        tone = toneForStatus(row.status),
                    )
                }
                Text(
                    text = listOfNotNull(
                        row.username ?: "অ্যাডমিন #${row.adminId}",
                        row.phone?.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = row.createdAt ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = row.reviewedAt?.let { "রিভিউ: $it" } ?: "রিভিউ বাকি",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun WithdrawDetailDialog(
    row: AdminWithdraw,
    busy: Boolean,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onClaim: () -> Unit,
    onRelease: () -> Unit,
) {
    var reason by remember(row.id) { mutableStateOf("") }
    var rejecting by remember(row.id) { mutableStateOf(false) }

    val open = row.status == "pending" || row.status == "review"

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("উত্তোলন #${row.id}")
                StatusBadge(
                    label = bengaliStatusLabel(row.status),
                    tone = toneForStatus(row.status),
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeyValueRow("অ্যাডমিন", row.username ?: "#${row.adminId}")
                KeyValueRow("ফোন", row.phone ?: "-", monospace = true)
                KeyValueRow("পরিমাণ", "৳${row.amount}", valueColor = MaterialTheme.colorScheme.primary)
                KeyValueRow("বর্তমান ব্যালেন্স", "৳${row.adminBalance}")
                KeyValueRow("তারিখ", row.createdAt ?: "-")
                KeyValueRow("রিভিউয়ার", row.reviewedBy?.let { "#$it" } ?: "-")

                if (open && !rejecting) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onClaim,
                            enabled = !busy && row.status == "pending",
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ধরুন")
                        }
                        OutlinedButton(
                            onClick = onRelease,
                            enabled = !busy && row.status == "review",
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ছাড়ুন")
                        }
                    }
                    OutlinedButton(
                        onClick = { rejecting = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text("বাতিল করুন (রিফান্ড)")
                    }
                }

                if (open && rejecting) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("বাতিলের কারণ (আবশ্যক)") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        minLines = 2,
                        shape = MaterialTheme.shapes.small,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "বাতিল করলে উত্তোলনের টাকা অ্যাডমিনের ব্যালেন্সে ফেরত যাবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                !open -> Button(
                    onClick = onDismiss,
                    shape = MaterialTheme.shapes.small,
                ) { Text("বন্ধ") }

                rejecting -> Button(
                    onClick = { onReject(reason.trim()) },
                    enabled = !busy && reason.isNotBlank(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("বাতিল নিশ্চিত") }

                else -> Button(
                    onClick = onApprove,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                ) { Text("অনুমোদন করুন") }
            }
        },
        dismissButton = {
            if (open) {
                if (rejecting) {
                    TextButton(onClick = { rejecting = false }, enabled = !busy) {
                        Text("ফিরে যান")
                    }
                } else {
                    TextButton(onClick = onDismiss, enabled = !busy) {
                        Text("বন্ধ")
                    }
                }
            }
        },
    )
}
