package com.ais.vehiclediagnostics.data.obd

/**
 * Orion_2.pdf — ELM327 CAN adapter over an [ObdAdapter].
 *
 * Sends the ELM init sequence, then translates between raw CAN
 * frames and the ELM's AT-command text protocol:
 *   ATSH<id>  — set the CAN request id
 *   <hex>     — send those bytes as a CAN frame
 *   "7E8 10 14 62 F1 90 ..." — parse a received frame back out.
 *
 * Two real-world details the PDF's sketch leaves out, handled here:
 * 1. ELM replies arrive in chunks and end with a ">" prompt, so
 *    reads poll until ">" (or a timeout) instead of trusting one
 *    read() to hold the whole reply.
 * 2. A multi-frame reply comes back as several lines in ONE ELM
 *    response. The frames after the first are queued and handed out
 *    one per [receiveCanFrame] call, so [IsoTpChannel] never loses
 *    consecutive frames to a second read that would time out.
 */
class ElmCanAdapter(private val obd: ObdAdapter) {

    /** Frames already received from the ELM, waiting to be consumed. */
    private val pendingFrames = ArrayDeque<Pair<Int, ByteArray>>()

    /**
     * ELM init sequence (Orion_2.pdf):
     * ATZ reset, ATE0 echo off, ATL0 linefeeds off, ATS0 spaces off,
     * ATSP0 auto protocol, ATCAF0 no auto formatting,
     * ATSH7E0 default request id, ATCRA7E8 default response id.
     */
    fun init(reqId: Int = 0x7E0, respId: Int = 0x7E8) {
        sendAt("ATZ")
        sendAt("ATE0")
        sendAt("ATL0")
        sendAt("ATS0")
        sendAt("ATSP0")
        sendAt("ATCAF0")
        sendAt("ATSH${reqId.toString(16).uppercase()}")
        sendAt("ATCRA${respId.toString(16).uppercase()}")
    }

    private fun sendAt(cmd: String): String {
        obd.write((cmd + "\r").toByteArray())
        return readUntilPrompt()
    }

    /** Read from the adapter until the ELM ">" prompt, or timeout. */
    private fun readUntilPrompt(timeoutMs: Long = 2000): String {
        val sb = StringBuilder()
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            val chunk = obd.read()
            if (chunk.isNotEmpty()) {
                sb.append(chunk.decodeToString())
                if (sb.contains('>')) break
            } else {
                Thread.sleep(10)
            }
        }
        return sb.toString()
    }

    fun sendCanFrame(id: Int, data: ByteArray) {
        // 11-bit ids print as 3 hex digits, 29-bit ids as 8.
        val header = if (id > 0x7FF) "ATSH%08X".format(id) else "ATSH%03X".format(id)
        sendAt(header)
        val payload = data.joinToString("") { "%02X".format(it) }
        sendAt(payload)
    }

    /**
     * Returns the next received CAN frame as (id, bytes), parsing
     * ELM text like "7E8 10 14 62 F1 90 ...". Throws
     * [IllegalStateException] on NO DATA / ERROR / timeout instead
     * of returning a made-up frame.
     */
    fun receiveCanFrame(timeoutMs: Int): Pair<Int, ByteArray> {
        if (pendingFrames.isNotEmpty()) return pendingFrames.removeFirst()

        val resp = readUntilPrompt(timeoutMs.toLong())
        val frames = parseFrames(resp)
        if (frames.isEmpty()) {
            throw IllegalStateException(
                "No CAN frame received: ${resp.trim().take(80).ifBlank { "(empty reply)" }}"
            )
        }
        pendingFrames.addAll(frames.drop(1))
        return frames.first()
    }

    /**
     * Splits an ELM reply into (id, bytes) frames. Each line is
     * "7E8 10 14 62 F1 90 ..." — first token is the CAN id, the
     * rest are data bytes. Lines that are not hex frames (OK, echo,
     * SEARCHING...) are ignored.
     */
    private fun parseFrames(resp: String): List<Pair<Int, ByteArray>> {
        return resp
            .replace(">", " ")
            .split("\r", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split(" ").filter { it.isNotEmpty() }
                if (parts.size < 2) return@mapNotNull null
                val id = parts[0].toIntOrNull(16) ?: return@mapNotNull null
                val bytes = parts.drop(1).map { token ->
                    token.toIntOrNull(16)?.toByte() ?: return@mapNotNull null
                }.toByteArray()
                id to bytes
            }
    }
}
