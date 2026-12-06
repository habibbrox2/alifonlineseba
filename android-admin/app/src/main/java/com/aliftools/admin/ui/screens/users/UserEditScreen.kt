package com.aliftools.admin.ui.screens.users

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.ErrorStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.KeyValueRow
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.bengaliStatusLabel
import com.aliftools.admin.ui.components.toneForStatus
import com.aliftools.admin.ui.viewmodel.UserEditUiState
import com.aliftools.admin.ui.viewmodel.UserEditViewModel

@Composable
fun UserEditScreen(
    userId: Int,
    onBack: () -> Unit,
    viewModel: UserEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val saved by viewModel.saved.collectAsState()

    var fullName by remember(userId) { mutableStateOf("") }
    var username by remember(userId) { mutableStateOf("") }
    var phone by remember(userId) { mutableStateOf("") }
    var email by remember(userId) { mutableStateOf("") }
    var birthDate by remember(userId) { mutableStateOf("") }
    var seeded by remember(userId) { mutableStateOf(false) }

    LaunchedEffect(userId) {
        viewModel.load(userId)
    }

    LaunchedEffect(uiState) {
        val loaded = uiState as? UserEditUiState.Loaded
        if (loaded != null && !seeded) {
            fullName = loaded.user.fullName.orEmpty()
            username = loaded.user.username
            phone = loaded.user.phone
            email = loaded.user.email.orEmpty()
            birthDate = loaded.birthDateDisplay
            seeded = true
        }
    }

    LaunchedEffect(saved) {
        if (saved) {
            viewModel.consumeSaved()
            onBack()
        }
    }

    fun submit() {
        viewModel.save(fullName, username, phone, email, birthDate)
    }

    AdminScaffold(
        title = "ইউজার সম্পাদনা #$userId",
        onBack = onBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(
                onClick = {
                    seeded = false
                    viewModel.load(userId)
                },
                enabled = uiState !is UserEditUiState.Loading,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ")
            }
            IconButton(
                onClick = ::submit,
                enabled = !busy && uiState is UserEditUiState.Loaded,
            ) {
                Icon(Icons.Default.Save, contentDescription = "সংরক্ষণ")
            }
        },
        bottomBar = {
            if (uiState is UserEditUiState.Loaded) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Button(
                            onClick = ::submit,
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("সংরক্ষণ হচ্ছে...")
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("পরিবর্তন সংরক্ষণ করুন")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        when (val current = uiState) {
            is UserEditUiState.Loading -> ListSkeleton(
                count = 4,
                modifier = Modifier.padding(padding),
            )

            is UserEditUiState.Error -> ErrorStateView(
                message = current.message,
                onRetry = { viewModel.load(userId) },
                modifier = Modifier.padding(padding),
            )

            is UserEditUiState.Loaded -> {
                val user = current.user
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    AdminCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconTile(icon = Icons.Default.Person, contentDescription = null)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "ব্যালেন্স: ৳${user.balance}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                StatusBadge(
                                    label = bengaliStatusLabel(user.status ?: "active"),
                                    tone = toneForStatus(user.status ?: "active"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            KeyValueRow("রোল", user.role)
                            if (user.deletedAt != null) {
                                KeyValueRow("ট্র্যাশড", user.deletedAt)
                            }
                        }
                    }

                    AdminCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("পুরো নাম") },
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
                                label = { Text("মোবাইল নম্বর (01XXXXXXXXX)") },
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
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("ইমেইল (ঐচ্ছিক)") },
                                singleLine = true,
                                enabled = !busy,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = birthDate,
                                onValueChange = { birthDate = it },
                                label = { Text("জন্ম তারিখ (DD-MM-YYYY)") },
                                placeholder = { Text("যেমন 06-10-1995") },
                                singleLine = true,
                                enabled = !busy,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
