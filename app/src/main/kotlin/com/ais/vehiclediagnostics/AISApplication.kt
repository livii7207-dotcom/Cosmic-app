package com.ais.vehiclediagnostics

import android.app.Application
import com.ais.vehiclediagnostics.data.crash.CrashCapture
import com.ais.vehiclediagnostics.data.security.VerifiedProcedureStore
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
        runCatching { CrashCapture.install(this) }
        // Verified key procedures (starts empty; golden-vector gated).
        runCatching {
            assets.open(VerifiedProcedureStore.ASSET_NAME).bufferedReader()
                .use { VerifiedProcedureStore.installFromJson(it.readText()) }
        }
        // Trips record themselves while the app is open and connected.
        // A trip-recorder hiccup must never stop the app opening.
        runCatching { tripTracker.start() }
    }
}
