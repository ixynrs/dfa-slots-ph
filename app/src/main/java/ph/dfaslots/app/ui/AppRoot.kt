package ph.dfaslots.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.filterNotNull
import ph.dfaslots.app.AppContainer

@Composable
fun AppRoot(container: AppContainer) {
    val vm: SlotsViewModel = viewModel(factory = SlotsViewModel.factory(container))
    val nav = rememberNavController()

    // Deep links from notifications: dfaslots://office/<id>
    LaunchedEffect(Unit) {
        container.deepLinkOfficeId.filterNotNull().collect { officeId ->
            container.deepLinkOfficeId.value = null
            nav.navigate("office/$officeId")
        }
    }

    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (route == "dashboard" || route == "locations" || route == "settings") {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "dashboard",
                        onClick = {
                            nav.navigate("dashboard") {
                                popUpTo(nav.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                        label = { Text("Slots") }
                    )
                    NavigationBarItem(
                        selected = route == "locations",
                        onClick = {
                            nav.navigate("locations") {
                                popUpTo(nav.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Place, contentDescription = null) },
                        label = { Text("Locations") }
                    )
                    NavigationBarItem(
                        selected = route == "settings",
                        onClick = {
                            nav.navigate("settings") {
                                popUpTo(nav.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("Settings") }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding)
        ) {
            composable("dashboard") {
                DashboardScreen(
                    vm = vm,
                    onOpenOffice = { nav.navigate("office/$it") },
                    onOpenLocations = { nav.navigate("locations") },
                    onOpenSettings = { nav.navigate("settings") },
                    onOpenUnlock = { nav.navigate("unlock") }
                )
            }
            composable("locations") {
                LocationsScreen(
                    vm = vm,
                    onOpenOffice = { nav.navigate("office/$it") }
                )
            }
            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    onOpenUnlock = { nav.navigate("unlock") }
                )
            }
            composable("office/{officeId}") { entry ->
                entry.arguments?.getString("officeId")?.let { officeId ->
                    OfficeDetailScreen(
                        vm = vm,
                        officeId = officeId,
                        onBack = { nav.popBackStack() }
                    )
                }
            }
            composable("unlock") {
                UnlockWebViewScreen(
                    engine = container.coordinator.web,
                    onDone = { nav.popBackStack() }
                )
            }
        }
    }
}
