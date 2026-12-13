package com.ais.vehiclediagnostics.data.chipclone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production BLE GATT implementation of [ChipReaderConnection] that talks to
 * a real "SmartKey Chip Kit" device, identified by advertising the chip
 * kit's service UUID. minSdk is 33, so this always uses the modern
 * (non-deprecated) GATT write/notify APIs.
 */
@Singleton
class AndroidBleChipReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothAdapter: BluetoothAdapter?
) : ChipReaderConnection {

    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var statusChar: BluetoothGattCharacteristic? = null
    private val responseChannel = Channel<ByteArray>(Channel.CONFLATED)

    override val isConnected: Boolean
        get() = gatt != null && commandChar != null && statusChar != null

    @SuppressLint("MissingPermission")
    override suspend fun connect(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        val scanner = adapter.bluetoothLeScanner ?: return false

        val found = CompletableDeferred<BluetoothDevice?>()
        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(android.os.ParcelUuid(ChipProtocol.SERVICE_UUID))
                .build()
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (!found.isCompleted) found.complete(result.device)
            }
            override fun onScanFailed(errorCode: Int) {
                if (!found.isCompleted) found.complete(null)
            }
        }

        scanner.startScan(filters, settings, callback)
        val device = withTimeoutOrNull(10_000) { found.await() }
        scanner.stopScan(callback)

        if (device == null) return false

        val connected = CompletableDeferred<Boolean>()
        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (!connected.isCompleted) connected.complete(false)
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val service = g.getService(ChipProtocol.SERVICE_UUID)
                val cmd = service?.getCharacteristic(ChipProtocol.COMMAND_CHAR_UUID)
                val status2 = service?.getCharacteristic(ChipProtocol.STATUS_CHAR_UUID)
                if (cmd == null || status2 == null) {
                    if (!connected.isCompleted) connected.complete(false)
                    return
                }
                commandChar = cmd
                statusChar = status2
                g.setCharacteristicNotification(status2, true)
                val cccd = status2.getDescriptor(ChipProtocol.CCCD_UUID)
                if (cccd != null) {
                    g.writeDescriptor(cccd, ENABLE_NOTIFICATION_VALUE)
                }
                if (!connected.isCompleted) connected.complete(true)
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid == ChipProtocol.STATUS_CHAR_UUID) {
                    responseChannel.trySend(value)
                }
            }
        }

        gatt = device.connectGatt(context, false, gattCallback)
        val ok = withTimeoutOrNull(10_000) { connected.await() } ?: false
        if (!ok) {
            disconnect()
            return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    override suspend fun disconnect() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        commandChar = null
        statusChar = null
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendCommand(frame: ByteArray): ByteArray {
        val g = gatt ?: throw ChipKitException("Not connected to the kit.")
        val char = commandChar ?: throw ChipKitException("Not connected to the kit.")

        // minSdk is 33, so the modern write overload (returns a status int
        // instead of mutating characteristic.value) is always available.
        g.writeCharacteristic(char, frame, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)

        return withTimeoutOrNull(8_000) { responseChannel.receive() }
            ?: throw ChipKitException("The kit didn't respond in time.")
    }

    companion object {
        // 0x01 0x00 = ENABLE_NOTIFICATION_VALUE
        private val ENABLE_NOTIFICATION_VALUE = byteArrayOf(0x01, 0x00)
    }
}

/**
 * In-memory stand-in for the real chip kit — lets UI development and QA
 * proceed without the physical hardware. Swap [ChipModule.provideChipReaderConnection]
 * to [AndroidBleChipReader] once real hardware is available for end-to-end testing.
 */
@Singleton
class SimulatedChipReader @Inject constructor() : ChipReaderConnection {
    private var connected = false
    private val fakeChipData = byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x9A, 0xBC.toByte())

    override val isConnected: Boolean get() = connected

    override suspend fun connect(): Boolean {
        delay(600)
        connected = true
        return true
    }

    override suspend fun disconnect() {
        connected = false
    }

    override suspend fun sendCommand(frame: ByteArray): ByteArray {
        delay(400)
        val opcode = ChipProtocol.opcode(frame)
        return when (opcode) {
            ChipProtocol.OP_IDENTIFY -> ChipProtocol.frame(ChipProtocol.R_CHIP_FOUND, byteArrayOf(0x01)) // EM4100_FIXED
            ChipProtocol.OP_READ -> ChipProtocol.frame(ChipProtocol.R_READ_DATA, fakeChipData)
            ChipProtocol.OP_WRITE_BLANK -> ChipProtocol.frame(ChipProtocol.R_WRITE_OK)
            ChipProtocol.OP_VERIFY -> ChipProtocol.frame(ChipProtocol.R_WRITE_OK)
            ChipProtocol.OP_ABORT -> ChipProtocol.frame(ChipProtocol.R_WRITE_OK)
            else -> ChipProtocol.frame(ChipProtocol.R_ERROR)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ChipModule {

    /**
     * Wired to [SimulatedChipReader] for now: the physical Chip Kit hardware
     * hasn't shipped yet, so the real BLE UUIDs in [ChipProtocol] are
     * placeholders. Swap this to `AndroidBleChipReader(context, bluetoothAdapter)`
     * once real hardware with matching UUIDs is available for end-to-end testing.
     */
    @Provides
    @Singleton
    fun provideChipReaderConnection(simulated: SimulatedChipReader): ChipReaderConnection = simulated
}
