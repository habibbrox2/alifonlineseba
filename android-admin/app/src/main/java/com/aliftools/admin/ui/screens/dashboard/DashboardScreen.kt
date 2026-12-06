package com.aliftools.admin.ui.screens.dashboard

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.api.AppVersion
import com.aliftools.admin.data.model.ActivityLog
import com.aliftools.admin.data.model.AdminDashboard
import com.aliftools.admin.ui.components.AdminBottomBar
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.AdminTab
import com.aliftools.admin.ui.components.ConfirmActionDialog
import com.aliftools.admin.ui.components.ErrorStateView
import com.aliftools.admin.ui.components.IconTile
import com.aliftools.admin.ui.components.SectionLabel
import com.aliftools.admin.ui.components.StatusBadge
import com.aliftools.admin.ui.components.StatusTone
import com.aliftools.admin.ui.components.rememberShimmerAlpha
import com.aliftools.admin.ui.viewmodel.DashboardUiState
import com.aliftools.admin.ui.viewmodel.DashboardViewModel

private data class HubItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
    val accentTone: StatusTone = StatusTone.Positive,
    val onClick: () -> Unit,
)

@Composable
fun DashboardScreen(
    onNavigateToUsers: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToRecharges: () -> Unit,
    onNavigateToWithdraws: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onNavigateToCategories: () -> Unit = {},
    onNavigateToServices: () -> Unit = {},
    onNavigateToLedger: () -> Unit = {},
    onNavigateToReferrals: () -> Unit = {},
    onNavigateToRoleHierarchy: () -> Unit = {},
    onNavigateToPermissionsMatrix: () -> Unit = {},
    onLoggedOut: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()
    val loggedOut by viewModel.loggedOut.collectAsState()
    val role by viewModel.role.collectAsState(initial = null)
    val update by viewModel.update.collectAsState()
    val updateRequired by viewModel.updateRequired.collectAsState()
    val context = LocalContext.current

    var updateDismissed by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(loggedOut) {
        if (loggedOut) onLoggedOut()
    }

    val isSuperAdmin = role?.contains("super", ignoreCase = true) == true
    val roleDisplay = when {
        isSuperAdmin -> "সুপারঅ্যাডমিন"
        role.equals("admin", ignoreCase = true) -> "অ্যাডমিন"
        role.equals("staff", ignoreCase = true) -> "স্টাফ"
        else -> "অ্যাডমিন ডেস্ক"
    }

    val deadAlerts = (state as? DashboardUiState.Success)?.data?.notifyStats?.dead ?: 0

    AdminScaffold(
        title = "ড্যাশবোর্ড",
        subtitle = "Alif Tools · $roleDisplay",
        showBack = false,
        snack = snack,
        onSnackShown = viewModel::clearSnack,
        actions = {
            IconButton(onClick = onNavigateToNotifications) {
                BadgedBox(
                    badge = {
                        if (deadAlerts > 0) {
                            Badge { Text(deadAlerts.toString()) }
                        }
                    },
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "নোটিফিকেশন")
                }
            }
            IconButton(onClick = viewModel::load, enabled = state !is DashboardUiState.Loading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
            IconButton(onClick = { confirmLogout = true }, enabled = !busy) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "লগআউট")
            }
        },
        bottomBar = {
            AdminBottomBar(
                current = AdminTab.Dashboard,
                onSelect = { tab ->
                    when (tab) {
                        AdminTab.Dashboard -> Unit
                        AdminTab.Orders -> onNavigateToOrders()
                        AdminTab.Recharges -> onNavigateToRecharges()
                        AdminTab.Users -> onNavigateToUsers()
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (val current = state) {
                is DashboardUiState.Loading -> DashboardSkeleton()

                is DashboardUiState.Error -> ErrorStateView(
                    message = current.message,
                    onRetry = viewModel::load,
                    secondaryLabel = "লগ দেখুন",
                    onSecondary = onNavigateToLogs,
                )

                is DashboardUiState.Success -> {
                    PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = viewModel::load,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        DashboardContent(
                            data = current.data,
                            roleLabel = roleDisplay,
                            isSuperAdmin = isSuperAdmin,
                            update = update,
                            onOpenUpdate = { av ->
                                av.downloadUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            onNavigateToUsers = onNavigateToUsers,
                            onNavigateToOrders = onNavigateToOrders,
                            onNavigateToRecharges = onNavigateToRecharges,
                            onNavigateToWithdraws = onNavigateToWithdraws,
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToLogs = onNavigateToLogs,
                            onNavigateToNotifications = onNavigateToNotifications,
                            onNavigateToStaff = onNavigateToStaff,
                            onNavigateToCategories = onNavigateToCategories,
                            onNavigateToServices = onNavigateToServices,
                            onNavigateToLedger = onNavigateToLedger,
                            onNavigateToReferrals = onNavigateToReferrals,
                            onNavigateToRoleHierarchy = onNavigateToRoleHierarchy,
                            onNavigateToPermissionsMatrix = onNavigateToPermissionsMatrix,
                        )
                    }
                }
            }
        }
    }

    if (updateRequired && update != null && !updateDismissed) {
        AlertDialog(
            onDismissRequest = { updateDismissed = true },
            title = { Text("নতুন আপডেট প্রয়োজন") },
            text = {
                Text(
                    update?.releaseNotes?.takeIf { it.isNotBlank() }
                        ?: "অ্যাপের নতুন ভার্সন (${update?.versionName}) উপলব্ধ হয়েছে।",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        update?.downloadUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text("ডাউনলোড করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { updateDismissed = true }) { Text("পরে") }
            },
        )
    }

    if (confirmLogout) {
        ConfirmActionDialog(
            title = "লগআউট করবেন?",
            message = "বর্তমান সেশন থেকে লগআউট করলে পুনরায় সাইন ইন করতে হবে।",
            confirmLabel = "লগআউট",
            destructive = true,
            onConfirm = {
                confirmLogout = false
                viewModel.logout()
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun DashboardContent(
    data: AdminDashboard,
    roleLabel: String,
    isSuperAdmin: Boolean,
    update: AppVersion?,
    onOpenUpdate: (AppVersion) -> Unit,
    onNavigateToUsers: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToRecharges: () -> Unit,
    onNavigateToWithdraws: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onNavigateToCategories: () -> Unit,
    onNavigateToServices: () -> Unit,
    onNavigateToLedger: () -> Unit,
    onNavigateToReferrals: () -> Unit,
    onNavigateToRoleHierarchy: () -> Unit,
    onNavigateToPermissionsMatrix: () -> Unit,
) {
    val operationsItems = listOf(
        HubItem(
            title = "অর্ডার কিউ",
            subtitle = "${data.openOrders.count} টি অ্যাক্টিভ অর্ডার",
            icon = Icons.Default.ShoppingBag,
            badge = data.openOrders.count.takeIf { it > 0 }?.toString(),
            accentTone = StatusTone.Pending,
            onClick = onNavigateToOrders,
        ),
        HubItem(
            title = "রিচার্জ যাচাই",
            subtitle = "${data.unresolvedCount} টি পেন্ডিং · ৳${data.unresolvedAmount}",
            icon = Icons.Default.ReceiptLong,
            badge = data.unresolvedCount.takeIf { it > 0 }?.toString(),
            accentTone = StatusTone.Pending,
            onClick = onNavigateToRecharges,
        ),
        HubItem(
            title = "ইউজার ব্যবস্থাপনা",
            subtitle = "মোট ${data.userCount} জন ইউজার",
            icon = Icons.Default.People,
            onClick = onNavigateToUsers,
        ),
        HubItem(
            title = "নোটিফিকেশন কিউ",
            subtitle = data.notifyStats?.let { "কিউ ${it.queued} · ডেড ${it.dead}" } ?: "পুশ ও অ্যালার্ট কিউ",
            icon = Icons.Default.Notifications,
            badge = data.notifyStats?.dead?.takeIf { it > 0 }?.let { "$it ডেড" },
            accentTone = if ((data.notifyStats?.dead ?: 0) > 0) StatusTone.Negative else StatusTone.Neutral,
            onClick = onNavigateToNotifications,
        ),
        HubItem(
            title = "অ্যাক্টিভিটি লগ",
            subtitle = "নিরাপত্তা ও অপারেশন রেকর্ড",
            icon = Icons.Default.History,
            onClick = onNavigateToLogs,
        ),
    )

    val catalogFinanceItems = listOf(
        HubItem(
            title = "ক্যাটাগরি",
            subtitle = "${data.categoryCount} টি ক্যাটাগরি",
            icon = Icons.Default.Category,
            onClick = onNavigateToCategories,
        ),
        HubItem(
            title = "সার্ভিস তালিকা",
            subtitle = "${data.serviceCount} টি সার্ভিস",
            icon = Icons.Default.DesignServices,
            onClick = onNavigateToServices,
        ),
        HubItem(
            title = "লেজার ও লেনদেন",
            subtitle = data.txStats?.let { "মোট ${it.total} টি এন্ট্রি" } ?: "ব্যালেন্স ও লেনদেন হিসাব",
            icon = Icons.Default.AccountBalanceWallet,
            onClick = onNavigateToLedger,
        ),
        HubItem(
            title = "রেফারেল প্রোগ্রাম",
            subtitle = "যোগ্য রিচার্জ ও বোনাস ট্র্যাকার",
            icon = Icons.Default.GroupAdd,
            onClick = onNavigateToReferrals,
        ),
    )

    val superAdminItems = listOf(
        HubItem(
            title = "উত্তোলন অনুমোদন",
            subtitle = "অ্যাডমিন পেআউট রিকোয়েস্ট",
            icon = Icons.Default.Payments,
            onClick = onNavigateToWithdraws,
        ),
        HubItem(
            title = "স্টাফ ব্যবস্থাপনা",
            subtitle = "অ্যাডমিন ও স্টাফ অ্যাকাউন্ট",
            icon = Icons.Default.Badge,
            onClick = onNavigateToStaff,
        ),
        HubItem(
            title = "সাইট সেটিংস",
            subtitle = "সিস্টেম ও পেমেন্ট কনফিগারেশন",
            icon = Icons.Default.Settings,
            onClick = onNavigateToSettings,
        ),
        HubItem(
            title = "রোল হায়ারার্কি",
            subtitle = "রোল স্তর ও অগ্রাধিকার",
            icon = Icons.Default.AdminPanelSettings,
            onClick = onNavigateToRoleHierarchy,
        ),
        HubItem(
            title = "পারমিশন ম্যাট্রিক্স",
            subtitle = "রোল-ভিত্তিক অনুমতি তালিকা",
            icon = Icons.Default.Security,
            onClick = onNavigateToPermissionsMatrix,
        ),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HeroSummaryCard(
                data = data,
                roleLabel = roleLabel,
            )
        }

        update?.let { av ->
            item {
                UpdateOfferCard(av = av, onUpdate = { onOpenUpdate(av) })
            }
        }

        item {
            MetricGrid(
                data = data,
                onUsers = onNavigateToUsers,
                onOrders = onNavigateToOrders,
                onRecharges = onNavigateToRecharges,
                onLedger = onNavigateToLedger,
            )
        }

        item {
            SectionLabel("দৈনন্দিন অপারেশন")
            Spacer(Modifier.height(6.dp))
            HubListCard(items = operationsItems)
        }

        item {
            SectionLabel("ক্যাটালগ ও ফিন্যান্স")
            Spacer(Modifier.height(6.dp))
            HubListCard(items = catalogFinanceItems)
        }

        if (isSuperAdmin) {
            item {
                SectionLabel("সুপারঅ্যাডমিন কন্ট্রোল")
                Spacer(Modifier.height(6.dp))
                HubListCard(items = superAdminItems)
            }
        }

        if (data.recentLogs.isNotEmpty()) {
            item {
                SectionLabel(
                    text = "সাম্প্রতিক অ্যাক্টিভিটি",
                    trailing = {
                        TextButton(onClick = onNavigateToLogs) {
                            Text("সব দেখুন")
                        }
                    },
                )
                RecentLogsCard(logs = data.recentLogs.take(4))
            }
        }
    }
}

@Composable
private fun HeroSummaryCard(data: AdminDashboard, roleLabel: String) {
    AdminCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconTile(
                icon = Icons.Default.VerifiedUser,
                contentDescription = null,
                containerColor = MaterialTheme.colorScheme.primary,
                tint = MaterialTheme.colorScheme.onPrimary,
                size = 46.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "অপারেশন সারসংক্ষেপ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusBadge(label = roleLabel, tone = StatusTone.Positive)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "অ্যাক্টিভ অর্ডার ${data.openOrders.count} টি · পেন্ডিং রিচার্জ ${data.unresolvedCount} টি",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpdateOfferCard(av: AppVersion, onUpdate: () -> Unit) {
    AdminCard(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = Icons.Default.SystemUpdate,
                contentDescription = null,
                containerColor = MaterialTheme.colorScheme.tertiary,
                tint = MaterialTheme.colorScheme.onTertiary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "নতুন আপডেট উপলব্ধ: ${av.versionName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                if (!av.releaseNotes.isNullOrBlank()) {
                    Text(
                        text = av.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!av.downloadUrl.isNullOrBlank()) {
                Button(onClick = onUpdate, shape = MaterialTheme.shapes.small) {
                    Text("আপডেট")
                }
            }
        }
    }
}

@Composable
private fun MetricGrid(
    data: AdminDashboard,
    onUsers: () -> Unit,
    onOrders: () -> Unit,
    onRecharges: () -> Unit,
    onLedger: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricCard(
                title = "মোট ইউজার",
                value = data.userCount.toString(),
                subtitle = "ক্যাটাগরি ${data.categoryCount} · সার্ভিস ${data.serviceCount}",
                icon = Icons.Default.People,
                accent = MaterialTheme.colorScheme.primary,
                onClick = onUsers,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "অ্যাক্টিভ অর্ডার",
                value = data.openOrders.count.toString(),
                subtitle = "৳${"%.0f".format(data.openOrders.amount)}",
                icon = Icons.Default.ShoppingBag,
                accent = MaterialTheme.colorScheme.tertiary,
                onClick = onOrders,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricCard(
                title = "পেন্ডিং রিচার্জ",
                value = data.unresolvedCount.toString(),
                subtitle = data.topupStats?.let { "অনুমোদিত ${it.approved}" } ?: "যাচাই প্রয়োজন",
                icon = Icons.Default.ReceiptLong,
                accent = MaterialTheme.colorScheme.tertiary,
                onClick = onRecharges,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "পেন্ডিং পরিমাণ",
                value = "৳${data.unresolvedAmount}",
                subtitle = data.txStats?.let { "মোট লেনদেন ${it.total}" } ?: "লেজার দেখুন",
                icon = Icons.Default.AccountBalanceWallet,
                accent = MaterialTheme.colorScheme.primary,
                onClick = onLedger,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AdminCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HubListCard(items: List<HubItem>) {
    AdminCard {
        items.forEachIndexed { idx, item ->
            AdminCardRow(item = item)
            if (idx < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun AdminCardRow(item: HubItem) {
    androidx.compose.material3.Surface(
        onClick = item.onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(
                icon = item.icon,
                contentDescription = null,
                size = 40.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            item.badge?.let {
                StatusBadge(label = it, tone = item.accentTone)
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RecentLogsCard(logs: List<ActivityLog>) {
    AdminCard {
        logs.forEachIndexed { idx, log ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = log.action,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = log.createdAt ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = log.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (idx < logs.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun DashboardSkeleton() {
    val shimmer = rememberShimmerAlpha()
    val placeholder = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = shimmer)
    val placeholderStrong = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = shimmer)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(MaterialTheme.shapes.large)
                .background(placeholder),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(placeholder),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(placeholder),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(MaterialTheme.shapes.large)
                .background(placeholderStrong),
        )
    }
}
