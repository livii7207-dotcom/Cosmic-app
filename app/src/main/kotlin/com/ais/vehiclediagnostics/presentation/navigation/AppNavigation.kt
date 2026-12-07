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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.presentation.components.BottomNavBar
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalFirstRunScreen
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalScreen
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardScreen
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.emissions.EmissionsScreen
import com.ais.vehiclediagnostics.presentation.screen.keyvault.KeyVaultScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.payperkey.PayPerKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.prepurchase.PrePurchaseScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.screen.settings.SettingsScreen
import com.ais.vehiclediagnostics.presentation.screen.trips.TripsScreen
import com.ais.vehiclediagnostics.presentation.screen.vehicles.VehiclesScreen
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
    const val SETTINGS   = "settings"
    const val PRE_PURCHASE = "prepurchase"
    const val TRIPS = "trips"
    const val KEY_VAULT = "keyvault"
    const val VEHICLES = "vehicles"
    const val LEGAL = "legal"
    const val LEGAL_FIRST_RUN = "legal_first_run"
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
        && currentRoute != Routes.SETTINGS
        && currentRoute != Routes.LEGAL
        && currentRoute != Routes.LEGAL_FIRST_RUN

    // First run shows the legal screen once, before anything else.
    // Returning users who already accepted go straight to connection.
    // Acceptance lives in SharedPreferences (LocalStore), so it
    // survives app restarts.
    val context = LocalContext.current
    val legalStore = remember { LocalStore(context.applicationContext) }
    val startDestination = remember {
        if (legalStore.hasAcceptedLegal()) Routes.CONNECTION else Routes.LEGAL_FIRST_RUN
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            // First run starts on the legal screen; after that, on the
            // connection guide: connect the adapter first, then the
            // dashboard. The chat stays one tab away.
            startDestination = startDestination
        ) {
            composable(Routes.LEGAL_FIRST_RUN,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) {
                LegalFirstRunScreen(onAgreed = {
                    legalStore.acceptLegal()
                    navController.navigate(Routes.CONNECTION) {
                        popUpTo(Routes.LEGAL_FIRST_RUN) { inclusive = true }
                    }
                })
            }

            composable(Routes.LEGAL,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { LegalScreen(navController) }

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

            composable(Routes.SETTINGS,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { SettingsScreen(navController) }

            composable(Routes.PRE_PURCHASE,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { PrePurchaseScreen(navController) }

            composable(Routes.TRIPS,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { TripsScreen(navController) }

            composable(Routes.KEY_VAULT,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { KeyVaultScreen(navController) }

            composable(Routes.VEHICLES,
                enterTransition = { navEnter }, exitTransition = { navExit },
                popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
            ) { VehiclesScreen(navController) }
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
