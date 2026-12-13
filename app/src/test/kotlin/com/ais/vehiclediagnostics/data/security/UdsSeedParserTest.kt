package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UdsSeedParserTest {

    private fun seedOf(response: String): ByteArray {
        val result = UdsSeedParser.parse(response)
        assertTrue("expected Seed, got $result", result is UdsSeedParser.Result.Seed)
        return (result as UdsSeedParser.Result.Seed).bytes
    }

    @Test fun barePositiveResponseIsolatesSeedOnly() {
        assertArrayEquals(byteArrayOf(0x12, 0x34), seedOf("67 01 12 34"))
    }

    @Test fun canHeaderAndLengthByteAreStripped() {
        assertArrayEquals(
            byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte()),
            seedOf("7E8 06 67 01 AA BB CC DD")
        )
    }

    @Test fun spacelessBlobWithGluedHeader() {
        assertArrayEquals(byteArrayOf(0x12, 0x34), seedOf("7E80467011234"))
    }

    @Test fun echoAndNoiseLinesIgnored() {
        assertArrayEquals(byteArrayOf(0x12, 0x34), seedOf("27 01\rSEARCHING...\r67 01 12 34\r>"))
    }

    @Test fun negativeResponseReported() {
        val result = UdsSeedParser.parse("7F 27 35")
        assertEquals(UdsSeedParser.Result.NegativeResponse(0x35), result)
    }

    @Test fun responsePendingFlagged() {
        val result = UdsSeedParser.parse("7F 27 78")
        assertTrue(result is UdsSeedParser.Result.NegativeResponse && result.responsePending)
    }

    @Test fun wrongSubfunctionRejected() {
        assertTrue(UdsSeedParser.parse("67 03 12 34") is UdsSeedParser.Result.Malformed)
    }

    @Test fun lengthMismatchRejected() {
        assertTrue(UdsSeedParser.parse("7E8 05 67 01 12 34") is UdsSeedParser.Result.Malformed)
    }

    @Test fun headerBytesNeverBecomeSeed() {
        // Old parser returned [67 01 12 34]; payload must be [12 34].
        assertEquals(2, seedOf("67 01 12 34").size)
    }

    @Test fun emptyAndNoDataRejected() {
        assertTrue(UdsSeedParser.parse("") is UdsSeedParser.Result.Malformed)
        assertTrue(UdsSeedParser.parse("NO DATA") is UdsSeedParser.Result.Malformed)
        assertTrue(UdsSeedParser.parse("67 01") is UdsSeedParser.Result.Malformed)
    }

    @Test fun allZeroSeedMeansAlreadyUnlocked() {
        assertEquals(UdsSeedParser.Result.AlreadyUnlocked, UdsSeedParser.parse("67 01 00 00"))
    }

    @Test fun conflictingEcuSeedsRejected() {
        val response = "7E8 04 67 01 12 34\r7E9 04 67 01 56 78"
        assertTrue(UdsSeedParser.parse(response) is UdsSeedParser.Result.Malformed)
    }

    @Test fun unrelatedFrameRejected() {
        assertTrue(UdsSeedParser.parse("41 0C 1A F8") is UdsSeedParser.Result.Malformed)
    }
}
