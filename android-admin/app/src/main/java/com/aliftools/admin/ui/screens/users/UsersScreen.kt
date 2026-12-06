package com.aliftools.admin.ui.screens.users

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.model.User
import com.aliftools.admin.ui.components.AdminBottomBar
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminTab
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.PagedListView
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.StatusTone
import com.aliftools.admin.ui.components.TemporaryPasswordDialog
import com.aliftools.admin.ui.viewmodel.UsersViewModel
import com.aliftools.admin.util.BiometricHelper

private val ROLES = listOf("user" to "ইউজার", "staff" to "স্টাফ", "admin" to "অ্যাডমিন")

private sealed interface UserConfirmAction {
    data class ResetPassword(val user: User) : UserConfirmAction
    data class DeleteUser(val user: User) : UserConfirmAction
}

@Composable
fun UsersScreen(
    onBack: () -> Unit,
    onEditUser: (Int) -> Unit = {},
    onSelectTab: ((AdminTab) -> Unit)? = null,
    viewModel: UsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val temporaryPassword by viewModel.temporaryPassword.collectAsState()
    val created by viewModel.created.collectAsState()
    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    var selected by remember { mutableStateOf<User?>(null) }
    var rolePicker by remember { mutableStateOf<User?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<UserConfirmAction?>(null) }
    var confirmRestoreAll by remember { mutableStateOf(false) }

    fun runWithBiometric(onAuthed: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = onAuthed, onFailure = {})
        } else {
            onAuthed()
        }
    }

    LaunchedEffect(created) {
        if (created) {
            showCreate = false
            viewModel.dismissCreated()
        }
    }

    PagedListView(
        title = "ইউজার",
        state = state,
        onBack = onBack,
        showBack = onSelectTab == null,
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
        searchPlaceholder = "নাম, ইউজারনেম বা ফোন খুঁজুন…",
        bottomBar = {
            if (onSelectTab != null) {
                AdminBottomBar(current = AdminTab.Users, onSelect = onSelectTab)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = "নতুন ইউজার তৈরি")
            }
        },
        actions = {
            if (state.filter == "only" && state.rows.isNotEmpty()) {
                IconButton(onClick = { confirmRestoreAll = true }, enabled = !busy) {
                    Icon(Icons.Default.RestoreFromTrash, contentDescription = "সব রিস্টোর")
                }
            }
            IconButton(onClick = { showCreate = true }) {
                Icon(Icons.Default.PersonAdd, contentDescription = "নতুন ইউজার তৈরি")
            }
        },
        itemKey = { it.id },
    ) { user ->
        UserRow(user = user, onClick = { selected = user })
    }

    selected?.let { user ->
        UserActionsDialog(
            user = user,
            busy = busy,
            onDismiss = { selected = null },
            onEdit = {
                selected = null
                onEditUser(user.id)
            },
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
                pendingConfirm = UserConfirmAction.ResetPassword(user)
            },
            onDelete = {
                selected = null
                pendingConfirm = UserConfirmAction.DeleteUser(user)
            },
            onRestore = {
                selected = null
                viewModel.restoreUser(user)
            },
        )
    }

    pendingConfirm?.let { action ->
        when (action) {
            is UserConfirmAction.ResetPassword -> ConfirmActionDialog(
                title = "পাসওয়ার্ড রিসেট করবেন?",
                message = "@${action.user.username}-এর জন্য একটি নতুন অস্থায়ী পাসওয়ার্ড তৈরি হবে।",
                confirmLabel = "রিসেট করুন",
                onConfirm = {
                    pendingConfirm = null
                    runWithBiometric { viewModel.resetPassword(action.user) }
                },
                onDismiss = { pendingConfirm = null },
            )

            is UserConfirmAction.DeleteUser -> ConfirmActionDialog(
                title = "ট্র্যাশে পাঠাবেন?",
                message = "@${action.user.username} অ্যাকাউন্টটি ট্র্যাশে পাঠানো হবে (পরে ফিরিয়ে আনা যাবে)।",
                confirmLabel = "ট্র্যাশে পাঠান",
                destructive = true,
                onConfirm = {
                    pendingConfirm = null
                    runWithBiometric { viewModel.deleteUser(action.user) }
                },
                onDismiss = { pendingConfirm = null },
            )
        }
    }

    rolePicker?.let { user ->
        RoleDialog(
            user = user,
            busy = busy,
            onDismiss = { rolePicker = null },
            onPick = { role ->
                rolePicker = null
                runWithBiometric { viewModel.changeRole(user, role) }
            },
        )
    }

    temporaryPassword?.let { password ->
        TemporaryPasswordDialog(
            password = password,
            onDismiss = viewModel::dismissTemporaryPassword,
        )
    }

    if (showCreate) {
        CreateUserDialog(
            busy = busy,
            onDismiss = { showCreate = false },
            onCreate = { fullName, username, phone, password, role, email ->
                viewModel.createUser(username, phone, password, role, email, fullName)
            },
        )
    }

    if (confirmRestoreAll) {
        ConfirmActionDialog(
            title = "সব ট্র্যাশ ইউজার ফিরিয়ে আনবেন?",
            message = "ট্র্যাশে থাকা সব ইউজার অ্যাকাউন্ট পুনরুদ্ধার করা হবে।",
            confirmLabel = "সব ফিরিয়ে আনুন",
            onConfirm = {
                confirmRestoreAll = false
                viewModel.restoreAll()
            },
            onDismiss = { confirmRestoreAll = false },
        )
    }
}

