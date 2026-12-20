package com.ais.vehiclediagnostics.data.obd.usbcan

/**
 * Byte pipe to the USB serial adapter. The Android USB layer implements
 * this; [read] returns whatever bytes arrived within [timeoutMs], or an
 * empty array if nothing arrived in time.
 */
interface SlcanTransport {
    fun write(bytes: ByteArray)
    fun read(timeoutMs: Long): ByteArray
}

/**
 * Sends CAN frames through an SLCAN adapter and waits for replies.
 *
 * Every frame sent and received is reported to [log] in plain text, so a
 * transmit session can be audited after the fact. This class decides
 * nothing about what may be sent to a vehicle; callers own that decision
 * and any confirmation step before a destructive command.
 */
class SlcanTransceiver(
    private val transport: SlcanTransport,
    private val log: (String) -> Unit = {}
) {
    private val decoder = SlcanRxDecoder()

    /** Sets bitrate, then opens the channel. Normal mode can transmit. */
    fun open(bitrate: SlcanTxEncoder.Bitrate, listenOnly: Boolean = false) {
        sendCommand(SlcanTxEncoder.setBitrate(bitrate), "set bitrate ${bitrate.bitsPerSecond}")
        if (listenOnly) {
            sendCommand(SlcanTxEncoder.openListenOnly(), "open listen-only")
        } else {
            sendCommand(SlcanTxEncoder.openChannel(), "open channel")
        }
    }

    fun close() {
        sendCommand(SlcanTxEncoder.closeChannel(), "close channel")
    }

    /** Transmits one frame. Throws if the frame is invalid. */
    fun send(frame: CanFrame) {
        val bytes = SlcanTxEncoder.encode(frame)
        transport.write(bytes)
        log("TX ${describe(frame)}")
    }

    /**
     * Transmits [frame], then reads until a frame with [responseId]
     * arrives or [timeoutMs] passes. Frames with other IDs are logged
     * and skipped. Returns the matching frame, or null on timeout.
     */
    fun request(
        frame: CanFrame,
        responseId: Int,
        timeoutMs: Long = 1_000,
        nowMs: () -> Long = System::currentTimeMillis
    ): CanFrame? {
        require(timeoutMs > 0) { "timeoutMs must be positive, was $timeoutMs" }
        send(frame)
        val deadline = nowMs() + timeoutMs
        while (true) {
            val remaining = deadline - nowMs()
            if (remaining <= 0) {
                log("RX timeout after ${timeoutMs}ms waiting for id ${hexId(responseId)}")
                return null
            }
            val chunk = transport.read(remaining)
            if (chunk.isEmpty()) continue
            for (received in decoder.feed(chunk)) {
                log("RX ${describe(received)}")
                if (received.id == responseId) return received
            }
        }
    }

    private fun sendCommand(bytes: ByteArray, what: String) {
        transport.write(bytes)
        log("CMD $what")
    }

    private fun describe(frame: CanFrame): String {
        val data = frame.data.joinToString(" ") {
            (it.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
        }
        val kind = if (frame.extended) "ext" else "std"
        return "$kind id=${hexId(frame.id)} len=${frame.data.size} data=[$data]"
    }

    private fun hexId(id: Int): String =
        "0x" + id.toString(16).uppercase()
}
