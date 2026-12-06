package com.aliftools.admin.ui.screens.referrals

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.ReferralsViewModel
import com.aliftools.admin.util.BiometricHelper

private val STATUS_CHIPS = listOf(
    "" to "সব",
    "pending" to "পেন্ডিং",
    "paid" to "পরিশোধিত",
    "rejected" to "বাতিল",
)

@Composable
fun ReferralsScreen(
    onBack: () -> Unit,
    viewModel: ReferralsViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    var statusFilter by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var selectedRow by remember { mutableStateOf<Map<String, Any?>?>(null) }

    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    val rows = (data["rows"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
    val total = (data["total"] as? Number)?.toInt() ?: 0
    val perPage = (data["perPage"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 20
    val stats = data["stats"] as? Map<*, *>

    fun reload(newPage: Int = page) {
        page = newPage
        viewModel.load(page = newPage, status = statusFilter, query = query)
    }

    fun runWithBiometric(onAuthed: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = onAuthed, onFailure = {})
        } else {
            onAuthed()
        }
    }

    AdminScaffold(
        title = "রেফারেল",
        subtitle = if (total > 0) "মোট $total টি রেফারেল" else null,
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = { reload(1) }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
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
                    modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        placeholder = { Text("কোড, ইউজারনেম বা ফোন খুঁজুন…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    query = ""
                                    reload(1)
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "মুছুন")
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            reload(1)
                        }),
                    )
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        STATUS_CHIPS.forEach { (value, label) ->
                            FilterChip(
                                selected = statusFilter == value,
                                onClick = {
                                    if (statusFilter != value) {
                                        statusFilter = value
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
                        title = "কোনো রেফারেল রেকর্ড নেই",
                        subtitle = "ইউজার রেফারেল ও যোগ্য রিচার্জের তথ্য এখানে দেখা যাবে।",
                        icon = Icons.Default.GroupAdd,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = { reload(1) },
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            stats?.let { st ->
                                item(key = "stats") {
                                    AdminCard(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            StatMini("মোট", (st["total"] ?: 0).toString())
                                            StatMini("পেন্ডিং", (st["pending"] ?: 0).toString())
                                            StatMini("পরিশোধিত", (st["paid"] ?: 0).toString())
                                            StatMini("বাতিল", (st["rejected"] ?: 0).toString())
                                        }
                                    }
                                }
                            }

                            items(rows) { row ->
                                ReferralRowCard(row = row, onClick = { selectedRow = row })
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

    selectedRow?.let { row ->
        val id = (row["id"] as? Number)?.toInt() ?: 0
        if (id > 0) {
            ReferralActionDialog(
                row = row,
                busy = busy,
                onDismiss = { selectedRow = null },
                onPay = { note ->
                    selectedRow = null
                    runWithBiometric { viewModel.pay(id, note) }
                },
                onReject = { reason ->
                    selectedRow = null
                    runWithBiometric { viewModel.reject(id, reason) }
                },
                onReset = {
                    selectedRow = null
                    viewModel.reset(id)
                },
            )
        }
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReferralRowCard(row: Map<String, Any?>, onClick: () -> Unit) {
    val referrer = row["referrer_name"]?.toString()
        ?: row["referrer"]?.toString()
        ?: row["username"]?.toString()
        ?: "#${row["id"]}"
    val referee = row["referee_name"]?.toString()?.takeIf { it.isNotBlank() }
    val code = row["code"]?.toString()?.takeIf { it.isNotBlank() }
    val status = row["status"]?.toString() ?: "pending"
    val completed = (row["completed_count"] as? Number)?.toInt() ?: 0
    val required = (row["required_count"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
    val bonus = row["paid_referrer_amount"]?.toString() ?: row["referrer_amount"]?.toString()
    val createdAt = row["created_at"]?.toString()

    AdminCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = Icons.Default.GroupAdd,
                contentDescription = null,
                size = 40.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (referee != null) "$referrer → $referee" else referrer,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(
                        label = bengaliStatusLabel(status),
                        tone = toneForStatus(status),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = listOfNotNull(
                            code?.let { "কোড: $it" },
                            bonus?.let { "বোনাস: ৳$it" },
                        ).joinToString(" · ").ifBlank { "অগ্রগতি: $completed/$required" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$completed / $required",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                LinearProgressIndicator(
                    progress = { (completed.toFloat() / required.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )

                createdAt?.takeIf { it.isNotBlank() }?.let {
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
private fun ReferralActionDialog(
    row: Map<String, Any?>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPay: (String) -> Unit,
    onReject: (String) -> Unit,
    onReset: () -> Unit,
) {
    val id = (row["id"] as? Number)?.toInt() ?: 0
    val status = row["status"]?.toString() ?: "pending"
    var noteOrReason by remember(id) { mutableStateOf("") }
    var rejecting by remember(id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("রেফারেল #$id") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyValueRow("রেফারার", row["referrer_name"]?.toString() ?: "-")
                KeyValueRow("রেফারি", row["referee_name"]?.toString() ?: "-")
                KeyValueRow("কোড", row["code"]?.toString() ?: "-", monospace = true)
                KeyValueRow("অগ্রগতি", "${row["completed_count"] ?: 0} / ${row["required_count"] ?: 1}")
                KeyValueRow("স্ট্যাটাস", bengaliStatusLabel(status))
                row["admin_note"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                    KeyValueRow("নোট", it)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (status == "pending") {
                    OutlinedTextField(
                        value = noteOrReason,
                        onValueChange = { noteOrReason = it },
                        label = { Text(if (rejecting) "বাতিলের কারণ (আবশ্যক)" else "অ্যাডমিন নোট (ঐচ্ছিক)") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        shape = MaterialTheme.shapes.small,
                    )
                    if (!rejecting) {
                        OutlinedButton(
                            onClick = { rejecting = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) { Text("বাতিল করুন") }
                    }
                } else if (status == "rejected") {
                    OutlinedButton(
                        onClick = onReset,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    ) { Text("পেন্ডিং অবস্থায় ফেরান") }
                }
            }
        },
        confirmButton = {
            when {
                status == "pending" && rejecting -> Button(
                    onClick = { onReject(noteOrReason.trim()) },
                    enabled = !busy && noteOrReason.isNotBlank(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("বাতিল নিশ্চিত") }

                status == "pending" -> Button(
                    onClick = { onPay(noteOrReason.trim()) },
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                ) { Text("বোনাস পরিশোধ করুন") }

                else -> Button(
                    onClick = onDismiss,
                    shape = MaterialTheme.shapes.small,
                ) { Text("বন্ধ") }
            }
        },
        dismissButton = {
            if (status == "pending") {
                TextButton(
                    onClick = { if (rejecting) rejecting = false else onDismiss() },
                    enabled = !busy,
                ) { Text(if (rejecting) "ফিরে যান" else "বন্ধ") }
            }
        },
    )
}
