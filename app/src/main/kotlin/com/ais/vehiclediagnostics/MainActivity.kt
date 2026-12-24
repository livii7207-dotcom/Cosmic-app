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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ais.vehiclediagnostics.data.display.OutdoorMode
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

    // Multi-language: apply the language picked in Settings (empty =
    // follow the phone) before any resources load, so translated
    // string resources, dates and numbers follow the choice.
    override fun attachBaseContext(newBase: android.content.Context) {
        val tag = try {
            newBase
                .getSharedPreferences("cosmic_local", android.content.Context.MODE_PRIVATE)
                .getString("app_language", "") ?: ""
        } catch (e: Exception) {
            android.util.Log.e("CosmicStartup", "Language pref read failed", e); ""
        }
        if (tag.isBlank()) {
            super.attachBaseContext(newBase)
            return
        }
        val locale = java.util.Locale.forLanguageTag(tag)
        java.util.Locale.setDefault(locale)
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }
    @Inject
    lateinit var localStore: LocalStore

    // Outdoor mode auto (light sensor -> brightness + high-contrast
    // light appearance in bright sun, restored after). Sensor runs
    // only while Cosmic is in front (onResume/onPause).
    private val outdoorMode by lazy { OutdoorMode(this) }
    /** Window brightness before the outdoor boost, restored exactly. */
    private var savedBrightness: Float? = null

    override fun onResume() {
        super.onResume()
        // Outdoor-mode sensor/settings must never block opening.
        runCatching {
            outdoorMode.enabled = localStore.outdoorAutoEnabled()
            outdoorMode.start()
        }
    }

    override fun onPause() {
        // stop() flips active=false; restore here too so brightness
        // is back even if composition is already gone.
        runCatching { outdoorMode.stop() }
            .onFailure { android.util.Log.e("CosmicStartup", "Outdoor stop failed", it) }
        runCatching { restoreBrightness() }
        super.onPause()
    }

    private fun applyOutdoorBrightness(active: Boolean) {
        if (active) {
            if (savedBrightness == null) {
                savedBrightness = window.attributes.screenBrightness
            }
            window.attributes = window.attributes.apply {
                screenBrightness = 1.0f
            }
        } else {
            restoreBrightness()
        }
    }

    private fun restoreBrightness() {
        val saved = savedBrightness ?: return
        savedBrightness = null
        window.attributes = window.attributes.apply {
            // saved is usually BRIGHTNESS_OVERRIDE_NONE (-1): back
            // to following the system brightness, exactly as before.
            screenBrightness = saved
        }
    }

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
        requestHighestRefreshRate()

        // No permission barrage at launch. Each permission is asked
        // just-in-time, on the screen that needs it: microphone in
        // ORION voice chat, camera in VIN scan, Bluetooth on the
        // connection screen, notifications in Settings.

        setContent {
            // The theme follows Settings → Appearance (dark by default).
            // The flow recomposes the whole app when the user flips it.
            val darkTheme by localStore.themeFlow().collectAsStateWithLifecycle()
            // Outdoor mode: bright sun flips to the existing
            // high-contrast Light appearance and full brightness;
            // her chosen theme returns untouched when light drops
            // or she turns the Settings toggle off.
            val outdoorEnabled by localStore.outdoorAutoFlow()
                .collectAsStateWithLifecycle()
            val outdoorActive by outdoorMode.active.collectAsStateWithLifecycle()
            LaunchedEffect(outdoorEnabled) { outdoorMode.enabled = outdoorEnabled }
            LaunchedEffect(outdoorActive) { applyOutdoorBrightness(outdoorActive) }
            AISTheme(darkTheme = darkTheme && !outdoorActive) {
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
                                tween(250, easing = FastOutSlowInEasing)
                            ) + scaleOut(
                                targetScale = 0.985f,
                                animationSpec = tween(250, easing = FastOutSlowInEasing)
                            )
                        ) {
                            SplashLogo(onDone = { showSplash = false }, durationMs = 0L)
                        }
                    }
                }
            }
        }
    }


    /**
     * 120Hz tuning: ask the display for its fastest mode at the
     * current resolution (90/120Hz where the hardware offers it,
     * unchanged on 60Hz phones). Compose springs/carousel are
     * frame-driven, so they simply get more frames to be smooth
     * with. Android 15+ also gets an explicit requested frame rate
     * on the decor view so the system does not down-clock Cosmic
     * to 60Hz between gestures.
     */
    private fun requestHighestRefreshRate() {
        // Battery: in power-save mode leave the display rate alone.
        val power = getSystemService(android.os.PowerManager::class.java)
        if (power?.isPowerSaveMode == true) return
        runCatching {
            val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION") windowManager.defaultDisplay
            } ?: return
            val current = display.mode
            val fastest = display.supportedModes
                .filter {
                    it.physicalWidth == current.physicalWidth &&
                        it.physicalHeight == current.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
            if (fastest != null && fastest.refreshRate > current.refreshRate + 1f) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = fastest.modeId
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                window.decorView.requestedFrameRate =
                    fastest?.refreshRate ?: current.refreshRate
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
