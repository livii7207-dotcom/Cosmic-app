package com.ais.vehiclediagnostics.presentation.screen.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.diagnostics.AutoSanitizeEngine
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.notifications.ConnectionForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.BleOBDManager
import com.ais.vehiclediagnostics.data.obd.BluetoothOBDManager
import com.ais.vehiclediagnostics.data.obd.WifiOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.obd.UsbOBDManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val autoSanitizeEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val adapterName: String = "",
    /** Blank = not set. Trip costs stay hidden until the user enters one. */
    val gasPriceText: String = "",
    /** True = dark theme (default), false = light theme. */
    val isDarkTheme: Boolean = true,
    /** Result/alert notifications (default on; also needs the system permission). */
    val notificationsEnabled: Boolean = true,
    /** Foreground service keeps the adapter connection alive in the background. */
    val backgroundConnectionEnabled: Boolean = true,
    /** Auto-reconnect to the last adapter on Connection screen entry. */
    val autoConnectEnabled: Boolean = true,
    /** Last recorded crash (CrashCapture), null if none. */
    val lastCrash: String? = null
)

/**
 * SettingsViewModel: Owns the Auto-Sanitize toggle — the feature had no UI
 * at all before this screen, so it could never be turned on (and its
 * monitoring loop was starting anyway). Enabling it here is the only way
 * the monitoring loop runs; disabling stops it.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val autoSanitizeEngine: AutoSanitizeEngine,
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager,
    private val bluetoothOBDManager: BluetoothOBDManager,
    private val bleOBDManager: BleOBDManager,
    private val wifiOBDManager: WifiOBDManager,
    private val usbOBDManager: UsbOBDManager,
    private val localStore: LocalStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            autoSanitizeEnabled = autoSanitizeEngine.isAutoSanitizeEnabled(),
            gasPriceText = localStore.getGasPriceText(),
            isDarkTheme = localStore.isDarkTheme(),
            notificationsEnabled = localStore.notificationsEnabled(),
            backgroundConnectionEnabled = localStore.backgroundConnectionEnabled(),
            autoConnectEnabled = localStore.autoConnectEnabled(),
            lastCrash = com.ais.vehiclediagnostics.data.crash.CrashCapture.lastCrash(context)
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            localStore.themeFlow().collect { dark ->
                _uiState.update { it.copy(isDarkTheme = dark) }
            }
        }
        viewModelScope.launch {
            localStore.notificationsFlow().collect { enabled ->
                _uiState.update { it.copy(notificationsEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            localStore.backgroundConnectionFlow().collect { enabled ->
                _uiState.update { it.copy(backgroundConnectionEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            localStore.autoConnectFlow().collect { enabled ->
                _uiState.update { it.copy(autoConnectEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                _uiState.update { it.copy(isConnected = state is ConnectionState.Connected) }
            }
        }
        viewModelScope.launch {
            activeOBDManager.adapterCapability.collect { capability ->
                _uiState.update { it.copy(adapterName = capability.adapterName) }
            }
        }
    }

    fun setDarkTheme(dark: Boolean) {
        localStore.setDarkTheme(dark)
        _uiState.update { it.copy(isDarkTheme = dark) }
    }

    fun setAutoSanitize(enabled: Boolean) {
        autoSanitizeEngine.setEnabled(enabled)
        if (enabled) {
            autoSanitizeEngine.startMonitoring(viewModelScope) {
                obdRepository.performFullScan().storedDTCs
            }
        } else {
            autoSanitizeEngine.stopMonitoring()
        }
        _uiState.update { it.copy(autoSanitizeEnabled = enabled) }
    }

    fun setGasPrice(text: String) {
        // Only digits and one decimal point — a price, not a guess.
        var seenDot = false
        val cleaned = text.filter { ch ->
            when {
                ch.isDigit() -> true
                ch == '.' && !seenDot -> { seenDot = true; true }
                else -> false
            }
        }
        localStore.setGasPrice(cleaned)
        _uiState.update { it.copy(gasPriceText = cleaned) }
    }

    fun clearLastCrash() {
        com.ais.vehiclediagnostics.data.crash.CrashCapture.clear(context)
        _uiState.update { it.copy(lastCrash = null) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        localStore.setNotificationsEnabled(enabled)
        _uiState.update { it.copy(notificationsEnabled = enabled) }
    }

    fun setAutoConnectEnabled(enabled: Boolean) {
        localStore.setAutoConnectEnabled(enabled)
        _uiState.update { it.copy(autoConnectEnabled = enabled) }
    }

    fun setBackgroundConnectionEnabled(enabled: Boolean) {
        localStore.setBackgroundConnectionEnabled(enabled)
        _uiState.update { it.copy(backgroundConnectionEnabled = enabled) }
        // Apply immediately to a live connection: turning it off stops
        // the foreground service (connection itself stays up); turning
        // it on while connected starts the service now rather than
        // waiting for the next reconnect.
        if (!enabled) {
            ConnectionForegroundService.stop(context)
        } else if (activeOBDManager.connectionState.value is ConnectionState.Connected) {
            ConnectionForegroundService.start(context, localStore)
        }
    }

    fun disconnect() {
        // Stop the service first so this user-initiated disconnect is
        // not reported as a lost connection.
        ConnectionForegroundService.stop(context)
        bluetoothOBDManager.disconnect()
        bleOBDManager.disconnect()
        wifiOBDManager.disconnect()
        usbOBDManager.disconnect()
        activeOBDManager.deactivate()
    }
}
