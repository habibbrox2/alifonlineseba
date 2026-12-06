package com.aliftools.admin.ui.screens.ledger

import androidx.biometric.BiometricManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.LedgerViewModel
import com.aliftools.admin.util.BiometricHelper
import com.aliftools.admin.util.asIntOrNull

private val TYPE_LABELS = mapOf(
    "" to "সব ধরন",
    "order_credit" to "অর্ডার আয়",
    "withdraw" to "উত্তোলন",
    "withdraw_refund" to "উত্তোলন রিফান্ড",
    "topup" to "রিচার্জ",
    "order_debit" to "অর্ডার খরচ",
    "order_refund" to "অর্ডার ফেরত",
    "referral_bonus" to "রেফারেল বোনাস",
    "adjustment" to "সমন্বয়",
)

private val METHODS = listOf(
    "bkash" to "bKash",
    "nagad" to "Nagad",
    "rocket" to "Rocket",
    "bank" to "ব্যাংক",
)

@Composable
fun LedgerScreen(
    onBack: () -> Unit,
    viewModel: LedgerViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val role by viewModel.role.collectAsState(initial = null)
    val isSuperAdmin = role?.contains("super", ignoreCase = true) == true

    var scope by remember { mutableStateOf("me") }
    var selectedType by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var showWithdrawDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    val rows = (data["rows"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
    val balance = data["balance"]?.toString()
    val total = data["total"].asIntOrNull() ?: 0
    val perPage = (data["perPage"].asIntOrNull() ?: 20).coerceAtLeast(1)
    val hasOpenWithdrawal = data["hasOpenWithdrawal"] as? Boolean ?: false
    val minAmount = data["minAmount"]?.toString() ?: "10"

    fun reload(newPage: Int = page) {
        page = newPage
        viewModel.load(page = newPage, scope = scope, type = selectedType, query = query)
    }

    AdminScaffold(
        title = "লেজার ও লেনদেন",
        subtitle = if (total > 0) "মোট $total টি এন্ট্রি" else null,
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = { reload(1) }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showWithdrawDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Payments, contentDescription = "উত্তোলন অনুরোধ")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isSuperAdmin && scope == "all") {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            placeholder = { Text("রেফারেন্স বা ইউজারনেম খুঁজুন…") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                Row {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = {
                                            query = ""
                                            reload(1)
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "মুছুন")
                                        }
                                    }
                                    IconButton(onClick = { reload(1) }) {
                                        Icon(Icons.Default.Search, contentDescription = "খুঁজুন")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val scopeOptions = if (isSuperAdmin) {
                            listOf("me" to "আমার লেজার", "all" to "সব লেজার")
                        } else {
                            listOf("me" to "আমার লেজার")
                        }
                        scopeOptions.forEach { (value, label) ->
                            FilterChip(
                                selected = scope == value,
                                onClick = {
                                    if (scope != value) {
                                        scope = value
                                        reload(1)
                                    }
                                },
                                label = { Text(label) },
                                shape = MaterialTheme.shapes.small,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TYPE_LABELS.forEach { (value, label) ->
                            FilterChip(
                                selected = selectedType == value,
                                onClick = {
                                    if (selectedType != value) {
                                        selectedType = value
                                        reload(1)
                                    }
                                },
                                label = { Text(label) },
                                shape = MaterialTheme.shapes.small,
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = loading && rows.isNotEmpty(),
                onRefresh = { reload(page) },
                modifier = Modifier.weight(1f),
            ) {
                when {
                    loading && rows.isEmpty() -> ListSkeleton()

                    rows.isEmpty() -> EmptyStateView(
                        title = "কোনো লেজার এন্ট্রি নেই",
                        subtitle = "এই ফিল্টারে কোনো লেনদেন পাওয়া যায়নি।",
                        icon = Icons.Default.AccountBalanceWallet,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = { reload(1) },
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (balance != null) {
                                item(key = "balance-summary") {
                                    AdminCard(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "বর্তমান ব্যালেন্স",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = "৳$balance",
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                if (hasOpenWithdrawal) {
                                                    StatusBadge(
                                                        label = "চলমান উত্তোলন অনুরোধ আছে",
                                                        tone = com.aliftools.admin.ui.components.StatusTone.Pending,
                                                    )
                                                }
                                            }
                                            FilledTonalButton(
                                                onClick = { showWithdrawDialog = true },
                                                enabled = !busy && !hasOpenWithdrawal,
                                                shape = MaterialTheme.shapes.small,
                                            ) {
                                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("উত্তোলন")
                                            }
                                        }
                                    }
                                }
                            }

                            items(rows) { row ->
                                LedgerRowCard(row)
                            }

                            if (total > perPage) {
                                item(key = "pagination") {
                                    val totalPages = ((total + perPage - 1) / perPage).coerceAtLeast(1)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FilledTonalButton(
                                            onClick = { reload((page - 1).coerceAtLeast(1)) },
                                            enabled = page > 1 && !loading,
                                            shape = MaterialTheme.shapes.small,
                                        ) { Text("পূর্ববর্তী") }
                                        Text(
                                            text = "পৃষ্ঠা $page / $totalPages",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        FilledTonalButton(
                                            onClick = { reload(page + 1) },
                                            enabled = page < totalPages && !loading,
                                            shape = MaterialTheme.shapes.small,
                                        ) { Text("পরবর্তী") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWithdrawDialog) {
        WithdrawRequestDialog(
            minAmount = minAmount,
            busy = busy,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amount, method, accountDetails, note ->
                val activity = context as? FragmentActivity
                val send = {
                    viewModel.requestWithdraw(amount, method, accountDetails, note) {
                        showWithdrawDialog = false
                    }
                }
                if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
                    biometric.showPrompt(activity, onSuccess = send, onFailure = {})
                } else {
                    send()
                }
            },
        )
    }
}

@Composable
private fun WithdrawRequestDialog(
    minAmount: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amount: String, method: String, accountDetails: String, note: String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("bkash") }
    var accountDetails by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("উত্তোলন অনুরোধ") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "সর্বনিম্ন পরিমাণ: ৳$minAmount। অনুরোধ জমা দিলে ব্যালেন্স থেকে তাৎক্ষণিক হোল্ড হবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    METHODS.forEach { (value, label) ->
                        FilterChip(
                            selected = method == value,
                            onClick = { method = value },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("পরিমাণ (৳)") },
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = accountDetails,
                    onValueChange = { accountDetails = it },
                    label = { Text("অ্যাকাউন্ট / মোবাইল নম্বর") },
                    minLines = 2,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amount, method, accountDetails, note) },
                enabled = !busy && amount.isNotBlank() && accountDetails.isNotBlank(),
                shape = MaterialTheme.shapes.small,
            ) { Text("অনুরোধ পাঠান") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("বাতিল") }
        },
    )
}

@Composable
private fun LedgerRowCard(row: Map<String, Any?>) {
    val direction = row["direction"]?.toString()?.lowercase().orEmpty()
    val isCredit = direction == "credit"
    val amount = row["amount"]?.toString() ?: "0"
    val status = row["status"]?.toString()
    val title = row["description"]?.toString()?.takeIf { it.isNotBlank() }
        ?: row["type"]?.toString()?.takeIf { it.isNotBlank() }
        ?: "#${row["id"]}"
    val userOrAdmin = row["user_name"]?.toString()?.takeIf { it.isNotBlank() }
        ?: row["admin_name"]?.toString()?.takeIf { it.isNotBlank() }
    val reference = row["reference"]?.toString()?.takeIf { it.isNotBlank() }
    val before = row["balance_before"]?.toString()
    val after = row["balance_after"]?.toString()
    val createdAt = row["created_at"]?.toString()

    AdminCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = if (isCredit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                contentDescription = null,
                containerColor = if (isCredit) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                tint = if (isCredit) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                size = 40.dp,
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
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = (if (isCredit) "+৳" else if (direction == "debit") "-৳" else "৳") + amount,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCredit) {
                            MaterialTheme.colorScheme.primary
                        } else if (direction == "debit") {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                val meta = listOfNotNull(userOrAdmin, reference).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (before != null && after != null) "৳$before → ৳$after" else (createdAt ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!status.isNullOrBlank()) {
                        StatusBadge(
                            label = bengaliStatusLabel(status),
                            tone = toneForStatus(status),
                        )
                    }
                }
            }
        }
    }
}
