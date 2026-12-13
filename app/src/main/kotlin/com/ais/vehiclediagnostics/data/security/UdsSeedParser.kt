package com.ais.vehiclediagnostics.data.security

/**
 * Pure, unit-testable parser for a UDS SecurityAccess seed response
 * (request 0x27 <sub>, positive response 0x67 <sub> <seed...>).
 *
 * The old parser took every hex pair in the reply as seed bytes —
 * CAN headers, ISO-TP length bytes, the 67/subfunction header and
 * even the echoed request all became part of the "seed", so the
 * calculated key was wrong before any OEM difference mattered.
 *
 * This parser instead:
 * - validates the positive response ID (0x67) and subfunction,
 * - isolates only the seed payload after 67 <sub>,
 * - validates ISO-TP single/first-frame length bytes when present,
 * - ignores ELM noise lines (SEARCHING..., NO DATA, OK, >) and a
 *   bare echoed request line,
 * - reports negative responses (7F 27 <NRC>) as failures, with
 *   response-pending (NRC 0x78) flagged separately,
 * - rejects malformed frames, wrong subfunctions, empty/oversized
 *   seeds, and conflicting seeds from multiple ECUs.
 */
object UdsSeedParser {

    sealed class Result {
        /** Seed payload only — no header, length or echo bytes. */
        data class Seed(val bytes: ByteArray) : Result() {
            override fun equals(other: Any?): Boolean =
                other is Seed && bytes.contentEquals(other.bytes)
            override fun hashCode(): Int = bytes.contentHashCode()
        }

        /** All-zero seed: per ISO 14229 the ECU is already unlocked. */
        data object AlreadyUnlocked : Result()

        /** Negative response 7F 27 <nrc>. */
        data class NegativeResponse(val nrc: Int) : Result() {
            val responsePending: Boolean get() = nrc == 0x78
        }

        data class Malformed(val reason: String) : Result()
    }

    private const val MAX_SEED_BYTES = 32

    fun parse(response: String, expectedSubFunction: Int = 0x01): Result {
        if (response.isBlank()) return Result.Malformed("Empty response — no seed received.")

        val seeds = mutableListOf<ByteArray>()
        var negative: Result.NegativeResponse? = null
        var sawFrame = false

        for (rawLine in response.lines()) {
            val line = rawLine.trim().trimEnd('>').trim()
            if (line.isEmpty()) continue
            // ELM multi-frame continuation markers: "0: ...", "1: ..."
            val unmarked = line.replace(Regex("^\\d+:\\s*"), "")
            val tokens = unmarked.uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            // Drop ELM words; keep hex tokens (bytes, CAN IDs, blobs).
            val hexTokens = tokens.filter { token -> token.all { it.isHex() } }
            if (hexTokens.isEmpty()) continue // SEARCHING / NO DATA / OK / ?
            if (hexTokens.size != tokens.size) {
                return Result.Malformed("Unrecognized response line: \"$line\"")
            }

            val frame = frameBytes(hexTokens)
                ?: return Result.Malformed("Malformed hex in response line: \"$line\"")
            if (frame.isEmpty()) continue
            // A bare echoed request ("27 01") is not a response.
            if (frame.size == 2 && frame[0] == 0x27 && frame[1] == expectedSubFunction) continue
            sawFrame = true

            when (val parsed = parseFrame(frame, expectedSubFunction)) {
                is Result.Seed -> seeds.add(parsed.bytes)
                is Result.AlreadyUnlocked -> seeds.add(ByteArray(0))
                is Result.NegativeResponse -> negative = parsed
                is Result.Malformed -> return parsed
            }
        }

        if (seeds.isEmpty()) {
            negative?.let { return it }
            return Result.Malformed(
                if (sawFrame) "No valid 67 seed response in reply: \"$response\""
                else "No seed received from vehicle: \"$response\""
            )
        }
        // Multiple ECUs answering with different seeds is ambiguous —
        // never silently pick one.
        val first = seeds.first()
        if (seeds.any { !it.contentEquals(first) }) {
            return Result.Malformed("Multiple ECUs returned different seeds — refusing to guess which is the immobilizer.")
        }
        return if (first.isEmpty()) Result.AlreadyUnlocked else Result.Seed(first)
    }

