package com.aliftools.admin.ui.screens.rolehierarchy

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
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
import com.aliftools.admin.ui.model.ScreenState
import com.aliftools.admin.ui.theme.AlifAdminTheme
import com.aliftools.admin.ui.viewmodel.RoleHierarchyUiState
import com.aliftools.admin.ui.viewmodel.RoleHierarchyViewModel
import com.aliftools.admin.util.BiometricHelper
import com.aliftools.admin.util.BiometricReauth

private val ROLE_LABELS = mapOf(
    "superadmin" to "সুপারএডমিন",
    "admin" to "এডমিন",
    "staff" to "স্টাফ",
    "user" to "ইউজার",
)

@Composable
fun RoleHierarchyScreen(
    onBack: () -> Unit,
    viewModel: RoleHierarchyViewModel = hiltViewModel(),
    onUnauthorized: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    AdminScaffold(
        title = "রোল হায়ারার্কি",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        when (val s = state) {
            is RoleHierarchyUiState.Loading -> ScreenStateView(ScreenState.Loading, modifier = modifier)

            is RoleHierarchyUiState.Error -> ScreenStateView(
                state = ScreenState.Error(s.message),
                modifier = modifier,
                onRetry = viewModel::load,
            )

            is RoleHierarchyUiState.Offline -> ScreenStateView(
                state = ScreenState.Offline,
                modifier = modifier,
                onRetry = viewModel::load,
            )

            is RoleHierarchyUiState.Forbidden -> ScreenStateView(
                state = ScreenState.Forbidden,
                modifier = modifier,
            )

            is RoleHierarchyUiState.Unauthorized -> ScreenStateView(
                state = ScreenState.Unauthorized,
                modifier = modifier,
                onLogin = onUnauthorized,
            )

            is RoleHierarchyUiState.Success -> RoleHierarchyContent(
                ranks = s.data.ranks,
                defaultRanks = s.data.defaultRanks,
                busy = busy,
                onSave = viewModel::saveRanks,
                onReset = viewModel::resetRanks,
                onRetry = viewModel::load,
                onSnack = viewModel::showSnack,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun RoleHierarchyContent(
    ranks: Map<String, Int>,
    defaultRanks: Map<String, Int>,
    busy: Boolean,
    onSave: (Map<String, Int>) -> Unit,
    onReset: () -> Unit,
    onRetry: () -> Unit = {},
    onSnack: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val roleOrder = roleOrderOf(defaultRanks, ranks)
    var values by remember(ranks) { mutableStateOf(ranks.mapValues { it.value.toString() }) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    var pendingBiometricFallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }
    val activity = context as? FragmentActivity

    fun reauthenticate(onSuccess: () -> Unit) {
        biometric.requireReauth(
            activity = activity,
            onSuccess = onSuccess,
            onFallback = { pendingBiometricFallback = onSuccess },
            onFailure = onSnack,
        )
    }

    val parsed = remember(values) {
        values.mapNotNull { (role, raw) -> raw.toIntOrNull()?.let { role to it } }.toMap()
    }
    val valid = roleOrder.all { role ->
        val v = values[role]?.toIntOrNull()
        v != null && v in RANK_MIN..RANK_MAX
    } && parsed.size == roleOrder.size

    if (roleOrder.isEmpty()) {
        ScreenStateView(
            state = ScreenState.Empty(
                message = "কোনো ভূমিকা পাওয়া যায়নি",
                actionLabel = ScreenState.RETRY_LABEL,
            ),
            modifier = modifier,
            onRetry = onRetry,
            onEmptyAction = onRetry,
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "পদক্ষেপের ক্রম",
                actionLabel = "ডিফল্টে ফিরান",
                onAction = { if (!busy) confirmReset = true },
            )
        }
        item {
            Text(
                text = "উচ্চ পদক্ষেপ নিম্ন পদক্ষেপের অ্যাকাউন্ট পরিচালনা করতে পারে। সংখ্যা ০ থেকে ১০০০।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(roleOrder, key = { it }) { role ->
            val label = ROLE_LABELS[role] ?: role
            val current = values[role].orEmpty()
            val defaultRank = defaultRanks[role]
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (defaultRank != null) {
                            Text(
                                text = "ডিফল্ট $defaultRank",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = current,
                        onValueChange = { input -> values = values + (role to input.filter { it in '0'..'9' }) },
                        label = { Text("পদক্ষেপ") },
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = current.toIntOrNull() == null || (current.toIntOrNull() ?: 0) !in RANK_MIN..RANK_MAX,
                        supportingText = {
                            Text(text = "$RANK_MIN–$RANK_MAX", style = MaterialTheme.typography.labelSmall)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = "$label পদক্ষেপ" },
                    )
                }
            }
        }
        item {
            Button(
                onClick = { if (valid) confirmSave = true },
                enabled = !busy && valid,
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            ) { Text("সংরক্ষণ করুন") }
        }
        item {
            OutlinedButton(
                onClick = { if (!busy) confirmReset = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            ) { Text("ডিফল্টে ফিরান") }
        }
    }

    if (confirmSave) {
        ConfirmSheet(
            title = "পদক্ষেপ সংরক্ষণ করবেন?",
            confirmLabel = "সংরক্ষণ",
            message = "নতুন পদক্ষেপ কার্যকর হবে এবং পরিচালনার ক্ষমতা বদলাতে পারে। বায়োমেট্রিক দিয়ে আবার নিশ্চিত করুন। সার্ভার চূড়ান্ত অনুমোদন করবে।",
            tone = ConfirmTone.Warn,
            busy = busy,
            onConfirm = {
                confirmSave = false
                if (valid) reauthenticate { onSave(parsed) }
            },
            onDismiss = { confirmSave = false },
        )
    }

    if (confirmReset) {
        ConfirmSheet(
            title = "ডিফল্টে ফিরাবেন?",
            confirmLabel = "ডিফল্টে ফিরান",
            message = "সব ভূমিকার পদক্ষেপ সার্ভারের ডিফল্টে ফিরে যাবে। বায়োমেট্রিক দিয়ে আবার নিশ্চিত করুন। সার্ভার চূড়ান্ত অনুমোদন করবে।",
            tone = ConfirmTone.Danger,
            busy = busy,
            onConfirm = {
                confirmReset = false
                reauthenticate(onReset)
            },
            onDismiss = { confirmReset = false },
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

private fun roleOrderOf(defaults: Map<String, Int>, ranks: Map<String, Int>): List<String> {
    val roles = defaults.keys + ranks.keys
    return roles.sortedByDescending { ranks[it] ?: defaults[it] ?: 0 }
}

private const val RANK_MIN = 0
private const val RANK_MAX = 1000

@Preview(name = "RoleHierarchy", showBackground = true, fontScale = 2.0f)
@Composable
private fun RoleHierarchyContentPreview() {
    AlifAdminTheme {
        RoleHierarchyContent(
            ranks = mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0),
            defaultRanks = mapOf("superadmin" to 1000, "admin" to 500, "staff" to 250, "user" to 0),
            busy = false,
            onSave = {},
            onReset = {},
        )
    }
}
