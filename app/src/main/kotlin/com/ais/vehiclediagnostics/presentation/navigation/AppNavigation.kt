package com.ais.vehiclediagnostics.presentation.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateBottomPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardScreen
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.emissions.EmissionsScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.BackgroundDark
import com.ais.vehiclediagnostics.presentation.theme.TextDim

object Routes {
    const val CONNECTION = "connection"
    const val DASHBOARD = "dashboard"
    const val DIAGNOSTICS = "diagnostics"
    const val LIVE_DATA = "livedata"
    const val SECURITY = "security"
    const val EMISSIONS = "emissions"
    const val ASSISTANT = "assistant"
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.ASSISTANT, "ORION", Icons.Default.AutoAwesome),
    BottomNavItem(Routes.DASHBOARD, "Scans", Icons.Default.Dashboard),
    BottomNavItem(Routes.CONNECTION, "Connect", Icons.Default.Cable)
)

private val topLevelRoutes = setOf(Routes.ASSISTANT, Routes.DASHBOARD, Routes.CONNECTION)

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelRoutes

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                CosmicBottomNav(navController = navController, currentRoute = currentRoute)
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.ASSISTANT,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding())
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
}

@Composable
private fun CosmicBottomNav(navController: NavHostController, currentRoute: String?) {
    NavigationBar(
        containerColor = BackgroundDark.copy(alpha = 0.97f),
        tonalElevation = 0.dp
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (currentRoute != item.route) {
                        navController.navigate(item.route) {
                            popUpTo(Routes.ASSISTANT) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AISBlue,
                    selectedTextColor = AISBlue,
                    unselectedIconColor = TextDim,
                    unselectedTextColor = TextDim,
                    indicatorColor = AISBlue.copy(alpha = 0.12f)
                )
            )
        }
    }
}
