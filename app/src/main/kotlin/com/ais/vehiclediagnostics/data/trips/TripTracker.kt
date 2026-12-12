package com.ais.vehiclediagnostics.data.trips

import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.TripRecord
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.power.CosmicWakeLock
import com.ais.vehiclediagnostics.domain.model.PID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Trip tracker: records trips automatically from live OBD data while the
 * app is open and connected. No manual entry, no background service.
 *
 * How it works, plainly: every few seconds it reads engine speed, road
 * speed and fuel use from the car. Engine on (RPM above idle) starts a
 * trip; engine off for a minute ends it. Distance is speed × time.
 * Fuel used is the car's own fuel-rate reading × time — if the car
 * doesn't report fuel rate, the trip is still saved, but MPG is shown
 * as "not available" instead of guessed.
 *
 * Trips record while Cosmic is connected — including with the screen
 * locked, via ConnectionForegroundService plus a partial wake lock
 * held only while a trip is actually recording (released when the
 * trip ends). Short drives under 0.2 miles are dropped — they are
 * usually just moving the car in a driveway.
 */
@Singleton
class TripTracker @Inject constructor(
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager,
    private val localStore: LocalStore,
    private val wakeLock: CosmicWakeLock
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val pollPids = listOf(PID.ENGINE_RPM, PID.VEHICLE_SPEED, PID.FUEL_RATE)

    private var running = false
    private var currentTrip: MutableTrip? = null
    private var lastEngineOffAt: Long = 0L
    private var lastPollAt: Long = 0L
    private var lastFuelRateKnown: Boolean = false

    fun start() {
        if (running) return
        running = true
        scope.launch {
            while (isActive) {
                try {
                    pollOnce()
                } catch (_: Exception) {
                    // Not connected, or the car didn't answer — end any
                    // open trip and wait for the next poll.
                    endTripIfAny(reason = "disconnected")
                }
                delay(POLL_MS)
            }
        }
    }

    private suspend fun pollOnce() {
        if (activeOBDManager.activeType == ActiveOBDManager.ConnectionType.NONE) {
            endTripIfAny(reason = "disconnected")
            return
        }
        val now = System.currentTimeMillis()
        val values = obdRepository.readLiveValues(pollPids)
        val rpm = values[PID.ENGINE_RPM]?.value ?: 0.0
        val speedKmh = values[PID.VEHICLE_SPEED]?.value
        val fuelRateLPerHour = values[PID.FUEL_RATE]?.value

        val dtHours = if (lastPollAt > 0L) {
            ((now - lastPollAt).coerceAtMost(30_000L)) / 3_600_000.0
        } else 0.0
        lastPollAt = now

        val engineOn = rpm > 100.0
        if (engineOn) {
            lastEngineOffAt = 0L
            if (currentTrip == null) {
                currentTrip = MutableTrip(startTime = now)
                // Recording: keep polling with the screen locked.
                // Released in endTripIfAny; timeout is a safeguard and
                // refreshIfNeeded re-takes it on long trips.
                wakeLock.acquire(
                    CosmicWakeLock.HOLDER_TRIP,
                    CosmicWakeLock.TIMEOUT_TRIP_MS
                )
            } else {
                wakeLock.refreshIfNeeded(
                    CosmicWakeLock.HOLDER_TRIP,
                    CosmicWakeLock.TIMEOUT_TRIP_MS
                )
            }
            val trip = currentTrip ?: return
            if (dtHours > 0.0) {
                if (speedKmh != null && speedKmh > 0.0) {
                    trip.distanceMiles += speedKmh * KM_TO_MILES * dtHours
                }
                if (fuelRateLPerHour != null) {
                    trip.fuelGallons = (trip.fuelGallons ?: 0.0) + fuelRateLPerHour * L_TO_GALLONS * dtHours
                    lastFuelRateKnown = true
                }
            }
        } else {
            if (currentTrip != null) {
                if (lastEngineOffAt == 0L) lastEngineOffAt = now
                if (now - lastEngineOffAt >= ENGINE_OFF_GRACE_MS) {
                    endTripIfAny(reason = "engine off")
                }
            }
        }
    }

    private fun endTripIfAny(reason: String) {
        val trip = currentTrip ?: return
        currentTrip = null
        wakeLock.release(CosmicWakeLock.HOLDER_TRIP)
        lastEngineOffAt = 0L
        lastPollAt = 0L
        if (trip.distanceMiles >= MIN_TRIP_MILES) {
            val now = System.currentTimeMillis()
            localStore.addTrip(
                TripRecord(
                    id = UUID.randomUUID().toString(),
                    startTime = trip.startTime,
                    endTime = now,
                    distanceMiles = trip.distanceMiles,
                    // Only report fuel use if the car actually reported it
                    // at least once during the trip.
                    fuelGallons = if (lastFuelRateKnown) trip.fuelGallons else null
                )
            )
        }
        lastFuelRateKnown = false
    }

    private class MutableTrip(
        val startTime: Long,
        var distanceMiles: Double = 0.0,
        var fuelGallons: Double? = null
    )

    companion object {
        private const val POLL_MS = 3_000L
        private const val ENGINE_OFF_GRACE_MS = 60_000L
        private const val MIN_TRIP_MILES = 0.2
        private const val KM_TO_MILES = 0.621371
        private const val L_TO_GALLONS = 0.264172
    }
}
