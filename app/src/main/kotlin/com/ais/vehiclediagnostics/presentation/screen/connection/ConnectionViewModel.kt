package com.ais.vehiclediagnostics.presentation.screen.connection

import android.bluetooth.BluetoothDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.BluetoothOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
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

data class ConnectionScreenState(
    val pairedDevices: List<BluetoothDevice> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val adapterCapability: AdapterCapability? = null,
    val uiState: ConnectionUiState = ConnectionUiState.Idle
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val bluetoothOBDManager: BluetoothOBDManager
) : ViewModel() {

    private val _screenState = MutableStateFlow(ConnectionScreenState())
    val screenState: StateFlow<ConnectionScreenState> = _screenState.asStateFlow()

    init {
        observeConnectionState()
    }

    private fun observeConnectionState() {
        viewModelScope.launch {
            combine(
                bluetoothOBDManager.connectionState,
                bluetoothOBDManager.adapterCapability
            ) { connectionState, adapterCapability ->
                Pair(connectionState, adapterCapability)
            }.collect { (connectionState, adapterCapability) ->
                val derivedUiState: ConnectionUiState = when (connectionState) {
                    is ConnectionState.Disconnected -> {
                        val current = _screenState.value.uiState
                        // Preserve Scanning/Idle so the device list stays visible after scan
                        if (current is ConnectionUiState.Scanning || current is ConnectionUiState.Idle) {
                            current
                        } else {
                            ConnectionUiState.Idle
                        }
                    }
                    is ConnectionState.Connecting   -> ConnectionUiState.Connecting(connectionState.deviceName)
                    is ConnectionState.Initializing -> ConnectionUiState.Connecting("Initializing adapter...")
                    is ConnectionState.Connected    -> ConnectionUiState.Connected(connectionState.capability)
                    is ConnectionState.Error        -> ConnectionUiState.Error(connectionState.message)
                }

                val resolvedCapability: AdapterCapability? = when (connectionState) {
                    is ConnectionState.Connected -> connectionState.capability
                    is ConnectionState.Disconnected,
                    is ConnectionState.Error -> null
                    else -> adapterCapability.takeIf { it.adapterName != "Unknown" }
                }

                _screenState.update {
                    it.copy(
                        connectionState = connectionState,
                        adapterCapability = resolvedCapability,
                        uiState = derivedUiState
                    )
                }
            }
        }
    }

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
        viewModelScope.launch {
            bluetoothOBDManager.connect(device)
        }
    }

    fun disconnect() {
        bluetoothOBDManager.disconnect()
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
        }
        _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
    }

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
}
