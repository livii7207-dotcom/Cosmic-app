package com.ais.vehiclediagnostics

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.presentation.components.SplashLogo
import com.ais.vehiclediagnostics.presentation.navigation.AppNavigation
import com.ais.vehiclediagnostics.presentation.theme.AISTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var localStore: LocalStore

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Warm notification tap: Dashboard collects this and opens the
        // matching floating card / payoff without restarting the app.
        intent.getStringExtra(EXTRA_PAYOFF)?.let { _deepLink.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent?.getStringExtra(EXTRA_PAYOFF)?.let { _deepLink.value = it }
        enableEdgeToEdge()

        // No permission barrage at launch. Each permission is asked
        // just-in-time, on the screen that needs it: microphone in
        // ORION voice chat, camera in VIN scan, Bluetooth on the
        // connection screen, notifications in Settings.

        setContent {
            // The theme follows Settings → Appearance (dark by default).
            // The flow recomposes the whole app when the user flips it.
            val darkTheme by localStore.themeFlow().collectAsStateWithLifecycle()
            AISTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // App composes underneath the splash so the
                        // exit is a pure crossfade (fade + slight
                        // scale) into a ready home screen, not a
                        // cold first composition after the splash.
                        AppNavigation()
                        var showSplash by remember { mutableStateOf(true) }
                        AnimatedVisibility(
                            visible = showSplash,
                            exit = fadeOut(
                                tween(450, easing = FastOutSlowInEasing)
                            ) + scaleOut(
                                targetScale = 0.985f,
                                animationSpec = tween(450, easing = FastOutSlowInEasing)
                            )
                        ) {
                            SplashLogo(onDone = { showSplash = false }, durationMs = if (localStore.hasAcceptedLegal()) 700L else 1_100L)
                        }
                    }
                }
            }
        }
    }


    companion object {
        const val EXTRA_PAYOFF = "payoff"
        private val _deepLink = MutableStateFlow<String?>(null)
        val deepLink: StateFlow<String?> = _deepLink.asStateFlow()
        fun consumeDeepLink() { _deepLink.value = null }
    }
}
