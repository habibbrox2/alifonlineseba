package com.aliftools.admin.ui.screens.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.aliftools.admin.ui.viewmodel.CategoriesViewModel
import com.aliftools.admin.util.asIntOrNull

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    var showCreate by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var deleteCandidate by remember { mutableStateOf<Pair<Int, String>?>(null) }

    AdminScaffold(
        title = "ক্যাটাগরি",
        subtitle = if (rows.isNotEmpty()) "মোট ${rows.size} টি" else null,
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = { showCreate = true }, enabled = !busy) {
                Icon(Icons.Default.Add, contentDescription = "নতুন ক্যাটাগরি")
            }
            IconButton(onClick = viewModel::load, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "নতুন ক্যাটাগরি যোগ করুন")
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

            PullToRefreshBox(
                isRefreshing = loading && rows.isNotEmpty(),
                onRefresh = viewModel::load,
                modifier = Modifier.weight(1f),
            ) {
                when {
                    loading && rows.isEmpty() -> ListSkeleton()

                    rows.isEmpty() -> EmptyStateView(
                        title = "কোনো ক্যাটাগরি নেই",
                        subtitle = "নতুন ক্যাটাগরি তৈরি করতে + বাটনে ট্যাপ করুন।",
                        icon = Icons.Default.Category,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = viewModel::load,
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = rows,
                                key = { it["id"].asIntOrNull() ?: it.hashCode() },
                            ) { row ->
                                val id = row["id"].asIntOrNull() ?: 0
                                val title = row["name"]?.toString().orEmpty()
                                val slug = row["slug"]?.toString().orEmpty()
                                val status = row["status"]?.toString() ?: "inactive"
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
                                            icon = Icons.Default.Category,
                                            contentDescription = null,
                                            size = 40.dp,
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                StatusBadge(
                                                    label = bengaliStatusLabel(status),
                                                    tone = toneForStatus(status),
                                                )
                                                if (slug.isNotBlank()) {
                                                    Text(
                                                        text = slug,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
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
                                                contentDescription = "মুছুন",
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

    if (showCreate) {
        CategoryFormDialog(
            title = "নতুন ক্যাটাগরি",
            busy = busy,
            showSlug = true,
            showStatus = false,
            onDismiss = { showCreate = false },
            onSubmit = { name, slug, description, sortOrder, _ ->
                showCreate = false
                viewModel.create(name, slug, description, sortOrder)
            },
        )
    }

    editingRow?.let { row ->
        val id = row["id"].asIntOrNull() ?: 0
        CategoryFormDialog(
            title = "ক্যাটাগরি সম্পাদনা",
            initialName = row["name"]?.toString().orEmpty(),
            initialSlug = row["slug"]?.toString().orEmpty(),
            initialDescription = row["description"]?.toString().orEmpty(),
            initialSortOrder = row["sort_order"].asIntOrNull() ?: 0,
            initialStatus = row["status"]?.toString() ?: "active",
            busy = busy,
            showSlug = false,
            showStatus = true,
            onDismiss = { editingRow = null },
            onSubmit = { name, _, description, sortOrder, status ->
                editingRow = null
                if (id > 0) {
                    viewModel.update(id, name, description, sortOrder, status)
                }
            },
        )
    }

    deleteCandidate?.let { (id, name) ->
        ConfirmActionDialog(
            title = "ক্যাটাগরি মুছবেন?",
            message = "\"$name\" ক্যাটাগরিটি মুছে ফেলা হবে।",
            confirmLabel = "মুছে ফেলুন",
            destructive = true,
            onConfirm = {
                deleteCandidate = null
                viewModel.delete(id)
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}

@Composable
private fun CategoryFormDialog(
    title: String,
    initialName: String = "",
    initialSlug: String = "",
    initialDescription: String = "",
    initialSortOrder: Int = 0,
    initialStatus: String = "active",
    busy: Boolean,
    showSlug: Boolean,
    showStatus: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, slug: String, description: String, sortOrder: Int, status: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var slug by remember { mutableStateOf(initialSlug) }
    var description by remember { mutableStateOf(initialDescription) }
    var sortOrderText by remember { mutableStateOf(initialSortOrder.toString()) }
    var status by remember { mutableStateOf(initialStatus) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ক্যাটাগরির নাম") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showSlug) {
                    OutlinedTextField(
                        value = slug,
                        onValueChange = { slug = it },
                        label = { Text("স্লাগ (ঐচ্ছিক)") },
                        placeholder = { Text("স্বয়ংক্রিয়ভাবে তৈরি হবে") },
                        singleLine = true,
                        enabled = !busy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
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
                if (showStatus) {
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalSlug = slug.trim().ifBlank {
                        name.trim().lowercase().replace(Regex("\\s+"), "-")
                    }
                    onSubmit(
                        name.trim(),
                        finalSlug,
                        description.trim(),
                        sortOrderText.toIntOrNull() ?: 0,
                        status,
                    )
                },
                enabled = !busy && name.isNotBlank(),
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
