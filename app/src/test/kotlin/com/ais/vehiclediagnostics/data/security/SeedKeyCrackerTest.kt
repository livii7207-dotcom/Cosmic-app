package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertNull
import org.junit.Test

class SeedKeyCrackerTest {

    @Test
    fun crackDisabledReturnsNullForXorTransform() {
        val truth = SeedKeyTransform(
            perm = Perm.IDENTITY,
            invert = false,
            rotBits = 5,
            op = Op.XOR,
            constant = 0x5A3C7E11UL,
            widthBytes = 4,
        )
        val pairs = listOf("11223344", "01020304", "ABCD1234", "DEADBEEF").map { seed ->
            SeedKeyPair(seedHex = seed, keyHex = truth.apply(seed.hexToByteArray()).toHexString())
        }

        // Brute-force seed/key search is disabled; only documented transforms may run.
        assertNull(SeedKeyCracker.crack(pairs))
    }

    @Test
    fun crackDisabledReturnsNullForAddTransformWithReversePerm() {
        val truth = SeedKeyTransform(
            perm = Perm.REVERSE,
            invert = false,
            rotBits = 9,
            op = Op.ADD,
            constant = 0x1122UL,
            widthBytes = 2,
        )
        val pairs = listOf("1001", "8080", "AA55", "F00D").map { seed ->
            SeedKeyPair(seedHex = seed, keyHex = truth.apply(seed.hexToByteArray()).toHexString())
        }

        // Brute-force seed/key search is disabled; only documented transforms may run.
        assertNull(SeedKeyCracker.crack(pairs))
    }

    @Test
    fun crackReturnsNullForInconsistentPairs() {
        val pairs = listOf(
            SeedKeyPair("01020304", "AABBCCDD"),
            SeedKeyPair("11121314", "00010203"),
            SeedKeyPair("21222324", "FFEEDDCC"),
        )
        assertNull(SeedKeyCracker.crack(pairs))
    }

    @Test
    fun crackRequiresAtLeastTwoPairs() {
        assertNull(SeedKeyCracker.crack(emptyList()))
        assertNull(SeedKeyCracker.crack(listOf(SeedKeyPair("0102", "0304"))))
    }
}

