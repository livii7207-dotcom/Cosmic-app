package com.ais.vehiclediagnostics.presentation.screen.connection

import android.bluetooth.BluetoothDevice
import android.hardware.usb.UsbDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.BleOBDManager
import com.ais.vehiclediagnostics.data.obd.BluetoothOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.UsbOBDManager
import com.ais.vehiclediagnostics.data.obd.WifiOBDManager
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class ConnectionUiState {
    object Idle : ConnectionUiState()
    object Scanning : ConnectionUiState()
    data class Connecting(val deviceName: String) : ConnectionUiState()
    data class Connected(val capability: AdapterCapability) : ConnectionUiState()
    data class Error(val message: String) : ConnectionUiState()
}

/** Which transport the user picked on the Connection screen. */
enum class ConnectionTransport {
    CLASSIC, BLE, WIFI, USB
}

data class ConnectionScreenState(
    val pairedDevices: List<BluetoothDevice> = emptyList(),
    val bleDevices: List<BluetoothDevice> = emptyList(),
    val bleScanning: Boolean = false,
    val usbDevices: List<UsbDevice> = emptyList(),
    val selectedTransport: ConnectionTransport = ConnectionTransport.CLASSIC,
    val wifiHost: String = WifiOBDManager.DEFAULT_HOST,
    val wifiPort: String = WifiOBDManager.DEFAULT_PORT.toString(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val adapterCapability: AdapterCapability? = null,
    val uiState: ConnectionUiState = ConnectionUiState.Idle
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val bluetoothOBDManager: BluetoothOBDManager,
    private val bleOBDManager: BleOBDManager,
    private val wifiOBDManager: WifiOBDManager,
    private val usbOBDManager: UsbOBDManager,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _screenState = MutableStateFlow(
        ConnectionScreenState(
            wifiHost = wifiOBDManager.savedHost,
            wifiPort = wifiOBDManager.savedPort.toString()
        )
    )
    val screenState: StateFlow<ConnectionScreenState> = _screenState.asStateFlow()

    // Tracks which physical connection the user is currently attempting
    private var currentSource = ActiveOBDManager.ConnectionType.NONE

    init {
        observeBluetoothState()
        observeBleState()
        observeWifiState()
        observeUsbState()
        refreshUsbDevices()
    }

    // -------------------------------------------------------------------------
    // Observers
    // -------------------------------------------------------------------------

    private fun observeBluetoothState() {
        viewModelScope.launch {
            combine(
                bluetoothOBDManager.connectionState,
                bluetoothOBDManager.adapterCapability
            ) { state, cap -> state to cap }
                .collect { (state, cap) ->
                    if (currentSource == ActiveOBDManager.ConnectionType.BLUETOOTH) {
                        handleConnectionUpdate(state, cap, ActiveOBDManager.ConnectionType.BLUETOOTH)
                    }
                }
        }
    }

    private fun observeBleState() {
        viewModelScope.launch {
            combine(
                bleOBDManager.connectionState,
                bleOBDManager.adapterCapability
            ) { state, cap -> state to cap }
                .collect { (state, cap) ->
                    if (currentSource == ActiveOBDManager.ConnectionType.BLE) {
                        handleConnectionUpdate(state, cap, ActiveOBDManager.ConnectionType.BLE)
                    }
                }
        }
        viewModelScope.launch {
            combine(
                bleOBDManager.discoveredDevices,
                bleOBDManager.isScanning
            ) { devices, scanning -> devices to scanning }
                .collect { (devices, scanning) ->
                    _screenState.update {
                        it.copy(bleDevices = devices, bleScanning = scanning)
                    }
                }
        }
    }

    private fun observeWifiState() {
        viewModelScope.launch {
            combine(
                wifiOBDManager.connectionState,
                wifiOBDManager.adapterCapability
            ) { state, cap -> state to cap }
                .collect { (state, cap) ->
                    if (currentSource == ActiveOBDManager.ConnectionType.WIFI) {
                        handleConnectionUpdate(state, cap, ActiveOBDManager.ConnectionType.WIFI)
                    }
                }
        }
    }

    private fun observeUsbState() {
        viewModelScope.launch {
            combine(
                usbOBDManager.connectionState,
                usbOBDManager.adapterCapability
            ) { state, cap -> state to cap }
                .collect { (state, cap) ->
                    if (currentSource == ActiveOBDManager.ConnectionType.USB) {
                        handleConnectionUpdate(state, cap, ActiveOBDManager.ConnectionType.USB)
                    }
                }
        }
    }

    private fun handleConnectionUpdate(
        state: ConnectionState,
        cap: AdapterCapability,
        source: ActiveOBDManager.ConnectionType
    ) {
        val derivedUiState: ConnectionUiState = when (state) {
            is ConnectionState.Disconnected -> {
                val current = _screenState.value.uiState
                if (current is ConnectionUiState.Scanning || current is ConnectionUiState.Idle) current
                else ConnectionUiState.Idle
            }
            is ConnectionState.Connecting   -> ConnectionUiState.Connecting(state.deviceName)
            is ConnectionState.Initializing -> ConnectionUiState.Connecting("Initializing adapter...")
            is ConnectionState.Connected    -> {
                activeOBDManager.activate(source)
                activeOBDManager.updateCapability(state.capability)
                ConnectionUiState.Connected(state.capability)
            }
            is ConnectionState.Error        -> ConnectionUiState.Error(state.message)
        }

        activeOBDManager.updateState(state)

        val resolvedCapability: AdapterCapability? = when (state) {
            is ConnectionState.Connected    -> state.capability
            is ConnectionState.Disconnected,
            is ConnectionState.Error        -> null
            else                            -> cap.takeIf { it.adapterName != "Unknown" }
        }

        _screenState.update {
            it.copy(
                connectionState = state,
                adapterCapability = resolvedCapability,
                uiState = derivedUiState
            )
        }
    }

    // -------------------------------------------------------------------------
    // Transport picker
    // -------------------------------------------------------------------------

    fun selectTransport(transport: ConnectionTransport) {
        _screenState.update { it.copy(selectedTransport = transport) }
    }

    // -------------------------------------------------------------------------
    // Classic Bluetooth
    // -------------------------------------------------------------------------

    fun getPairedDevices() {
        _screenState.update { it.copy(uiState = ConnectionUiState.Scanning) }
        if (!bluetoothOBDManager.isBluetoothEnabled()) {
            _screenState.update { current ->
                current.copy(
                    uiState = ConnectionUiState.Error(
                        "Bluetooth is off. Turn on Bluetooth in your phone settings, " +
                            "then tap Scan again."
                    )
                )
            }
            return
        }
        val devices = bluetoothOBDManager.getPairedDevices()
        _screenState.update { current ->
            current.copy(
                pairedDevices = devices,
                uiState = if (devices.isEmpty()) {
                    ConnectionUiState.Error(
                        "No paired Bluetooth devices found. " +
                                "Pair your OBD-II adapter in system Bluetooth settings first."
                    )
                } else {
                    ConnectionUiState.Idle
                }
            )
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        currentSource = ActiveOBDManager.ConnectionType.BLUETOOTH
        viewModelScope.launch {
            bluetoothOBDManager.connect(device)
        }
    }

    // -------------------------------------------------------------------------
    // Bluetooth LE
    // -------------------------------------------------------------------------

    /**
     * Scans for BLE OBD adapters (10s, like iOS). BLE adapters are
     * not paired — they advertise — so this lists what is actually
     * in range instead of the bonded-device list.
     */
    fun startBleScan() {
        if (!bleOBDManager.isBluetoothEnabled()) {
            _screenState.update { current ->
                current.copy(
                    uiState = ConnectionUiState.Error(
                        "Bluetooth is off. Turn on Bluetooth in your phone settings, " +
                            "then tap Scan again."
                    )
                )
            }
            return
        }
        _screenState.update { it.copy(uiState = ConnectionUiState.Scanning) }
        viewModelScope.launch {
            val devices = bleOBDManager.startScan()
            _screenState.update { current ->
                current.copy(
                    bleDevices = devices,
                    uiState = if (devices.isEmpty()) {
                        ConnectionUiState.Error(
                            "No BLE OBD adapters found. Make sure the adapter is " +
                                "plugged in and powered, then tap Scan again. " +
                                "Only adapters advertising an ELM327 BLE service " +
                                "(OBDLink MX+, Viecar, …) appear here."
                        )
                    } else {
                        ConnectionUiState.Idle
                    }
                )
            }
        }
    }

    fun connectToBleDevice(device: BluetoothDevice) {
        currentSource = ActiveOBDManager.ConnectionType.BLE
        viewModelScope.launch {
            bleOBDManager.connect(device)
        }
    }

    // -------------------------------------------------------------------------
    // WiFi
    // -------------------------------------------------------------------------

    fun updateWifiHost(host: String) {
        _screenState.update { it.copy(wifiHost = host) }
    }

    fun updateWifiPort(port: String) {
        _screenState.update { it.copy(wifiPort = port.filter { it.isDigit() }.take(5)) }
    }

    fun connectToWifi() {
        val host = _screenState.value.wifiHost.trim()
        val port = _screenState.value.wifiPort.toIntOrNull()
            ?: WifiOBDManager.DEFAULT_PORT
        currentSource = ActiveOBDManager.ConnectionType.WIFI
        viewModelScope.launch {
            wifiOBDManager.connect(host, port)
        }
    }

    // -------------------------------------------------------------------------
    // USB
    // -------------------------------------------------------------------------

    fun refreshUsbDevices() {
        val devices = usbOBDManager.getAvailableOBDDevices()
        _screenState.update { it.copy(usbDevices = devices) }
    }

    fun connectToUsbDevice(device: UsbDevice) {
        currentSource = ActiveOBDManager.ConnectionType.USB
        usbOBDManager.requestPermissionAndConnect(device)
    }

    // -------------------------------------------------------------------------
    // Demo mode
    // -------------------------------------------------------------------------

    fun enterDemoMode() {
        val demoCapability = AdapterCapability(
            tier = AdapterTier.FULL,
            supportsIsoTp = true,
            supportsUds = true,
            supportsMultiModule = true,
            supportsFastLiveData = true,
            maxProtocol = OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
            adapterName = "Demo Mode",
            firmwareVersion = "Simulated — no adapter required"
        )
        _screenState.update { it.copy(uiState = ConnectionUiState.Connected(demoCapability)) }
    }

    // -------------------------------------------------------------------------
    // Common
    // -------------------------------------------------------------------------

    fun disconnect() {
        bluetoothOBDManager.disconnect()
        bleOBDManager.disconnect()
        wifiOBDManager.disconnect()
        usbOBDManager.disconnect()
        activeOBDManager.deactivate()
        currentSource = ActiveOBDManager.ConnectionType.NONE
        _screenState.update {
            it.copy(
                connectionState = ConnectionState.Disconnected,
                adapterCapability = null,
                uiState = ConnectionUiState.Idle
            )
        }
    }

    fun clearError() {
        if (_screenState.value.connectionState is ConnectionState.Error) {
            bluetoothOBDManager.disconnect()
            bleOBDManager.disconnect()
            wifiOBDManager.disconnect()
            usbOBDManager.disconnect()
        }
        currentSource = ActiveOBDManager.ConnectionType.NONE
        _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
    }
}
