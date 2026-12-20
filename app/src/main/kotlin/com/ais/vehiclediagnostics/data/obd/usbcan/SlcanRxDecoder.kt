package com.ais.vehiclediagnostics.data.obd.usbcan

data class CanFrame(
    val id: Int,
    val extended: Boolean,
    val data: ByteArray
)

/**
 * Parses received SLCAN ASCII frames only.
 *
 * Supports standard frames: "t" + 3 hex ID digits + DLC + data
 * Supports extended frames: "T" + 8 hex ID digits + DLC + data
 *
 * Feed it bytes read from a compatible USB serial adapter.
 * Transmit lives in [SlcanTxEncoder]; key programming is not in this package.
 */
class SlcanRxDecoder {
    private val pending = StringBuilder()

    /** Call serially from the USB read loop. Returns complete valid frames. */
    fun feed(bytes: ByteArray): List<CanFrame> {
        val frames = mutableListOf<CanFrame>()

        for (byte in bytes) {
            val ch = byte.toInt() and 0xFF

            if (ch == '\r'.code || ch == '\n'.code) {
                parse(pending.toString())?.let(frames::add)
                pending.setLength(0)
            } else if (ch in 0x20..0x7E && pending.length < MAX_LINE_LENGTH) {
                pending.append(ch.toChar())
            } else {
                // Discard malformed or oversized input up to the next line.
                pending.setLength(0)
            }
        }
        return frames
    }

    private fun parse(line: String): CanFrame? {
        if (line.isEmpty()) return null

        val extended = when (line[0]) {
            't' -> false
            'T' -> true
            else -> return null // Ignore adapter status and other line types.
        }

        val idDigits = if (extended) 8 else 3
        val dlcIndex = 1 + idDigits
        if (line.length <= dlcIndex) return null

        val id = line.substring(1, dlcIndex).toLongOrNull(16) ?: return null
        if (extended && id > 0x1FFF_FFFF) return null
        if (!extended && id > 0x7FF) return null

        val dlc = line[dlcIndex].digitToIntOrNull(16) ?: return null
        if (dlc !in 0..8) return null

        val payloadStart = dlcIndex + 1
        if (line.length != payloadStart + dlc * 2) return null

        val payload = ByteArray(dlc) { index ->
            val start = payloadStart + index * 2
            (line.substring(start, start + 2).toIntOrNull(16) ?: return null).toByte()
        }

        return CanFrame(id.toInt(), extended, payload)
    }

    private companion object {
        const val MAX_LINE_LENGTH = 64
    }
}
