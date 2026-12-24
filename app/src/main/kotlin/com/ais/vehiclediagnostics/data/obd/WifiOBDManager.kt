package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import android.content.Context
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WiFi OBD manager — the Android counterpart of the iOS
 * WiFiOBDManager (Network framework, commit 73e1ef4).
 *
 * Connects over TCP to the host:port the user entered (default
 * 192.168.0.10:35000, like iOS) through [WifiObdAdapter], then
 * runs the shared [Elm327Session] (same AT init and tier gating
 * as Bluetooth). The endpoint is persisted in SharedPreferences
 * so the user only enters it once.
 *
 * The phone must already be on the adapter's WiFi network — the
 * adapter is a hotspot, joined in system settings. This class
 * only opens the TCP socket; it cannot join a network itself.
 *
 * Tier honesty: WiFi caps at MID (see [Elm327Session]) — no WiFi
 * adapter is a known Full adapter, and a WiFi link has never
 * been proven stable for UDS / ISO-TP key programming.
 */
@Singleton
class WifiOBDManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val DEFAULT_HOST: String = WifiObdAdapter.DEFAULT_HOST
        const val DEFAULT_PORT: Int = WifiObdAdapter.DEFAULT_PORT

        private const val PREFS_NAME = "cosmic_obd_wifi"
        private const val KEY_HOST = "wifi_host"
        private const val KEY_PORT = "wifi_port"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Last used WiFi endpoint, persisted across launches. */
    val savedHost: String get() = VaultCrypto.readEncryptedPref(prefs, KEY_HOST) ?: DEFAULT_HOST
    val savedPort: Int get() = prefs.getInt(KEY_PORT, DEFAULT_PORT)

    fun saveEndpoint(host: String, port: Int) {
        VaultCrypto.writeEncryptedPref(prefs, KEY_HOST, host)
        prefs.edit().putInt(KEY_PORT, port).apply()
    }

    private var adapter: WifiObdAdapter? = null
    private var session: Elm327Session? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    val isConnected: Boolean get() = adapter?.isConnected() == true

    suspend fun connect(host: String, port: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) {
            val message = "Enter the adapter's WiFi address (usually 192.168.0.10)."
            _connectionState.value = ConnectionState.Error(message)
            return@withContext Result.failure(IllegalArgumentException(message))
        }
        if (port !in 1..65535) {
            val message = "Port must be between 1 and 65535."
            _connectionState.value = ConnectionState.Error(message)
            return@withContext Result.failure(IllegalArgumentException(message))
        }
        _connectionState.value = ConnectionState.Connecting("$cleanHost:$port")
        try {
            disconnect()
            val wifiAdapter = WifiObdAdapter.connect(cleanHost, port)
            adapter = wifiAdapter
            saveEndpoint(cleanHost, port)
            _connectionState.value = ConnectionState.Initializing
            val newSession = Elm327Session(wifiAdapter)
            session = newSession
            val capability = newSession.initialize("WiFi ELM327", ObdTransport.WIFI)
            _adapterCapability.value = capability
            _connectionState.value = ConnectionState.Connected(capability)
            Result.success(Unit)
        } catch (e: Exception) {
            _connectionState.value =
                ConnectionState.Error("WiFi connection failed: ${e.message}")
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
        } catch (_: IOException) {
        }
        adapter = null
        session = null
        _connectionState.value = ConnectionState.Disconnected
    }
}
