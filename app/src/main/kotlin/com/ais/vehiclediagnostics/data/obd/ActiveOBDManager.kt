package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes OBD commands to whichever physical connection is currently active
 * (Bluetooth or USB). The ConnectionViewModel sets the active type when a
 * connection is established; all other repositories go through this class.
 */
@Singleton
class ActiveOBDManager @Inject constructor(
    val bluetooth: BluetoothOBDManager,
    val usb: UsbOBDManager
) {
    enum class ConnectionType { NONE, BLUETOOTH, USB }

    private val _activeType = AtomicReference(ConnectionType.NONE)
    val activeType: ConnectionType get() = _activeType.get()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    fun activate(type: ConnectionType) {
        _activeType.set(type)
    }

    fun updateState(state: ConnectionState) {
        _connectionState.value = state
    }

    fun updateCapability(cap: AdapterCapability) {
        _adapterCapability.value = cap
    }

    fun deactivate() {
        _activeType.set(ConnectionType.NONE)
        _connectionState.value = ConnectionState.Disconnected
        _adapterCapability.value = AdapterCapability()
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Long = 2000): OBDResponse =
        when (activeType) {
            ConnectionType.BLUETOOTH -> bluetooth.sendCommand(command, timeoutMs)
            ConnectionType.USB -> usb.sendCommand(command, timeoutMs.toInt())
            ConnectionType.NONE -> OBDResponse("NOT CONNECTED", command, true, "No active connection")
        }
}
