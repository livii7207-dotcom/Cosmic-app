package com.ais.vehiclediagnostics.presentation.screen.connection

import android.bluetooth.BluetoothDevice
import android.hardware.usb.UsbDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.BluetoothOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.UsbOBDManager
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

data class ConnectionScreenState(
    val pairedDevices: List<BluetoothDevice> = emptyList(),
    val usbDevices: List<UsbDevice> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val adapterCapability: AdapterCapability? = null,
    val uiState: ConnectionUiState = ConnectionUiState.Idle
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val bluetoothOBDManager: BluetoothOBDManager,
    private val usbOBDManager: UsbOBDManager,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _screenState = MutableStateFlow(ConnectionScreenState())
    val screenState: StateFlow<ConnectionScreenState> = _screenState.asStateFlow()

    // Tracks which physical connection the user is currently attempting
    private var currentSource = ActiveOBDManager.ConnectionType.NONE
    private var reconnectJob: Job? = null
    private var wasConnectedBluetooth = false

    init {
        observeBluetoothState()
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
                    if (currentSource != ActiveOBDManager.ConnectionType.USB) {
                        when (state) {
                            is ConnectionState.Connected -> wasConnectedBluetooth = true
                            is ConnectionState.Error, is ConnectionState.Disconnected -> {
                                if (wasConnectedBluetooth) {
                                    wasConnectedBluetooth = false
                                    scheduleAutoReconnect()
                                }
                            }
                            else -> {}
                        }
                        handleConnectionUpdate(state, cap, ActiveOBDManager.ConnectionType.BLUETOOTH)
                    }
                }
        }
    }

    private fun scheduleAutoReconnect() {
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            val device = bluetoothOBDManager.lastConnectedDevice ?: return@launch
            repeat(3) { attempt ->
                delay(5000L)
                if (bluetoothOBDManager.connectionState.value is ConnectionState.Connected) {
                    return@launch
                }
                _screenState.update { it.copy(uiState = ConnectionUiState.Connecting("Auto-reconnecting… (${attempt + 1}/3)")) }
                bluetoothOBDManager.connect(device)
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
    // Bluetooth
    // -------------------------------------------------------------------------

    fun getPairedDevices() {
        _screenState.update { it.copy(uiState = ConnectionUiState.Scanning) }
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
        reconnectJob?.cancel()
        reconnectJob = null
        wasConnectedBluetooth = false
        bluetoothOBDManager.disconnect(clearLastDevice = true)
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
            usbOBDManager.disconnect()
        }
        currentSource = ActiveOBDManager.ConnectionType.NONE
        _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
    }
}
