package com.ais.vehiclediagnostics.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ELM327 BLE service / characteristic UUIDs.
 *
 * These are the exact UUIDs the iOS app uses (BLEOBDManager.swift,
 * branch claude/ios-apple-readiness-norosa, commit 73e1ef4) — do not
 * invent others:
 * - Service FFF0, TX FFF1, RX FFF2: the generic ELM327 BLE profile
 *   used by Viecar / generic BLE ELM327 adapters.
 * - Service 18F0, TX 18F1, RX 18F2: the alternate generic profile.
 * - Service E7810A71-73AE-499D-8C15-FAA9AEF0C3F2 and characteristic
 *   BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F: the OBDLink MX+ BLE
 *   profile (one characteristic carries both directions — TX is the
 *   write property, RX is the notify property of the same UUID).
 *   This UUID pair is the one OBDLink documents for the MX+.
 *
 * FLAGGED — could not verify from the iOS code or any adapter doc
 * in this repo: whether any other adapter in the compatibility
 * lists (Vgate iCar Pro, UniCarScan UCSI-2000, vLinker) exposes a
 * BLE GATT profile at all, and if so which UUIDs. This file only
 * claims the three profiles above. An adapter advertising none of
 * them fails connect with a plain error instead of being guessed at.
 */
object BleObdUuids {
    private fun shortUuid(short: String): UUID =
        UUID.fromString("0000$short-0000-1000-8000-00805F9B34FB")

    val SERVICE_FFF0: UUID = shortUuid("FFF0")
    val SERVICE_18F0: UUID = shortUuid("18F0")
    val SERVICE_OBDLINK: UUID =
        UUID.fromString("E7810A71-73AE-499D-8C15-FAA9AEF0C3F2")

    val serviceUuids: List<UUID> = listOf(SERVICE_FFF0, SERVICE_18F0, SERVICE_OBDLINK)

    private val TX_FFF1: UUID = shortUuid("FFF1")
    private val TX_18F1: UUID = shortUuid("18F1")
    private val TX_OBDLINK: UUID =
        UUID.fromString("BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F")

    val txUuids: List<UUID> = listOf(TX_FFF1, TX_18F1, TX_OBDLINK)

    private val RX_FFF2: UUID = shortUuid("FFF2")
    private val RX_18F2: UUID = shortUuid("18F2")

    // OBDLink uses the same characteristic UUID for both directions.
    val rxUuids: List<UUID> = listOf(RX_FFF2, RX_18F2, TX_OBDLINK)

    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
}

/**
 * Bluetooth LE transport implementing [ObdAdapter], so BLE adapters
 * go through the same AT init, ISO-TP and OBDRepository paths as
 * classic Bluetooth — there is no second OBD stack.
 *
 * GATT is callback-based while [ObdAdapter] is poll-based, so the
 * two are bridged here: notifications append to an internal buffer
 * that [read] drains (exactly like the SPP socket's available()),
 * and [write] blocks briefly on the write callback (callers run on
 * Dispatchers.IO, as they do for classic Bluetooth).
 *
 * Created only through [connect], which does the GATT connect,
 * service discovery, characteristic resolution, MTU negotiation
 * and notification setup — a half-connected GATT is never handed
 * out. [close] disconnects and closes the GATT.
 */
