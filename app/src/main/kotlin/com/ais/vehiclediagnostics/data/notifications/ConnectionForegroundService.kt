package com.ais.vehiclediagnostics.data.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.power.CosmicWakeLock
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the OBD adapter connection alive while Cosmic is in the
 * background (screen off, another app in front), so live data, trip
 * recording and an in-progress key-programming wait are not killed
 * by Android reclaiming the process.
 *
 * What this does and does not do:
 *  - It only raises the process priority and shows the persistent
 *    "Cosmic connected to your car" notification with a Stop action.
 *    The Bluetooth/BLE/WiFi/USB sockets themselves still live in the
 *    existing transport managers; nothing is moved into the service.
 *  - If the process is killed anyway (force-stop, very low memory),
 *    the socket dies with it. START_NOT_STICKY is deliberate: a
 *    restarted service would claim "connected" with no connection.
 *  - While running it watches ActiveOBDManager.connectionState: a
 *    Connected -> Disconnected/Error transition that the user did not
 *    ask for posts the "connection lost" notification and stops the
 *    service. This observer is the one place that fires that
 *    notification while background mode is on, because it outlives
 *    the Connection screen's ViewModel.
 *  - The notification's Stop action disconnects every transport via
 *    ActiveOBDManager (its bluetooth/ble/wifi/usb managers are public
 *    vals) and deactivates it, then stops the service — without a
 *    "connection lost" notification, since the user asked for it.
 */
@AndroidEntryPoint
class ConnectionForegroundService : Service() {

    @Inject lateinit var activeOBDManager: ActiveOBDManager
    @Inject lateinit var notifications: CosmicNotifications
    @Inject lateinit var wakeLock: CosmicWakeLock

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var sawConnected = false
    private var reconnectWaitJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Screen locked / phone asleep: keep the CPU awake enough for
        // the adapter socket and any scan/key/trip work on it. Timeout
        // is a safeguard; onDestroy releases. Scan/key/trip holders in
        // CosmicWakeLock cover those jobs even if this service is off.
        wakeLock.acquire(
            CosmicWakeLock.HOLDER_CONNECTION_SESSION,
            CosmicWakeLock.TIMEOUT_SESSION_MS
        )
        scope.launch {
            activeOBDManager.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Connected -> {
                        sawConnected = true
                        reconnectWaitJob?.cancel()
                        reconnectWaitJob = null
                    }
                    is ConnectionState.Disconnected,
                    is ConnectionState.Error -> {
                        if (sawConnected && !suppressLostNotification &&
                            activeOBDManager.reconnectInProgress &&
                            !activeOBDManager.userDisconnectRequested
                        ) {
                            // A drop ConnectionViewModel is already
                            // retrying with backoff: stay up (the
                            // process priority is what lets the
                            // retry run in the background) and only
                            // report "lost" if recovery does not
                            // land inside the window. The ViewModel
                            // also stops this service itself when it
                            // gives up.
                            if (reconnectWaitJob?.isActive != true) {
                                reconnectWaitJob = scope.launch {
                                    delay(RECONNECT_WAIT_MS)
                                    if (activeOBDManager.connectionState.value
                                        !is ConnectionState.Connected &&
                                        !suppressLostNotification
                                    ) {
                                        notifications.connectionLost()
                                        stopSelf()
                                    }
                                }
                            }
                            return@collect
                        }
                        if (sawConnected && !suppressLostNotification) {
                            notifications.connectionLost()
                        }
                        // Also covers the race where the disconnect beat
                        // onCreate: the replayed state is already
                        // Disconnected, sawConnected is false, no
                        // notification — but the service must not linger
                        // claiming a connection that is gone. The service
                        // is only ever started on Connected, never during
                        // Connecting, so stopping here is safe.
                        stopSelf()
                    }
                    else -> Unit // Connecting / Initializing: keep waiting.
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            disconnectAndStop()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_PAUSE) {
            // Pause background session only; adapter connection stays up.
            suppressLostNotification = true
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = notifications.buildConnectionNotification(stopActionIntent(), pauseActionIntent())
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // API 34+: type must be stated and match the manifest
                // (connectedDevice) and its prerequisite permissions
                // (e.g. BLUETOOTH_CONNECT granted). If that prerequisite
                // is missing this throws SecurityException — handled below.
                startForeground(
                    CosmicNotifications.ID_FOREGROUND_CONNECTION,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                // API 33 (minSdk): two-arg form; the manifest type applies.
                startForeground(CosmicNotifications.ID_FOREGROUND_CONNECTION, notification)
            }
        } catch (_: Exception) {
            // Never crash the app over background mode. stopSelf() also
            // satisfies Android's "must call startForeground promptly"
            // rule for a service started with startForegroundService().
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wakeLock.release(CosmicWakeLock.HOLDER_CONNECTION_SESSION)
        scope.cancel()
        super.onDestroy()
    }

    /** Stop action: user asked to end it — disconnect, no "lost" notification. */
    private fun disconnectAndStop() {
        suppressLostNotification = true
        // Her tap wins over auto-reconnect (see ActiveOBDManager).
        activeOBDManager.userDisconnectRequested = true
        reconnectWaitJob?.cancel()
        try {
            activeOBDManager.bluetooth.disconnect()
            activeOBDManager.ble.disconnect()
            activeOBDManager.wifi.disconnect()
            activeOBDManager.usb.disconnect()
            activeOBDManager.deactivate()
        } catch (_: Exception) {
            // A transport already gone must not block stopping.
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopActionIntent(): PendingIntent {
        val intent = Intent(this, ConnectionForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this,
            REQUEST_STOP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pauseActionIntent(): PendingIntent {
        val intent = Intent(this, ConnectionForegroundService::class.java).apply { action = ACTION_PAUSE }
        return PendingIntent.getService(this, REQUEST_PAUSE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    companion object {
        private const val ACTION_PAUSE = "com.ais.vehiclediagnostics.action.PAUSE_CONNECTION_SERVICE"
        private const val REQUEST_PAUSE = 2002
        private const val ACTION_STOP =
            "com.ais.vehiclediagnostics.action.STOP_CONNECTION_SERVICE"
        private const val REQUEST_STOP = 2001
        /** Longer than ConnectionViewModel's whole backoff budget. */
        private const val RECONNECT_WAIT_MS = 6 * 60_000L

        /**
         * Set before any user-initiated teardown (Stop action, in-app
         * Disconnect, turning the background toggle off) so the
         * Connected -> Disconnected transition it causes is not
         * reported as a lost connection. Reset on the next start().
         * Same-process only, which is fine: service and UI share it.
         */
        @Volatile
        private var suppressLostNotification: Boolean = false

        /**
         * Starts the service if the background-connection toggle is on.
         * Call when the connection becomes Connected, ideally while the
         * app is in the foreground: Android 12+ throws
         * ForegroundServiceStartNotAllowedException for background
         * starts, which is caught here — the connection itself is
         * unaffected, it just gets no foreground protection.
         */
        fun start(context: Context, localStore: LocalStore) {
            if (!localStore.backgroundConnectionEnabled()) return
            suppressLostNotification = false
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ConnectionForegroundService::class.java)
                )
            } catch (_: Exception) {
                // Background-start restriction or OEM quirk: stay silent.
            }
        }

        /**
         * Stops the service only — the adapter connection stays up.
         * Used on disconnect and when the background toggle goes off.
         */
        fun stop(context: Context) {
            suppressLostNotification = true
            try {
                context.stopService(Intent(context, ConnectionForegroundService::class.java))
            } catch (_: Exception) {
                // Already stopped.
            }
        }
    }
}
