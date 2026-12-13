package com.ais.vehiclediagnostics.presentation.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ais.vehiclediagnostics.presentation.components.BottomNavBar
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.chipclone.ChipCloneScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardScreen
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.emissions.EmissionsScreen
import com.ais.vehiclediagnostics.presentation.screen.keyprogramming.SmartKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.payperkey.PayPerKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.screen.settings.SettingsScreen
import com.ais.vehiclediagnostics.presentation.screen.vinscan.VinScanScreen

object Routes {
    const val CONNECTION = "connection"
    const val DASHBOARD  = "dashboard"
    const val DIAGNOSTICS = "diagnostics"
    const val LIVE_DATA  = "livedata"
    const val SECURITY   = "security"
    const val EMISSIONS  = "emissions"
    const val ASSISTANT  = "assistant"
    const val VIN_SCAN   = "vinscan"
    const val PAY_PER_KEY = "payperkey"
    const val SMART_KEY  = "smart_key"
    const val CHIP_CLONE = "chip_clone"
    const val SETTINGS   = "settings"
}

private val navEnter = fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 6 }
private val navExit  = fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { -it / 6 }
private val navPopEnter = fadeIn(tween(300)) + slideInHorizontally(tween(300)) { -it / 6 }
private val navPopExit  = fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 6 }

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomNav = currentRoute != null
        && currentRoute != Routes.ASSISTANT
        && currentRoute != Routes.CONNECTION
        && currentRoute != Routes.VIN_SCAN
        && currentRoute != Routes.PAY_PER_KEY
        && currentRoute != Routes.SMART_KEY
        && currentRoute != Routes.CHIP_CLONE
        && currentRoute != Routes.SETTINGS

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            // First run starts on the connection guide: connect the adapter
            // first, then the dashboard. The chat stays one tab away.
            startDestination = Routes.CONNECTION
        ) {
            composable(Routes.CONNECTION,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { ConnectionScreen(navController) }

            composable(Routes.DASHBOARD,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { DashboardScreen(navController) }

            composable(Routes.DIAGNOSTICS,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { DiagnosticsScreen(navController) }

            composable(Routes.LIVE_DATA,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { LiveDataScreen(navController) }

            composable(Routes.SECURITY,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { SecurityScreen(navController) }

            composable(Routes.EMISSIONS,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { EmissionsScreen(navController) }

            composable(Routes.ASSISTANT,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { AssistantScreen(navController) }

            composable(Routes.VIN_SCAN,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { VinScanScreen(navController) }

            composable(Routes.PAY_PER_KEY,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { PayPerKeyScreen(navController) }

            composable(Routes.SMART_KEY,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { SmartKeyScreen(navController) }

            composable(Routes.CHIP_CLONE,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { ChipCloneScreen(navController) }

            composable(Routes.SETTINGS,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { SettingsScreen(navController) }
        }

        // Floating bottom nav — visible on all sub-screens (not on home or connection)
        AnimatedVisibility(
            visible = showBottomNav,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it },
            exit  = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            BottomNavBar(navController = navController, currentRoute = currentRoute)
        }
    }
}
