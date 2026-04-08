package com.mahabir.uptimemonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.mahabir.uptimemonitor.ui.screen.*
import com.mahabir.uptimemonitor.ui.theme.UptimeMonitorTheme
import com.mahabir.uptimemonitor.ui.viewmodel.*

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op, notifications are optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request notification permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            UptimeMonitorTheme {
                UptimeMonitorApp()
            }
        }
    }
}

@Composable
fun UptimeMonitorApp() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    selected = currentRoute == "dashboard",
                    onClick = {
                        navController.navigate("dashboard") {
                            popUpTo("dashboard") { inclusive = true }
                        }
                    }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Warning, contentDescription = "Incidents") },
                    label = { Text("Incidents") },
                    selected = currentRoute == "incidents",
                    onClick = {
                        navController.navigate("incidents") {
                            popUpTo("dashboard")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("dashboard") {
                val vm: DashboardViewModel = viewModel()
                DashboardScreen(
                    viewModel = vm,
                    onMonitorClick = { id -> navController.navigate("monitor/$id") },
                    onAddClick = { navController.navigate("monitor/new") }
                )
            }

            composable(
                "monitor/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                val vm: MonitorDetailViewModel = viewModel()
                MonitorDetailScreen(
                    monitorId = id,
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onEdit = { editId -> navController.navigate("monitor/$editId/edit") }
                )
            }

            composable("monitor/new") {
                val vm: MonitorFormViewModel = viewModel()
                MonitorFormScreen(
                    editMonitorId = null,
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onSaved = { id ->
                        navController.navigate("monitor/$id") {
                            popUpTo("dashboard")
                        }
                    }
                )
            }

            composable(
                "monitor/{id}/edit",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                val vm: MonitorFormViewModel = viewModel()
                MonitorFormScreen(
                    editMonitorId = id,
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        navController.navigate("monitor/$savedId") {
                            popUpTo("dashboard")
                        }
                    }
                )
            }

            composable("incidents") {
                val vm: IncidentsViewModel = viewModel()
                IncidentsScreen(
                    viewModel = vm,
                    onMonitorClick = { id -> navController.navigate("monitor/$id") }
                )
            }
        }
    }
}
