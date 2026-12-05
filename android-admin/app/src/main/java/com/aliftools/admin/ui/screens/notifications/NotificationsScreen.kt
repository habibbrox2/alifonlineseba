package com.aliftools.admin.ui.screens.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.model.AdminNotification
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.design.ConfirmSheet
import com.aliftools.admin.ui.components.design.ConfirmTone
import com.aliftools.admin.ui.components.design.StatusPill
import com.aliftools.admin.ui.theme.AlifAdminTheme
import com.aliftools.admin.ui.viewmodel.NotificationsViewModel

private val STATUS_CHIPS = listOf(
    "" to "সব",
    "queued" to "কিউ",
    "processing" to "চলছে",
    "sent" to "পাঠানো",
    "dead" to "ডেড",
)

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
    onUnauthorized: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    var pendingAction by remember { mutableStateOf<PendingNotificationAction?>(null) }

    PagedListView(
        title = "নোটিফিকেশন কিউ",
        state = state,
        onBack = onBack,
        onRefresh = viewModel::reload,
        onLoadMore = viewModel::loadMore,
        onSearch = viewModel::search,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::retry,
        onUnauthorized = onUnauthorized,
        busy = busy,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        onFilterChange = viewModel::onFilterChange,
        filters = STATUS_CHIPS,
        showSearch = false,
        itemKey = { it.id },
        emptyText = "কোনো নোটিফিকেশন নেই",
    ) { row ->
        NotificationRow(
            row = row,
            busy = busy,
            onRetry = { pendingAction = PendingNotificationAction(NotificationActionKind.Retry, row) },
            onDelete = { pendingAction = PendingNotificationAction(NotificationActionKind.Delete, row) },
        )
    }

    pendingAction?.let { pending ->
        when (pending.kind) {
            NotificationActionKind.Retry -> ConfirmSheet(
                title = "নোটিফিকেশন আবার চালাবেন?",
                confirmLabel = "আবার চালান",
                message = "ডেড-লেটার নোটিফিকেশনটি আবার কিউতে পাঠানো হবে।",
                tone = ConfirmTone.Warn,
                busy = busy,
                onConfirm = {
                    pendingAction = null
                    viewModel.retry(pending.row)
                },
                onDismiss = { pendingAction = null },
            )

            NotificationActionKind.Delete -> ConfirmSheet(
                title = "নোটিফিকেশন মুছে ফেলবেন?",
                confirmLabel = "মুছে ফেলুন",
                message = "এই নোটিফিকেশনটি কিউ থেকে মুছে ফেলা হবে।",
                tone = ConfirmTone.Danger,
                busy = busy,
                onConfirm = {
                    pendingAction = null
                    viewModel.delete(pending.row)
                },
                onDismiss = { pendingAction = null },
            )
        }
    }
}

@Composable
private fun NotificationRow(row: AdminNotification, busy: Boolean, onRetry: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.event ?: "#${row.id}",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                StatusPill(status = row.status.ifBlank { null })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listOfNotNull(
                        row.channel,
                        row.attempts?.let { "চেষ্টা $it" },
                        row.createdAt,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    if (row.status == "dead") {
                        TextButton(
                            onClick = onRetry,
                            enabled = !busy,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("আবার চালান", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (row.status == "sent" || row.status == "dead") {
                        TextButton(
                            onClick = onDelete,
                            enabled = !busy,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("মুছে ফেলুন", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            row.lastError?.takeIf { it.isNotBlank() }?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private enum class NotificationActionKind { Retry, Delete }

private data class PendingNotificationAction(
    val kind: NotificationActionKind,
    val row: AdminNotification,
)

@Preview(name = "NotificationRow", showBackground = true, fontScale = 2.0f)
@Composable
private fun NotificationRowPreview() {
    AlifAdminTheme {
        NotificationRow(
            row = AdminNotification(
                id = 1,
                event = "notification.send",
                channel = "push",
                status = "dead",
                attempts = 3,
                createdAt = "2026-12-05",
                lastError = "ব্যর্থ",
            ),
            busy = false,
            onRetry = {},
            onDelete = {},
        )
    }
}
