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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.design.ConfirmSheet
import com.aliftools.admin.ui.components.design.ConfirmTone
import com.aliftools.admin.ui.components.design.ScreenStateView
import com.aliftools.admin.ui.components.design.SectionHeader
import com.aliftools.admin.ui.components.design.StatusPill
import com.aliftools.admin.ui.model.ScreenState
import com.aliftools.admin.ui.theme.AlifAdminTheme
import com.aliftools.admin.ui.viewmodel.CategoriesViewModel
import com.aliftools.admin.util.BiometricHelper
import com.aliftools.admin.util.BiometricReauth

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel(),
    onUnauthorized: () -> Unit = {},
) {
    val rows by viewModel.rows.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val screenState by viewModel.screenState.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    var name by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var pendingUpdate by remember { mutableStateOf<CategoryUpdate?>(null) }
    var pendingBiometricFallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }
    val activity = context as? FragmentActivity

    fun reauthenticate(onSuccess: () -> Unit) {
        biometric.requireReauth(
            activity = activity,
            onSuccess = onSuccess,
            onFallback = { pendingBiometricFallback = onSuccess },
            onFailure = viewModel::showSnack,
        )
    }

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
                    SectionHeader(title = "নতুন ক্যাটাগরি যোগ করুন")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("নাম") },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    )
                    OutlinedTextField(
                        value = slug,
                        onValueChange = { slug = it },
                        label = { Text("স্লাগ") },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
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
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("যোগ করুন")
                    }
                }
            }

            when {
                screenState is ScreenState.Unauthorized -> ScreenStateView(
                    state = ScreenState.Unauthorized,
                    modifier = Modifier.fillMaxWidth(),
                    onLogin = onUnauthorized,
                )

                screenState is ScreenState.Forbidden -> ScreenStateView(
                    state = ScreenState.Forbidden,
                    modifier = Modifier.fillMaxWidth(),
                )

                screenState is ScreenState.Offline -> ScreenStateView(
                    state = ScreenState.Offline,
                    modifier = Modifier.fillMaxWidth(),
                    onRetry = viewModel::load,
                )

                screenState is ScreenState.Error -> ScreenStateView(
                    state = screenState as ScreenState.Error,
                    modifier = Modifier.fillMaxWidth(),
                    onRetry = viewModel::load,
                )

                loading && rows.isEmpty() -> ScreenStateView(
                    state = ScreenState.Loading,
                    modifier = Modifier.fillMaxWidth(),
                )

                else -> {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val displayRows = rows
                            .mapNotNull { row -> rowId(row)?.let { id -> CategoryRow(id = id, source = row) } }
                            .distinctBy { it.id }

                        if (displayRows.isEmpty()) {
                            item {
                                ScreenStateView(
                                    state = ScreenState.Empty(
                                        message = ScreenState.DEFAULT_EMPTY_MESSAGE,
                                        actionLabel = ScreenState.RETRY_LABEL,
                                    ),
                                    onRetry = viewModel::load,
                                    onEmptyAction = viewModel::load,
                                )
                            }
                        }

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
                                        Text(
                                            text = title,
                                            modifier = Modifier.semantics { heading() },
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        StatusPill(status = status.ifBlank { null })
                                    }
                                    Row {
                                        IconButton(
                                            onClick = { editing = row },
                                            enabled = !busy,
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা করুন")
                                        }
                                        IconButton(
                                            onClick = { if (id > 0) viewModel.toggle(id) },
                                            enabled = !busy,
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Default.ToggleOff, contentDescription = "স্ট্যাটাস টগল করুন")
                                        }
                                        IconButton(
                                            onClick = { if (id > 0) viewModel.delete(id) },
                                            enabled = !busy,
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "মুছুন")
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

    editing?.let { row ->
        EditCategoryDialog(
            row = row,
            busy = busy,
            onDismiss = { editing = null },
            onSave = { id, nameValue, icon, description, accent, sortOrder, status ->
                editing = null
                pendingUpdate = CategoryUpdate(
                    id = id,
                    name = nameValue,
                    icon = icon,
                    description = description,
                    accent = accent,
                    sortOrder = sortOrder,
                    status = status,
                )
            },
        )
    }

    pendingUpdate?.let { update ->
        ConfirmSheet(
            title = "ক্যাটাগরি সংরক্ষণ করবেন?",
            confirmLabel = "সংরক্ষণ করুন",
            message = "ক্যাটাগরির তথ্য পরিবর্তন হবে। বায়োমেট্রিক দিয়ে আবার নিশ্চিত করুন। সার্ভার চূড়ান্ত অনুমোদন করবে।",
            tone = ConfirmTone.Warn,
            busy = busy,
            onConfirm = {
                pendingUpdate = null
                reauthenticate {
                    viewModel.update(
                        id = update.id,
                        name = update.name,
                        icon = update.icon,
                        description = update.description,
                        accent = update.accent,
                        sortOrder = update.sortOrder,
                        status = update.status,
                    )
                }
            },
            onDismiss = { pendingUpdate = null },
        )
    }

    pendingBiometricFallback?.let { onConfirm ->
        ConfirmSheet(
            title = BiometricReauth.BIOMETRIC_FALLBACK_TITLE,
            confirmLabel = BiometricReauth.BIOMETRIC_FALLBACK_CONFIRM_LABEL,
            message = BiometricReauth.BIOMETRIC_FALLBACK_MESSAGE,
            tone = ConfirmTone.Warn,
            busy = busy,
            onConfirm = {
                pendingBiometricFallback = null
                onConfirm()
            },
            onDismiss = { pendingBiometricFallback = null },
        )
    }
}

private data class CategoryRow(val id: Int, val source: Map<String, Any?>)

private data class CategoryUpdate(
    val id: Int,
    val name: String,
    val icon: String,
    val description: String,
    val accent: String,
    val sortOrder: Int,
    val status: String,
)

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
        title = { Text("ক্যাটাগরি সম্পাদনা", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("নাম") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("আইকন") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("বিবরণ") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    enabled = !busy,
                )
                OutlinedTextField(
                    value = accent,
                    onValueChange = { accent = it },
                    label = { Text("অ্যাকসেন্ট") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { input -> sortOrder = input.filter { it in '0'..'9' } },
                    label = { Text("সর্ট অর্ডার") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = "স্ট্যাটাস" },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(id, name.trim(), icon.trim(), description.trim(), accent.trim(), sortOrder.toIntOrNull() ?: 0, status) },
                enabled = !busy && name.isNotBlank(),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) { Text("সংরক্ষণ করুন") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) { Text("বাতিল") }
        },
    )
}

@Preview(name = "Categories", showBackground = true, fontScale = 2.0f)
@Composable
private fun CategoriesScreenPreview() {
    AlifAdminTheme {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("ক্যাটাগরি", style = MaterialTheme.typography.titleSmall)
                    StatusPill("active")
                }
            }
        }
    }
}

@Preview(name = "EditCategoryDialog", showBackground = true, fontScale = 2.0f)
@Composable
private fun EditCategoryDialogPreview() {
    AlifAdminTheme {
        EditCategoryDialog(
            row = mapOf("id" to 1, "name" to "বিকাশ", "status" to "active"),
            busy = false,
            onDismiss = {},
            onSave = { _, _, _, _, _, _, _ -> },
        )
    }
}
