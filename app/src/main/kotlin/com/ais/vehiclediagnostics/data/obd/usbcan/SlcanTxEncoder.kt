package com.ais.vehiclediagnostics.data.obd.usbcan

/**
 * Builds SLCAN ASCII transmit frames and adapter control commands.
 *
 * Mirror of [SlcanRxDecoder]: standard frames are "t" + 3 hex ID digits +
 * DLC + data, extended frames are "T" + 8 hex ID digits + DLC + data,
 * every command ends with carriage return. Validation mirrors the decoder,
 * so anything encoded here parses back through the decoder unchanged.
 *
 * This only formats bytes. Writing them to the USB adapter, and deciding
 * what may be sent to a vehicle, belongs to the caller.
 */
object SlcanTxEncoder {

    /** CAN bitrates with their SLCAN "S" command codes. */
    enum class Bitrate(val code: Char, val bitsPerSecond: Int) {
        BPS_10K('0', 10_000),
        BPS_20K('1', 20_000),
        BPS_50K('2', 50_000),
        BPS_100K('3', 100_000),
        BPS_125K('4', 125_000),
        BPS_250K('5', 250_000),
        BPS_500K('6', 500_000),
        BPS_800K('7', 800_000),
        BPS_1M('8', 1_000_000)
    }

    /** Encodes one frame for transmit. Throws on an invalid ID or length. */
    fun encode(frame: CanFrame): ByteArray {
        require(frame.data.size in 0..8) {
            "CAN data length must be 0..8 bytes, was ${frame.data.size}"
        }
        val text = StringBuilder()
        if (frame.extended) {
            require(frame.id in 0..0x1FFF_FFFF) {
                "Extended CAN ID out of range: ${frame.id}"
            }
            text.append('T')
            text.append(frame.id.toString(16).uppercase().padStart(8, '0'))
        } else {
            require(frame.id in 0..0x7FF) {
                "Standard CAN ID out of range: ${frame.id}"
            }
            text.append('t')
            text.append(frame.id.toString(16).uppercase().padStart(3, '0'))
        }
        text.append(frame.data.size.toString(16).uppercase())
        for (byte in frame.data) {
            text.append((byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
        }
        text.append('\r')
        return text.toString().toByteArray(Charsets.US_ASCII)
    }

    /** "S<code>" — set CAN bitrate. Send while the channel is closed. */
    fun setBitrate(bitrate: Bitrate): ByteArray = command("S${bitrate.code}")

    /** "O" — open the CAN channel in normal (transmit + receive) mode. */
    fun openChannel(): ByteArray = command("O")

    /** "L" — open the CAN channel listen-only; adapter cannot transmit. */
    fun openListenOnly(): ByteArray = command("L")

    /** "C" — close the CAN channel. */
    fun closeChannel(): ByteArray = command("C")

    /** "V" — ask the adapter for its version string. */
    fun version(): ByteArray = command("V")

    /** "F" — ask the adapter for its status flags. */
    fun status(): ByteArray = command("F")

    private fun command(text: String): ByteArray =
        (text + "\r").toByteArray(Charsets.US_ASCII)
}
