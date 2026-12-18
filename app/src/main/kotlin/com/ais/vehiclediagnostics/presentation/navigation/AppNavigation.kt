package com.ais.vehiclediagnostics.presentation.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalFirstRunScreen
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalScreen
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.chipclone.ChipCloneScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardScreen
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.emissions.EmissionsScreen
import com.ais.vehiclediagnostics.presentation.screen.keyprogramming.SmartKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.keyvault.KeyVaultScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.onboardkey.OnboardKeyGuideScreen
import com.ais.vehiclediagnostics.presentation.screen.payperkey.PayPerKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.prepurchase.PrePurchaseScreen
import com.ais.vehiclediagnostics.presentation.screen.seedcracker.SeedCrackerScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ClearImmobilizerFaultsScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ImmobilizerHandshakeScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ReadKeyCodeScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ResetAntiTheftScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.screen.servicereset.ServiceResetScreen
import com.ais.vehiclediagnostics.presentation.screen.settings.SettingsScreen
import com.ais.vehiclediagnostics.presentation.screen.sound.SoundDiagnosisScreen
import com.ais.vehiclediagnostics.presentation.screen.trips.TripsScreen
import com.ais.vehiclediagnostics.presentation.screen.vinscan.VinScanScreen

object Routes {
    const val CONNECTION = "connection"
    const val DASHBOARD  = "dashboard"
    const val DIAGNOSTICS = "diagnostics"
    const val LIVE_DATA  = "livedata"
    const val SECURITY   = "security"
    const val HANDSHAKE = "handshake"
    const val CLEAR_IMMO_FAULTS = "clearimmofaults"
    const val RESET_ANTI_THEFT = "resetantitheft"
    const val READ_KEY_CODE = "readkeycode"
    const val EMISSIONS  = "emissions"
    const val ASSISTANT  = "assistant"
    const val VIN_SCAN   = "vinscan"
    const val PAY_PER_KEY = "payperkey"
    const val SETTINGS   = "settings"
    const val PRE_PURCHASE = "prepurchase"
    const val TRIPS = "trips"
    const val KEY_VAULT = "keyvault"
    const val ONBOARD_KEY = "onboardkey"
    const val SMART_KEY  = "smart_key"
    const val SEED_CRACKER = "seed_cracker"
    const val CHIP_CLONE = "chip_clone"
    const val LEGAL = "legal"
    const val LEGAL_FIRST_RUN = "legal_first_run"
    const val SOUND_DIAGNOSIS = "sounddiagnosis"
}

// ── Shared spring transitions for every route ───────────────────────────────
// One spring for the whole app, so every screen change feels the same:
// a soft slide (a quarter of the screen width, not a full push) plus a
// fade, with a gentle overshoot-free spring. No hard cuts, no jarring
// jumps. Popping back mirrors the direction.
private val navSpringFloat = spring<Float>(dampingRatio = 0.85f, stiffness = 450f)
private val navSpringOffset = spring<IntOffset>(dampingRatio = 0.85f, stiffness = 450f)
private val navEnter = fadeIn(navSpringFloat) + slideInHorizontally(navSpringOffset) { it / 4 }
private val navExit = fadeOut(navSpringFloat) + slideOutHorizontally(navSpringOffset) { -it / 4 }
private val navPopEnter = fadeIn(navSpringFloat) + slideInHorizontally(navSpringOffset) { -it / 4 }
private val navPopExit = fadeOut(navSpringFloat) + slideOutHorizontally(navSpringOffset) { it / 4 }

// ── Navigation ────────────────────────────────────────────────────────────────
// No bottom navigation bar: it floated over screen content and hid text at
// the bottom (the Security screen bug in Liv's photos). The home feed is
// the hub — every feature is a card on the dashboard, and every sub-screen
// has a back button to home. Nothing is stranded: Connection, Diagnostics,
// Live Data, Security / Keys, Emissions, AI Chat, VIN scan, Pay-per-key,
// Settings, Pre-purchase, Trips, Key vault and Legal are all reachable
// from home cards or from inside a flow. (My cars / the Vehicles route
// was removed Dec 2026 — Liv said it isn't needed. The Vehicles screen
// file and the stored vehicle profiles are still in the app, just
// unreachable; nothing was deleted from storage.)
@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    // First run shows the legal screen once, before anything else.
    // Returning users open straight to the cover-flow home, connected
    // or not — pairing lives in the swipe-down drawer / Pair flow.
    // Acceptance lives in SharedPreferences (LocalStore), so it
    // survives app restarts.
    val context = LocalContext.current
    val legalStore = remember { LocalStore(context.applicationContext) }
    val startDestination = remember {
        if (legalStore.hasAcceptedLegal()) Routes.DASHBOARD else Routes.LEGAL_FIRST_RUN
    }

    NavHost(
        navController = navController,
        // First run starts on the legal screen; after that, on the
        // cover-flow home. The chat stays one tap away, on a home card.
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(Routes.LEGAL_FIRST_RUN,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) {
            LegalFirstRunScreen(onAgreed = {
                legalStore.acceptLegal()
                navController.navigate(Routes.DASHBOARD) {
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

        composable(Routes.HANDSHAKE,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { ImmobilizerHandshakeScreen(navController) }

        composable(Routes.CLEAR_IMMO_FAULTS,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { ClearImmobilizerFaultsScreen(navController) }

        composable(Routes.RESET_ANTI_THEFT,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { ResetAntiTheftScreen(navController) }

        composable(Routes.READ_KEY_CODE,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { ReadKeyCodeScreen(navController) }

        composable(Routes.EMISSIONS,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { EmissionsScreen(navController) }

        composable(
            Routes.ASSISTANT + "?query={query}&voice={voice}",
            arguments = listOf(
                navArgument("query") {
                    type = NavType.StringType; nullable = true; defaultValue = null
                },
                navArgument("voice") {
                    type = NavType.BoolType; defaultValue = false
                }
            ),
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { entry ->
            AssistantScreen(
                navController,
                initialQuery = entry.arguments?.getString("query"),
                startInVoiceChat = entry.arguments?.getBoolean("voice") == true
            )
        }

        composable(
            "servicereset/{resetId}",
            arguments = listOf(navArgument("resetId") { type = NavType.StringType }),
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { entry ->
            ServiceResetScreen(navController, entry.arguments?.getString("resetId") ?: "oil")
        }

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

        composable(Routes.ONBOARD_KEY,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { OnboardKeyGuideScreen(navController) }

        // SmartKey cover-flow guide (default branch, adapted): same
        // verified onboard procedures as ONBOARD_KEY, carousel UI.
        composable(Routes.SMART_KEY,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { SmartKeyScreen(navController) }

        composable(Routes.SEED_CRACKER,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { SeedCrackerScreen(navController) }

        // Chip Kit: honest not-available screen until real cloner
        // hardware/protocol is validated. No cloning is claimed.
        composable(Routes.CHIP_CLONE,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { ChipCloneScreen(navController) }

        composable(Routes.KEY_VAULT,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { KeyVaultScreen(navController) }

        // Diagnose by Sound: record the noise, ORION listens and shows
        // the likely part on the 3D axle model.
        composable(Routes.SOUND_DIAGNOSIS,
            enterTransition = { navEnter }, exitTransition = { navExit },
            popEnterTransition = { navPopEnter }, popExitTransition = { navPopExit }
        ) { SoundDiagnosisScreen(navController) }
    }
}
