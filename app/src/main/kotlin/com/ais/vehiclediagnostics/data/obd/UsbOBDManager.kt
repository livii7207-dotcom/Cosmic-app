package com.ais.vehiclediagnostics.data.obd

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.*
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterCompatibility
import com.ais.vehiclediagnostics.domain.model.AdapterHardwareClass
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val ACTION_USB_PERMISSION = "com.orion.vehiclediagnostics.USB_PERMISSION"

// Common USB-Serial VID/PID pairs for OBD adapters
private val KNOWN_OBD_DEVICES = mapOf(
    // FTDI FT232R (used by many OBD cables)
    0x0403 to listOf(0x6001, 0x6010, 0x6011, 0x6014, 0x6015),
    // Prolific PL2303
    0x067B to listOf(0x2303),
    // Silicon Labs CP210x
    0x10C4 to listOf(0xEA60, 0xEA61, 0xEA70, 0xEA80),
    // CH340/CH341
    0x1A86 to listOf(0x7523, 0x5523),
    // OBDLink cables (based on CP210x)
    0x10C4 to listOf(0xEA60)
)

@Singleton
class UsbOBDManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    // Nullable: some emulators/devices have no USB host service;
    // a hard cast here crashed home (ConnectionViewModel init).
    private val usbManager =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _adapterCapability = MutableStateFlow(AdapterCapability())
    val adapterCapability: StateFlow<AdapterCapability> = _adapterCapability.asStateFlow()

    private val commandMutex = Mutex()

    private var usbConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var readEndpoint: UsbEndpoint? = null
    private var writeEndpoint: UsbEndpoint? = null
    private var currentDevice: UsbDevice? = null

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action == ACTION_USB_PERMISSION) {
                val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                if (granted && device != null) {
                    connectToDevice(device)
                } else {
                    _connectionState.value = ConnectionState.Error("USB permission denied")
                }
            }
        }
    }

    fun getAvailableOBDDevices(): List<UsbDevice> {
        return usbManager?.deviceList?.values?.filter { device ->
            KNOWN_OBD_DEVICES[device.vendorId]?.contains(device.productId) == true
        } ?: emptyList()
    }

    fun hasPermission(device: UsbDevice): Boolean = try {
        usbManager?.hasPermission(device) == true
    } catch (_: Exception) {
        false
    }

    fun requestPermissionAndConnect(device: UsbDevice) {
        context.registerReceiver(
            permissionReceiver,
            IntentFilter(ACTION_USB_PERMISSION),
            Context.RECEIVER_NOT_EXPORTED
        )
        val permissionIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(ACTION_USB_PERMISSION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        usbManager?.requestPermission(device, permissionIntent)
    }

    private fun connectToDevice(device: UsbDevice) {
        _connectionState.value = ConnectionState.Connecting(device.productName ?: "USB OBD Adapter")
        try {
            val intf = device.getInterface(0)
            val connection = usbManager?.openDevice(device) ?: run {
                _connectionState.value = ConnectionState.Error("Cannot open USB device")
                return
            }

            if (!connection.claimInterface(intf, true)) {
                connection.close()
                _connectionState.value = ConnectionState.Error("Cannot claim USB interface")
                return
            }

            // Find bulk endpoints
            var inEp: UsbEndpoint? = null
            var outEp: UsbEndpoint? = null
            for (i in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(i)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                    else outEp = ep
                }
            }

            if (inEp == null || outEp == null) {
                connection.releaseInterface(intf)
                connection.close()
                _connectionState.value = ConnectionState.Error("No bulk endpoints found")
                return
            }

            usbConnection = connection
            usbInterface = intf
            readEndpoint = inEp
            writeEndpoint = outEp
            currentDevice = device

            // OBDLink EX (STN2230/31/32) is a USB STN adapter whose
            // documented default baud is 115200 (OBDLink Family
            // Reference Manual: USB OBDLink adapters 115200 bps).
            // Probe for it by evidence — ATI/ST I identity — before
            // falling back to the generic 38400 USB-cable setup. A
            // plain FTDI cable never gets Full from its bridge chip.
            val exIdentity = probeObdLinkEx(connection, device, inEp, outEp)
            if (exIdentity == null) configureSerialPort(connection, device)

            val capability = if (exIdentity != null) AdapterCapability(
                tier = AdapterTier.FULL,
                supportsIsoTp = true,
                supportsUds = true,
                supportsMultiModule = true,
                supportsFastLiveData = true,
                adapterName = "OBDLink EX",
                firmwareVersion = exIdentity,
                maxProtocol = OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
                compatibility = AdapterCompatibility.FULL,
                compatibilityNote = AdapterCompatibilityCatalog.noteFor(
                    AdapterCompatibility.FULL
                ) + " Connected over USB (STN2230, MS-CAN/HS-CAN).",
                hardwareClass = AdapterHardwareClass.STN_OBDLINK
            ) else AdapterCapability(
                tier = AdapterTier.MID, // USB cables generally higher quality
                supportsIsoTp = true,
                supportsMultiModule = true,
                adapterName = device.productName ?: "USB OBD Cable",
                maxProtocol = OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
                // J2534 pass-thru boxes identify by name; Cosmic has
                // no J2534 driver yet, so this never unlocks key
                // writing — it is displayed honestly instead.
                hardwareClass = if (
                    (device.productName ?: "").contains("J2534", ignoreCase = true) ||
                    (device.productName ?: "").contains("PassThru", ignoreCase = true) ||
                    (device.productName ?: "").contains("Pass-Thru", ignoreCase = true)
                ) AdapterHardwareClass.J2534_CLASS else AdapterHardwareClass.UNKNOWN
            )
            _adapterCapability.value = capability
            _connectionState.value = ConnectionState.Connected(capability)
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error("USB connection failed: ${e.message}")
        }
    }

    /**
     * Returns the EX identity string if this USB device answers as
     * an OBDLink EX / STN223x at its documented 115200 baud, else
     * null (caller then runs the generic 38400 setup). FTDI only:
     * the EX presents through an FTDI bridge. Identity comes from
     * the adapter's own ATI / ST I replies, never the USB name.
     */
    private fun probeObdLinkEx(
        connection: UsbDeviceConnection,
        device: UsbDevice,
        inEp: UsbEndpoint,
        outEp: UsbEndpoint
    ): String? {
        if (device.vendorId != 0x0403) return null
        return try {
            configureFtdi(connection, baudDivisor = 0x001A) // 115200
            val ati = rawUsbCommand(connection, inEp, outEp, "ATI")
            val sti = rawUsbCommand(connection, inEp, outEp, "ST I")
            val identity = "$ati $sti"
            val isEx = identity.contains("OBDLink EX", ignoreCase = true) ||
                identity.contains("STN2230", ignoreCase = true) ||
                identity.contains("STN2231", ignoreCase = true) ||
                identity.contains("STN2232", ignoreCase = true)
            if (isEx) identity.trim() else null
        } catch (_: Exception) {
            null
        }
    }

    private fun rawUsbCommand(
        connection: UsbDeviceConnection,
        inEp: UsbEndpoint,
        outEp: UsbEndpoint,
        command: String
    ): String {
        val bytes = "$command\r".toByteArray()
        connection.bulkTransfer(outEp, bytes, bytes.size, 500)
        val buffer = ByteArray(4096)
        val sb = StringBuilder()
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 700) {
            val received = connection.bulkTransfer(inEp, buffer, buffer.size, 100)
            if (received > 0) {
                // FTDI prepends 2 modem-status bytes per packet.
                val offset = if (received > 2) 2 else 0
                sb.append(String(buffer, offset, received - offset))
                if (sb.contains('>')) break
            }
        }
        return sb.toString()
    }

    private fun configureFtdi(connection: UsbDeviceConnection, baudDivisor: Int) {
        connection.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 0) // Reset
        connection.controlTransfer(0x40, 0x03, baudDivisor, 0, null, 0, 0)
        connection.controlTransfer(0x40, 0x04, 0x0008, 0, null, 0, 0) // 8N1
    }

    private fun configureSerialPort(connection: UsbDeviceConnection, device: UsbDevice) {
        // CP210x configuration
        if (device.vendorId == 0x10C4) {
            connection.controlTransfer(0x41, 0x00, 0x0001, 0, null, 0, 0) // Enable
            connection.controlTransfer(0x40, 0x01, 0x0000, 0, null, 0, 0) // Baud rate (38400)
            connection.controlTransfer(0x40, 0x03, 0x0800, 0, null, 0, 0) // 8N1
        }
        // FTDI configuration
        else if (device.vendorId == 0x0403) {
            connection.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 0) // Reset
            connection.controlTransfer(0x40, 0x03, 0x004E, 0, null, 0, 0) // 38400 baud
            connection.controlTransfer(0x40, 0x04, 0x0008, 0, null, 0, 0) // 8N1
        }
        // CH340 configuration
        else if (device.vendorId == 0x1A86) {
            connection.controlTransfer(0xC0, 0x5F, 0, 0, ByteArray(8), 8, 0) // Init
            connection.controlTransfer(0x40, 0xA1, 0xD380, 0xEB, null, 0, 0) // 38400 baud
        }
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Int = 2000): OBDResponse =
        withContext(Dispatchers.IO) {
            commandMutex.withLock {
                try {
                    val conn = usbConnection ?: return@withLock OBDResponse(
                        "NOT CONNECTED", command, true, "USB not connected"
                    )
                    val outEp = writeEndpoint ?: return@withLock OBDResponse(
                        "NO ENDPOINT", command, true, "No write endpoint"
                    )
                    val inEp = readEndpoint ?: return@withLock OBDResponse(
                        "NO ENDPOINT", command, true, "No read endpoint"
                    )

                    val cmdBytes = "${command.command}\r".toByteArray()
                    conn.bulkTransfer(outEp, cmdBytes, cmdBytes.size, timeoutMs)

                    val buffer = ByteArray(4096)
                    val sb = StringBuilder()
                    val startTime = System.currentTimeMillis()

                    while (System.currentTimeMillis() - startTime < timeoutMs) {
                        val received = conn.bulkTransfer(inEp, buffer, buffer.size, 100)
                        if (received > 0) {
                            val chunk = String(buffer, 0, received)
                            sb.append(chunk)
                            if (chunk.contains('>')) break
                        } else {
                            delay(10)
                        }
                    }

                    val raw = sb.toString().trim()
                    OBDResponse(
                        raw = raw,
                        command = command,
                        isError = raw.contains("ERROR") || raw.contains("UNABLE")
                    )
                } catch (e: Exception) {
                    OBDResponse("ERROR: ${e.message}", command, true, e.message ?: "Unknown error")
                }
            }
        }

    fun disconnect() {
        // Guarded: disconnect is called from Retry/clearError and
        // must never crash, whatever state USB is in.
        try { usbConnection?.releaseInterface(usbInterface) } catch (_: Exception) {}
        try { usbConnection?.close() } catch (_: Exception) {}
        usbConnection = null
        usbInterface = null
        readEndpoint = null
        writeEndpoint = null
        currentDevice = null
        _connectionState.value = ConnectionState.Disconnected
        try { context.unregisterReceiver(permissionReceiver) } catch (_: Exception) {}
    }

    // Unplugging USB does not null the connection object, so also
    // require the device to still be enumerated by Android.
    val isConnected: Boolean
        get() = usbConnection != null && currentDevice != null &&
            usbManager?.deviceList?.values?.any {
                it.vendorId == currentDevice?.vendorId &&
                    it.productId == currentDevice?.productId
            } == true
}
