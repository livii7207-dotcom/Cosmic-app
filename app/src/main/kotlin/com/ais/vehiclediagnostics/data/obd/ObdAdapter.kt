package com.ais.vehiclediagnostics.data.obd

import android.bluetooth.BluetoothSocket
import java.io.IOException

/**
 * Orion_2.pdf — the adapter layer.
 *
 * The app talks to an ELM327-compatible adapter over one of three
 * transports: classic Bluetooth SPP (UUID
 * 00001101-0000-1000-8000-00805F9B34FB), Bluetooth LE GATT
 * ([BleObdAdapter]) or WiFi TCP ([WifiObdAdapter]). Every piece of
 * hardware communication goes through this one interface, so the
 * rest of the app never touches a BluetoothSocket, a BluetoothGatt
 * or a TCP socket directly. That is what makes the app
 * adapter-agnostic: OBDLink LX / MX+, Vgate iCar Pro, UniCarScan
 * UCSI-2000 and WiFi ELM327 adapters all speak through the same
 * four functions, and the same AT init / ISO-TP stack ([Elm327Session],
 * [IsoTpChannel], [ElmCanAdapter]) runs on top of each.
 *
 * A BLE adapter implements this interface through GATT
 * notifications and characteristic writes, not an SPP socket —
 * the old claim that BLE-only adapters cannot implement it is
 * gone, along with the code that said so. What has NOT changed:
 * a cheap BLE-only clone still gets the BASIC tier from the
 * compatibility catalog, because it cannot do stable ISO-TP.
 */
interface ObdAdapter {
    /** Write bytes to the adapter (the caller appends "\r" for AT commands). */
    fun write(bytes: ByteArray)

    /**
     * Read whatever bytes the adapter has sent so far.
     * Returns an empty array when nothing has arrived yet — it never
     * blocks waiting for data, because a BluetoothSocket has no read
     * timeout API. Callers poll until they see the ">" prompt or
     * their own timeout expires (see BluetoothOBDManager).
     * The PDF's example read() blocks on InputStream.read(); this
     * version returns what is buffered instead, which is the same
     * behaviour the app already used — it just lives behind the
     * interface now.
     */
    fun read(): ByteArray

    fun isConnected(): Boolean
    fun close()
}

/**
 * Orion_2.pdf — wraps the classic Bluetooth SPP socket in [ObdAdapter].
 * Used for OBDLink LX, OBDLink MX+, Vgate iCar Pro Bluetooth 4.0 and
 * UniCarScan UCSI-2000 — the only adapters stable enough for this app.
 */
class BluetoothObdAdapter(
    private val socket: BluetoothSocket
) : ObdAdapter {

    private val out = socket.outputStream
    private val inp = socket.inputStream

    override fun write(bytes: ByteArray) {
        out.write(bytes)
        out.flush()
    }

    override fun read(): ByteArray {
        if (inp.available() <= 0) return ByteArray(0)
        val buffer = ByteArray(4096)
        val len = inp.read(buffer)
        if (len <= 0) return ByteArray(0)
        return buffer.copyOf(len)
    }

    // BluetoothSocket exposes no closed/shutdown flags; a silent
    // vanish surfaces when a read/write fails, not here.
    override fun isConnected(): Boolean = socket.isConnected

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
        }
    }
}
