package com.ais.vehiclediagnostics.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bluetooth LE OBD manager — the Android counterpart of the iOS
 * BLEOBDManager (CoreBluetooth, commit 73e1ef4).
 *
 * Scans for adapters advertising a known ELM327 BLE service
 * ([BleObdUuids]) — BLE adapters are not paired in system
 * settings, they are discovered by advertising — then connects
 * through [BleObdAdapter] and runs the shared [Elm327Session]
 * (same AT init and tier gating as classic Bluetooth).
 *
 * Needs BLUETOOTH_SCAN for the scan and BLUETOOTH_CONNECT for the
 * GATT connect. No location permission is needed: minSdk is 33
 * and BLUETOOTH_SCAN is declared neverForLocation (see the
 * manifest note). MainActivity already requests both at startup;
 * the Connection screen re-requests them if still missing.
 */
@Singleton
class BleOBDManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothAdapter: BluetoothAdapter?
) {
    private var adapter: BleObdAdapter? = null
    private var session: Elm327Session? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BluetoothDevice>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val isConnected: Boolean get() = adapter?.isConnected() == true

    /** True when the phone's Bluetooth radio is switched on. */
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasScanPermission(): Boolean = BluetoothPermissions.hasScan(context)

    fun hasConnectPermission(): Boolean = BluetoothPermissions.hasConnect(context)

    /**
     * Scans for BLE OBD adapters for [timeoutMs] (10s, like iOS)
     * and returns the distinct devices found, live-updated in
     * [discoveredDevices] as they advertise. Filtered to the known
     * ELM327 BLE services — a device advertising none of them is
     * not an OBD adapter this app can talk to.
     */
    @SuppressLint("MissingPermission")
    suspend fun startScan(timeoutMs: Long = 10_000): List<BluetoothDevice> =
        withContext(Dispatchers.IO) {
            // startScan throws SecurityException without
            // BLUETOOTH_SCAN; return empty and let the caller
            // surface the permission message.
            if (!hasScanPermission()) return@withContext emptyList<BluetoothDevice>()
            val scanner = bluetoothAdapter?.bluetoothLeScanner
                ?: return@withContext emptyList<BluetoothDevice>()
            _discoveredDevices.value = emptyList()
            _isScanning.value = true
            // Scan callbacks arrive on a binder thread while this
            // coroutine reads the map after the timeout — guard it.
            val found = java.util.Collections.synchronizedMap(
                LinkedHashMap<String, BluetoothDevice>()
            )
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val device = result.device ?: return
                    val isNew = synchronized(found) {
                        found.putIfAbsent(
                            BluetoothPermissions.safeAddress(device), device
                        ) == null
                    }
                    if (isNew) {
                        _discoveredDevices.value =
                            synchronized(found) { found.values.toList() }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    // Surfaced as an empty / partial result, not a crash.
                }
            }
            try {
                val filters = BleObdUuids.serviceUuids.map { uuid ->
                    ScanFilter.Builder().setServiceUuid(ParcelUuid(uuid)).build()
                }
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                scanner.startScan(filters, settings, callback)
                delay(timeoutMs)
            } catch (_: SecurityException) {
                // Permission revoked mid-scan: partial/empty result,
                // never a crash.
            } catch (_: Exception) {
                // Scan start refused (radio off, too many scans…):
                // same — empty result, caller shows plain error.
            } finally {
                try {
                    scanner.stopScan(callback)
                } catch (_: Exception) {
                }
                _isScanning.value = false
            }
            synchronized(found) { found.values.toList() }
        }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice): Result<Unit> = withContext(Dispatchers.IO) {
        val deviceName = BluetoothPermissions.safeName(device)
        _connectionState.value =
            ConnectionState.Connecting(deviceName ?: BluetoothPermissions.safeAddress(device))
        try {
            if (!hasConnectPermission()) {
                throw SecurityException(BluetoothPermissions.PERMISSION_MESSAGE)
            }
            disconnect()
            val bleAdapter = BleObdAdapter.connect(context, device)
            adapter = bleAdapter
            _connectionState.value = ConnectionState.Initializing
            val newSession = Elm327Session(bleAdapter)
            session = newSession
            val capability = newSession.initialize(deviceName, ObdTransport.BLE)
            _adapterCapability.value = capability
            _connectionState.value = ConnectionState.Connected(capability)
            Result.success(Unit)
        } catch (e: SecurityException) {
            _connectionState.value =
                ConnectionState.Error(BluetoothPermissions.PERMISSION_MESSAGE)
            Result.failure(e)
        } catch (e: Exception) {
            _connectionState.value =
                ConnectionState.Error("BLE connection failed: ${e.message}")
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
            // Disconnect must never crash.
        }
        adapter = null
        session = null
        _connectionState.value = ConnectionState.Disconnected
    }
}
