package com.ais.vehiclediagnostics

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Permissions handled - app continues regardless
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request all required permissions immediately
        requestAllPermissions()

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

    private fun requestAllPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        // Microphone for voice input
        permissionsToRequest.add(Manifest.permission.RECORD_AUDIO)

        // Camera for VIN scanning
        permissionsToRequest.add(Manifest.permission.CAMERA)

        // Notifications (Android 13+; minSdk is 33 so it always exists).
        // Denying it is fine — CosmicNotifications checks at post time
        // and Settings can ask again when the toggle is turned on.
        permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)

        // Bluetooth permissions (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            permissionsToRequest.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }

        // Note: USB host access uses a custom broadcast action, not a system permission.
        // INTERNET and ACCESS_NETWORK_STATE are install-time only, not runtime-requestable.

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }
}
