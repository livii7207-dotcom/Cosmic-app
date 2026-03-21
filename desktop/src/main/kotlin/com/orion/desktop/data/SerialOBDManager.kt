package com.orion.desktop.data

import com.fazecast.jSerialComm.SerialPort
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DesktopConnectionState {
    DISCONNECTED, CONNECTING, CONNECTED, ERROR
}

data class DesktopConnectionStatus(
    val state: DesktopConnectionState = DesktopConnectionState.DISCONNECTED,
    val portName: String = "",
    val adapterInfo: String = "",
    val errorMessage: String = ""
)

/**
 * Manages wired USB/Serial OBD-II connection on Windows desktop via jSerialComm.
 * Supports ELM327-based USB cables (FTDI, CP210x, CH340, Prolific).
 */
class SerialOBDManager {
    private val _connectionStatus = MutableStateFlow(DesktopConnectionStatus())
    val connectionStatus: StateFlow<DesktopConnectionStatus> = _connectionStatus.asStateFlow()

    private var serialPort: SerialPort? = null

    fun getAvailablePorts(): List<SerialPort> {
        return SerialPort.getCommPorts()
            .filter { port ->
                // Filter to likely OBD devices based on description
                val desc = port.portDescription?.lowercase() ?: ""
                desc.contains("usb") || desc.contains("serial") ||
                        desc.contains("ftdi") || desc.contains("cp210") ||
                        desc.contains("ch340") || desc.contains("prolific") ||
                        port.systemPortName.startsWith("COM")
            }
            .toList()
    }

    suspend fun connect(port: SerialPort): Result<Unit> = withContext(Dispatchers.IO) {
        _connectionStatus.value = DesktopConnectionStatus(
            state = DesktopConnectionState.CONNECTING,
            portName = port.systemPortName
        )
        try {
            port.setComPortParameters(38400, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
            port.setComPortTimeouts(
                SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                2000, 0
            )

            if (!port.openPort()) {
                _connectionStatus.value = DesktopConnectionStatus(
                    state = DesktopConnectionState.ERROR,
                    errorMessage = "Failed to open port ${port.systemPortName}"
                )
                return@withContext Result.failure(Exception("Cannot open port"))
            }

            serialPort = port

            // Initialize ELM327
            delay(500)
            sendRaw("AT Z")
            delay(1000)
            sendRaw("AT E0")
            sendRaw("AT L0")
            sendRaw("AT S0")
            sendRaw("AT H1")
            sendRaw("AT AT1")
            sendRaw("AT SP 0")

            val info = sendRaw("AT I")

            _connectionStatus.value = DesktopConnectionStatus(
                state = DesktopConnectionState.CONNECTED,
                portName = port.systemPortName,
                adapterInfo = info.trim()
            )
            Result.success(Unit)
        } catch (e: Exception) {
            _connectionStatus.value = DesktopConnectionStatus(
                state = DesktopConnectionState.ERROR,
                errorMessage = "Connection error: ${e.message}"
            )
            Result.failure(e)
        }
    }

    suspend fun sendCommand(command: String, timeoutMs: Long = 2000): String =
        withContext(Dispatchers.IO) {
            sendRaw(command, timeoutMs)
        }

    private fun sendRaw(command: String, timeoutMs: Long = 2000): String {
        val port = serialPort ?: return "NOT CONNECTED"
        return try {
            val bytes = "$command\r".toByteArray()
            port.writeBytes(bytes, bytes.size.toLong())

            val buffer = StringBuilder()
            val buf = ByteArray(1024)
            val startTime = System.currentTimeMillis()

            while (System.currentTimeMillis() - startTime < timeoutMs) {
                val available = port.bytesAvailable()
                if (available > 0) {
                    val read = port.readBytes(buf, minOf(available, buf.size).toLong())
                    if (read > 0) {
                        val chunk = String(buf, 0, read)
                        buffer.append(chunk)
                        if (chunk.contains('>')) break
                    }
                } else {
                    Thread.sleep(10)
                }
            }
            buffer.toString().trim()
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    fun disconnect() {
        serialPort?.closePort()
        serialPort = null
        _connectionStatus.value = DesktopConnectionStatus(state = DesktopConnectionState.DISCONNECTED)
    }

    val isConnected: Boolean get() = serialPort?.isOpen == true
}
