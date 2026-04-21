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
        val splashScreen = installSplashScreen()
        
        super.onCreate(savedInstanceState)
        
        // Transition directly to MainActivity
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
