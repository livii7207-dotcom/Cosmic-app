package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GmSeedKey16Test {

    // Worked example from the published format description: entry
    // index 0x24, seed 0x1234, key 0x5E2C. The four operations are
    // complement, rotate right 3, swap-and-add, add.
    @Test fun publishedWorkedExample() {
        val ops = GmSeedKey16.parseEntry("4A 2A 5B 5A 6B 0C 03 7E 90 8B 14 14 24")
        assertEquals(4, ops?.size)
        assertEquals(0x5E2C, GmSeedKey16.calculate(0x1234, ops!!))
    }

    @Test fun bareTwelveByteEntryParsesTheSame() {
        val ops = GmSeedKey16.parseEntry("2A5B5A6B0C037E908B141424")
        assertEquals(0x5E2C, GmSeedKey16.calculate(0x1234, ops!!))
    }

    @Test fun byteArrayFormMatches() {
        val key = GmSeedKey16.calculateKey(
            byteArrayOf(0x12, 0x34),
            "4A2A5B5A6B0C037E908B141424",
        )
        assertArrayEquals(byteArrayOf(0x5E, 0x2C), key)
    }

    @Test fun complementUsesOperandOrder() {
        // HH < LL: two's complement. HH >= LL: one's complement.
        val twos = listOf(GmSeedKey16.Operation(0x2A, 0x01, 0x02))
        val ones = listOf(GmSeedKey16.Operation(0x2A, 0x02, 0x01))
        assertEquals(0xEDCC, GmSeedKey16.calculate(0x1234, twos))
        assertEquals(0xEDCB, GmSeedKey16.calculate(0x1234, ones))
    }

    @Test fun extendedOpcodes() {
        fun one(opcode: Int, hh: Int, ll: Int) =
            GmSeedKey16.calculate(0x1234, listOf(GmSeedKey16.Operation(opcode, hh, ll)))
        assertEquals(0x3412, one(0x05, 0, 0))          // swap bytes
        assertEquals(0x1234 and 0x3412, one(0x37, 0x12, 0x34)) // AND LLHH
        assertEquals(0x1234 or 0x3412, one(0x52, 0x12, 0x34))  // OR LLHH
        assertEquals((0x1234 + 0x3412) and 0xFFFF, one(0x75, 0x12, 0x34))
        assertEquals((0x1234 - 0x3412) and 0xFFFF, one(0xF8, 0x12, 0x34))
        assertEquals((0x1234 - 0x1234) and 0xFFFF, one(0x98, 0x12, 0x34))
    }

    @Test fun rotateByZeroAndSixteenAreNoOps() {
        val rol0 = listOf(GmSeedKey16.Operation(0x4C, 0, 0))
        val ror16 = listOf(GmSeedKey16.Operation(0x6B, 0, 16))
        assertEquals(0x1234, GmSeedKey16.calculate(0x1234, rol0))
        assertEquals(0x1234, GmSeedKey16.calculate(0x1234, ror16))
    }

    @Test fun unknownOpcodeIsNoOperation() {
        val ops = listOf(GmSeedKey16.Operation(0x42, 0xFF, 0xFF))
        assertEquals(0x1234, GmSeedKey16.calculate(0x1234, ops))
    }

    @Test fun badInputReturnsNullNotAGuess() {
        assertNull(GmSeedKey16.parseEntry(""))
        assertNull(GmSeedKey16.parseEntry("2A5B"))
        assertNull(GmSeedKey16.parseEntry("ZZZZZZZZZZZZZZZZZZZZZZZZ"))
        assertNull(GmSeedKey16.calculateKey(byteArrayOf(0x12), "2A5B5A6B0C037E908B141424"))
        assertNull(GmSeedKey16.calculateKey(byteArrayOf(0x12, 0x34, 0x56), "2A5B5A6B0C037E908B141424"))
    }
}
