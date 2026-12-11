package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.datastore.StoreSettings
import com.example.ui.navigation.BackupRoute
import com.example.ui.navigation.CashDrawerRoute
import com.example.ui.navigation.CurrenciesRoute
import com.example.ui.navigation.DashboardRoute
import com.example.ui.navigation.DebtLedgerRoute
import com.example.ui.navigation.InventoryRoute
import com.example.ui.navigation.InvoicesHistoryRoute
import com.example.ui.navigation.LicenseRoute
import com.example.ui.navigation.MoreRoute
import com.example.ui.navigation.PartnersRoute
import com.example.ui.navigation.PosRoute
import com.example.ui.navigation.ReportsRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CashDrawerScreen
import com.example.ui.screens.CurrenciesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtLedgerScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicesHistoryScreen
import com.example.ui.screens.LicenseScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.PartnersScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SouqiTheme
import com.example.ui.viewmodel.CashReportViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.PartnersViewModel
import com.example.ui.viewmodel.PosViewModel
import com.example.ui.viewmodel.SettingsBackupViewModel
import com.example.ui.viewmodel.SouqiViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SouqiApplication).container
        setContent {
            val settings by container.settingsDataStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = StoreSettings()
            )
            SouqiTheme(
                themeMode = settings.themeMode,
                isRtl = settings.languageCode == "ar"
            ) {
                SouqiMainApp(container = container)
            }
        }
    }
}

private data class TopLevelNavItem(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
fun SouqiMainApp(container: AppContainer) {
    val navController = rememberNavController()
    val factory = SouqiViewModelFactory(container)

    val dashboardVm: DashboardViewModel = viewModel(factory = factory)
    val posVm: PosViewModel = viewModel(factory = factory)
    val inventoryVm: InventoryViewModel = viewModel(factory = factory)
    val partnersVm: PartnersViewModel = viewModel(factory = factory)
    val cashReportVm: CashReportViewModel = viewModel(factory = factory)
    val settingsBackupVm: SettingsBackupViewModel = viewModel(factory = factory)

    val settings by settingsBackupVm.settings.collectAsStateWithLifecycle()
    val customers by partnersVm.customers.collectAsStateWithLifecycle()

    val topDestinations = listOf(
        TopLevelNavItem("الرئيسية", Icons.Default.Dashboard, DashboardRoute, "nav_dashboard"),
        TopLevelNavItem("الكاشير", Icons.Default.PointOfSale, PosRoute, "nav_pos"),
        TopLevelNavItem("المخزون", Icons.Default.Inventory2, InventoryRoute, "nav_inventory"),
        TopLevelNavItem("الحسابات", Icons.Default.People, PartnersRoute, "nav_partners"),
        TopLevelNavItem("المزيد", Icons.Default.MoreHoriz, MoreRoute, "nav_more")
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isTopLevel = topDestinations.any { item ->
        when (item.route) {
            is DashboardRoute -> currentDest?.hasRoute<DashboardRoute>() == true
            is PosRoute -> currentDest?.hasRoute<PosRoute>() == true
            is InventoryRoute -> currentDest?.hasRoute<InventoryRoute>() == true
            is PartnersRoute -> currentDest?.hasRoute<PartnersRoute>() == true
            is MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
            else -> false
        }
    } || currentDest == null

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && isTopLevel) {
                    androidx.compose.foundation.layout.Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            topDestinations.forEach { item ->
                                val selected = when (item.route) {
                                    is DashboardRoute -> currentDest?.hasRoute<DashboardRoute>() == true
                                    is PosRoute -> currentDest?.hasRoute<PosRoute>() == true
                                    is InventoryRoute -> currentDest?.hasRoute<InventoryRoute>() == true
                                    is PartnersRoute -> currentDest?.hasRoute<PartnersRoute>() == true
                                    is MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevel) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { item ->
                            val selected = when (item.route) {
                                is DashboardRoute -> currentDest?.hasRoute<DashboardRoute>() == true
                                is PosRoute -> currentDest?.hasRoute<PosRoute>() == true
                                is InventoryRoute -> currentDest?.hasRoute<InventoryRoute>() == true
                                is PartnersRoute -> currentDest?.hasRoute<PartnersRoute>() == true
                                is MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = DashboardRoute,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable<DashboardRoute> {
                        DashboardScreen(
                            viewModel = dashboardVm,
                            onOpenPos = { navigateTopLevel(PosRoute) },
                            onOpenInventory = { navigateTopLevel(InventoryRoute) },
                            onOpenPartners = { navigateTopLevel(PartnersRoute) },
                            onOpenDebtLedger = { navController.navigate(DebtLedgerRoute) },
                            onOpenCashDrawer = { navController.navigate(CashDrawerRoute) },
                            onOpenInvoicesHistory = { navController.navigate(InvoicesHistoryRoute) }
                        )
                    }
                    composable<PosRoute> {
                        PosScreen(
                            viewModel = posVm,
                            systemPrintAdapter = container.systemPrintAdapter,
                            bluetoothPrintAdapter = container.bluetoothPrintAdapter
                        )
                    }
                    composable<InventoryRoute> {
                        InventoryScreen(viewModel = inventoryVm)
                    }
                    composable<PartnersRoute> {
                        PartnersScreen(
                            viewModel = partnersVm,
                            onOpenDebtLedger = { navController.navigate(DebtLedgerRoute) }
                        )
                    }
                    composable<MoreRoute> {
                        MoreHubScreen(
                            settingsViewModel = settingsBackupVm,
                            onOpenDebtLedger = { navController.navigate(DebtLedgerRoute) },
                            onOpenCashDrawer = { navController.navigate(CashDrawerRoute) },
                            onOpenInvoices = { navController.navigate(InvoicesHistoryRoute) },
                            onOpenReports = { navController.navigate(ReportsRoute) },
                            onOpenCurrencies = { navController.navigate(CurrenciesRoute) },
                            onOpenBackup = { navController.navigate(BackupRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenLicense = { navController.navigate(LicenseRoute) }
                        )
                    }
                    composable<DebtLedgerRoute> {
                        DebtLedgerScreen(
                            viewModel = partnersVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<CashDrawerRoute> {
                        CashDrawerScreen(
                            viewModel = cashReportVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<InvoicesHistoryRoute> {
                        InvoicesHistoryScreen(
                            viewModel = cashReportVm,
                            customers = customers,
                            settings = settings,
                            systemPrintAdapter = container.systemPrintAdapter,
                            bluetoothPrintAdapter = container.bluetoothPrintAdapter,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<ReportsRoute> {
                        ReportsScreen(
                            viewModel = cashReportVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<CurrenciesRoute> {
                        CurrenciesScreen(
                            viewModel = settingsBackupVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            viewModel = settingsBackupVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<BackupRoute> {
                        BackupScreen(
                            viewModel = settingsBackupVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<LicenseRoute> {
                        LicenseScreen(
                            viewModel = settingsBackupVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
