package com.tripspend.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tripspend.app.R
import com.tripspend.app.ui.expenses.detail.ExpenseDetailScreen
import com.tripspend.app.ui.expenses.form.ExpenseFormScreen
import com.tripspend.app.ui.expenses.list.ExpenseListScreen
import com.tripspend.app.ui.map.MapScreen
import com.tripspend.app.ui.settings.SettingsScreen
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

private data class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    val labelRes: Int,
    val icon: ImageVector,
)

private val tabs = listOf(
    TopLevelTab(ExpensesRoute, ExpensesRoute::class, R.string.tab_expenses, Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevelTab(MapRoute, MapRoute::class, R.string.tab_map, Icons.Filled.Map),
    TopLevelTab(SettingsRoute, SettingsRoute::class, R.string.tab_settings, Icons.Filled.Settings),
)

/** Navegación principal: tres pestañas, detalle y formulario. El Snackbar es común a toda la app. */
@Composable
fun TripSpendNavHost() {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = tabs.any { tab -> destination?.hasRoute(tab.routeClass) == true }

    /** Vuelve atrás y muestra un mensaje que sobrevive al cambio de pantalla. */
    val popWithMessage: (String) -> Unit = { text ->
        navController.popBackStack()
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        // Cada pantalla gestiona sus márgenes del sistema con su propio Scaffold
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (showBottomBar) Modifier else Modifier.navigationBarsPadding(),
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ExpensesRoute,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable<ExpensesRoute> {
                ExpenseListScreen(
                    snackbarHostState = snackbarHostState,
                    onAddExpense = { navController.navigate(ExpenseFormRoute()) },
                    onOpenExpense = { id -> navController.navigate(ExpenseDetailRoute(id)) },
                )
            }
            composable<MapRoute> {
                MapScreen(onOpenExpense = { id -> navController.navigate(ExpenseDetailRoute(id)) })
            }
            composable<SettingsRoute> {
                SettingsScreen(snackbarHostState = snackbarHostState)
            }
            composable<ExpenseDetailRoute> {
                ExpenseDetailScreen(
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(ExpenseFormRoute(id)) },
                    onDeleted = popWithMessage,
                )
            }
            composable<ExpenseFormRoute> {
                ExpenseFormScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = popWithMessage,
                )
            }
        }
    }
}