class BleObdAdapter private constructor(
    private val gatt: BluetoothGatt,
    private val txCharacteristic: BluetoothGattCharacteristic,
    private val rxCharacteristic: BluetoothGattCharacteristic,
    private val callback: BleSetupCallback,
    private val payloadMtu: Int
) : ObdAdapter {

    private val bufferLock = Any()
    private val incoming = ByteArrayOutputStream()

    @Volatile
    private var connected = true

    // Prefer a write-with-response when the characteristic offers it
    // (FFF1 / the OBDLink characteristic do); fall back to
    // write-without-response for adapters that only offer that.
    private val txWriteType: Int =
        if ((txCharacteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }

    /** Called by the GATT callback when a notification arrives. */
    internal fun onNotification(value: ByteArray) {
        synchronized(bufferLock) {
            incoming.write(value)
        }
    }

    /** Called by the GATT callback when the link drops. */
    internal fun onDisconnected() {
        connected = false
    }

    override fun write(bytes: ByteArray) {
        // GATT allows one pending write per characteristic: serialize
        // chunks here, and chunk to the negotiated MTU (payload is
        // MTU minus 3 bytes of ATT overhead; 20 before negotiation).
        synchronized(this) {
            var offset = 0
            while (offset < bytes.size) {
                val end = minOf(offset + payloadMtu, bytes.size)
                writeChunk(bytes.copyOfRange(offset, end))
                offset = end
            }
        }
    }

    private fun writeChunk(chunk: ByteArray) {
        val latch = CountDownLatch(1)
        callback.writeLatch = latch
        callback.lastWriteStatus = BluetoothGatt.GATT_SUCCESS
        val startStatus = gatt.writeCharacteristic(txCharacteristic, chunk, txWriteType)
        if (startStatus != BluetoothStatusCodes.SUCCESS) {
            callback.writeLatch = null
            throw IOException("BLE write failed to start (status $startStatus)")
        }
        val completed = latch.await(WRITE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        callback.writeLatch = null
        if (txWriteType == BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) {
            if (!completed) throw IOException("BLE write timed out")
            if (callback.lastWriteStatus != BluetoothGatt.GATT_SUCCESS) {
                throw IOException("BLE write failed (GATT status ${callback.lastWriteStatus})")
            }
        }
        // WRITE_TYPE_NO_RESPONSE has no delivery confirmation: a
        // latch timeout there is best-effort, not an error.
    }

    override fun read(): ByteArray {
        synchronized(bufferLock) {
            if (incoming.size() == 0) return ByteArray(0)
            val bytes = incoming.toByteArray()
            incoming.reset()
            return bytes
        }
    }

    override fun isConnected(): Boolean = connected

    override fun close() {
        connected = false
        try {
            gatt.disconnect()
        } catch (_: Exception) {
        }
        try {
            gatt.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val SERVICES_TIMEOUT_MS = 5_000L
        private const val MTU_TIMEOUT_MS = 2_000L
        private const val DESCRIPTOR_TIMEOUT_MS = 2_000L
        private const val WRITE_TIMEOUT_MS = 2_000L
        private const val REQUESTED_MTU = 247

        /**
         * Connects to [device] over BLE and returns a ready adapter.
         * Throws [IOException] with a plain message on any failure
         * (timeout, no ELM327 BLE service, notifications refused) —
         * the GATT is closed on the way out.
         *
         * Needs BLUETOOTH_CONNECT (callers hold it; see
         * BleOBDManager). Runs its blocking waits on Dispatchers.IO.
         */
        @SuppressLint("MissingPermission")
        suspend fun connect(
            context: Context,
            device: BluetoothDevice,
            timeoutMs: Long = CONNECT_TIMEOUT_MS
        ): BleObdAdapter = withContext(Dispatchers.IO) {
            val callback = BleSetupCallback()
            val gatt = device.connectGatt(
                context, false, callback, BluetoothDevice.TRANSPORT_LE
            ) ?: throw IOException(
                "Could not open a BLE connection to ${BluetoothPermissions.safeAddress(device)}"
            )
            try {
                if (!callback.connectLatch.await(timeoutMs, TimeUnit.MILLISECONDS) ||
                    !callback.connected
                ) {
                    throw IOException(
                        "BLE connection to ${BluetoothPermissions.safeLabel(device)} timed out"
                    )
                }
                if (!gatt.discoverServices()) {
                    throw IOException("BLE service discovery failed to start")
                }
                if (!callback.servicesLatch.await(SERVICES_TIMEOUT_MS, TimeUnit.MILLISECONDS) ||
                    callback.servicesStatus != BluetoothGatt.GATT_SUCCESS
                ) {
                    throw IOException(
                        "BLE service discovery failed (status ${callback.servicesStatus})"
                    )
                }
                val (tx, rx) = resolveCharacteristics(gatt)
                    ?: throw IOException(
                        "No ELM327 BLE service found on ${BluetoothPermissions.safeLabel(device)}. " +
                            "This adapter does not expose FFF0, 18F0 or the OBDLink BLE service."
                    )

                // MTU is best-effort: a failed negotiation just leaves
                // the default 20-byte payload.
                if (gatt.requestMtu(REQUESTED_MTU)) {
                    callback.mtuLatch.await(MTU_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                }
                val payloadMtu = (callback.mtu - 3).coerceAtLeast(20)

                // Enable notifications on the RX characteristic, or
                // no ELM327 reply will ever arrive.
                gatt.setCharacteristicNotification(rx, true)
                val cccd = rx.getDescriptor(BleObdUuids.CCCD)
                    ?: throw IOException(
                        "BLE adapter has no notification descriptor on its RX characteristic"
                    )
                val descStart = gatt.writeDescriptor(
                    cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                )
                if (descStart != BluetoothStatusCodes.SUCCESS) {
                    throw IOException("Could not enable BLE notifications (status $descStart)")
                }
                if (!callback.descriptorLatch.await(DESCRIPTOR_TIMEOUT_MS, TimeUnit.MILLISECONDS) ||
                    callback.descriptorStatus != BluetoothGatt.GATT_SUCCESS
                ) {
                    throw IOException(
                        "Could not enable BLE notifications (status ${callback.descriptorStatus})"
                    )
                }

                val adapter = BleObdAdapter(gatt, tx, rx, callback, payloadMtu)
                callback.adapter = adapter
                adapter
            } catch (e: Exception) {
                try {
                    gatt.disconnect()
                } catch (_: Exception) {
                }
                try {
                    gatt.close()
                } catch (_: Exception) {
                }
                if (e is IOException) throw e
                throw IOException("BLE connection failed: ${e.message}", e)
            }
        }

        /**
         * Finds the ELM327 TX/RX characteristics. Prefers a known
         * ELM327 BLE service (FFF0 / 18F0 / OBDLink), then falls back
         * to any service exposing the known characteristic UUIDs —
         * some adapters put FFF1/FFF2 under a different service.
         * TX needs a write property, RX a notify property; the
         * OBDLink characteristic has both, so it can be both.
         */
        private fun resolveCharacteristics(
            gatt: BluetoothGatt
        ): Pair<BluetoothGattCharacteristic, BluetoothGattCharacteristic>? {
            val services = gatt.services
            val ordered = services.sortedBy { service ->
                BleObdUuids.serviceUuids.indexOf(service.uuid)
                    .takeIf { it >= 0 } ?: Int.MAX_VALUE
            }
            for (service in ordered) {
                val tx = service.characteristics.firstOrNull {
                    it.uuid in BleObdUuids.txUuids && it.hasWriteProperty()
                }
                val rx = service.characteristics.firstOrNull {
                    it.uuid in BleObdUuids.rxUuids &&
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                }
                if (tx != null && rx != null) return tx to rx
            }
            val all = services.flatMap { it.characteristics }
            val tx = all.firstOrNull {
                it.uuid in BleObdUuids.txUuids && it.hasWriteProperty()
            }
            val rx = all.firstOrNull {
                it.uuid in BleObdUuids.rxUuids &&
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            }
            return if (tx != null && rx != null) tx to rx else null
        }

        private fun BluetoothGattCharacteristic.hasWriteProperty(): Boolean =
            (properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                (properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
    }
}

/**
 * GATT callback used while setting a BLE connection up and while it
 * lives. The latches serve the blocking setup waits in
 * [BleObdAdapter.connect]; after setup, notifications and write
 * completions are forwarded to the adapter.
 */
internal class BleSetupCallback : BluetoothGattCallback() {
    @Volatile var adapter: BleObdAdapter? = null
    @Volatile var writeLatch: CountDownLatch? = null
    @Volatile var lastWriteStatus: Int = BluetoothGatt.GATT_SUCCESS

    val connectLatch = CountDownLatch(1)
    val servicesLatch = CountDownLatch(1)
    val mtuLatch = CountDownLatch(1)
    val descriptorLatch = CountDownLatch(1)

    @Volatile var connected: Boolean = false
    @Volatile var servicesStatus: Int = -1
    @Volatile var mtu: Int = 23
    @Volatile var descriptorStatus: Int = -1

    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
        if (newState == BluetoothProfile.STATE_CONNECTED) {
            connected = true
            connectLatch.countDown()
        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
            connected = false
            adapter?.onDisconnected()
            // Unblock any setup wait still holding the latches.
            connectLatch.countDown()
            servicesLatch.countDown()
            mtuLatch.countDown()
            descriptorLatch.countDown()
        }
    }

    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
        servicesStatus = status
        servicesLatch.countDown()
    }

    override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS) this.mtu = mtu
        mtuLatch.countDown()
    }

    override fun onDescriptorWrite(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        status: Int
    ) {
        descriptorStatus = status
        descriptorLatch.countDown()
    }

    override fun onCharacteristicWrite(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        status: Int
    ) {
        lastWriteStatus = status
        writeLatch?.countDown()
    }

    override fun onCharacteristicChanged(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        adapter?.onNotification(value)
    }
}
