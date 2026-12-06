package com.aliftools.admin.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.auth.FirebasePhoneSignIn
import com.aliftools.admin.ui.auth.FirebasePhoneSignIn.Companion.findActivity
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.theme.AlifAdminTheme
import com.aliftools.admin.ui.viewmodel.LoginUiState
import com.aliftools.admin.ui.viewmodel.LoginViewModel

@Composable
fun LoginScreen(
    onLoginSuccess: (String) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val remembered by viewModel.rememberedIdentifier.collectAsState()
    val rememberMe by viewModel.rememberMe.collectAsState()

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val phoneSignIn = remember(context) { context.findActivity()?.let { FirebasePhoneSignIn(it) } }
    val firebaseAvailable = remember(phoneSignIn) { phoneSignIn?.isAvailable() == true }
    var otpDialog by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var phoneBusy by remember { mutableStateOf(false) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    fun submitCredentials() {
        keyboard?.hide()
        viewModel.login(identifier, password, rememberMe)
    }

    fun beginPhoneSignIn() {
        val helper = phoneSignIn ?: return
        phoneError = null
        val raw = identifier.trim()
        val digits = raw.removePrefix("+").filter { it.isDigit() }
        if (digits.length < 9 || digits.length > 15 || digits.length != raw.removePrefix("+").length) {
            phoneError = "ফোন সাইন ইনের জন্য সঠিক ফোন নম্বর দিন (যেমন 01712345678)।"
            return
        }
        val e164 = if (raw.startsWith("+")) raw else "+880${raw.removePrefix("0")}"
        phoneBusy = true
        helper.start(
            phoneNumber = e164,
            onToken = { token ->
                phoneBusy = false
                viewModel.loginWithFirebase(token, provider = "phone")
            },
            onCodeSent = {
                phoneBusy = false
                otpDialog = true
                otpCode = ""
            },
            onError = { msg ->
                phoneBusy = false
                phoneError = msg
            },
        )
    }

    LaunchedEffect(remembered) {
        if (!remembered.isNullOrBlank() && identifier.isBlank()) {
            identifier = remembered.orEmpty()
        }
    }

    LaunchedEffect(state) {
        if (state is LoginUiState.Success) {
            onLoginSuccess((state as LoginUiState.Success).role)
        }
    }

    val busy = state is LoginUiState.Loading

    AlifAdminTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                )
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark()
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Alif Tools Admin",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "অ্যাডমিন কনসোলে সাইন ইন করুন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(28.dp))

                AdminCard(containerColor = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = { Text("ইউজারনেম / ফোন") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            enabled = !busy,
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("পাসওয়ার্ড") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (passwordVisible) {
                                            "পাসওয়ার্ড লুকান"
                                        } else {
                                            "পাসওয়ার্ড দেখুন"
                                        },
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitCredentials() }),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            enabled = !busy,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Switch(
                                checked = rememberMe,
                                onCheckedChange = viewModel::setRememberMe,
                                enabled = !busy,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "আমাকে মনে রাখুন",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = "শুধু ইউজারনেম সেভ হবে, পাসওয়ার্ড নয়",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (state is LoginUiState.Error) {
                            ErrorBanner((state as LoginUiState.Error).message)
                        }

                        Button(
                            onClick = ::submitCredentials,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            enabled = !busy,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("লগইন হচ্ছে...")
                            } else {
                                Text("লগইন করুন", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (firebaseAvailable) {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Text(
                            text = "অথবা",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    FirebasePhoneButton(
                        enabled = !busy && !phoneBusy,
                        loading = phoneBusy,
                        onClick = ::beginPhoneSignIn,
                    )
                    phoneError?.let { msg ->
                        Spacer(Modifier.height(10.dp))
                        ErrorBanner(msg)
                    }
                }
            }
        }

        if (otpDialog) {
            OtpDialog(
                code = otpCode,
                onCodeChange = { otpCode = it },
                onConfirm = {
                    otpDialog = false
                    phoneBusy = true
                    phoneSignIn?.signInWithCode(
                        code = otpCode.trim(),
                        onToken = { token ->
                            phoneBusy = false
                            viewModel.loginWithFirebase(token, provider = "phone")
                        },
                        onError = { msg ->
                            phoneBusy = false
                            phoneError = msg
                        },
                    )
                },
                onDismiss = {
                    otpDialog = false
                    phoneSignIn?.reset()
                },
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BrandMark() {
    Surface(
        modifier = Modifier.size(72.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FirebasePhoneButton(
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Text("কোড পাঠানো হচ্ছে...")
        } else {
            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("ফোন নম্বর দিয়ে লগইন", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun OtpDialog(
    code: String,
    onCodeChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("যাচাইকরণ কোড") },
        text = {
            Column {
                Text(
                    text = "আপনার ফোনে পাঠানো ৬-সংখ্যার কোডটি লিখুন।",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { input ->
                        onCodeChange(input.filter { it.isDigit() }.take(6))
                    },
                    label = { Text("কোড") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (code.length == 6) onConfirm() },
                    ),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = code.length == 6,
                shape = MaterialTheme.shapes.small,
            ) {
                Text("যাচাই করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        },
        shape = MaterialTheme.shapes.large,
    )
}
