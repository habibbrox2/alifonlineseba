package com.aliftools.admin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aliftools.admin.data.repository.AdminRepository
import com.aliftools.admin.ui.components.AdminTab
import com.aliftools.admin.ui.navigation.Screen
import com.aliftools.admin.ui.screens.categories.CategoriesScreen
import com.aliftools.admin.ui.screens.dashboard.DashboardScreen
import com.aliftools.admin.ui.screens.ledger.LedgerScreen
import com.aliftools.admin.ui.screens.login.LoginScreen
import com.aliftools.admin.ui.screens.logs.LogsScreen
import com.aliftools.admin.ui.screens.notifications.NotificationsScreen
import com.aliftools.admin.ui.screens.orders.OrderDetailScreen
import com.aliftools.admin.ui.screens.orders.OrdersScreen
import com.aliftools.admin.ui.screens.permissions.PermissionsMatrixScreen
import com.aliftools.admin.ui.screens.recharges.ReceiptScreen
import com.aliftools.admin.ui.screens.recharges.RechargesScreen
import com.aliftools.admin.ui.screens.referrals.ReferralsScreen
import com.aliftools.admin.ui.screens.rolehierarchy.RoleHierarchyScreen
import com.aliftools.admin.ui.screens.services.ServicesScreen
import com.aliftools.admin.ui.screens.settings.SettingsScreen
import com.aliftools.admin.ui.screens.splash.SplashScreen
import com.aliftools.admin.ui.screens.staff.StaffScreen
import com.aliftools.admin.ui.screens.users.UserEditScreen
import com.aliftools.admin.ui.screens.users.UsersScreen
import com.aliftools.admin.ui.screens.withdraws.WithdrawsScreen
import com.aliftools.admin.ui.theme.AlifAdminTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    /** Read once at startup to choose Login vs Dashboard (splash route). */
    @Inject
    lateinit var repository: AdminRepository

    private var pendingIntentRoute by mutableStateOf<String?>(null)

    /** Must be registered before the activity starts, hence a property. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) Log.w(TAG, "POST_NOTIFICATIONS denied; push alerts will not display")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        pendingIntentRoute = intentRoute(intent)

        setContent {
            AlifAdminTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    var splashReady by remember { mutableStateOf(false) }

                    fun navigateToTab(tab: AdminTab) {
                        val route = when (tab) {
                            AdminTab.Dashboard -> Screen.Dashboard.route
                            AdminTab.Orders -> Screen.Orders.route
                            AdminTab.Recharges -> Screen.Recharges.route
                            AdminTab.Users -> Screen.Users.route
                        }
                        navController.navigate(route) {
                            popUpTo(Screen.Dashboard.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    LaunchedEffect(splashReady, pendingIntentRoute) {
                        val route = pendingIntentRoute
                        if (splashReady && route != null) {
                            pendingIntentRoute = null
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        }
                    }

                    NavHost(navController = navController, startDestination = Screen.Splash.route) {
                        composable(Screen.Splash.route) {
                            var target by remember { mutableStateOf<String?>(null) }

                            SplashScreen()
                            LaunchedEffect(Unit) {
                                val token = repository.accessTokenFlow().first()
                                val authed = !token.isNullOrBlank()
                                target = if (authed) Screen.Dashboard.route else Screen.Login.route
                            }
                            LaunchedEffect(target) {
                                target?.let { route ->
                                    navController.navigate(route) {
                                        popUpTo(Screen.Splash.route) { inclusive = true }
                                    }
                                    if (route == Screen.Dashboard.route) {
                                        splashReady = true
                                    } else {
                                        pendingIntentRoute = null
                                    }
                                }
                            }
                        }

                        composable(Screen.Login.route) {
                            LoginScreen(
                                onLoginSuccess = {
                                    navController.navigate(Screen.Dashboard.route) {
                                        popUpTo(Screen.Login.route) { inclusive = true }
                                    }
                                    splashReady = true
                                },
                            )
                        }

                        composable(Screen.Dashboard.route) {
                            DashboardScreen(
                                onNavigateToUsers = { navigateToTab(AdminTab.Users) },
                                onNavigateToOrders = { navigateToTab(AdminTab.Orders) },
                                onNavigateToRecharges = { navigateToTab(AdminTab.Recharges) },
                                onNavigateToWithdraws = { navController.navigate(Screen.Withdraws.route) },
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                                onNavigateToLogs = { navController.navigate(Screen.Logs.route) },
                                onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                                onNavigateToStaff = { navController.navigate(Screen.Staff.route) },
                                onNavigateToCategories = { navController.navigate(Screen.Categories.route) },
                                onNavigateToServices = { navController.navigate(Screen.Services.route) },
                                onNavigateToLedger = { navController.navigate(Screen.Ledger.route) },
                                onNavigateToReferrals = { navController.navigate(Screen.Referrals.route) },
                                onNavigateToRoleHierarchy = { navController.navigate(Screen.RoleHierarchy.route) },
                                onNavigateToPermissionsMatrix = { navController.navigate(Screen.PermissionsMatrix.route) },
                                onLoggedOut = {
                                    splashReady = false
                                    navController.navigate(Screen.Login.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                            )
                        }

                        composable(Screen.Users.route) {
                            UsersScreen(
                                onBack = { navController.popBackStack() },
                                onEditUser = { userId ->
                                    navController.navigate(Screen.UserEdit(userId).route)
                                },
                                onSelectTab = ::navigateToTab,
                            )
                        }
                        composable(
                            route = Screen.UserEdit.ROUTE_PATTERN,
                            arguments = listOf(
                                navArgument(Screen.UserEdit.ARG_USER_ID) { type = NavType.IntType },
                            ),
                        ) { backStackEntry ->
                            val userId = backStackEntry.arguments?.getInt(Screen.UserEdit.ARG_USER_ID) ?: 0
                            UserEditScreen(
                                userId = userId,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Screen.Orders.route) {
                            OrdersScreen(
                                onBack = { navController.popBackStack() },
                                onOpenOrder = { orderId ->
                                    navController.navigate(Screen.OrderDetail(orderId).route)
                                },
                                onSelectTab = ::navigateToTab,
                            )
                        }
                        composable(
                            route = Screen.OrderDetail.ROUTE_PATTERN,
                            arguments = listOf(
                                navArgument(Screen.OrderDetail.ARG_ORDER_ID) { type = NavType.IntType },
                            ),
                        ) { backStackEntry ->
                            val orderId = backStackEntry.arguments?.getInt(Screen.OrderDetail.ARG_ORDER_ID) ?: 0
                            OrderDetailScreen(
                                orderId = orderId,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Screen.Recharges.route) {
                            RechargesScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToReceipt = { rechargeId ->
                                    navController.navigate(Screen.Receipt(rechargeId).route) {
                                        popUpTo(Screen.Recharges.route) { inclusive = false }
                                    }
                                },
                                onSelectTab = ::navigateToTab,
                            )
                        }
                        composable(Screen.Withdraws.route) {
                            WithdrawsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Logs.route) {
                            LogsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Notifications.route) {
                            NotificationsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Staff.route) {
                            StaffScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Categories.route) {
                            CategoriesScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Services.route) {
                            ServicesScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Ledger.route) {
                            LedgerScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.Referrals.route) {
                            ReferralsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.RoleHierarchy.route) {
                            RoleHierarchyScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Screen.PermissionsMatrix.route) {
                            PermissionsMatrixScreen(onBack = { navController.popBackStack() })
                        }
                        composable(
                            route = Screen.Receipt.ROUTE_PATTERN,
                            arguments = listOf(
                                navArgument(Screen.Receipt.ARG_RECHARGE_ID) { type = NavType.IntType },
                            ),
                        ) { backStackEntry ->
                            val rechargeId = backStackEntry.arguments?.getInt(Screen.Receipt.ARG_RECHARGE_ID) ?: 0
                            ReceiptScreen(
                                rechargeId = rechargeId,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentRoute(intent)?.let { pendingIntentRoute = it }
    }

    /** Android 13+ needs the runtime grant or notify() is silently dropped */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        private const val TAG = "AlifAdminMain"

        /** Extra carried by notification PendingIntents: a Screen.route value. */
        const val EXTRA_ROUTE = "route"

        /** Only these routes may arrive from outside; anything else is dropped. */
        private val NAVIGABLE = setOf(
            Screen.Users.route,
            Screen.Orders.route,
            Screen.Recharges.route,
            Screen.Withdraws.route,
            Screen.Settings.route,
            Screen.Logs.route,
            Screen.Notifications.route,
            Screen.Staff.route,
        )

        private fun intentRoute(intent: Intent?): String? =
            intent?.getStringExtra(EXTRA_ROUTE)?.takeIf { it in NAVIGABLE }
    }
}
