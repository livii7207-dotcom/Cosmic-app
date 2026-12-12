package com.ais.vehiclediagnostics

import android.app.Application
import com.ais.vehiclediagnostics.data.crash.CrashCapture
import com.ais.vehiclediagnostics.data.trips.TripTracker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AISApplication : Application() {

    @Inject
    lateinit var tripTracker: TripTracker

    override fun onCreate() {
        super.onCreate()
        // First: record any crash so Settings can show it next launch.
        CrashCapture.install(this)
        // Trips record themselves while the app is open and connected.
        tripTracker.start()
    }
}
