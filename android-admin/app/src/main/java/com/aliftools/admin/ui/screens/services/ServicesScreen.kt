package com.aliftools.admin.ui.screens.services

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.ServicesViewModel

private val TRASH_FILTERS = listOf(
    "exclude" to "সক্রিয় তালিকা",
    "all" to "সব",
    "only" to "ট্র্যাশ",
)

@Composable
fun ServicesScreen(
    onBack: () -> Unit,
    viewModel: ServicesViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val trashedCount by viewModel.trashedCount.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    var query by remember { mutableStateOf("") }
    var trashedFilter by remember { mutableStateOf("exclude") }
    var showCreate by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var deleteCandidate by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var confirmRestoreAll by remember { mutableStateOf(false) }

    val filtered = remember(rows, query) {
        if (query.isBlank()) rows
        else rows.filter { row ->
            row["name"]?.toString()?.contains(query, ignoreCase = true) == true
        }
    }

    AdminScaffold(
        title = "সার্ভিস",
        subtitle = if (rows.isNotEmpty()) "মোট ${filtered.size} টি" else null,
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            if (trashedFilter == "only" && trashedCount > 0) {
                IconButton(onClick = { confirmRestoreAll = true }, enabled = !busy) {
                    Icon(Icons.Default.RestoreFromTrash, contentDescription = "সব রিস্টোর")
                }
            }
            IconButton(onClick = { showCreate = true }, enabled = !busy) {
                Icon(Icons.Default.Add, contentDescription = "নতুন সার্ভিস")
            }
            IconButton(onClick = { viewModel.load(trashedFilter) }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "নতুন সার্ভিস যোগ করুন")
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
                        placeholder = { Text("সার্ভিসের নাম খুঁজুন…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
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
                    )
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TRASH_FILTERS.forEach { (value, label) ->
                            val chipLabel = if (value == "only" && trashedCount > 0) {
                                "$label ($trashedCount)"
                            } else {
                                label
                            }
                            FilterChip(
                                selected = trashedFilter == value,
                                onClick = {
                                    if (trashedFilter != value) {
                                        trashedFilter = value
                                        viewModel.load(value)
                                    }
                                },
                                label = { Text(chipLabel) },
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
                onRefresh = { viewModel.load(trashedFilter) },
                modifier = Modifier.weight(1f),
            ) {
                when {
                    loading && rows.isEmpty() -> ListSkeleton()

                    filtered.isEmpty() -> EmptyStateView(
                        title = "কোনো সার্ভিস পাওয়া যায়নি",
                        icon = Icons.Default.DesignServices,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = { viewModel.load(trashedFilter) },
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = filtered,
                                key = { (it["id"] as? Number)?.toInt() ?: it.hashCode() },
                            ) { row ->
                                val id = (row["id"] as? Number)?.toInt() ?: 0
                                val title = row["name"]?.toString().orEmpty()
                                val status = row["status"]?.toString() ?: "inactive"
                                val price = row["price"]?.toString().orEmpty()
                                val trashed = row["deleted_at"] != null
                                val active = status.equals("active", ignoreCase = true)

                                AdminCard(onClick = { editingRow = row }) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        IconTile(
                                            icon = Icons.Default.DesignServices,
                                            contentDescription = null,
                                            size = 40.dp,
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = title.ifBlank { "#$id" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (price.isNotBlank()) {
                                                    Text(
                                                        text = "৳$price",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                StatusBadge(
                                                    label = bengaliStatusLabel(status),
                                                    tone = toneForStatus(status),
                                                )
                                                if (trashed) {
                                                    StatusBadge(
                                                        label = "ট্র্যাশে",
                                                        tone = com.aliftools.admin.ui.components.StatusTone.Pending,
                                                    )
                                                }
                                            }
                                        }
                                        if (trashed) {
                                            IconButton(
                                                onClick = { if (id > 0) viewModel.restore(id) },
                                                enabled = !busy && id > 0,
                                            ) {
                                                Icon(
                                                    Icons.Default.Restore,
                                                    contentDescription = "ফিরিয়ে আনুন",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { editingRow = row },
                                                enabled = !busy && id > 0,
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা")
                                            }
                                            Switch(
                                                checked = active,
                                                onCheckedChange = { if (id > 0) viewModel.toggle(id) },
                                                enabled = !busy && id > 0,
                                            )
                                            IconButton(
                                                onClick = { if (id > 0) deleteCandidate = id to title },
                                                enabled = !busy && id > 0,
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "ট্র্যাশে পাঠান",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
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

    if (showCreate) {
        val defaultCat = (categories.firstOrNull()?.get("id") as? Number)?.toInt() ?: 0
        ServiceFormDialog(
            title = "নতুন সার্ভিস",
            categories = categories,
            initialCategoryId = defaultCat,
            busy = busy,
            onDismiss = { showCreate = false },
            onSubmit = { catId, name, price, desc, sort, status ->
                showCreate = false
                viewModel.create(catId, name, price, desc, sort, status)
            },
        )
    }

    editingRow?.let { row ->
        val id = (row["id"] as? Number)?.toInt() ?: 0
        ServiceFormDialog(
            title = "সার্ভিস সম্পাদনা",
            categories = categories,
            initialCategoryId = (row["category_id"] as? Number)?.toInt() ?: 0,
            initialName = row["name"]?.toString().orEmpty(),
            initialPrice = row["price"]?.toString() ?: "0",
            initialDescription = row["description"]?.toString().orEmpty(),
            initialSortOrder = (row["sort_order"] as? Number)?.toInt() ?: 0,
            initialStatus = row["status"]?.toString() ?: "active",
            busy = busy,
            onDismiss = { editingRow = null },
            onSubmit = { catId, name, price, desc, sort, status ->
                editingRow = null
                if (id > 0) {
                    viewModel.update(id, catId, name, price, desc, sort, status)
                }
            },
        )
    }

    deleteCandidate?.let { (id, name) ->
        ConfirmActionDialog(
            title = "সার্ভিস ট্র্যাশে পাঠাবেন?",
            message = "\"$name\" সার্ভিসটি ট্র্যাশে পাঠানো হবে (পরে ফিরিয়ে আনা যাবে)।",
            confirmLabel = "ট্র্যাশে পাঠান",
            destructive = true,
            onConfirm = {
                deleteCandidate = null
                viewModel.delete(id)
            },
            onDismiss = { deleteCandidate = null },
        )
    }

    if (confirmRestoreAll) {
        ConfirmActionDialog(
            title = "সব সার্ভিস ফিরিয়ে আনবেন?",
            message = "ট্র্যাশে থাকা সব সার্ভিস ফিরিয়ে আনা হবে।",
            confirmLabel = "সব রিস্টোর",
            onConfirm = {
                confirmRestoreAll = false
                viewModel.restoreAll()
            },
            onDismiss = { confirmRestoreAll = false },
        )
    }
}

@Composable
private fun ServiceFormDialog(
    title: String,
    categories: List<Map<String, Any?>>,
    initialCategoryId: Int,
    initialName: String = "",
    initialPrice: String = "0",
    initialDescription: String = "",
    initialSortOrder: Int = 0,
    initialStatus: String = "active",
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        categoryId: Int,
        name: String,
        price: String,
        description: String,
        sortOrder: Int,
        status: String,
    ) -> Unit,
) {
    var categoryId by remember { mutableStateOf(initialCategoryId) }
    var name by remember { mutableStateOf(initialName) }
    var price by remember { mutableStateOf(initialPrice) }
    var description by remember { mutableStateOf(initialDescription) }
    var sortOrderText by remember { mutableStateOf(initialSortOrder.toString()) }
    var status by remember { mutableStateOf(initialStatus) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("সার্ভিসের নাম") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (categories.isNotEmpty()) {
                    Text(
                        text = "ক্যাটাগরি",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            val cid = (cat["id"] as? Number)?.toInt() ?: 0
                            val cname = cat["name"]?.toString() ?: "#$cid"
                            FilterChip(
                                selected = categoryId == cid,
                                onClick = { categoryId = cid },
                                label = { Text(cname) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("মূল্য (৳)") },
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("বিবরণ (ঐচ্ছিক)") },
                    minLines = 2,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("সর্ট অর্ডার") },
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "active",
                        onClick = { status = "active" },
                        label = { Text("সক্রিয়") },
                    )
                    FilterChip(
                        selected = status == "inactive",
                        onClick = { status = "inactive" },
                        label = { Text("নিষ্ক্রিয়") },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        categoryId,
                        name.trim(),
                        price.trim().ifBlank { "0" },
                        description.trim(),
                        sortOrderText.toIntOrNull() ?: 0,
                        status,
                    )
                },
                enabled = !busy && name.isNotBlank() && categoryId > 0,
                shape = MaterialTheme.shapes.small,
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("বাতিল") }
        },
    )
}
