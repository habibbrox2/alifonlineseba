package com.aliftools.admin.ui.screens.staff

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.model.User
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.StatusTone
import com.aliftools.admin.ui.components.TemporaryPasswordDialog
import com.aliftools.admin.ui.viewmodel.StaffViewModel
import com.aliftools.admin.util.BiometricHelper

private val ROLE_LABELS = mapOf(
    "superadmin" to "সুপারঅ্যাডমিন",
    "admin" to "অ্যাডমিন",
    "staff" to "স্টাফ",
    "user" to "ইউজার",
)

private val ASSIGNABLE_ROLES = listOf(
    "superadmin" to "সুপারঅ্যাডমিন",
    "admin" to "অ্যাডমিন",
    "staff" to "স্টাফ",
    "user" to "ইউজার",
)

@Composable
fun StaffScreen(
    onBack: () -> Unit,
    viewModel: StaffViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val temporaryPassword by viewModel.temporaryPassword.collectAsState()
    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    var selected by remember { mutableStateOf<User?>(null) }
    var rolePicker by remember { mutableStateOf<User?>(null) }
    var confirmResetFor by remember { mutableStateOf<User?>(null) }

    fun runWithBiometric(onAuthed: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = onAuthed, onFailure = {})
        } else {
            onAuthed()
        }
    }

    PagedListView(
        title = "স্টাফ",
        state = state,
        onBack = onBack,
        onRefresh = viewModel::reload,
        onLoadMore = viewModel::loadMore,
        onSearch = viewModel::search,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::retry,
        busy = busy,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        onFilterChange = viewModel::onFilterChange,
        filters = listOf("" to "সক্রিয়", "all" to "সব", "only" to "ট্র্যাশ"),
        searchPlaceholder = "স্টাফের নাম বা ফোন খুঁজুন…",
        itemKey = { it.id },
    ) { member ->
        StaffRow(member = member, onClick = { selected = member })
    }

    selected?.let { user ->
        StaffActionsDialog(
            user = user,
            busy = busy,
            onDismiss = { selected = null },
            onToggle = {
                selected = null
                viewModel.toggleStatus(user)
            },
            onChangeRole = {
                rolePicker = user
                selected = null
            },
            onReset = {
                selected = null
                confirmResetFor = user
            },
        )
    }

    rolePicker?.let { user ->
        StaffRoleDialog(
            user = user,
            busy = busy,
            onDismiss = { rolePicker = null },
            onPick = { role ->
                rolePicker = null
                runWithBiometric { viewModel.changeRole(user, role) }
            },
        )
    }

    confirmResetFor?.let { user ->
        ConfirmActionDialog(
            title = "স্টাফ পাসওয়ার্ড রিসেট?",
            message = "@${user.username}-এর পাসওয়ার্ড রিসেট করলে নতুন অস্থায়ী পাসওয়ার্ড তৈরি হবে।",
            confirmLabel = "রিসেট করুন",
            onConfirm = {
                confirmResetFor = null
                runWithBiometric { viewModel.resetPassword(user) }
            },
            onDismiss = { confirmResetFor = null },
        )
    }

    temporaryPassword?.let { password ->
        TemporaryPasswordDialog(
            password = password,
            onDismiss = viewModel::dismissTemporaryPassword,
        )
    }
}

@Composable
private fun StaffRow(member: User, onClick: () -> Unit) {
    val displayName = member.fullName?.takeIf { it.isNotBlank() } ?: member.username
    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val active = member.status == "active" || member.status == null

    AdminCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(
                        label = ROLE_LABELS[member.role] ?: member.role,
                        tone = if (member.role == "superadmin") StatusTone.Positive else StatusTone.Neutral,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "@${member.username} · ${member.phone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(
                        label = if (active) "সক্রিয়" else "ব্লকড",
                        tone = if (active) StatusTone.Positive else StatusTone.Negative,
                    )
                }
            }
        }
    }
}

@Composable
private fun StaffActionsDialog(
    user: User,
    busy: Boolean,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onChangeRole: () -> Unit,
    onReset: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(user.fullName?.takeIf { it.isNotBlank() } ?: user.username) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyValueRow("ইউজারনেম", "@${user.username}")
                KeyValueRow("ফোন", user.phone, monospace = true)
                KeyValueRow("রোল", ROLE_LABELS[user.role] ?: user.role)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = onToggle,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(
                        if (user.status == "active" || user.status == null) Icons.Default.Block else Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (user.status == "active" || user.status == null) "ব্লক করুন" else "আনব্লক করুন")
                }
                OutlinedButton(
                    onClick = onChangeRole,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("রোল পরিবর্তন")
                }
                OutlinedButton(
                    onClick = onReset,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("পাসওয়ার্ড রিসেট")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ") }
        },
    )
}

@Composable
private fun StaffRoleDialog(
    user: User,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var picked by remember(user.id) { mutableStateOf(user.role) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("স্টাফ রোল — @${user.username}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ASSIGNABLE_ROLES.forEach { (value, label) ->
                    Surface(
                        onClick = { if (!busy) picked = value },
                        shape = MaterialTheme.shapes.small,
                        color = if (picked == value) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = picked == value,
                                onClick = { picked = value },
                                enabled = !busy,
                            )
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPick(picked) },
                enabled = !busy,
                shape = MaterialTheme.shapes.small,
            ) { Text("সংরক্ষণ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        },
    )
}
