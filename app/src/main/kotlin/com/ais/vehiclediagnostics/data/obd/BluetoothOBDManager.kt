package com.ais.vehiclediagnostics.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val commandMutex = Mutex()

    // Orion_2.pdf: all hardware communication goes through the
    // ObdAdapter interface. The manager never touches the socket
    // or its streams directly — BluetoothObdAdapter owns them.
    private var adapter: ObdAdapter? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    val isConnected: Boolean get() = adapter?.isConnected() == true

    /** True when the phone's Bluetooth radio is switched on. */
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice): Result<Unit> = withContext(Dispatchers.IO) {
        _connectionState.value = ConnectionState.Connecting(device.name ?: "Unknown")
        try {
            disconnect()
            val newSocket = device.createRfcommSocketToServiceRecord(sppUuid)
            bluetoothAdapter?.cancelDiscovery()
            newSocket.connect()
            // Orion_2.pdf: wrap the SPP socket in the adapter layer.
            adapter = BluetoothObdAdapter(newSocket)
            _connectionState.value = ConnectionState.Initializing
            initializeAdapter(device.name)
            Result.success(Unit)
        } catch (e: IOException) {
            _connectionState.value = ConnectionState.Error("Connection failed: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun initializeAdapter(deviceName: String?) {
        // ELM327 initialization sequence
        sendRawCommand("AT Z", 2000)  // Reset
        delay(500)
        sendRawCommand("AT E0", 500)  // Echo off
        sendRawCommand("AT L0", 500)  // Linefeeds off
        sendRawCommand("AT S0", 500)  // Spaces off
        sendRawCommand("AT H1", 500)  // Headers on (for multi-module)
        sendRawCommand("AT AT1", 500) // Adaptive timing
        sendRawCommand("AT SP 0", 500) // Auto protocol

        // Detect adapter capabilities
        val deviceInfo = sendRawCommand("AT I", 1000)
        val protocolResponse = sendRawCommand("AT DP", 1000)

        val capability = detectCapability(deviceName, deviceInfo, protocolResponse)
        _adapterCapability.value = capability
        _connectionState.value = ConnectionState.Connected(capability)
    }

    private fun detectCapability(
        deviceName: String?,
        deviceInfo: String,
        protocolResponse: String
    ): AdapterCapability {
        // Only an adapter that actually reports "MX+" is an MX+.
        // The old code named ANY OBDLink device "OBDLink MX+", which
        // wrongly gave non-MX+ OBDLink adapters the Full tier (and
        // with it, UDS security access they may not support).
        val adapterName = when {
            deviceInfo.contains("MX+", ignoreCase = true) -> "OBDLink MX+"
            deviceInfo.contains("OBDLink LX", ignoreCase = true) ||
                (deviceName?.contains("LX", ignoreCase = true) == true &&
                    deviceInfo.contains("OBDLink", ignoreCase = true)) -> "OBDLink LX"
            deviceInfo.contains("OBDLink", ignoreCase = true) -> "OBDLink"
            deviceInfo.contains("vLinker", ignoreCase = true) -> "vLinker"
            deviceInfo.contains("Vgate", ignoreCase = true) ||
                deviceInfo.contains("iCar Pro", ignoreCase = true) -> "Vgate iCar Pro"
            deviceInfo.contains("UCSI", ignoreCase = true) ||
                deviceInfo.contains("UniCarScan", ignoreCase = true) -> "UniCarScan UCSI-2000"
            deviceInfo.contains("v2.2", ignoreCase = true) -> "ELM327 v2.2"
            deviceInfo.contains("v1.5", ignoreCase = true) -> "ELM327 v1.5"
            deviceInfo.contains("ELM327", ignoreCase = true) -> "ELM327"
            else -> "Unknown OBD Adapter"
        }

        // Orion_2.pdf: compatibility decides the tier. Only the
        // named Full adapters (OBDLink LX / MX+) get Full; Vgate,
        // UniCarScan and vLinker are diagnostics-only (MID); cheap
        // clones (v1.5 / v2.1) and unrecognised adapters are BASIC.
        val compatibility = AdapterCompatibilityCatalog.classify(
            deviceName = "${deviceName.orEmpty()} $adapterName",
            deviceInfo = deviceInfo
        )
        val tier = AdapterCompatibilityCatalog.tierFor(compatibility)

        val protocol = when {
            protocolResponse.contains("ISO 15765", ignoreCase = true) -> OBDProtocol.ISO_15765_4_CAN_11BIT_500K
            protocolResponse.contains("ISO 14230", ignoreCase = true) -> OBDProtocol.ISO_14230_4_KWP
            protocolResponse.contains("ISO 9141", ignoreCase = true) -> OBDProtocol.ISO_9141_2
            else -> OBDProtocol.AUTO
        }

        return AdapterCapability(
            tier = tier,
            supportsIsoTp = tier != AdapterTier.BASIC || protocol == OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
            supportsUds = tier == AdapterTier.FULL,
            supportsMultiModule = tier != AdapterTier.BASIC,
            supportsFastLiveData = tier == AdapterTier.FULL,
            maxProtocol = protocol,
            adapterName = adapterName,
            firmwareVersion = deviceInfo,
            compatibility = compatibility,
            compatibilityNote = AdapterCompatibilityCatalog.noteFor(compatibility)
        )
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Long = 2000): OBDResponse =
        withContext(Dispatchers.IO) {
            val raw = sendRawCommand(command.command, timeoutMs)
            val isError = raw.contains("ERROR") || raw.contains("UNABLE") ||
                    raw.contains("BUS BUSY") || raw.contains("STOPPED")
            OBDResponse(
                raw = raw,
                command = command,
                isError = isError,
                errorMessage = if (isError) raw else ""
            )
        }

    private suspend fun sendRawCommand(command: String, timeoutMs: Long = 2000): String =
        withContext(Dispatchers.IO) {
            commandMutex.withLock {
                try {
                    val obd = adapter ?: return@withLock "NOT CONNECTED"

                    obd.write("$command\r".toByteArray())

                    val buffer = StringBuilder()
                    val startTime = System.currentTimeMillis()

                    while (System.currentTimeMillis() - startTime < timeoutMs) {
                        val chunk = obd.read()
                        if (chunk.isNotEmpty()) {
                            for (byte in chunk) {
                                val char = byte.toInt().toChar()
                                buffer.append(char)
                                if (char == '>') break
                            }
                            if (buffer.contains('>')) break
                        } else {
                            delay(10)
                        }
                    }
                    buffer.toString().trim()
                } catch (e: IOException) {
                    "ERROR: ${e.message}"
                }
            }
        }

    fun disconnect() {
        try {
            adapter?.close()
        } catch (_: IOException) {}
        adapter = null
        _connectionState.value = ConnectionState.Disconnected
    }
}

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    data class Connecting(val deviceName: String) : ConnectionState()
    object Initializing : ConnectionState()
    data class Connected(val capability: AdapterCapability) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}
