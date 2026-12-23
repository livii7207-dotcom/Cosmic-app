package com.ais.vehiclediagnostics.data.security

/**
 * GM 16-bit seed/key calculator (clean-room implementation).
 *
 * Older GM modules answer a SecurityAccess seed request (service 0x27)
 * with a 2-byte seed. The matching 2-byte key is produced by running
 * four operations, in order, over the seed. Each operation is stored
 * as three bytes: an opcode and a two-byte operand (HH then LL).
 * A full algorithm entry is 13 bytes: one leading byte that the
 * operation sequence does not use, then the four 3-byte operations.
 *
 * This file implements only the operation meanings, written from the
 * published descriptions of the format. It deliberately contains no
 * algorithm table copied from any outside project: the tables in the
 * projects Liv supplied are either GPL-3.0 (YustasSwamp/gm-seed-key)
 * or carry no licence at all (jezzab/GMSeedKey, malibuw projects),
 * so copying their code or tables into Cosmic would not be legal.
 * See docs/gm-seed-key-sources.md for the source-by-source record.
 *
 * A caller must already know which algorithm entry belongs to the
 * module it is talking to and pass that entry in. This calculator
 * never tries entries against a car: sending wrong keys can lock a
 * module out (NRC 0x36), so one known entry, one key, or stop.
 */
object GmSeedKey16 {

    /** One operation: [opcode] plus its operand bytes [hh] and [ll]. */
    data class Operation(val opcode: Int, val hh: Int, val ll: Int) {
        init {
            require(opcode in 0..0xFF && hh in 0..0xFF && ll in 0..0xFF) {
                "Operation bytes must each be 0x00..0xFF"
            }
        }

        /** Operand read as HHLL (big-endian). */
        val operand: Int get() = (hh shl 8) or ll

        /** Operand read as LLHH (byte-swapped). */
        val swappedOperand: Int get() = (ll shl 8) or hh
    }

    /**
     * Parses an algorithm entry from hex. Accepts the full 13-byte
     * entry (leading unused byte plus four operations) or the bare
     * 12 operation bytes. Returns null for anything else instead of
     * guessing.
     */
    fun parseEntry(entryHex: String): List<Operation>? {
        val clean = entryHex.replace(" ", "").replace("-", "").uppercase()
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        if (!clean.all { it.isDigit() || it in 'A'..'F' }) return null
        val bytes = clean.chunked(2).map { it.toInt(16) }
        val ops = when (bytes.size) {
            13 -> bytes.drop(1)
            12 -> bytes
            else -> return null
        }
        return ops.chunked(3).map { Operation(it[0], it[1], it[2]) }
    }

    /**
     * Runs [operations] over a 16-bit [seed] and returns the 16-bit
     * key. Unknown opcodes are no-operations, matching the published
     * format description.
     */
    fun calculate(seed: Int, operations: List<Operation>): Int {
        var value = seed and 0xFFFF
        for (op in operations) {
            value = when (op.opcode) {
                // Swap the high and low bytes.
                0x05 -> swapBytes(value)
                // Add HHLL.
                0x14 -> value + op.operand
                // Complement: two's complement when HH < LL,
                // otherwise one's complement.
                0x2A -> if (op.hh < op.ll) -value else value.inv()
                // AND with LLHH.
                0x37 -> value and op.swappedOperand
                // Rotate left by HH bits (mod 16).
                0x4C -> rotateLeft(value, op.hh % 16)
                // OR with LLHH.
                0x52 -> value or op.swappedOperand
                // Rotate right by LL bits (mod 16).
                0x6B -> rotateRight(value, op.ll % 16)
                // Add LLHH.
                0x75 -> value + op.swappedOperand
                // Swap bytes, then add LLHH when LL > HH, else HHLL.
                0x7E -> swapBytes(value) +
                    if (op.ll > op.hh) op.swappedOperand else op.operand
                // Subtract HHLL.
                0x98 -> value - op.operand
                // Subtract LLHH.
                0xF8 -> value - op.swappedOperand
                else -> value
            } and 0xFFFF
        }
        return value
    }

    /**
     * Convenience form for the OBD path: a 2-byte [seed] plus an
     * algorithm [entryHex] gives the 2-byte key, or null when the
     * seed is not 2 bytes or the entry does not parse. Null means
     * stop — no guessed key is ever produced.
     */
    fun calculateKey(seed: ByteArray, entryHex: String): ByteArray? {
        if (seed.size != 2) return null
        val operations = parseEntry(entryHex) ?: return null
        val seedValue = ((seed[0].toInt() and 0xFF) shl 8) or
            (seed[1].toInt() and 0xFF)
        val key = calculate(seedValue, operations)
        return byteArrayOf((key shr 8).toByte(), key.toByte())
    }

    private fun swapBytes(value: Int): Int =
        ((value and 0xFF) shl 8) or ((value shr 8) and 0xFF)

    private fun rotateLeft(value: Int, bits: Int): Int =
        if (bits == 0) value and 0xFFFF
        else ((value shl bits) or (value shr (16 - bits))) and 0xFFFF

    private fun rotateRight(value: Int, bits: Int): Int =
        if (bits == 0) value and 0xFFFF
        else ((value shr bits) or (value shl (16 - bits))) and 0xFFFF
}
