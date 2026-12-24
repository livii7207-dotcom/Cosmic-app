package com.ais.vehiclediagnostics

import android.app.Application
import android.util.Log
import com.ais.vehiclediagnostics.data.crash.CrashCapture
import com.ais.vehiclediagnostics.data.security.VerifiedProcedureStore
import com.ais.vehiclediagnostics.data.trips.TripTracker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class AISApplication : Application() {

    private companion object {
        const val TAG = "CosmicStartup"
    }

    // Lazy on purpose: injecting TripTracker itself would construct
    // it (and the whole OBD/local-store/wake-lock graph behind it)
    // during Application injection, before onCreate's guards run.
    // A failure there crashed the app before splash. The Provider
    // defers construction to the guarded call in onCreate below.
    @Inject
    lateinit var tripTrackerProvider: Provider<TripTracker>

    override fun onCreate() {
        super.onCreate()
        // First, before anything else can fail: record any crash so
        // Settings can show it next launch.
        runCatching { CrashCapture.install(this) }
            .onFailure { Log.e(TAG, "CrashCapture install failed", it) }
        // Verified key procedures (starts empty; golden-vector gated).
        runCatching {
            assets.open(VerifiedProcedureStore.ASSET_NAME).bufferedReader()
                .use { VerifiedProcedureStore.installFromJson(it.readText()) }
        }.onFailure { Log.e(TAG, "Verified procedure load failed", it) }
        // Trips record themselves while the app is open and connected.
        // Construction happens here, inside the guard: a trip-recorder
        // hiccup must never stop the app opening. Trip tracking itself
        // is unchanged — it still starts on every launch.
        runCatching { tripTrackerProvider.get().start() }
            .onFailure { Log.e(TAG, "TripTracker start failed", it) }
    }
}