    /**
     * One ELM line -> payload bytes. Strips a leading CAN header ID
     * (3-char 11-bit or 8-char 29-bit token, or glued to a spaceless
     * blob) and validates/strips the ISO-TP PCI byte:
     * single frame 0x0n (n = payload length) or first frame 0x10 <len>.
     * Returns null on malformed hex; a length mismatch is reported
     * by returning a sentinel handled in [parseFrame] via size check.
     */
    private fun frameBytes(hexTokens: List<String>): List<Int>? {
        var tokens = hexTokens
        // Leading CAN header ID token.
        if (tokens.size > 1 && (tokens[0].length == 3 || tokens[0].length == 8)) {
            tokens = tokens.drop(1)
        }
        val bytes = mutableListOf<Int>()
        for (token in tokens) {
            when {
                token.length == 2 -> bytes.add(token.toInt(16))
                token.length > 2 && token.length % 2 == 0 ->
                    token.chunked(2).forEach { bytes.add(it.toInt(16)) }
                // Odd-length spaceless blob: 3-char CAN ID glued on front.
                token.length > 3 && token.length % 2 == 1 ->
                    token.drop(3).chunked(2).forEach { bytes.add(it.toInt(16)) }
                else -> return null
            }
        }
        if (bytes.isEmpty()) return bytes
        // ISO-TP PCI validation. A bare payload starting 0x67/0x7F has
        // no PCI byte; anything else in 0x01..0x0F / 0x10 is framing.
        return when {
            bytes[0] in 1..15 -> {
                val declared = bytes[0]
                if (declared != bytes.size - 1) null else bytes.drop(1)
            }
            bytes[0] == 0x10 && bytes.size >= 2 -> {
                val declared = bytes[1]
                // First frame carries at most 6 payload bytes; a
                // longer seed continues in consecutive frames, which
                // this parser does not reassemble — reject rather
                // than truncate the seed.
                if (declared > bytes.size - 2) null else bytes.drop(2).take(declared)
            }
            else -> bytes
        }
    }

    private fun parseFrame(frame: List<Int>, expectedSubFunction: Int): Result {
        return when (frame[0]) {
            0x7F -> {
                if (frame.size != 3 || frame[1] != 0x27) {
                    Result.Malformed("Malformed negative response: ${frame.hex()}")
                } else {
                    Result.NegativeResponse(frame[2])
                }
            }
            0x67 -> {
                if (frame.size < 2) {
                    Result.Malformed("Seed response missing subfunction: ${frame.hex()}")
                } else if (frame[1] != expectedSubFunction) {
                    Result.Malformed(
                        "Seed response subfunction 0x%02X does not match request 0x%02X."
                            .format(frame[1], expectedSubFunction)
                    )
                } else {
                    val seed = frame.drop(2)
                    when {
                        seed.isEmpty() ->
                            Result.Malformed("Seed response carried no seed bytes.")
                        seed.size > MAX_SEED_BYTES ->
                            Result.Malformed("Seed is ${seed.size} bytes — implausibly long, refusing it.")
                        seed.all { it == 0 } -> Result.AlreadyUnlocked
                        else -> Result.Seed(ByteArray(seed.size) { seed[it].toByte() })
                    }
                }
            }
            else -> Result.Malformed(
                "Unexpected response ${frame.hex()} — expected 67 seed or 7F negative response."
            )
        }
    }

    private fun Char.isHex(): Boolean = this in '0'..'9' || this in 'A'..'F'
    private fun List<Int>.hex(): String = joinToString(" ") { "%02X".format(it) }
}
