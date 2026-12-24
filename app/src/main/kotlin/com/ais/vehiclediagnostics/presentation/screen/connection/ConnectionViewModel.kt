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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
            wifiHost = runCatching { wifiOBDManager.savedHost }.getOrDefault(WifiOBDManager.DEFAULT_HOST),
            wifiPort = runCatching { wifiOBDManager.savedPort }.getOrDefault(WifiOBDManager.DEFAULT_PORT).toString()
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

    // ── Drop recovery ───────────────────────────────────────────
    // Entry auto-connect above only covers opening the card. If a
    // live connection drops (adapter power-cycled, walked out of
    // range, car turned off and back on), reconnectJob retries
    // the same adapter with backoff. It never runs after her own
    // disconnect (ActiveOBDManager.userDisconnectRequested, set by
    // every disconnect path) and stops the moment she turns the
    // Settings auto-connect toggle off.
    private var reconnectJob: Job? = null
    /** Adapter that most recently reached Connected in this session. */
    private var lastConnectedAdapter: LastAdapter? = null

    init {
        // This ViewModel is created on the home screen's first
        // frame: no init step may crash launch (emulator has no
        // Bluetooth/USB/sensors; stored adapter data may be stale).
        // Each step guarded + logged, none silently swallowed.
        listOf<Pair<String, () -> Unit>>(
            "observeBluetooth" to ::observeBluetoothState,
            "observeBle" to ::observeBleState,
            "observeWifi" to ::observeWifiState,
            "observeUsb" to ::observeUsbState,
            "refreshUsb" to ::refreshUsbDevices,
            "watchAutoConnect" to ::watchAutoConnectToggle,
            "watchLiveness" to ::watchLinkLiveness,
            "autoConnect" to ::autoConnectLastAdapter
        ).forEach { (name, step) ->
            runCatching { step() }.onFailure {
                android.util.Log.e("CosmicStartup", "Connection init $name failed", it)
            }
        }
    }

    /** Turning auto-connect off in Settings stops a retry loop
     *  already running, not just future ones. */
    private fun watchAutoConnectToggle() {
        viewModelScope.launch {
            localStore.autoConnectFlow().collect { enabled ->
                if (!enabled) cancelReconnect()
            }
        }
    }

    /**
     * No transport manager reports an unexpected drop on its own —
     * connectionState would sit on Connected forever. The link
     * flags do move for BLE (GATT disconnect) and for a closed
     * classic/WiFi socket, so poll the active one while Connected
     * and normalize a dead link through the manager's disconnect,
     * which produces the Connected -> Disconnected edge the
     * reconnect loop keys on. Two dead polls in a row, so one
     * transient flag flip does not tear down a live session.
     * (A classic/WiFi socket whose far end vanished silently can
     * still report connected; that drop surfaces on the next
     * state change instead — commands are never injected here,
     * they would fight live-data/key-programming traffic.)
     */
    private fun watchLinkLiveness() {
        viewModelScope.launch {
            var deadPolls = 0
            while (isActive) {
                delay(1_000)
                val connected =
                    _screenState.value.connectionState is ConnectionState.Connected
                if (!connected || reconnectJob?.isActive == true ||
                    activeOBDManager.userDisconnectRequested
                ) {
                    deadPolls = 0
                    continue
                }
                val alive = when (currentSource) {
                    ActiveOBDManager.ConnectionType.BLUETOOTH ->
                        bluetoothOBDManager.isConnected
                    ActiveOBDManager.ConnectionType.BLE -> bleOBDManager.isConnected
                    ActiveOBDManager.ConnectionType.WIFI -> wifiOBDManager.isConnected
                    ActiveOBDManager.ConnectionType.USB -> usbOBDManager.isConnected
                    ActiveOBDManager.ConnectionType.NONE -> true
                }
                if (alive) {
                    deadPolls = 0
                } else if (++deadPolls >= 2) {
                    deadPolls = 0
                    disconnectTransport(currentSource)
                }
            }
        }
    }

    private fun disconnectTransport(source: ActiveOBDManager.ConnectionType) {
        try {
            when (source) {
                ActiveOBDManager.ConnectionType.BLUETOOTH ->
                    bluetoothOBDManager.disconnect()
                ActiveOBDManager.ConnectionType.BLE -> bleOBDManager.disconnect()
                ActiveOBDManager.ConnectionType.WIFI -> wifiOBDManager.disconnect()
                ActiveOBDManager.ConnectionType.USB -> usbOBDManager.disconnect()
                ActiveOBDManager.ConnectionType.NONE -> Unit
            }
        } catch (_: Exception) {}
    }

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        activeOBDManager.reconnectInProgress = false
    }

    /**
     * Unexpected drop of a live connection: retry the same
     * adapter with backoff (1s, 3s, 6s, 12s, 20s, then 30s) for up
     * to ~5 minutes — long enough to walk back to the car or
     * power-cycle the adapter, bounded so it never retries
     * forever. Success lands through the normal Connected edge
     * (foreground service restarts, status clears). Giving up
     * posts the one "connection lost" notification and leaves a
     * plain status message; manual connect works throughout and
     * cancels the loop.
     */
    private fun startReconnect(source: ActiveOBDManager.ConnectionType) {
        if (reconnectJob?.isActive == true) return
        if (activeOBDManager.userDisconnectRequested) return
        if (!localStore.autoConnectEnabled()) return
        val adapter = lastConnectedAdapter ?: localStore.getLastAdapter() ?: return
        val label = adapter.name.ifBlank { "your adapter" }
        activeOBDManager.reconnectInProgress = true
        reconnectJob = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            var attempt = 0
            var recovered = false
            while (isActive &&
                System.currentTimeMillis() - startedAt < RECONNECT_BUDGET_MS
            ) {
                if (activeOBDManager.userDisconnectRequested ||
                    !localStore.autoConnectEnabled()
                ) break
                attempt++
                val bluetoothOff = (adapter.type == "CLASSIC" ||
                    adapter.type == "BLE") &&
                    !bluetoothOBDManager.isBluetoothEnabled()
                _screenState.update {
                    it.copy(
                        uiState = ConnectionUiState.Idle,
                        statusMessage = if (bluetoothOff)
                            "Bluetooth is off — Cosmic will reconnect to " +
                                "$label when it's back on."
                        else
                            "Connection lost — reconnecting to " +
                                "$label… (try $attempt)"
                    )
                }
                delay(RECONNECT_BACKOFF_MS[(attempt - 1)
                    .coerceAtMost(RECONNECT_BACKOFF_MS.lastIndex)])
                if (!isActive || activeOBDManager.userDisconnectRequested ||
                    !localStore.autoConnectEnabled()
                ) break
                if (_screenState.value.connectionState
                    is ConnectionState.Connected
                ) { recovered = true; break }
                pendingAdapter = adapter
                currentSource = source
                val ok = try {
                    attemptConnect(adapter)
                } catch (_: kotlinx.coroutines.CancellationException) {
                    // Cancelled because the Connected edge (or her
                    // manual connect/disconnect) beat this attempt.
                    // Never tear down a connection that just came
                    // up as a side effect of that cancellation.
                    if (_screenState.value.connectionState
                        is ConnectionState.Connected
                    ) recovered = true
                    break
                }
                if (ok || _screenState.value.connectionState
                    is ConnectionState.Connected
                ) { recovered = true; break }
                // Close any half-open socket/GATT before the next try.
                disconnectTransport(
                    when (adapter.type) {
                        "BLE" -> ActiveOBDManager.ConnectionType.BLE
                        "WIFI" -> ActiveOBDManager.ConnectionType.WIFI
                        "USB" -> ActiveOBDManager.ConnectionType.USB
                        else -> ActiveOBDManager.ConnectionType.BLUETOOTH
                    }
                )
            }
            // Only the current loop clears the shared flags; a
            // superseded loop unwinding must not clear a newer
            // loop's in-progress marker.
            if (reconnectJob === coroutineContext[Job]) {
                activeOBDManager.reconnectInProgress = false
                reconnectJob = null
            }
            if (!recovered && isActive &&
                !activeOBDManager.userDisconnectRequested &&
                _screenState.value.connectionState !is ConnectionState.Connected
            ) {
                // The one lost-connection report for this drop: the
                // Connected -> Disconnected edge deliberately did
                // not post it while recovery was running (and the
                // foreground service waits on reconnectInProgress).
                ConnectionForegroundService.stop(context)
                notifications.connectionLost()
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

    /** One time-boxed connect attempt to a known adapter. */
    private suspend fun attemptConnect(adapter: LastAdapter): Boolean =
        when (adapter.type) {
            "CLASSIC", "BLE" -> {
                if (!bluetoothOBDManager.hasConnectPermission() ||
                    !bluetoothOBDManager.isBluetoothEnabled()
                ) false
                else {
                    val device = bluetoothOBDManager.remoteDevice(adapter.address)
                    if (device == null) false
                    else withTimeoutOrNull(15_000) {
                        try {
                            if (adapter.type == "BLE") bleOBDManager.connect(device)
                            else bluetoothOBDManager.connect(device)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }?.isSuccess == true
                }
            }
            "WIFI" -> {
                if (adapter.host.isBlank()) false
                else withTimeoutOrNull(10_000) {
                    try {
                        wifiOBDManager.connect(
                            adapter.host,
                            if (adapter.port > 0) adapter.port
                            else WifiOBDManager.DEFAULT_PORT
                        )
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }?.isSuccess == true
            }
            "USB" -> {
                refreshUsbDevices()
                val device = _screenState.value.usbDevices.firstOrNull {
                    it.vendorId == adapter.usbVendorId &&
                        it.productId == adapter.usbProductId
                }
                // Only when permission is already granted — never
                // pop a USB permission dialog from a background
                // retry. The connect itself is callback-driven, so
                // success is the state reaching Connected.
                if (device == null || !usbOBDManager.hasPermission(device)) false
                else if (!try {
                        usbOBDManager.requestPermissionAndConnect(device)
                        true
                    } catch (_: Exception) {
                        false
                    }
                ) false
                else {
                    var waited = 0L
                    var ok = false
                    while (waited < 10_000) {
                        if (_screenState.value.connectionState
                            is ConnectionState.Connected
                        ) { ok = true; break }
                        delay(250)
                        waited += 250
                    }
                    ok
                }
            }
            else -> false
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
        // Opening the card is her asking to connect again.
        activeOBDManager.userDisconnectRequested = false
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
                if (autoConnecting || reconnectJob?.isActive == true)
                    ConnectionUiState.Idle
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
        if (isConnected && !wasConnected &&
            activeOBDManager.userDisconnectRequested
        ) {
            // Her disconnect tap landed while a retry was in flight
            // and the retry won the race. Her tap wins: tear this
            // connection back down instead of undoing her choice.
            disconnectTransport(source)
            cancelReconnect()
            previousState = ConnectionState.Disconnected
            _screenState.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    adapterCapability = null,
                    uiState = ConnectionUiState.Idle,
                    statusMessage = null
                )
            }
            return
        }
        if (isConnected && !wasConnected) {
            // Remember what worked, for auto-connect next time and
            // for drop recovery in this session.
            pendingAdapter?.let {
                localStore.saveLastAdapter(it)
                lastConnectedAdapter = it
            }
            autoConnecting = false
            // Recovered (or freshly connected): retry loop done.
            // Say so plainly when this connect ended a recovery —
            // live data resumes on its own; scans and key work are
            // never repeated automatically.
            if (activeOBDManager.reconnectInProgress) {
                val label = lastConnectedAdapter?.name
                    ?.ifBlank { null } ?: "your adapter"
                _screenState.update {
                    it.copy(statusMessage = "Reconnected to $label — " +
                        "live data resumed.")
                }
            }
            cancelReconnect()
            ConnectionForegroundService.start(context, localStore)
        } else if (wasConnected &&
            (state is ConnectionState.Disconnected || state is ConnectionState.Error)
        ) {
            // A live connection just dropped. If it was not her
            // disconnect and auto-connect is on, recovery starts
            // now and the "connection lost" report waits until it
            // succeeds or gives up (startReconnect posts it then;
            // the foreground service waits on reconnectInProgress).
            // Otherwise keep the old behavior exactly.
            val willReconnect = !activeOBDManager.userDisconnectRequested &&
                localStore.autoConnectEnabled() &&
                (lastConnectedAdapter ?: localStore.getLastAdapter()) != null
            if (willReconnect) {
                startReconnect(source)
            } else if (!activeOBDManager.userDisconnectRequested &&
                !localStore.backgroundConnectionEnabled()
            ) {
                notifications.connectionLost()
            }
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
                statusMessage = if (isConnected && !wasConnected &&
                    it.statusMessage?.startsWith("Reconnected") == true
                ) it.statusMessage
                else if (isConnected) null else it.statusMessage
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
        // Manual connect wins over any retry loop.
        cancelReconnect()
        activeOBDManager.userDisconnectRequested = false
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
        // Manual connect wins over any retry loop.
        cancelReconnect()
        activeOBDManager.userDisconnectRequested = false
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
        // Manual connect wins over any retry loop.
        cancelReconnect()
        activeOBDManager.userDisconnectRequested = false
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
        // Manual connect wins over any retry loop.
        cancelReconnect()
        activeOBDManager.userDisconnectRequested = false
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
    // Common
    // -------------------------------------------------------------------------

    fun disconnect() {
        // User-initiated: stop the service first so this is not
        // reported as a lost connection, and make sure
        // auto-reconnect never undoes her tap.
        activeOBDManager.userDisconnectRequested = true
        cancelReconnect()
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
        // Dismissing the error is her call: no background retries.
        activeOBDManager.userDisconnectRequested = true
        cancelReconnect()
        if (_screenState.value.connectionState is ConnectionState.Error) {
            ConnectionForegroundService.stop(context)
            previousState = ConnectionState.Disconnected
            disconnectAllSafely()
        }
        currentSource = ActiveOBDManager.ConnectionType.NONE
        _screenState.update { it.copy(uiState = ConnectionUiState.Idle) }
    }

    private companion object {
        /** Backoff before each reconnect try; last value repeats. */
        val RECONNECT_BACKOFF_MS = longArrayOf(1_000, 3_000, 6_000, 12_000, 20_000, 30_000)
        /** Total drop-recovery budget before giving up. */
        const val RECONNECT_BUDGET_MS = 5 * 60_000L
    }
}
