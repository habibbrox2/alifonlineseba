package com.aliftools.admin.ui.screens.orders

import androidx.biometric.BiometricManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.aliftools.admin.data.model.AdminOrder
import com.aliftools.admin.ui.components.AdminBottomBar
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminTab
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.OrdersViewModel
import com.aliftools.admin.util.BiometricHelper

// Backend semantics: scope=all -> unclaimed queue, mine -> claimed by me, taken -> all rows.
// "" maps to "all" so the default chip is selected on first load.
private val SCOPES = listOf("" to "মুক্ত কাজ", "mine" to "আমার কাজ", "taken" to "সব অর্ডার")

/** Bulk settle targets — StatusPresenter::REQUEST_STATUSES. */
private val SETTLE_STATUSES = listOf(
    "pending" to "পেন্ডিং",
    "processing" to "প্রসেসিং",
    "completed" to "সম্পন্ন",
    "failed" to "ব্যর্থ",
    "cancelled" to "বাতিল",
)

private val QUICK_ACTIONS = listOf(
    "processing" to "প্রসেসিং",
    "completed" to "সম্পন্ন",
    "cancelled" to "বাতিল",
    "failed" to "ব্যর্থ",
)

@Composable
fun OrdersScreen(
    onBack: () -> Unit,
    onOpenOrder: (Int) -> Unit = {},
    onSelectTab: ((AdminTab) -> Unit)? = null,
    viewModel: OrdersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val selected by viewModel.selected.collectAsState()
    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    var pendingBulkStatus by remember { mutableStateOf<String?>(null) }

    fun runWithBiometric(onAuthed: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = onAuthed, onFailure = {})
        } else {
            onAuthed()
        }
    }

    PagedListView(
        title = "অর্ডার",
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
        filters = SCOPES,
        searchPlaceholder = "অর্ডার আইডি, সার্ভিস বা ইউজার খুঁজুন…",
        bottomBar = {
            if (selected.isNotEmpty()) {
                SettleBar(
                    count = selected.size,
                    busy = busy,
                    onSettle = { status -> pendingBulkStatus = status },
                    onClear = viewModel::clearSelection,
                )
            } else if (onSelectTab != null) {
                AdminBottomBar(current = AdminTab.Orders, onSelect = onSelectTab)
            }
        },
        itemKey = { it.id },
    ) { order ->
        OrderRow(
            order = order,
            checked = order.id in selected,
            onOpen = { onOpenOrder(order.id) },
            onToggle = { viewModel.toggleSelected(order.id) },
            onAction = { status ->
                runWithBiometric { viewModel.settleSelectedStatus(order.id, status) }
            },
            busy = busy,
        )
    }

    pendingBulkStatus?.let { status ->
        val label = bengaliStatusLabel(status)
        ConfirmActionDialog(
            title = "বাল্ক সেটেল নিশ্চিত করুন",
            message = "নির্বাচিত ${selected.size} টি অর্ডারের স্ট্যাটাস \"$label\" হিসেবে সেটেল করতে চান?",
            confirmLabel = "নিশ্চিত করুন",
            destructive = status == "failed" || status == "cancelled",
            onConfirm = {
                pendingBulkStatus = null
                runWithBiometric { viewModel.settleSelected(status) }
            },
            onDismiss = { pendingBulkStatus = null },
        )
    }
}

@Composable
private fun OrderRow(
    order: AdminOrder,
    checked: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onAction: (String) -> Unit,
    busy: Boolean,
) {
    val borderColor = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = if (checked) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    AdminCard(
        containerColor = containerColor,
        borderColor = borderColor,
        onClick = onOpen,
    ) {
        Column(modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = { onToggle() })
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#${order.id} · ${order.service ?: "সার্ভিস"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(
                            label = bengaliStatusLabel(order.status),
                            tone = toneForStatus(order.status),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = listOfNotNull(
                                order.username?.takeIf { it.isNotBlank() },
                                order.phone?.takeIf { it.isNotBlank() },
                            ).joinToString(" · ").ifBlank { "ইউজার #${order.userId}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = order.claimedByName?.let { "ধরা: $it" } ?: "মালিকহীন",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (order.claimedByName != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    order.createdAt?.takeIf { it.isNotBlank() }?.let { created ->
                        Text(
                            text = created,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            val availableActions = QUICK_ACTIONS.filter { it.first != order.status.lowercase() }
            if (availableActions.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableActions.forEach { (status, label) ->
                        OutlinedButton(
                            onClick = { onAction(status) },
                            enabled = !busy,
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettleBar(
    count: Int,
    busy: Boolean,
    onSettle: (String) -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$count টি অর্ডার নির্বাচিত",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onClear, enabled = !busy) {
                        Text("নির্বাচন মুছুন")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SETTLE_STATUSES.forEach { (value, label) ->
                        FilledTonalButton(
                            onClick = { onSettle(value) },
                            enabled = !busy,
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
