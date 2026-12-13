package com.ais.vehiclediagnostics

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var localStore: LocalStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                        AppNavigation()
                        var showSplash by remember { mutableStateOf(true) }
                        if (showSplash) {
                            SplashLogo(onDone = { showSplash = false })
                        }
                    }
                }
            }
        }
    }

}
