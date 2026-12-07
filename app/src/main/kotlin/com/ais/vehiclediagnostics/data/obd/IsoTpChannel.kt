package com.ais.vehiclediagnostics.data.obd

/**
 * Orion_2.pdf — ISO-TP (ISO 15765-2) multi-frame transport.
 *
 * A CAN frame carries at most 8 bytes, so anything longer than 7
 * payload bytes is split: a First Frame (PCI 0x1n, length in the
 * next nibble + byte), a Flow Control frame from the receiver
 * (PCI 0x30), then Consecutive Frames (PCI 0x2n, sequence 1..15,
 * wrapping to 0). Single frames use PCI 0x0n. Sequence numbers are
 * checked on receive — a gap means the message is corrupt and the
 * whole receive fails instead of silently returning bad data.
 *
 * This is the layer cheap ELM327 clones break: they drop or garble
 * multi-frame ISO-TP, which is why VIN reads and UDS multi-frame
 * replies fail on them (see AdapterCompatibility).
 */

/** Minimal transport contract: send a request, receive a response. */
interface TransportLayer {
    suspend fun send(request: ByteArray)
    suspend fun receive(timeoutMs: Int): ByteArray
    suspend fun transact(request: ByteArray, timeoutMs: Int = 2000): ByteArray
    suspend fun close()
}

/**
 * ISO-TP channel over raw CAN frames.
 *
 * [sendCan] puts one 8-byte frame on the bus addressed to [reqId];
 * [receiveCan] returns the next frame as (response id, 8 bytes) and
 * waits at most [timeoutMs]. The channel only accepts frames from
 * [respId] — a frame from any other ECU is rejected, so a reply
 * meant for another module can never be mistaken for ours.
 */
class IsoTpChannel(
    private val sendCan: (id: Int, data: ByteArray) -> Unit,
    private val receiveCan: (timeoutMs: Int) -> Pair<Int, ByteArray>,
    private val reqId: Int,
    private val respId: Int
) {
    suspend fun send(request: ByteArray) {
        if (request.size <= 7) {
            // Single frame: PCI 0x00 | length, then the payload.
            val frame = ByteArray(8)
            frame[0] = (0x00 or request.size).toByte()
            System.arraycopy(request, 0, frame, 1, request.size)
            sendCan(reqId, frame)
        } else {
            var remaining = request.size
            var offset = 0
            var seq = 1

            // First frame: PCI 0x10 | length high nibble, length low byte,
            // then the first 6 payload bytes.
            val firstLen = remaining
            val first = ByteArray(8)
            first[0] = (0x10 or ((firstLen shr 8) and 0x0F)).toByte()
            first[1] = (firstLen and 0xFF).toByte()
            val chunk = minOf(6, remaining)
            System.arraycopy(request, 0, first, 2, chunk)
            sendCan(reqId, first)
            remaining -= chunk
            offset += chunk

            // Wait for flow control (PCI 0x30) before sending more.
            val (fcId, fc) = receiveCan(1000)
            if (fcId != respId || fc[0].toInt() and 0xF0 != 0x30) {
                throw IllegalStateException("No flow control from ECU 0x${respId.toString(16)}")
            }

            // Consecutive frames: PCI 0x20 | sequence, 7 payload bytes each.
            while (remaining > 0) {
                val cf = ByteArray(8)
                cf[0] = (0x20 or (seq and 0x0F)).toByte()
                val cfChunk = minOf(7, remaining)
                System.arraycopy(request, offset, cf, 1, cfChunk)
                sendCan(reqId, cf)
                remaining -= cfChunk
                offset += cfChunk
                seq = (seq + 1) and 0x0F
            }
        }
    }

    suspend fun receive(timeoutMs: Int): ByteArray {
        val (id, first) = receiveCan(timeoutMs)
        require(id == respId) {
            "Unexpected CAN id 0x${id.toString(16)} (expected 0x${respId.toString(16)})"
        }

        val pci = first[0].toInt() and 0xF0
        return when (pci) {
            0x00 -> {
                // Single frame: length is the low nibble of byte 0.
                val len = first[0].toInt() and 0x0F
                first.copyOfRange(1, 1 + len)
            }
            0x10 -> {
                // First frame: length is low nibble of byte 0 + byte 1.
                val len = ((first[0].toInt() and 0x0F) shl 8) or (first[1].toInt() and 0xFF)
                val buffer = ByteArray(len)
                var copied = minOf(6, len)
                System.arraycopy(first, 2, buffer, 0, copied)

                // Send flow control: continue, no block size limit, no delay.
                sendCan(reqId, byteArrayOf(0x30, 0x00, 0x00, 0, 0, 0, 0, 0))

                var expectedSeq = 1
                while (copied < len) {
                    val (_, cf) = receiveCan(timeoutMs)
                    val seq = cf[0].toInt() and 0x0F
                    if (seq != expectedSeq) {
                        throw IllegalStateException(
                            "ISO-TP sequence mismatch: expected $expectedSeq, got $seq"
                        )
                    }
                    val chunk = minOf(7, len - copied)
                    System.arraycopy(cf, 1, buffer, copied, chunk)
                    copied += chunk
                    expectedSeq = (expectedSeq + 1) and 0x0F
                }
                buffer
            }
            else -> throw IllegalStateException(
                "Unexpected ISO-TP PCI 0x${pci.toString(16)}"
            )
        }
    }
}

/**
 * Orion_2.pdf — a [TransportLayer] backed by an [IsoTpChannel].
 * This is what the UDS layer sends requests through: one
 * [transact] is one complete request/response, however many CAN
 * frames it takes.
 */
class CanTransport(private val iso: IsoTpChannel) : TransportLayer {

    override suspend fun send(request: ByteArray) {
        iso.send(request)
    }

    override suspend fun receive(timeoutMs: Int): ByteArray {
        return iso.receive(timeoutMs)
    }

    override suspend fun transact(request: ByteArray, timeoutMs: Int): ByteArray {
        send(request)
        return receive(timeoutMs)
    }

    override suspend fun close() {
        /* no-op here — the underlying ObdAdapter owns the socket */
    }
}
