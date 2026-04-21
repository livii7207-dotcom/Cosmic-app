package com.ais.vehiclediagnostics.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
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
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothOBDManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothAdapter: BluetoothAdapter?
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    var lastConnectedDevice: BluetoothDevice? = null
        private set

    private val commandMutex = Mutex()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    val isConnected: Boolean get() = socket?.isConnected == true

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice): Result<Unit> = withContext(Dispatchers.IO) {
        _connectionState.value = ConnectionState.Connecting(device.name ?: "Unknown")
        disconnect()
        val newSocket = try {
            device.createRfcommSocketToServiceRecord(sppUuid)
        } catch (e: IOException) {
            _connectionState.value = ConnectionState.Error("Connection failed: ${e.message}")
            return@withContext Result.failure(e)
        }
        try {
            bluetoothAdapter?.cancelDiscovery()
            newSocket.connect()
            socket = newSocket
            inputStream = newSocket.inputStream
            outputStream = newSocket.outputStream
            _connectionState.value = ConnectionState.Initializing
            initializeAdapter()
            lastConnectedDevice = device
            Result.success(Unit)
        } catch (e: Exception) {
            try { newSocket.close() } catch (_: IOException) {}
            socket = null
            inputStream = null
            outputStream = null
            _connectionState.value = ConnectionState.Error("Connection failed: ${e.message}")
            Result.failure(IOException(e.message, e))
        }
    }

    private suspend fun initializeAdapter() {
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

        val capability = detectCapability(deviceInfo, protocolResponse)
        _adapterCapability.value = capability
        _connectionState.value = ConnectionState.Connected(capability)
    }

    private fun detectCapability(deviceInfo: String, protocolResponse: String): AdapterCapability {
        val adapterName = when {
            deviceInfo.contains("OBDLink", ignoreCase = true) -> "OBDLink MX+"
            deviceInfo.contains("OBDLINK", ignoreCase = true) -> "OBDLink"
            deviceInfo.contains("vLinker", ignoreCase = true) -> "vLinker"
            deviceInfo.contains("v2.2", ignoreCase = true) -> "ELM327 v2.2"
            deviceInfo.contains("v1.5", ignoreCase = true) -> "ELM327 v1.5"
            deviceInfo.contains("ELM327", ignoreCase = true) -> "ELM327"
            else -> "Unknown OBD Adapter"
        }

        val tier = when {
            adapterName.contains("OBDLink MX+", ignoreCase = true) -> AdapterTier.FULL
            adapterName.contains("OBDLink", ignoreCase = true) ||
                    adapterName.contains("vLinker", ignoreCase = true) -> AdapterTier.MID
            else -> AdapterTier.BASIC
        }

        val protocol = when {
            protocolResponse.contains("ISO 15765", ignoreCase = true) -> OBDProtocol.ISO_15765_4_CAN_11BIT_500K
            protocolResponse.contains("ISO 14230", ignoreCase = true) -> OBDProtocol.ISO_14230_4_KWP
            protocolResponse.contains("ISO 9141", ignoreCase = true) -> OBDProtocol.ISO_9141_2
            else -> OBDProtocol.AUTO
        }

        // Real ELM327 v1.5 chips were discontinued; any adapter claiming v1.5 today is a clone.
        val isLikelyClone = adapterName == "ELM327 v1.5"

        return AdapterCapability(
            tier = tier,
            supportsIsoTp = tier != AdapterTier.BASIC || protocol == OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
            supportsUds = tier == AdapterTier.FULL,
            supportsMultiModule = tier != AdapterTier.BASIC,
            supportsFastLiveData = tier == AdapterTier.FULL,
            maxProtocol = protocol,
            adapterName = adapterName,
            firmwareVersion = deviceInfo,
            isLikelyClone = isLikelyClone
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
                    val out = outputStream ?: return@withLock "NOT CONNECTED"
                    val inp = inputStream ?: return@withLock "NOT CONNECTED"

                    val cmdBytes = "$command\r".toByteArray()
                    out.write(cmdBytes)
                    out.flush()

                    val buffer = StringBuilder()
                    val startTime = System.currentTimeMillis()

                    while (System.currentTimeMillis() - startTime < timeoutMs) {
                        if (inp.available() > 0) {
                            val byte = inp.read()
                            if (byte == -1) break
                            val char = byte.toChar()
                            buffer.append(char)
                            if (char == '>') break // ELM327 prompt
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

    fun disconnect(clearLastDevice: Boolean = false) {
        try {
            socket?.close()
        } catch (_: IOException) {}
        socket = null
        inputStream = null
        outputStream = null
        if (clearLastDevice) lastConnectedDevice = null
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
