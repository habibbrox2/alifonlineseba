package com.aliftools.admin.ui.screens.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.viewmodel.CategoriesViewModel

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    var name by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Map<String, Any?>?>(null) }

    AdminScaffold(
        title = "ক্যাটাগরি",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "নতুন ক্যাটাগরি যোগ করুন", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("নাম") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = slug,
                        onValueChange = { slug = it },
                        label = { Text("স্লাগ") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                viewModel.create(name, slug.ifBlank { name.lowercase().replace(" ", "-") })
                                name = ""
                                slug = ""
                            }
                        },
                        enabled = !busy,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("যোগ করুন")
                    }
                }
            }

            if (loading) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val displayRows = rows
                    .mapNotNull { row -> rowId(row)?.let { id -> CategoryRow(id = id, source = row) } }
                    .distinctBy { it.id }
                items(displayRows, key = { it.id }) { entry ->
                    val row = entry.source
                    val id = entry.id
                    val title = row["name"]?.toString() ?: ""
                    val status = row["status"]?.toString() ?: ""
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = title, style = MaterialTheme.typography.titleSmall)
                                Text(text = "স্ট্যাটাস: $status", style = MaterialTheme.typography.bodySmall)
                            }
                            Row {
                                IconButton(
                                    onClick = { editing = row },
                                    enabled = !busy,
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা করুন")
                                }
                                IconButton(onClick = { if (id > 0) viewModel.toggle(id) }, enabled = !busy) {
                                    Icon(Icons.Default.ToggleOff, contentDescription = "টগল")
                                }
                                IconButton(onClick = { if (id > 0) viewModel.delete(id) }, enabled = !busy) {
                                    Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { row ->
        EditCategoryDialog(
            row = row,
            busy = busy,
            onDismiss = { editing = null },
            onSave = { id, nameValue, icon, description, accent, sortOrder, status ->
                viewModel.update(id, nameValue, icon, description, accent, sortOrder, status)
                editing = null
            },
        )
    }
}

private data class CategoryRow(val id: Int, val source: Map<String, Any?>)

private fun rowId(row: Map<String, Any?>): Int? =
    ((row["id"] as? Number)?.toInt() ?: (row["id"] as? String)?.toIntOrNull())?.takeIf { it > 0 }

@Composable
private fun EditCategoryDialog(
    row: Map<String, Any?>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (id: Int, name: String, icon: String, description: String, accent: String, sortOrder: Int, status: String) -> Unit,
) {
    val id = rowId(row) ?: 0
    var name by remember(row) { mutableStateOf(row["name"]?.toString() ?: "") }
    var icon by remember(row) { mutableStateOf(row["icon"]?.toString() ?: "grid") }
    var description by remember(row) { mutableStateOf(row["description"]?.toString() ?: "") }
    var accent by remember(row) { mutableStateOf(row["accent"]?.toString() ?: "blue") }
    var sortOrder by remember(row) { mutableStateOf(row["sort_order"]?.toString() ?: "0") }
    var status by remember(row) { mutableStateOf(row["status"]?.toString() ?: "active") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("ক্যাটাগরি সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("নাম") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("আইকন") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("বিবরণ") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                )
                OutlinedTextField(
                    value = accent,
                    onValueChange = { accent = it },
                    label = { Text("অ্যাকসেন্ট") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { input -> sortOrder = input.filter { it in '0'..'9' } },
                    label = { Text("সর্ট অর্ডার") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (status == "active") "সক্রিয়" else "নিষ্ক্রিয়",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = status == "active",
                        onCheckedChange = { status = if (it) "active" else "inactive" },
                        enabled = !busy,
                        modifier = Modifier.semantics { contentDescription = "স্ট্যাটাস" },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(id, name.trim(), icon.trim(), description.trim(), accent.trim(), sortOrder.toIntOrNull() ?: 0, status) },
                enabled = !busy && name.isNotBlank(),
            ) { Text("সংরক্ষণ করুন") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("বাতিল") }
        },
    )
}
