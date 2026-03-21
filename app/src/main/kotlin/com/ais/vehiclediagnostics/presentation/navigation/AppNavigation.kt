package com.ais.vehiclediagnostics.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardScreen
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.emissions.EmissionsScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen

object Routes {
    const val CONNECTION = "connection"
    const val DASHBOARD = "dashboard"
    const val DIAGNOSTICS = "diagnostics"
    const val LIVE_DATA = "livedata"
    const val SECURITY = "security"
    const val EMISSIONS = "emissions"
    const val ASSISTANT = "assistant"
}

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    NavHost(
        navController = navController,
        startDestination = Routes.CONNECTION
    ) {
        composable(Routes.CONNECTION) {
            ConnectionScreen(navController = navController)
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(navController = navController)
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen(navController = navController)
        }
        composable(Routes.LIVE_DATA) {
            LiveDataScreen(navController = navController)
        }
        composable(Routes.SECURITY) {
            SecurityScreen(navController = navController)
        }
        composable(Routes.EMISSIONS) {
            EmissionsScreen(navController = navController)
        }
        composable(Routes.ASSISTANT) {
            AssistantScreen(navController = navController)
        }
    }
}