@Composable
private fun UserRow(user: User, onClick: () -> Unit) {
    val displayName = user.fullName?.takeIf { it.isNotBlank() } ?: user.username
    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

    AdminCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                    Text(
                        text = "৳${user.balance}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "@${user.username} · ${user.phone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        label = roleLabel(user.role),
                        tone = if (user.role.contains("admin", ignoreCase = true)) {
                            StatusTone.Positive
                        } else {
                            StatusTone.Neutral
                        },
                    )
                    if (user.status != null && user.status != "active") {
                        StatusBadge(label = "ব্লকড", tone = StatusTone.Negative)
                    }
                    if (user.deletedAt != null) {
                        StatusBadge(label = "ট্র্যাশে", tone = StatusTone.Pending)
                    }
                }
            }
        }
    }
}

@Composable
private fun UserActionsDialog(
    user: User,
    busy: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onChangeRole: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(user.fullName?.takeIf { it.isNotBlank() } ?: user.username)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeyValueRow("ইউজারনেম", "@${user.username}")
                KeyValueRow("ফোন", user.phone, monospace = true)
                KeyValueRow("ইমেইল", user.email ?: "-")
                KeyValueRow("রোল", roleLabel(user.role))
                KeyValueRow("ব্যালেন্স", "৳${user.balance}", valueColor = MaterialTheme.colorScheme.primary)

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                OutlinedButton(
                    onClick = onEdit,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("তথ্য সম্পাদনা")
                }

                OutlinedButton(
                    onClick = onToggle,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(
                        if (user.status == "active") Icons.Default.Block else Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (user.status == "active") "ব্লক করুন" else "আনব্লক করুন")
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

                if (user.deletedAt != null) {
                    Button(
                        onClick = onRestore,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ট্র্যাশ থেকে ফিরিয়ে আনুন")
                    }
                } else {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ট্র্যাশে পাঠান")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ") }
        },
    )
}

@Composable
private fun RoleDialog(
    user: User,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var picked by remember(user.id) { mutableStateOf(user.role) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("রোল পরিবর্তন — @${user.username}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ROLES.forEach { (value, label) ->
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

@Composable
private fun CreateUserDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (fullName: String, username: String, phone: String, password: String, role: String, email: String) -> Unit,
) {
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("user") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("নতুন ইউজার তৈরি") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("পুরো নাম (ঐচ্ছিক)") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("ইউজারনেম") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল (01XXXXXXXXX)") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("পাসওয়ার্ড (৮+ অক্ষর)") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("ইমেইল (ঐচ্ছিক)") },
                    singleLine = true,
                    enabled = !busy,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "রোল নির্বাচন",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ROLES.forEach { (value, label) ->
                        FilterChip(
                            selected = role == value,
                            onClick = { role = value },
                            enabled = !busy,
                            label = { Text(label) },
                            shape = MaterialTheme.shapes.small,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(fullName.trim(), username.trim(), phone.trim(), password, role, email.trim()) },
                enabled = !busy && username.isNotBlank() && phone.isNotBlank() && password.isNotBlank(),
                shape = MaterialTheme.shapes.small,
            ) {
                Text("তৈরি করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("বাতিল") }
        },
    )
}

private fun roleLabel(role: String): String = when (role.lowercase()) {
    "superadmin" -> "সুপারঅ্যাডমিন"
    else -> ROLES.firstOrNull { it.first == role.lowercase() }?.second ?: role
}
