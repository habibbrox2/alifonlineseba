package com.aliftools.admin.ui.screens.recharges

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.aliftools.admin.data.model.AdminTopup
import com.aliftools.admin.ui.components.AdminBottomBar
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminTab
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.RechargesViewModel
import com.aliftools.admin.util.BiometricHelper

private val STATUS_CHIPS = listOf(
    "" to "সব",
    "pending" to "পেন্ডিং",
    "review" to "রিভিউ",
    "approved" to "অনুমোদিত",
    "rejected" to "বাতিল",
)

@Composable
fun RechargesScreen(
    onBack: () -> Unit,
    onNavigateToReceipt: (Int) -> Unit = {},
    onSelectTab: ((AdminTab) -> Unit)? = null,
    viewModel: RechargesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val detail by viewModel.detail.collectAsState()
    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    fun runWithBiometric(onAuthed: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = onAuthed, onFailure = {})
        } else {
            onAuthed()
        }
    }

    PagedListView(
        title = "রিচার্জ",
        state = state,
        onBack = onBack,
        showBack = onSelectTab == null,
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
        showSearch = false,
        bottomBar = {
            if (onSelectTab != null) {
                AdminBottomBar(current = AdminTab.Recharges, onSelect = onSelectTab)
            }
        },
        itemKey = { it.id },
    ) { row ->
        RechargeRow(row = row, onClick = { viewModel.openDetail(row) })
    }

    detail?.let { row ->
        RechargeDetailDialog(
            row = row,
            busy = busy,
            onDismiss = viewModel::closeDetail,
            onApprove = { runWithBiometric { viewModel.approve(row) } },
            onReject = { note -> viewModel.reject(row, note) },
            onReceipt = {
                viewModel.closeDetail()
                onNavigateToReceipt(row.id)
            },
        )
    }
}

@Composable
private fun RechargeRow(row: AdminTopup, onClick: () -> Unit) {
    AdminCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = Icons.Default.AccountBalanceWallet,
                contentDescription = null,
                size = 42.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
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
                        row.username?.takeIf { it.isNotBlank() },
                        row.phone?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { "রিচার্জ #${row.id}" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        row.method?.takeIf { it.isNotBlank() },
                        row.reference?.takeIf { it.isNotBlank() },
                        row.senderNumber?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { "বিবরণ নেই" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                row.createdAt?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RechargeDetailDialog(
    row: AdminTopup,
    busy: Boolean,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onReceipt: () -> Unit,
) {
    var note by remember(row.id) { mutableStateOf("") }
    var rejecting by remember(row.id) { mutableStateOf(false) }
    val actionable = row.status == "pending" || row.status == "review"

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("রিচার্জ #${row.id}")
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
                KeyValueRow("ইউজার", row.username ?: "-")
                KeyValueRow("ফোন", row.phone ?: "-")
                KeyValueRow("পরিমাণ", "৳${row.amount}", valueColor = MaterialTheme.colorScheme.primary)
                KeyValueRow("মাধ্যম", row.method ?: "-")
                KeyValueRow("প্রেরক নম্বর", row.senderNumber ?: "-", monospace = true)
                KeyValueRow("রেফারেন্স / TrxID", row.reference ?: "-", monospace = true)
                KeyValueRow("নোট", row.note ?: "-")
                KeyValueRow("তারিখ", row.createdAt ?: "-")

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = onReceipt,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("রিসিপ্ট দেখুন")
                }

                if (actionable && !rejecting) {
                    Text(
                        text = "অনুমোদন বা বাতিল করার আগে তথ্য ভালোভাবে যাচাই করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (actionable && rejecting) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("বাতিলের কারণ (আবশ্যক)") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        minLines = 2,
                        shape = MaterialTheme.shapes.small,
                    )
                } else if (!actionable) {
                    Text(
                        text = "এই রিকোয়েস্টের সিদ্ধান্ত ইতিমধ্যে নেওয়া হয়েছে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            when {
                actionable && rejecting -> Button(
                    onClick = { onReject(note.trim()) },
                    enabled = !busy && note.isNotBlank(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("বাতিল নিশ্চিত") }

                actionable -> Button(
                    onClick = onApprove,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                ) { Text("অনুমোদন করুন") }

                else -> Button(
                    onClick = onDismiss,
                    shape = MaterialTheme.shapes.small,
                ) { Text("বন্ধ") }
            }
        },
        dismissButton = {
            if (actionable) {
                if (rejecting) {
                    TextButton(onClick = { rejecting = false }, enabled = !busy) {
                        Text("ফিরে যান")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onDismiss, enabled = !busy) { Text("বন্ধ") }
                        TextButton(
                            onClick = { rejecting = true },
                            enabled = !busy,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) { Text("বাতিল করুন") }
                    }
                }
            }
        },
    )
}
