package com.ais.vehiclediagnostics.presentation.screen.connection

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.hardware.usb.UsbDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.local.LastAdapter
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.notifications.ConnectionForegroundService
import com.ais.vehiclediagnostics.data.notifications.CosmicNotifications
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import dagger.hilt.android.qualifiers.ApplicationContext
import com.ais.vehiclediagnostics.data.obd.BleOBDManager
import com.ais.vehiclediagnostics.data.obd.BluetoothPermissions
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
    /** Plain one-line status, e.g. auto-connect outcome. */
    val statusMessage: String? = null,
    val adapterCapability: AdapterCapability? = null,
    val uiState: ConnectionUiState = ConnectionUiState.Idle
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothOBDManager: BluetoothOBDManager,
    private val bleOBDManager: BleOBDManager,
    private val wifiOBDManager: WifiOBDManager,
    private val usbOBDManager: UsbOBDManager,
    private val activeOBDManager: ActiveOBDManager,
    private val localStore: LocalStore,
    private val notifications: CosmicNotifications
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

    // Previous transport state, for Connected edge detection below.
    private var previousState: ConnectionState = ConnectionState.Disconnected

    // Adapter the current connect attempt targets; saved as the
    // last adapter only when it actually reaches Connected.
    private var pendingAdapter: LastAdapter? = null

    // Auto-connect runs once per Connection screen entry (this
    // ViewModel), never in a loop.
    private var autoConnectAttempted = false
    private var autoConnecting = false

    init {
        observeBluetoothState()
        observeBleState()
        observeWifiState()
        observeUsbState()
        refreshUsbDevices()
        autoConnectLastAdapter()
    }

    /**
     * One auto-reconnect attempt to the last adapter that worked.
     * Any failure (off, out of range, permission missing, timeout)
     * falls back to the manual scan list with a plain message —
     * never a crash, never a retry loop.
     */
    private fun autoConnectLastAdapter() {
        if (autoConnectAttempted) return
        autoConnectAttempted = true
        if (!localStore.autoConnectEnabled()) return
        val last = localStore.getLastAdapter() ?: return
        if (_screenState.value.connectionState is ConnectionState.Connected) return
        if (activeOBDManager.connectionState.value is ConnectionState.Connected) return
        val label = last.name.ifBlank { "your adapter" }
        when (last.type) {
            "CLASSIC", "BLE" -> {
                if (!bluetoothOBDManager.hasConnectPermission() ||
                    !bluetoothOBDManager.isBluetoothEnabled()
                ) return
                val device = bluetoothOBDManager.remoteDevice(last.address) ?: return
                autoConnecting = true
                pendingAdapter = last
                currentSource = if (last.type == "BLE")
                    ActiveOBDManager.ConnectionType.BLE
                else ActiveOBDManager.ConnectionType.BLUETOOTH
                _screenState.update {
                    it.copy(uiState = ConnectionUiState.Connecting("Reconnecting to $label…"))
                }
                viewModelScope.launch {
                    var connected = false
                    // One attempt plus one retry, each time-boxed:
                    // a classic socket connect to an absent adapter
                    // can otherwise hang for a long time.
                    for (attempt in 1..2) {
                        val result = withTimeoutOrNull(15_000) {
                            try {
                                if (last.type == "BLE") bleOBDManager.connect(device)
                                else bluetoothOBDManager.connect(device)
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (result?.isSuccess == true) { connected = true; break }
                        // Close any half-open socket/GATT before retry.
                        try {
                            if (last.type == "BLE") bleOBDManager.disconnect()
                            else bluetoothOBDManager.disconnect()
                        } catch (_: Exception) {}
                        if (attempt == 1) delay(1_500)
                    }
                    autoConnecting = false
                    if (!connected &&
                        _screenState.value.connectionState !is ConnectionState.Connected
                    ) {
                        currentSource = ActiveOBDManager.ConnectionType.NONE
                        _screenState.update {
                            it.copy(
                                uiState = ConnectionUiState.Idle,
                                statusMessage = "Couldn't reconnect to $label. " +
                                    "Tap Scan for adapters to pick one."
                            )
                        }
                    }
                }
            }
            "WIFI" -> {
                if (last.host.isBlank()) return
                autoConnecting = true
                pendingAdapter = last
                currentSource = ActiveOBDManager.ConnectionType.WIFI
                _screenState.update {
                    it.copy(
                        wifiHost = last.host,
                        wifiPort = if (last.port > 0) last.port.toString() else it.wifiPort,
                        uiState = ConnectionUiState.Connecting("Reconnecting to $label…")
                    )
                }
                viewModelScope.launch {
                    val result = withTimeoutOrNull(10_000) {
                        try {
                            wifiOBDManager.connect(
                                last.host,
                                if (last.port > 0) last.port else WifiOBDManager.DEFAULT_PORT
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                    autoConnecting = false
                    if (result?.isSuccess != true &&
                        _screenState.value.connectionState !is ConnectionState.Connected
                    ) {
                        try { wifiOBDManager.disconnect() } catch (_: Exception) {}
                        currentSource = ActiveOBDManager.ConnectionType.NONE
                        _screenState.update {
                            it.copy(
                                uiState = ConnectionUiState.Idle,
                                statusMessage = "Couldn't reconnect to $label. " +
                                    "Join the adapter's WiFi network, then connect below."
                            )
                        }
                    }
                }
            }
            "USB" -> {
                val device = _screenState.value.usbDevices.firstOrNull {
                    it.vendorId == last.usbVendorId && it.productId == last.usbProductId
                } ?: return
                // Only auto-connect when permission is already
                // granted — never pop a USB permission dialog
                // unprompted on entry.
                if (!usbOBDManager.hasPermission(device)) return
                autoConnecting = true
                pendingAdapter = last
                currentSource = ActiveOBDManager.ConnectionType.USB
                _screenState.update {
                    it.copy(uiState = ConnectionUiState.Connecting("Reconnecting to $label…"))
                }
                try {
                    usbOBDManager.requestPermissionAndConnect(device)
                } catch (_: Exception) {
                    autoConnecting = false
                    currentSource = ActiveOBDManager.ConnectionType.NONE
                    _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
                }
            }
        }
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
            is ConnectionState.Error        ->
                // Auto-connect failure is not an error screen: fall
                // back to the manual list (message set by the
                // auto-connect job / below).
                if (autoConnecting) ConnectionUiState.Idle
                else ConnectionUiState.Error(state.message)
        }

        activeOBDManager.updateState(state)

        // Background service + lost-connection notification edges.
        // Connected edge: start the foreground service (no-op if the
        // Settings background toggle is off). While it runs, the
        // service itself watches for Connected -> Disconnected/Error,
        // posts "connection lost" and stops — it outlives this
        // ViewModel, so it is the primary observer. Only when the
        // background toggle is OFF (service never started) does this
        // ViewModel post the lost notification itself.
        val wasConnected = previousState is ConnectionState.Connected
        val isConnected = state is ConnectionState.Connected
        if (isConnected && !wasConnected) {
            // Remember what worked, for auto-connect next time.
            pendingAdapter?.let { localStore.saveLastAdapter(it) }
            autoConnecting = false
            ConnectionForegroundService.start(context, localStore)
        } else if (wasConnected &&
            (state is ConnectionState.Disconnected || state is ConnectionState.Error) &&
            !localStore.backgroundConnectionEnabled()
        ) {
            notifications.connectionLost()
        }
        previousState = state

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
                uiState = derivedUiState,
                statusMessage = if (isConnected) null else it.statusMessage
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
        // Permission first: bondedDevices throws SecurityException
        // without BLUETOOTH_CONNECT. This is the Retry path that
        // crashed the app — it must land on a plain error, and the
        // screen re-requests the permission from there.
        if (!bluetoothOBDManager.hasConnectPermission()) {
            _screenState.update { current ->
                current.copy(
                    pairedDevices = emptyList(),
                    uiState = ConnectionUiState.Error(BluetoothPermissions.PERMISSION_MESSAGE)
                )
            }
            return
        }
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
        val devices = try {
            bluetoothOBDManager.getPairedDevices()
        } catch (e: Exception) {
            _screenState.update { current ->
                current.copy(
                    uiState = ConnectionUiState.Error(
                        "Bluetooth scan failed: ${e.message ?: e.javaClass.simpleName}"
                    )
                )
            }
            return
        }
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

    /**
     * Unified scan: one tap checks classic paired adapters AND
     * scans BLE at the same time. Paired results show immediately;
     * BLE results merge in as they advertise. If BLE permission is
     * missing, classic still works and the screen shows what it has.
     */
    fun scanForAdapters() {
        if (!bluetoothOBDManager.hasConnectPermission()) {
            _screenState.update { current ->
                current.copy(
                    uiState = ConnectionUiState.Error(BluetoothPermissions.PERMISSION_MESSAGE)
                )
            }
            return
        }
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
        _screenState.update { it.copy(uiState = ConnectionUiState.Scanning) }
        val paired = try {
            bluetoothOBDManager.getPairedDevices()
        } catch (_: Exception) {
            emptyList()
        }
        _screenState.update { it.copy(pairedDevices = paired) }
        if (!bleOBDManager.hasScanPermission()) {
            _screenState.update { current ->
                current.copy(
                    uiState = if (paired.isEmpty()) {
                        ConnectionUiState.Error(
                            "No paired Bluetooth devices found. Pair your OBD-II " +
                                "adapter in system Bluetooth settings, or allow " +
                                "Nearby devices permission so Cosmic can also " +
                                "scan for BLE adapters."
                        )
                    } else {
                        ConnectionUiState.Idle
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            val ble = try {
                bleOBDManager.startScan()
            } catch (_: Exception) {
                emptyList()
            }
            _screenState.update { current ->
                current.copy(
                    bleDevices = ble,
                    uiState = if (paired.isEmpty() && ble.isEmpty()) {
                        ConnectionUiState.Error(
                            "No adapters found. Make sure the adapter is plugged " +
                                "in and powered, paired in system Bluetooth " +
                                "settings (classic) or advertising (BLE), then " +
                                "tap Scan again."
                        )
                    } else {
                        ConnectionUiState.Idle
                    }
                )
            }
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        pendingAdapter = LastAdapter(
            type = "CLASSIC",
            name = BluetoothPermissions.safeName(device) ?: "",
            address = BluetoothPermissions.safeAddress(device)
        )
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
        if (!bleOBDManager.hasScanPermission() || !bleOBDManager.hasConnectPermission()) {
            _screenState.update { current ->
                current.copy(
                    uiState = ConnectionUiState.Error(BluetoothPermissions.PERMISSION_MESSAGE)
                )
            }
            return
        }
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
            val devices = try {
                bleOBDManager.startScan()
            } catch (e: Exception) {
                _screenState.update { current ->
                    current.copy(
                        uiState = ConnectionUiState.Error(
                            "BLE scan failed: ${e.message ?: e.javaClass.simpleName}"
                        )
                    )
                }
                return@launch
            }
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
        pendingAdapter = LastAdapter(
            type = "BLE",
            name = BluetoothPermissions.safeName(device) ?: "",
            address = BluetoothPermissions.safeAddress(device)
        )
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
        pendingAdapter = LastAdapter(
            type = "WIFI", name = "WiFi adapter $host", host = host, port = port
        )
        currentSource = ActiveOBDManager.ConnectionType.WIFI
        viewModelScope.launch {
            wifiOBDManager.connect(host, port)
        }
    }

    // -------------------------------------------------------------------------
    // USB
    // -------------------------------------------------------------------------

    fun refreshUsbDevices() {
        // Called from init: a USB stack hiccup must not crash the
        // Connection screen before it even renders.
        val devices = try {
            usbOBDManager.getAvailableOBDDevices()
        } catch (_: Exception) {
            emptyList()
        }
        _screenState.update { it.copy(usbDevices = devices) }
    }

    fun connectToUsbDevice(device: UsbDevice) {
        pendingAdapter = LastAdapter(
            type = "USB",
            name = device.productName ?: "USB OBD Adapter",
            usbVendorId = device.vendorId,
            usbProductId = device.productId
        )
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
        // User-initiated: stop the service first so this is not
        // reported as a lost connection.
        ConnectionForegroundService.stop(context)
        previousState = ConnectionState.Disconnected
        disconnectAllSafely()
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

    /**
     * Every transport disconnect, individually guarded: a
     * SecurityException from one (permission revoked while
     * connected) must not crash Retry/clearError or skip the rest.
     */
    private fun disconnectAllSafely() {
        try { bluetoothOBDManager.disconnect() } catch (_: Exception) {}
        try { bleOBDManager.disconnect() } catch (_: Exception) {}
        try { wifiOBDManager.disconnect() } catch (_: Exception) {}
        try { usbOBDManager.disconnect() } catch (_: Exception) {}
    }

    fun clearError() {
        if (_screenState.value.connectionState is ConnectionState.Error) {
            ConnectionForegroundService.stop(context)
            previousState = ConnectionState.Disconnected
            disconnectAllSafely()
        }
        currentSource = ActiveOBDManager.ConnectionType.NONE
        _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
    }
}
