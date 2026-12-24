package com.ais.vehiclediagnostics

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

/**
 * SplashActivity: Handles the initial application entry using the official Android Splash Screen API.
 * This ensures a smooth, professional transition into the main application.
 */
@SuppressLint("CustomSplashScreen")
class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install the splash screen before calling super.onCreate()
        // Splash styling must never block opening the app.
        runCatching { installSplashScreen() }
        
        super.onCreate(savedInstanceState)
        
        // Transition directly to MainActivity, forwarding the payoff
        // extra (launcher shortcut / notification) so Dashboard can
        // open the matching card. CLEAR_TOP + SINGLE_TOP (with
        // MainActivity singleTop) routes a warm tap through
        // onNewIntent instead of stacking a second MainActivity.
        startActivity(Intent(this, MainActivity::class.java).apply {
            intent?.getStringExtra(MainActivity.EXTRA_PAYOFF)?.let { payoff ->
                putExtra(MainActivity.EXTRA_PAYOFF, payoff)
            }
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        })
        finish()
    }
}
