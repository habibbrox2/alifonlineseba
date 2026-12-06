package com.aliftools.admin.ui.screens.rolehierarchy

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.SectionLabel
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.StatusTone
import com.aliftools.admin.ui.viewmodel.RoleHierarchyViewModel
import com.aliftools.admin.util.BiometricHelper
import com.aliftools.admin.util.asIntOrNull

private val ROLE_ORDER = listOf("superadmin", "admin", "staff", "user")

@Composable
fun RoleHierarchyScreen(
    onBack: () -> Unit,
    viewModel: RoleHierarchyViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    val ranks = (data["ranks"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val roleLabels = (data["roleLabels"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val defaultRanks = (data["defaultRanks"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
    val editableRanks = remember { mutableStateMapOf<String, String>() }

    var confirmSave by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    LaunchedEffect(ranks) {
        ROLE_ORDER.forEach { role ->
            val v = ranks[role].asIntOrNull()?.toString() ?: ranks[role]?.toString()
            if (v != null) editableRanks[role] = v
        }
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
        title = "রোল হায়ারার্কি",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = viewModel::load, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
        bottomBar = {
            if (ranks.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { confirmReset = true },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ডিফল্ট")
                            }
                            Button(
                                onClick = { confirmSave = true },
                                enabled = !busy,
                                modifier = Modifier.weight(1.4f).height(48.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("সংরক্ষণ করুন")
                            }
                        }
                    }
                }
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
                isRefreshing = loading && data.isNotEmpty(),
                onRefresh = viewModel::load,
                modifier = Modifier.weight(1f),
            ) {
                when {
                    loading && data.isEmpty() -> ListSkeleton(count = 4)

                    ranks.isEmpty() -> EmptyStateView(
                        title = "কোনো হায়ারার্কি ডেটা নেই",
                        icon = Icons.Default.AdminPanelSettings,
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = viewModel::load,
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                AdminCard(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        IconTile(icon = Icons.Default.AdminPanelSettings, contentDescription = null)
                                        Text(
                                            text = "উচ্চতর র‍্যাংক নিম্নতর র‍্যাংক পরিচালনা করতে পারে: সুপারঅ্যাডমিন > অ্যাডমিন > স্টাফ > ইউজার।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            item { SectionLabel("রোল র‍্যাংক (০ – ১০০০)") }

                            ROLE_ORDER.forEach { role ->
                                item(key = "role-$role") {
                                    val label = roleLabels[role]?.toString() ?: role
                                    val defVal = defaultRanks[role].asIntOrNull()?.toString() ?: "-"
                                    AdminCard {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                StatusBadge(
                                                    label = "ডিফল্ট: $defVal",
                                                    tone = StatusTone.Neutral,
                                                )
                                            }
                                            OutlinedTextField(
                                                value = editableRanks[role].orEmpty(),
                                                onValueChange = { input ->
                                                    editableRanks[role] = input.filter { it.isDigit() }
                                                },
                                                label = { Text("র‍্যাংক ($role)") },
                                                singleLine = true,
                                                enabled = !busy,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier.fillMaxWidth(),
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

    if (confirmSave) {
        ConfirmActionDialog(
            title = "রোল র‍্যাঙ্ক সংরক্ষণ করবেন?",
            message = "নতুন র‍্যাঙ্ক মানগুলো ডাটাবেজে সংরক্ষিত হয়ে তাৎক্ষণিকভাবে কার্যকর হবে।",
            confirmLabel = "সংরক্ষণ করুন",
            onConfirm = {
                confirmSave = false
                runWithBiometric { viewModel.saveRanks(editableRanks.toMap()) }
            },
            onDismiss = { confirmSave = false },
        )
    }

    if (confirmReset) {
        ConfirmActionDialog(
            title = "ডিফল্ট র‍্যাঙ্কে ফেরাবেন?",
            message = "সব রোলের র‍্যাঙ্ক ডিফল্ট মানে (১০০, ৫০, ২৫, ১০) ফিরে যাবে।",
            confirmLabel = "রিসেট করুন",
            destructive = true,
            onConfirm = {
                confirmReset = false
                runWithBiometric { viewModel.resetRanks() }
            },
            onDismiss = { confirmReset = false },
        )
    }
}
