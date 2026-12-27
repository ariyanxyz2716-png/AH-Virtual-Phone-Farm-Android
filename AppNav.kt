package com.ah.virtualphonefarm.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ah.virtualphonefarm.di.AppContainer
import com.ah.virtualphonefarm.ui.dashboard.DashboardScreen
import com.ah.virtualphonefarm.ui.device.DeviceScreen
import com.ah.virtualphonefarm.ui.logs.LogsScreen
import com.ah.virtualphonefarm.ui.server.ServerScreen
import com.ah.virtualphonefarm.ui.settings.SettingsScreen
import com.ah.virtualphonefarm.ui.tasks.TasksScreen

private enum class Tab(val route: String, val title: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Home", Icons.Filled.Home),
    TASKS("tasks", "Tasks", Icons.Filled.CheckCircle),
    SERVER("server", "Server", Icons.Filled.Build),
    LOGS("logs", "Logs", Icons.Filled.Info),
    SETTINGS("settings", "Settings", Icons.Filled.Settings),
}

@Composable
private fun <T : FarmViewModel> farmViewModel(
    type: Class<T>,
    snackbar: SnackbarHostState,
    build: () -> T,
): T {
    @Suppress("UNCHECKED_CAST")
    val factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <V : androidx.lifecycle.ViewModel> create(modelClass: Class<V>): V = build() as V
    }
    val model = viewModel(modelClass = type, factory = factory)
    LaunchedEffect(model) { model.messages.collect { snackbar.showSnackbar(it) } }
    return model
}

@Composable
fun AppNav(container: AppContainer) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    fun open(target: String) = nav.navigate(target) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { open(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.DASHBOARD.route, modifier = Modifier.padding(padding)) {
            composable(Tab.DASHBOARD.route) {
                val model = farmViewModel(DashboardViewModel::class.java, snackbar) {
                    DashboardViewModel(container.farm, container.settings)
                }
                DashboardScreen(model, onOpen = { nav.navigate("device/$it") }, onServer = { open("server") })
            }
            composable("device/{id}") { backStack ->
                val model = farmViewModel(DeviceViewModel::class.java, snackbar) {
                    DeviceViewModel(container.farm, container.settings)
                }
                DeviceScreen(
                    model,
                    deviceId = backStack.arguments?.getString("id").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Tab.TASKS.route) {
                TasksScreen(farmViewModel(TasksViewModel::class.java, snackbar) { TasksViewModel(container.farm) })
            }
            composable(Tab.SERVER.route) {
                ServerScreen(
                    farmViewModel(ServerViewModel::class.java, snackbar) {
                        ServerViewModel(container.farm, container.settings)
                    },
                )
            }
            composable(Tab.LOGS.route) {
                LogsScreen(farmViewModel(LogsViewModel::class.java, snackbar) { LogsViewModel(container.farm) })
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(
                    farmViewModel(SettingsViewModel::class.java, snackbar) {
                        SettingsViewModel(container.farm, container.settings)
                    },
                    onServer = { open("server") },
                )
            }
        }
    }
}
