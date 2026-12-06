package com.aliftools.admin.ui.screens.orders

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.ErrorStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.SectionLabel
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.OrderDetailUiState
import com.aliftools.admin.ui.viewmodel.OrderDetailViewModel
import com.aliftools.admin.util.BiometricHelper

@Composable
fun OrderDetailScreen(
    orderId: Int,
    onBack: () -> Unit,
    viewModel: OrderDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    var adminNote by remember(orderId) { mutableStateOf("") }
    var showApproveConfirm by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var showDetachConfirm by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = queryFileName(context.contentResolver, uri) ?: "deliverable"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                viewModel.attachFile(name, mime, bytes)
            } else {
                viewModel.showSnack("ফাইল পড়া যায়নি।")
            }
        }
    }

    LaunchedEffect(orderId) {
        viewModel.load(orderId)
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
        title = "অর্ডার #$orderId",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(
                onClick = { viewModel.load(orderId) },
                enabled = uiState !is OrderDetailUiState.Loading,
            ) {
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

            when (val current = uiState) {
                is OrderDetailUiState.Loading -> ListSkeleton(count = 4)

                is OrderDetailUiState.Error -> ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.load(orderId) },
                )

                is OrderDetailUiState.Loaded -> {
                    val data = current.payload
                    val order = (data["order"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                    val user = data["user"] as? Map<*, *>
                    val metadata = (data["metadata"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                    val resultEntries = (data["resultEntries"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()
                    val status = order["status"]?.toString().orEmpty()
                    val canDecide = data["canDecide"] as? Boolean ?: false
                    val isOpen = data["isOpen"] as? Boolean ?: false
                    val claimerName = data["claimerName"]?.toString()
                    val approverName = data["approverName"]?.toString()
                    val hasFile = data["hasFile"] as? Boolean ?: false
                    val fileName = data["fileName"]?.toString()
                    val fileSize = data["fileSize"]?.toString()

                    PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = { viewModel.load(orderId) },
                        modifier = Modifier.weight(1f),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                AdminCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            IconTile(icon = Icons.Default.ShoppingBag, contentDescription = null)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = order["reference"]?.toString() ?: "অর্ডার #$orderId",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "৳${order["amount"] ?: "0"}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            StatusBadge(
                                                label = bengaliStatusLabel(status),
                                                tone = toneForStatus(status),
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        KeyValueRow("অর্ডার আইডি", "#$orderId")
                                        KeyValueRow("তৈরি হয়েছে", order["created_at"]?.toString() ?: "-")
                                        claimerName?.let { KeyValueRow("দখলদার", it) }
                                        approverName?.let { KeyValueRow("অনুমোদনকারী", it) }
                                        order["admin_note"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                                            KeyValueRow("অ্যাডমিন নোট", it)
                                        }
                                    }
                                }
                            }

                            if (!canDecide) {
                                item {
                                    AdminCard(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f),
                                    ) {
                                        Text(
                                            text = "এই অর্ডারটি ${claimerName ?: "অন্য একজন অ্যাডমিন"} রিভিউয়ের জন্য ধরে আছেন (শুধুমাত্র দেখার মোড)।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    }
                                }
                            }

                            user?.let { u ->
                                item {
                                    SectionLabel("গ্রাহকের তথ্য")
                                    Spacer(Modifier.height(4.dp))
                                    AdminCard {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                IconTile(icon = Icons.Default.Person, contentDescription = null, size = 36.dp)
                                                Column {
                                                    Text(
                                                        text = u["full_name"]?.toString()?.takeIf { it.isNotBlank() }
                                                            ?: u["username"]?.toString()
                                                            ?: "-",
                                                        style = MaterialTheme.typography.titleSmall,
                                                    )
                                                    Text(
                                                        text = "@${u["username"] ?: "-"} · ${u["phone"] ?: "-"}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val formFields = (metadata["form"] as? Map<*, *>)
                                ?: metadata.filterKeys { it.toString() !in setOf("result", "form") }
                            if (formFields.isNotEmpty() || resultEntries.isNotEmpty()) {
                                item {
                                    SectionLabel("জমা দেওয়া তথ্য ও ফলাফল")
                                    Spacer(Modifier.height(4.dp))
                                    AdminCard {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            formFields.forEach { (k, v) ->
                                                if (k != null && v != null && v.toString().isNotBlank()) {
                                                    KeyValueRow(k.toString(), v.toString())
                                                }
                                            }
                                            resultEntries.forEach { entry ->
                                                val label = entry["label"]?.toString() ?: entry["key"]?.toString() ?: "-"
                                                val value = entry["value"]?.toString() ?: "-"
                                                KeyValueRow(label, value)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                SectionLabel("ডেলিভারেবল ফাইল")
                                Spacer(Modifier.height(4.dp))
                                AdminCard {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (hasFile) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                IconTile(icon = Icons.Default.Description, contentDescription = null, size = 38.dp)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = fileName ?: "সংযুক্ত ফাইল",
                                                        style = MaterialTheme.typography.titleSmall,
                                                    )
                                                    fileSize?.let {
                                                        Text(
                                                            text = it,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                if (canDecide) {
                                                    IconButton(
                                                        onClick = { showDetachConfirm = true },
                                                        enabled = !busy,
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "ফাইল সরান",
                                                            tint = MaterialTheme.colorScheme.error,
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "কোনো ডেলিভারেবল ফাইল সংযুক্ত নেই।",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (canDecide) {
                                            OutlinedButton(
                                                onClick = { filePicker.launch("*/*") },
                                                enabled = !busy,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = MaterialTheme.shapes.small,
                                            ) {
                                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(if (hasFile) "নতুন ফাইল প্রতিস্থাপন করুন" else "ফাইল সংযুক্ত করুন")
                                            }
                                        }
                                    }
                                }
                            }

                            if (canDecide) {
                                item {
                                    SectionLabel("অপারেটর সিদ্ধান্ত")
                                    Spacer(Modifier.height(4.dp))
                                    AdminCard {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = adminNote,
                                                onValueChange = { adminNote = it },
                                                label = { Text("অ্যাডমিন নোট (ঐচ্ছিক)") },
                                                modifier = Modifier.fillMaxWidth(),
                                                enabled = !busy,
                                                minLines = 2,
                                                shape = MaterialTheme.shapes.small,
                                            )

                                            if (isOpen) {
                                                Text(
                                                    text = "সংবেদনশীল সিদ্ধান্তের আগে নিশ্চিতকরণ দেখানো হবে।",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Button(
                                                        onClick = { showApproveConfirm = true },
                                                        enabled = !busy,
                                                        modifier = Modifier.weight(1f),
                                                        shape = MaterialTheme.shapes.small,
                                                    ) {
                                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("অনুমোদন")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { showRejectDialog = true },
                                                        enabled = !busy,
                                                        modifier = Modifier.weight(1f),
                                                        shape = MaterialTheme.shapes.small,
                                                        colors = ButtonDefaults.outlinedButtonColors(
                                                            contentColor = MaterialTheme.colorScheme.error,
                                                        ),
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("বাতিল / রিফান্ড")
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = "এই অর্ডারের চূড়ান্ত সিদ্ধান্ত নেওয়া হয়েছে।",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }

                                            if (isOpen && (status != "processing" || status == "review")) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    if (status != "processing") {
                                                        OutlinedButton(
                                                            onClick = { viewModel.setStatus("processing", adminNote.trim()) },
                                                            enabled = !busy,
                                                            modifier = Modifier.weight(1f),
                                                            shape = MaterialTheme.shapes.small,
                                                        ) {
                                                            Text("প্রসেসিং করুন")
                                                        }
                                                    }
                                                    if (status == "review") {
                                                        OutlinedButton(
                                                            onClick = viewModel::release,
                                                            enabled = !busy,
                                                            modifier = Modifier.weight(1f),
                                                            shape = MaterialTheme.shapes.small,
                                                        ) {
                                                            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("ক্লেইম ছাড়ুন")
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
            }
        }
    }

    if (showApproveConfirm) {
        ConfirmActionDialog(
            title = "অর্ডার অনুমোদন করবেন?",
            message = "অর্ডার #$orderId সম্পন্ন হিসেবে চিহ্নিত হবে এবং পেআউট আপনার ব্যালেন্সে যোগ হবে।",
            confirmLabel = "অনুমোদন করুন",
            onConfirm = {
                showApproveConfirm = false
                runWithBiometric { viewModel.approve(adminNote.trim()) }
            },
            onDismiss = { showApproveConfirm = false },
        )
    }

    if (showRejectDialog) {
        RejectOrderDialog(
            busy = busy,
            onDismiss = { showRejectDialog = false },
            onConfirm = { targetStatus, reason ->
                showRejectDialog = false
                runWithBiometric { viewModel.reject(targetStatus, reason, adminNote.trim()) }
            },
        )
    }

    if (showDetachConfirm) {
        ConfirmActionDialog(
            title = "ফাইল সরিয়ে ফেলবেন?",
            message = "সংযুক্ত ডেলিভারেবল ফাইলটি মুছে ফেলা হবে।",
            confirmLabel = "সরিয়ে ফেলুন",
            destructive = true,
            onConfirm = {
                showDetachConfirm = false
                viewModel.detachFile()
            },
            onDismiss = { showDetachConfirm = false },
        )
    }
}

@Composable
private fun RejectOrderDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (status: String, reason: String) -> Unit,
) {
    var status by remember { mutableStateOf("cancelled") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("অর্ডার বাতিল ও রিফান্ড") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "বাতিল বা ব্যর্থ করলে অর্ডারের টাকা গ্রাহকের ব্যালেন্সে ফেরত যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "cancelled",
                        onClick = { status = "cancelled" },
                        label = { Text("বাতিল") },
                    )
                    FilterChip(
                        selected = status == "failed",
                        onClick = { status = "failed" },
                        label = { Text("ব্যর্থ") },
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("কারণ (আবশ্যক)") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    minLines = 2,
                    shape = MaterialTheme.shapes.small,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(status, reason.trim()) },
                enabled = !busy && reason.isNotBlank(),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text("নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("ফিরে যান") }
        },
    )
}

private fun queryFileName(resolver: android.content.ContentResolver, uri: Uri): String? {
    return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}
