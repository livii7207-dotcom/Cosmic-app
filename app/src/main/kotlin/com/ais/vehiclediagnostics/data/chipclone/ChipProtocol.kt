package com.ais.vehiclediagnostics.data.chipclone

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Wire protocol for the "SmartKey Chip Kit" — our own-brand BLE accessory
 * that reads a transponder chip from an old key and writes it onto a blank.
 * Phase 1 only supports fixed-code chips (no cryptographic challenge);
 * crypto families are identified but reported as "coming soon", never faked.
 */
object ChipProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("0000FFF0-0000-1000-8000-00805F9B34FB")
    val COMMAND_CHAR_UUID: UUID = UUID.fromString("0000FFF1-0000-1000-8000-00805F9B34FB")
    val STATUS_CHAR_UUID: UUID = UUID.fromString("0000FFF2-0000-1000-8000-00805F9B34FB")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    // Opcodes — commands sent to the kit.
    const val OP_IDENTIFY: Byte = 0x01
    const val OP_READ: Byte = 0x02
    const val OP_WRITE_BLANK: Byte = 0x03
    const val OP_VERIFY: Byte = 0x04
    const val OP_LED: Byte = 0x05
    const val OP_ABORT: Byte = 0x06

    // Response codes — status frames received from the kit.
    const val R_CHIP_FOUND: Byte = 0x10
    const val R_READ_DATA: Byte = 0x11
    const val R_WRITE_OK: Byte = 0x12
    const val R_NO_CHIP: Byte = 0x13
    const val R_WRITE_FAIL: Byte = 0x14
    const val R_ERROR: Byte = 0x1F

    /** Builds a command frame: [opcode][payload...]. */
    fun frame(opcode: Byte, payload: ByteArray = ByteArray(0)): ByteArray =
        byteArrayOf(opcode) + payload

    /** Extracts the opcode/response-code byte from a received frame. */
    fun opcode(frame: ByteArray): Byte? = frame.firstOrNull()

    /** Extracts everything after the opcode byte. */
    fun payload(frame: ByteArray): ByteArray =
        if (frame.size > 1) frame.copyOfRange(1, frame.size) else ByteArray(0)
}

enum class ChipFamily(val cloneable: Boolean, val comingSoon: Boolean = false) {
    EM4100_FIXED(cloneable = true),
    T5577_PROGRAMMED(cloneable = true),
    OTHER_FIXED(cloneable = true),
    CRYPTO_ID4D(cloneable = false, comingSoon = true),
    CRYPTO_ID46(cloneable = false, comingSoon = true),
    UNKNOWN(cloneable = false)
}

data class ChipReport(
    val family: ChipFamily,
    val rawData: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean =
        other is ChipReport && family == other.family && rawData.contentEquals(other.rawData)

    override fun hashCode(): Int = family.hashCode() * 31 + (rawData?.contentHashCode() ?: 0)
}

/** Transport-level connection to a physical or simulated chip kit. */
interface ChipReaderConnection {
    suspend fun connect(): Boolean
    suspend fun disconnect()
    suspend fun sendCommand(frame: ByteArray): ByteArray
    val isConnected: Boolean
}

class ChipKitException(message: String) : Exception(message)

/**
 * Serializes all chip-kit operations behind a mutex — the kit is a single
 * physical radio and can only do one thing at a time. Every write is
 * followed by a mandatory read-back verify.
 *
 * NEVER skip verify — write-verify is load-bearing for trust: a chip clone
 * that silently fails to actually write is far worse than one that reports
 * failure honestly, since the user may drive away and get stranded with
 * a "cloned" blank that doesn't actually start the car.
 */
@Singleton
class ChipReaderService @Inject constructor(
    private val connection: ChipReaderConnection
) {
    private val mutex = Mutex()

    suspend fun connect(): Boolean = mutex.withLock { connection.connect() }

    suspend fun disconnect() = mutex.withLock { connection.disconnect() }

    suspend fun identify(): ChipReport = mutex.withLock {
        val response = connection.sendCommand(ChipProtocol.frame(ChipProtocol.OP_IDENTIFY))
        when (ChipProtocol.opcode(response)) {
            ChipProtocol.R_CHIP_FOUND -> {
                val payload = ChipProtocol.payload(response)
                val family = parseFamily(payload)
                ChipReport(family)
            }
            ChipProtocol.R_NO_CHIP -> throw ChipKitException("No chip detected. Make sure the old key is seated flat on the reader pad.")
            else -> throw ChipKitException("The kit didn't respond. Try again.")
        }
    }

    suspend fun read(): ByteArray = mutex.withLock {
        val response = connection.sendCommand(ChipProtocol.frame(ChipProtocol.OP_READ))
        when (ChipProtocol.opcode(response)) {
            ChipProtocol.R_READ_DATA -> ChipProtocol.payload(response)
            ChipProtocol.R_NO_CHIP -> throw ChipKitException("Lost contact with the chip. Make sure it's seated flat and try again.")
            else -> throw ChipKitException("Couldn't read the chip. Try again.")
        }
    }

    /** Writes [data] onto a blank, then mandatorily reads it back to confirm. */
    suspend fun writeBlank(data: ByteArray): Boolean = mutex.withLock {
        val writeResponse = connection.sendCommand(ChipProtocol.frame(ChipProtocol.OP_WRITE_BLANK, data))
        if (ChipProtocol.opcode(writeResponse) != ChipProtocol.R_WRITE_OK) {
            return@withLock false
        }

        // Mandatory write-verify — never report success without a matching readback.
        val verifyResponse = connection.sendCommand(ChipProtocol.frame(ChipProtocol.OP_VERIFY, data))
        ChipProtocol.opcode(verifyResponse) == ChipProtocol.R_WRITE_OK
    }

    suspend fun abort() = mutex.withLock {
        connection.sendCommand(ChipProtocol.frame(ChipProtocol.OP_ABORT))
        Unit
    }

    private fun parseFamily(payload: ByteArray): ChipFamily {
        val code = payload.firstOrNull()?.toInt() ?: return ChipFamily.UNKNOWN
        return when (code) {
            0x01 -> ChipFamily.EM4100_FIXED
            0x02 -> ChipFamily.T5577_PROGRAMMED
            0x03 -> ChipFamily.OTHER_FIXED
            0x10 -> ChipFamily.CRYPTO_ID4D
            0x11 -> ChipFamily.CRYPTO_ID46
            else -> ChipFamily.UNKNOWN
        }
    }
}
