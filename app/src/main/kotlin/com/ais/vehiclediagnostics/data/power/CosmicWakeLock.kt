package com.ais.vehiclediagnostics.data.power

import android.content.Context
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One shared PARTIAL_WAKE_LOCK so work keeps running with the screen
 * locked: a scan, a key-programming job (including the GM/Ford
 * 10-minute security wait), a recorded trip, and the connected
 * session held by ConnectionForegroundService.
 *
 * Rules that keep this from draining the battery by accident:
 *  - Holders are named and tracked in a set; the underlying lock is
 *    released as soon as the last holder releases. Overlapping jobs
 *    (e.g. a scan during a trip) share the one lock.
 *  - Every acquire carries a timeout, so even if a release is missed
 *    (crash in a finally-less path, process weirdness) Android drops
 *    the lock on its own. Callers must still release in finally /
 *    onDestroy / end-of-trip — the timeout is a safeguard, not the
 *    mechanism.
 *  - PARTIAL only: CPU stays awake, screen stays off. Nothing here
 *    turns the display on.
 *
 * Limits, honestly: a wake lock does not override Battery Saver or
 * every OEM's background Bluetooth throttling, and Doze can still
 * defer network access. It keeps Cosmic's own code and the adapter
 * socket polling alive; it cannot force the phone or the adapter to
 * behave. Settings hints at exempting Cosmic from battery
 * optimization for long sessions.
 */
@Singleton
class CosmicWakeLock @Inject constructor(
    @ApplicationContext context: Context
) {
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val wakeLock: PowerManager.WakeLock? = powerManager?.newWakeLock(
        PowerManager.PARTIAL_WAKE_LOCK,
        "Cosmic::ConnectionWakeLock"
    )?.apply { setReferenceCounted(false) }

    private val holders = mutableSetOf<String>()

    companion object {
        const val HOLDER_SCAN = "scan"
        const val HOLDER_KEY_PROGRAMMING = "key_programming"
        const val HOLDER_TRIP = "trip"
        const val HOLDER_CONNECTION_SESSION = "connection_session"

        const val TIMEOUT_SCAN_MS = 10 * 60 * 1000L
        /** Covers the 10-minute security wait plus enrollment, with room. */
        const val TIMEOUT_KEY_PROGRAMMING_MS = 30 * 60 * 1000L
        const val TIMEOUT_TRIP_MS = 30 * 60 * 1000L
        /** Safeguard cap for a connected session left running parked. */
        const val TIMEOUT_SESSION_MS = 2 * 60 * 60 * 1000L
    }

    @Synchronized
    fun acquire(holder: String, timeoutMs: Long) {
        holders.add(holder)
        try {
            wakeLock?.acquire(timeoutMs)
        } catch (_: Exception) {
            // No wake lock (missing permission on some OEM build, etc.)
            // must never break the job it was protecting.
        }
    }

    /**
     * For long-running holders (a trip): if the timeout safeguard
     * already dropped the lock but the job is still active, take it
     * again. No-op if this holder never acquired or lock still held.
     */
    @Synchronized
    fun refreshIfNeeded(holder: String, timeoutMs: Long) {
        if (holder in holders && wakeLock?.isHeld != true) {
            try {
                wakeLock?.acquire(timeoutMs)
            } catch (_: Exception) {
            }
        }
    }

    @Synchronized
    fun release(holder: String) {
        holders.remove(holder)
        if (holders.isEmpty()) {
            try {
                if (wakeLock?.isHeld == true) wakeLock.release()
            } catch (_: Exception) {
                // Already released by timeout.
            }
        }
    }
}
