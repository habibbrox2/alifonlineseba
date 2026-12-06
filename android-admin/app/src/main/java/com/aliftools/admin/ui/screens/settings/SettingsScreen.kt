package com.aliftools.admin.ui.screens.settings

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.ErrorStateView
import com.aliftools.admin.ui.components.ListSkeleton
import com.aliftools.admin.ui.components.SectionLabel
import com.aliftools.admin.ui.viewmodel.SettingsViewModel
import com.aliftools.admin.util.BiometricHelper

private val BOOLEAN_KEYS = setOf(
    "topup_receipt_required",
    "notice_enabled",
    "referral_enabled",
    "order_window_enabled",
    "maintenance_enabled",
)

private val MULTILINE_KEYS = setOf(
    "footer_note",
    "topup_note",
    "notice_body",
    "referral_terms",
    "maintenance_message",
    "maintenance_schedule_message",
)

private val NUMERIC_KEYS = setOf(
    "topup_min_amount",
    "topup_max_amount",
    "referrer_bonus_amount",
    "referee_bonus_amount",
    "referral_required_recharges",
    "referral_min_qualifying_recharge",
    "referral_min_first_recharge",
)

/** Values written by the system, not by an operator: shown, never edited. */
private val READONLY_KEYS = setOf("footer_updated_at")

/**
 * Bengali labels for the keys the backend ships today. Unknown keys fall back
 * to the raw key so a new backend setting still renders without an app release.
 */
private val KEY_LABELS = mapOf(
    "site_tagline" to "সাইট ট্যাগলাইন",
    "contact_email" to "যোগাযোগ ইমেইল",
    "contact_phone" to "যোগাযোগ ফোন",
    "footer_note" to "ফুটার নোট",
    "footer_updated_at" to "ফুটার সর্বশেষ হালনাগাদ",
    "facebook_url" to "ফেসবুক লিংক",
    "youtube_url" to "ইউটিউব লিংক",
    "whatsapp_url" to "হোয়াটসঅ্যাপ লিংক",
    "telegram_url" to "টেলিগ্রাম লিংক",
    "topup_receipt_required" to "টপআপে রসিদ আবশ্যক",
    "topup_min_amount" to "সর্বনিম্ন টপআপ",
    "topup_max_amount" to "সর্বোচ্চ টপআপ",
    "topup_quick_amounts" to "দ্রুত টপআপ পরিমাণসমূহ",
    "topup_offer_text" to "টপআপ অফার টেক্সট",
    "topup_note" to "টপআপ নোট",
    "wallet_bkash" to "বিকাশ নম্বর",
    "wallet_nagad" to "নগদ নম্বর",
    "wallet_rocket" to "রকেট নম্বর",
    "referral_enabled" to "রেফারেল সক্রিয়",
    "referrer_bonus_amount" to "রেফারার বোনাস",
    "referee_bonus_amount" to "রেফারি বোনাস",
    "referral_required_recharges" to "প্রয়োজনীয় রিচার্জ সংখ্যা",
    "referral_min_qualifying_recharge" to "যোগ্য রিচার্জের সর্বনিম্ন পরিমাণ",
    "referral_min_first_recharge" to "প্রথম রিচার্জের সর্বনিম্ন পরিমাণ",
    "referral_terms" to "রেফারেল শর্তাবলি",
    "order_window_enabled" to "অর্ডার সময়সূচি সক্রিয়",
    "order_window_start" to "অর্ডার শুরুর সময়",
    "order_window_end" to "অর্ডার শেষের সময়",
    "notice_enabled" to "নোটিশ সক্রিয়",
    "notice_title" to "নোটিশ শিরোনাম",
    "notice_body" to "নোটিশ বিবরণ",
    "maintenance_enabled" to "মেইনটেন্যান্স সক্রিয়",
    "maintenance_message" to "মেইনটেন্যান্স বার্তা",
    "maintenance_schedule_start" to "মেইনটেন্যান্স শুরু",
    "maintenance_schedule_end" to "মেইনটেন্যান্স শেষ",
    "maintenance_schedule_message" to "মেইনটেন্যান্স সময়সূচি বার্তা",
)

private data class SettingsSection(
    val title: String,
    val keys: List<String>,
)

