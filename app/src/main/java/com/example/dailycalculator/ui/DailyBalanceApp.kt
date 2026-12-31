package com.example.dailycalculator.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.dailycalculator.FinanceViewModel
import com.example.dailycalculator.data.repository.FinanceSnapshot

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("overview", "Today", Icons.Default.WbTwilight), Tab("history", "History", Icons.AutoMirrored.Filled.ReceiptLong), Tab("stats", "Stats", Icons.Default.BarChart),
    Tab("accounts", "Accounts", Icons.Default.AccountBalanceWallet), Tab("settings", "Settings", Icons.Default.Settings)
)
private const val ENTRY = "transaction?id={id}"

@Composable
fun DailyBalanceApp(model: FinanceViewModel, state: FinanceSnapshot?) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) { model.message.collect { snackbar.showSnackbar(it) } }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    fun openTab(target: String) = nav.navigate(target) { popUpTo("overview") { saveState = true }; launchSingleTop = true; restoreState = true }
    fun openEntry(id: Long) = nav.navigate("transaction?id=$id") { launchSingleTop = true }
    fun closeEntry() { if (nav.currentDestination?.route == ENTRY) nav.popBackStack() }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (route != ENTRY) NavigationBar { tabs.forEach { tab ->
            NavigationBarItem(route == tab.route, { openTab(tab.route) }, { Icon(tab.icon, null) }, label = { Text(tab.label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface))
        } } },
        // Centred, it sits between names and amounts instead of covering the amounts.
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = { if (!state?.accounts.isNullOrEmpty() && (route == "overview" || route == "history")) FloatingActionButton({ openEntry(0) },
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Icon(Icons.Default.Add, "Add transaction") } }
    ) { padding ->
        if (state == null) Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        else NavHost(nav, "overview", Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("overview") { OverviewScreen(state, { openEntry(it.id) }, { openTab("settings") }, { openTab("accounts") }) }
            composable("history") { HistoryScreen(state) { openEntry(it.id) } }
            composable("stats") { StatsScreen(state) }
            composable("accounts") { AccountsScreen(state, model) }
            composable("settings") { SettingsScreen(state, model) }
            composable(ENTRY, listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                // Kept from the first composition, so the form does not blank out while closing after a delete.
                val original = remember(id) { state.transactions.firstOrNull { it.id == id } }
                EntryScreen(state, original, ::closeEntry,
                    onSave = { model.run { model.repository.saveTransaction(it) }; closeEntry() },
                    onDelete = { model.run { model.repository.deleteTransaction(it) }; closeEntry() })
            }
        }
    }
}
