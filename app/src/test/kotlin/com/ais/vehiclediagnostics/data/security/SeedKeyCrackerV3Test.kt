package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedKeyCrackerV3Test {

    private class MemRegistry : SeedKeyRegistry {
        private val store = mutableListOf<SeedKeyProfile>()

        override fun save(profile: SeedKeyProfile) {
            store.removeAll {
                it.oem == profile.oem &&
                    it.module == profile.module &&
                    it.secLevelHex == profile.secLevelHex
            }
            store.add(profile)
        }

        override fun find(oem: String, module: String, secLevelHex: String): SeedKeyProfile? =
            store.firstOrNull {
                it.oem == oem.uppercase() &&
                    it.module == module.uppercase() &&
                    it.secLevelHex == secLevelHex.uppercase()
            }

        override fun all(): List<SeedKeyProfile> = store.toList()
    }

    private fun pairFor(transform: SeedKeyTransform, seed: String) =
        SeedKeyPair(seed, transform.apply(seed.hexToByteArray()).toHexString(), "test")

    @Test
    fun crackerRecoversDocumentedOpelHsfi() {
        val pairs = listOf(
            SeedKeyPair("4F3C", "2DDA"),
            SeedKeyPair("1234", "6AE2"),
            SeedKeyPair("0000", "7D16"),
        )
        val found = SeedKeyCracker.crack(pairs)
        assertNotNull(found)
        assertArrayEquals("2DDA".hexToByteArray(), found!!.apply("4F3C".hexToByteArray()))
    }

    @Test
    fun crackerRecoversDocumentedTech2Algo3() {
        val pairs = listOf(
            SeedKeyPair("32E0", "7204"),
            SeedKeyPair("0102", "5035"),
            SeedKeyPair("FFFF", "5237"),
        )
        val found = SeedKeyCracker.crack(pairs)
        assertNotNull(found)
        assertArrayEquals("7204".hexToByteArray(), found!!.apply("32E0".hexToByteArray()))
    }

    @Test
    fun crackerRecoversSwapFamily() {
        val truth = SeedKeyTransform(Perm.SWAP, false, 0, Op.XOR, 0xA5A5UL, 4)
        val pairs = listOf("01020304", "08010101", "DEADBEEF").map { pairFor(truth, it) }
        val found = SeedKeyCracker.crack(pairs)
        assertNotNull(found)
        assertArrayEquals(
            truth.apply("9E3779B9".hexToByteArray()),
            found!!.apply("9E3779B9".hexToByteArray())
        )
    }

    @Test
    fun oracleFindsOpelMathAndSavesProfile() = kotlinx.coroutines.runBlocking {
        val reg = MemRegistry()
        val seed = "4F3C"
        val correctKey = "2DDA"
        val send: suspend (String) -> String = { cmd ->
            when {
                cmd.startsWith("27 03") -> "67 03 $seed"
                cmd == "27 04 $correctKey" -> "67 04"
                cmd.startsWith("27 04") -> "7F 27 35"
                else -> ""
            }
        }
        val tool = SeedKeyLearningTool(send, reg, failDelayMs = 0)
        val outcome = tool.discoverOnCar("OPEL", "7E0", 3)
        assertTrue(outcome is CrackOutcome.Found)
        assertEquals(
            correctKey,
            reg.find("OPEL", "7E0", "03")!!.transform!!.apply(seed.hexToByteArray()).toHexString()
        )
    }

    @Test
    fun oracleTreatsAllZeroSeedAsAlreadyUnlocked() = kotlinx.coroutines.runBlocking {
        val reg = MemRegistry()
        val send: suspend (String) -> String = { cmd ->
            if (cmd.startsWith("27 03")) "67 03 0000" else if (cmd.startsWith("27 04")) "67 04" else ""
        }
        val tool = SeedKeyLearningTool(send, reg, failDelayMs = 0)
        val outcome = tool.discoverOnCar("GM", "24B", 3)
        assertTrue(outcome is CrackOutcome.AlreadyUnlocked)
        assertNull(reg.find("GM", "24B", "03"))
    }

    @Test
    fun oracleReportsNotFoundOnStubbornCar() = kotlinx.coroutines.runBlocking {
        val reg = MemRegistry()
        val send: suspend (String) -> String = { cmd ->
            when {
                cmd.startsWith("27 03") -> "67 03 BEEF"
                cmd.startsWith("27 04") -> "7F 27 35"
                else -> ""
            }
        }
        val tool = SeedKeyLearningTool(send, reg, failDelayMs = 0, startSession = null, endSession = null)
        val outcome = tool.discoverOnCar("FORD", "7E0", 3, maxAttempts = 30)
        assertTrue(outcome is CrackOutcome.NotFound)
    }

    @Test
    fun oracleUsesSavedProfileBeforeOnCarLearning() = kotlinx.coroutines.runBlocking {
        val reg = MemRegistry()
        val transform = SeedKeyTransform(Perm.IDENTITY, false, 0, Op.XOR, 0x1234UL, 2)
        reg.save(
            SeedKeyProfile(
                oem = "GM",
                module = "24B",
                secLevelHex = "03",
                transform = transform,
                rawKeyHex = null,
                validatedPairCount = 3,
                capturedAtEpochMs = 0L,
                source = "cracker",
            )
        )
        val oracle = SeedKeyOracle(reg)
        val seed = "A1B2"
        val key = oracle.keyFor(
            oem = "GM",
            module = "24B",
            secLevel = 3,
            seedHex = seed,
            send = { throw IllegalStateException("on-car learning should not run when profile exists") },
        )
        assertEquals(transform.apply(seed.hexToByteArray()).toHexString(), key)
    }
}

