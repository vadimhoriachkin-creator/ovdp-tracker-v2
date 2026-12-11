package ua.ovdp.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.ovdp.tracker.ui.OvdpViewModel
import ua.ovdp.tracker.ui.screens.AddEditPositionScreen
import ua.ovdp.tracker.ui.screens.AnalyticsScreen
import ua.ovdp.tracker.ui.screens.CalendarScreen
import ua.ovdp.tracker.ui.screens.EarlySaleForecastScreen
import ua.ovdp.tracker.ui.screens.PinLockScreen
import ua.ovdp.tracker.ui.screens.PortfolioScreen
import ua.ovdp.tracker.ui.screens.PositionDetailScreen
import ua.ovdp.tracker.ui.screens.SettingsScreen
import ua.ovdp.tracker.ui.theme.OvdpTrackerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: OvdpViewModel by viewModels {
        val app = application as OvdpApplication
        OvdpViewModel.Factory(app.repository, app.backupManager, app.pinManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OvdpTrackerTheme {
                OvdpAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun OvdpAppRoot(viewModel: OvdpViewModel) {
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()

    if (!isUnlocked) {
        PinLockScreen(
            errorMessage = pinError,
            onUnlock = { viewModel.verifyPin(it) }
        )
        return
    }

    val navController = rememberNavController()
    val positions by viewModel.positions.collectAsStateWithLifecycle()
    val brokers by viewModel.brokers.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val isPinEnabled by viewModel.isPinEnabled.collectAsStateWithLifecycle()
    val nbuRegistry by viewModel.nbuRegistry.collectAsStateWithLifecycle()
    val isLoadingNbu by viewModel.isLoadingNbu.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var forecastPositionId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf("portfolio", "calendar", "analytics", "forecast", "settings")

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == "portfolio",
                        onClick = { navController.navigate("portfolio") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                        label = { Text("Портфель") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "calendar",
                        onClick = { navController.navigate("calendar") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        label = { Text("Календар") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "analytics",
                        onClick = { navController.navigate("analytics") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                        label = { Text("Аналітика") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "forecast",
                        onClick = {
                            forecastPositionId = null
                            navController.navigate("forecast") { launchSingleTop = true }
                        },
                        icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                        label = { Text("Прогноз") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "settings",
                        onClick = { navController.navigate("settings") { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Опції") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "portfolio",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("portfolio") {
                PortfolioScreen(
                    positions = positions,
                    onAddClick = { navController.navigate("add") },
                    onPositionClick = { id -> navController.navigate("detail/$id") },
                    onEditClick = { id -> navController.navigate("edit/$id") }
                )
            }

            composable("calendar") {
                CalendarScreen(
                    positions = positions,
                    onToggleCoupon = { coupon, checked -> viewModel.toggleCouponReceived(coupon, checked) }
                )
            }

            composable("analytics") {
                AnalyticsScreen(analytics = analytics)
            }

            composable("forecast") {
                EarlySaleForecastScreen(
                    positions = positions,
                    preselectedPositionId = forecastPositionId
                )
            }

            composable("settings") {
                SettingsScreen(
                    isPinEnabled = isPinEnabled,
                    brokers = brokers,
                    onSetPin = { viewModel.setPin(it) },
                    onDisablePin = { viewModel.disablePin() },
                    onExportBackup = { viewModel.exportBackup(it) },
                    onImportBackup = { viewModel.importBackup(it) },
                    onAddBroker = { name, comm -> viewModel.addBroker(name, comm) },
                    onDeleteBroker = { viewModel.deleteBroker(it) }
                )
            }

            composable("add") {
                AddEditPositionScreen(
                    existingPosition = null,
                    brokers = brokers,
                    nbuRegistry = nbuRegistry,
                    isLoadingNbu = isLoadingNbu,
                    onRequestNbuFetch = { viewModel.fetchNbuRegistry() },
                    onSave = { issue, pos, coupons ->
                        viewModel.savePosition(issue, pos, coupons) {
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "edit/{positionId}",
                arguments = listOf(navArgument("positionId") { type = NavType.LongType })
            ) { backStack ->
                val posId = backStack.arguments?.getLong("positionId") ?: 0L
                val existing by viewModel.observePosition(posId).collectAsStateWithLifecycle(initialValue = null)
                AddEditPositionScreen(
                    existingPosition = existing,
                    brokers = brokers,
                    nbuRegistry = nbuRegistry,
                    isLoadingNbu = isLoadingNbu,
                    onRequestNbuFetch = { viewModel.fetchNbuRegistry() },
                    onSave = { issue, pos, coupons ->
                        viewModel.savePosition(issue, pos, coupons) {
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "detail/{positionId}",
                arguments = listOf(navArgument("positionId") { type = NavType.LongType })
            ) { backStack ->
                val posId = backStack.arguments?.getLong("positionId") ?: 0L
                val details by viewModel.observePosition(posId).collectAsStateWithLifecycle(initialValue = null)
                PositionDetailScreen(
                    details = details,
                    onBack = { navController.popBackStack() },
                    onEditClick = { id -> navController.navigate("edit/$id") },
                    onToggleCoupon = { coupon, checked -> viewModel.toggleCouponReceived(coupon, checked) },
                    onMarkMatured = { viewModel.markPositionMatured(it) },
                    onRecordEarlySale = { det, date, qty, price, comm, broker, notes ->
                        viewModel.recordEarlySale(det, date, qty, price, comm, broker, notes)
                    },
                    onOpenForecast = { id ->
                        forecastPositionId = id
                        navController.navigate("forecast")
                    },
                    onDelete = { pos ->
                        viewModel.deletePosition(pos) {
                            navController.popBackStack()
                        }
                    }
                )
            }
        }
    }
}