private val SECTIONS = listOf(
    SettingsSection(
        title = "সাধারণ ও যোগাযোগ",
        keys = listOf("site_tagline", "contact_email", "contact_phone", "footer_note", "footer_updated_at"),
    ),
    SettingsSection(
        title = "সোশ্যাল ও সাপোর্ট লিংক",
        keys = listOf("facebook_url", "youtube_url", "whatsapp_url", "telegram_url"),
    ),
    SettingsSection(
        title = "টপআপ ও ওয়ালেট",
        keys = listOf(
            "topup_receipt_required",
            "topup_min_amount",
            "topup_max_amount",
            "topup_quick_amounts",
            "topup_offer_text",
            "topup_note",
            "wallet_bkash",
            "wallet_nagad",
            "wallet_rocket",
        ),
    ),
    SettingsSection(
        title = "রেফারেল ও অর্ডার সময়সূচি",
        keys = listOf(
            "referral_enabled",
            "referrer_bonus_amount",
            "referee_bonus_amount",
            "referral_required_recharges",
            "referral_min_qualifying_recharge",
            "referral_min_first_recharge",
            "referral_terms",
            "order_window_enabled",
            "order_window_start",
            "order_window_end",
        ),
    ),
    SettingsSection(
        title = "নোটিশ ও মেইনটেন্যান্স",
        keys = listOf(
            "notice_enabled",
            "notice_title",
            "notice_body",
            "maintenance_enabled",
            "maintenance_message",
            "maintenance_schedule_start",
            "maintenance_schedule_end",
            "maintenance_schedule_message",
        ),
    ),
)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    var showConfirm by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val loaded = uiState as? SettingsViewModel.UiState.Loaded
    val dirtyKeys = loaded?.dirtyKeys.orEmpty()

    val context = LocalContext.current
    val biometric = remember { BiometricHelper(context.applicationContext) }

    fun isSensitiveKey(key: String): Boolean {
        val k = key.lowercase()
        return listOf("secret", "key", "token", "password", "private", "merchant", "api_key", "apikey", "client_secret", "access_key").any { k.contains(it) }
    }

    fun requestSave() {
        val activity = context as? FragmentActivity
        if (activity != null && biometric.isBiometricAvailable() == BiometricManager.BIOMETRIC_SUCCESS) {
            biometric.showPrompt(activity, onSuccess = { viewModel.save() }, onFailure = {})
        } else {
            viewModel.save()
        }
    }

    fun triggerSave() {
        val pending = loaded ?: return
        if (pending.dirtyKeys.isEmpty()) return
        if (pending.dirtyKeys.any(::isSensitiveKey)) showConfirm = true else requestSave()
    }

    fun requestBack() {
        if (dirtyKeys.isNotEmpty()) showLeaveConfirm = true else onBack()
    }

    AdminScaffold(
        title = "সেটিংস",
        subtitle = if (dirtyKeys.isNotEmpty()) {
            "${dirtyKeys.size} টি অসংরক্ষিত পরিবর্তন"
        } else {
            "সুপারঅ্যাডমিন কনফিগারেশন"
        },
        onBack = ::requestBack,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(
                onClick = viewModel::load,
                enabled = !busy && uiState !is SettingsViewModel.UiState.Loading,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ")
            }
            IconButton(
                onClick = ::triggerSave,
                enabled = !busy && dirtyKeys.isNotEmpty(),
            ) {
                Icon(Icons.Default.Save, contentDescription = "সংরক্ষণ")
            }
        },
        bottomBar = {
            if (uiState is SettingsViewModel.UiState.Loaded) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Button(
                            onClick = ::triggerSave,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(48.dp),
                            enabled = !busy && dirtyKeys.isNotEmpty(),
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
                                Text(
                                    if (dirtyKeys.isEmpty()) "সব পরিবর্তন সংরক্ষিত"
                                    else "পরিবর্তন সংরক্ষণ করুন (${dirtyKeys.size})",
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        when (val state = uiState) {
            is SettingsViewModel.UiState.Loading -> ListSkeleton(
                count = 6,
                modifier = Modifier.padding(padding),
            )

            is SettingsViewModel.UiState.Error -> ErrorStateView(
                message = state.message,
                onRetry = viewModel::load,
                modifier = Modifier.padding(padding),
            )

            is SettingsViewModel.UiState.Loaded -> {
                val allValues = state.values
                val knownKeys = SECTIONS.flatMap { it.keys }.toSet()
                val extraKeys = allValues.keys.filter { it !in knownKeys }.sorted()
                val grouped = buildList {
                    SECTIONS.forEach { section ->
                        val matching = section.keys.filter { key ->
                            key in allValues && (search.isBlank() ||
                                key.contains(search, ignoreCase = true) ||
                                labelOf(key).contains(search, ignoreCase = true))
                        }
                        if (matching.isNotEmpty()) add(section.title to matching)
                    }
                    val matchingExtra = extraKeys.filter { key ->
                        search.isBlank() ||
                            key.contains(search, ignoreCase = true) ||
                            labelOf(key).contains(search, ignoreCase = true)
                    }
                    if (matchingExtra.isNotEmpty()) add("অন্যান্য সেটিংস" to matchingExtra)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            placeholder = { Text("সেটিংস খুঁজুন…") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (search.isNotEmpty()) {
                                    IconButton(onClick = { search = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "মুছুন")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                    }

                    if (grouped.isEmpty()) {
                        EmptyStateView(
                            title = "কোনো সেটিংস পাওয়া যায়নি",
                            subtitle = "অন্য কীওয়ার্ড দিয়ে খুঁজে দেখুন।",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            grouped.forEach { (sectionTitle, keys) ->
                                item(key = "section-$sectionTitle") {
                                    SectionLabel(sectionTitle)
                                    Spacer(Modifier.height(6.dp))
                                    AdminCard {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            keys.forEachIndexed { idx, key ->
                                                val value = allValues[key].orEmpty()
                                                SettingField(
                                                    settingKey = key,
                                                    value = value,
                                                    sensitive = isSensitiveKey(key),
                                                    enabled = !busy,
                                                    onChange = { viewModel.onValueChange(key, it) },
                                                )
                                                if (idx < keys.lastIndex && key in BOOLEAN_KEYS) {
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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

    if (showConfirm) {
        ConfirmActionDialog(
            title = "সেটিংস সংরক্ষণ করবেন?",
            message = "সংবেদনশীল সেটিংস পরিবর্তন হতে পারে। আপনি কি নিশ্চিত যে মানগুলো সঠিক?",
            confirmLabel = "সংরক্ষণ করুন",
            onConfirm = {
                showConfirm = false
                requestSave()
            },
            onDismiss = { showConfirm = false },
        )
    }

    if (showLeaveConfirm) {
        ConfirmActionDialog(
            title = "অসংরক্ষিত পরিবর্তন",
            message = "${dirtyKeys.size} টি পরিবর্তন এখনও সংরক্ষণ করা হয়নি। বেরিয়ে গেলে সেগুলো হারিয়ে যাবে।",
            confirmLabel = "হারিয়ে যেতে দিন",
            destructive = true,
            onConfirm = {
                showLeaveConfirm = false
                onBack()
            },
            onDismiss = { showLeaveConfirm = false },
        )
    }
}

@Composable
private fun SettingField(
    settingKey: String,
    value: String,
    sensitive: Boolean,
    enabled: Boolean,
    onChange: (String) -> Unit,
) {
    if (settingKey in READONLY_KEYS) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(labelOf(settingKey), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = settingKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value.ifBlank { "-" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    if (settingKey in BOOLEAN_KEYS) {
        val checked = value == "1" || value.equals("true", ignoreCase = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = labelOf(settingKey),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = settingKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onChange(if (it) "1" else "0") },
                enabled = enabled,
            )
        }
        return
    }

    var revealSensitive by remember(settingKey) { mutableStateOf(false) }
    val multiline = settingKey in MULTILINE_KEYS
    val keyboardType = when {
        settingKey in NUMERIC_KEYS -> KeyboardType.Decimal
        settingKey.contains("email") -> KeyboardType.Email
        settingKey.contains("phone") || settingKey.startsWith("wallet_") -> KeyboardType.Phone
        settingKey.endsWith("_url") -> KeyboardType.Uri
        sensitive -> KeyboardType.Password
        else -> KeyboardType.Text
    }

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(labelOf(settingKey)) },
        supportingText = {
            Text(
                text = settingKey,
                style = MaterialTheme.typography.labelSmall,
            )
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = !multiline,
        minLines = if (multiline) 2 else 1,
        maxLines = if (multiline) 4 else 1,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        visualTransformation = if (sensitive && !revealSensitive) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = if (sensitive) {
            {
                IconButton(onClick = { revealSensitive = !revealSensitive }) {
                    Icon(
                        imageVector = if (revealSensitive) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (revealSensitive) "লুকান" else "দেখুন",
                    )
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

private fun prettyKey(key: String): String =
    key.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }

/** Bengali label when known, the humanised key otherwise. */
private fun labelOf(key: String): String = KEY_LABELS[key] ?: prettyKey(key)
