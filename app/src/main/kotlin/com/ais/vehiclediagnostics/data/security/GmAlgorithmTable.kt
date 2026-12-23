
package com.ais.vehiclediagnostics.data.security

/**
 * Read-only parser for a legacy GM algorithm table.
 *
 * Expected format:
 * 256 records
 * 13 bytes per record
 * 3328 bytes total
 *
 * This class validates and exposes raw records for inspection.
 * It does not select algorithms or calculate security keys.
 */
object GmAlgorithmTable {

    const val RECORD_COUNT = 256
    const val RECORD_SIZE_BYTES = 13
    const val EXPECTED_FILE_SIZE_BYTES =
        RECORD_COUNT * RECORD_SIZE_BYTES

    data class Record(
        val index: Int,
        val bytes: ByteArray
    ) {
        init {
            require(index in 0 until RECORD_COUNT)
            require(bytes.size == RECORD_SIZE_BYTES)
        }

        fun toHex(): String =
            bytes.joinToString(" ") {
                "%02X".format(it.toInt() and 0xFF)
            }

        /**
         * Returns the 12 bytes following the leading byte,
         * grouped into four 3-byte blocks.
         */
        fun operationBytes(): List<ByteArray> =
            (1 until RECORD_SIZE_BYTES step 3).map { start ->
                bytes.copyOfRange(start, start + 3)
            }
    }

    sealed class ParseResult {
        data class Success(
            val records: List<Record>
        ) : ParseResult()

        data class InvalidSize(
            val actualBytes: Int,
            val expectedBytes: Int
        ) : ParseResult()
    }

    /**
     * Parses a complete 3328-byte table.
     */
    fun parse(data: ByteArray): ParseResult {
        if (data.size != EXPECTED_FILE_SIZE_BYTES) {
            return ParseResult.InvalidSize(
                actualBytes = data.size,
                expectedBytes = EXPECTED_FILE_SIZE_BYTES
            )
        }

        val records = (0 until RECORD_COUNT).map { index ->
            val start = index * RECORD_SIZE_BYTES
            val end = start + RECORD_SIZE_BYTES

            Record(
                index = index,
                bytes = data.copyOfRange(start, end)
            )
        }

        return ParseResult.Success(records)
    }

    /**
     * Safely retrieves a record by its table index.
     */
    fun recordAt(
        records: List<Record>,
        index: Int
    ): Record? {
        if (index !in 0 until RECORD_COUNT) return null

        return records.getOrNull(index)
            ?.takeIf { it.index == index }
    }

    /**
     * Parses one manually supplied 13-byte hexadecimal record.
     */
    fun parseRecordHex(
        hex: String,
        index: Int
    ): Record? {
        if (index !in 0 until RECORD_COUNT) return null

        val normalized = hex.filterNot { it.isWhitespace() }

        if (normalized.length != RECORD_SIZE_BYTES * 2) {
            return null
        }

        if (!normalized.all {
            it.digitToIntOrNull(16) != null
        }) {
            return null
        }

        val bytes = normalized
            .chunked(2)
            .map { it.toInt(16).toByte() }
            .toByteArray()

        return Record(index, bytes)
    }
}
