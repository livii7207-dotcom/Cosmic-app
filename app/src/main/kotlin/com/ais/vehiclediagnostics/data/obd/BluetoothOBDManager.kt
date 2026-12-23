package com.ais.vehiclediagnostics.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import androidx.compose.runtime.Immutable
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothOBDManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothAdapter: BluetoothAdapter?
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // Orion_2.pdf: all hardware communication goes through the
    // ObdAdapter interface, and all ELM327 behaviour (AT init,
    // capability detection, command round-trips) lives in
    // Elm327Session. The manager never touches the socket or its
    // streams directly — BluetoothObdAdapter owns them.
    private var adapter: ObdAdapter? = null
    private var session: Elm327Session? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    val isConnected: Boolean get() = adapter?.isConnected() == true

    /** True when the phone's Bluetooth radio is switched on. */
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasConnectPermission(): Boolean = BluetoothPermissions.hasConnect(context)

    /** Device handle for a remembered MAC (auto-connect), or null. */
    fun remoteDevice(address: String): BluetoothDevice? = try {
        bluetoothAdapter?.getRemoteDevice(address)
    } catch (_: Exception) {
        null
    }

    /**
     * Bonded devices, or empty when BLUETOOTH_CONNECT is missing.
     * bondedDevices throws SecurityException without it — that was
     * the Retry-rescan crash. Callers check hasConnectPermission()
     * to tell "no permission" apart from "none paired".
     */
    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        if (!hasConnectPermission()) return emptyList()
        return try {
            bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice): Result<Unit> = withContext(Dispatchers.IO) {
        val deviceName = BluetoothPermissions.safeName(device)
        _connectionState.value = ConnectionState.Connecting(deviceName ?: "Unknown")
        try {
            if (!hasConnectPermission()) {
                throw SecurityException(BluetoothPermissions.PERMISSION_MESSAGE)
            }
            disconnect()
            val newSocket = device.createRfcommSocketToServiceRecord(sppUuid)
            bluetoothAdapter?.cancelDiscovery()
            newSocket.connect()
            // Orion_2.pdf: wrap the SPP socket in the adapter layer.
            adapter = BluetoothObdAdapter(newSocket)
            _connectionState.value = ConnectionState.Initializing
            val newSession = Elm327Session(adapter!!)
            session = newSession
            val capability = newSession.initialize(deviceName, ObdTransport.CLASSIC)
            _adapterCapability.value = capability
            _connectionState.value = ConnectionState.Connected(capability)
            Result.success(Unit)
        } catch (e: SecurityException) {
            _connectionState.value =
                ConnectionState.Error(BluetoothPermissions.PERMISSION_MESSAGE)
            Result.failure(e)
        } catch (e: Exception) {
            // IOException and anything else the stack throws:
            // a failed connect is an error state, never a crash.
            _connectionState.value = ConnectionState.Error("Connection failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Long = 2000): OBDResponse =
        withContext(Dispatchers.IO) {
            session?.sendCommand(command, timeoutMs)
                ?: notConnectedResponse(command)
        }

    fun disconnect() {
        try {
            adapter?.close()
        } catch (_: Exception) {
            // Disconnect must never crash (incl. SecurityException
            // if permission was revoked while connected).
        }
        adapter = null
        session = null
        _connectionState.value = ConnectionState.Disconnected
    }
}

@Immutable
sealed class ConnectionState {
    object Disconnected : ConnectionState()
    data class Connecting(val deviceName: String) : ConnectionState()
    object Initializing : ConnectionState()
    data class Connected(val capability: AdapterCapability) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}
