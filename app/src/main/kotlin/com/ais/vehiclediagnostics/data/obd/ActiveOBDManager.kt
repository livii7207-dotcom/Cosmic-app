package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes OBD commands to whichever physical connection is currently active
 * (classic Bluetooth, BLE, WiFi or USB). The ConnectionViewModel sets the
 * active type when a connection is established; all other repositories go
 * through this class, so every screen works identically on every transport.
 */
@Singleton
class ActiveOBDManager @Inject constructor(
    val bluetooth: BluetoothOBDManager,
    val ble: BleOBDManager,
    val wifi: WifiOBDManager,
    val usb: UsbOBDManager
) {
    enum class ConnectionType { NONE, BLUETOOTH, BLE, WIFI, USB }

    @Volatile
    var activeType: ConnectionType = ConnectionType.NONE
        private set

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    /**
     * True after the user explicitly disconnects (Connect card,
     * Settings, or the background notification's Stop). Shared
     * here because those three places bypass each other: without
     * it, auto-reconnect would undo her disconnect tap. Cleared
     * by any manual connect and by entry auto-connect.
     */
    @Volatile
    var userDisconnectRequested: Boolean = false

    /**
     * True while ConnectionViewModel is retrying a dropped
     * adapter with backoff. The foreground service reads it so a
     * drop that is being recovered does not post "connection
     * lost" and stop itself mid-recovery.
     */
    @Volatile
    var reconnectInProgress: Boolean = false

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    fun activate(type: ConnectionType) {
        activeType = type
    }

    fun updateState(state: ConnectionState) {
        _connectionState.value = state
    }

    fun updateCapability(cap: AdapterCapability) {
        _adapterCapability.value = cap
    }

    fun deactivate() {
        activeType = ConnectionType.NONE
        _connectionState.value = ConnectionState.Disconnected
        _adapterCapability.value = AdapterCapability()
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Long = 2000): OBDResponse =
        when (activeType) {
            ConnectionType.BLUETOOTH -> bluetooth.sendCommand(command, timeoutMs)
            ConnectionType.BLE -> ble.sendCommand(command, timeoutMs)
            ConnectionType.WIFI -> wifi.sendCommand(command, timeoutMs)
            ConnectionType.USB -> usb.sendCommand(command, timeoutMs.toInt())
            ConnectionType.NONE -> OBDResponse("NOT CONNECTED", command, true, "No active connection")
        }
}
