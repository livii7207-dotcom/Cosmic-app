package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandPackTest {

    @Test
    fun lfsrTransformProducesExpectedChain() {
        val t = LfsrTransform(
            poly = 0xA001UL,
            addConstant = 0UL,
            xorOut = 0x55AAUL,
            rounds = 5,
            widthBytes = 2,
        )
        assertEquals("2D3B", t.apply("1234".hexToByteArray()).toHexString())
        assertEquals("725D", t.apply("BEEF".hexToByteArray()).toHexString())
        assertEquals("93AB", t.apply("0001".hexToByteArray()).toHexString())
        assertEquals("17FD", t.apply("CAFE".hexToByteArray()).toHexString())
    }

    @Test
    fun crackLfsrRecoversTransformFamily() {
        val truth = LfsrTransform(
            poly = 0xA001UL,
            addConstant = 0x5237UL,
            xorOut = 0x1111UL,
            rounds = 4,
            widthBytes = 2,
        )
        val pairs = listOf("1234", "ABCD", "0001", "BEEF").map {
            SeedKeyPair(it, truth.apply(it.hexToByteArray()).toHexString(), "test")
        }
        val found = SeedKeyCracker.crackLfsr(pairs)
        assertNotNull(found)
        val probe = "FACE"
        assertEquals(
            truth.apply(probe.hexToByteArray()).toHexString(),
            found!!.apply(probe.hexToByteArray()).toHexString(),
        )
    }

    @Test
    fun builtInsSelfCheckAndCoverage() {
        assertTrue(BuiltInKnowns.selfCheck())
        val profiles = BuiltInKnowns.buildProfiles(nowEpochMs = 0L)
        assertTrue(profiles.any { it.oem == "OPEL" && it.transform != null })
        assertTrue(profiles.any { it.oem == "GM" && it.transform != null })
        assertTrue(profiles.any { it.rawKeyHex != null })
    }

    @Test
    fun brandCatalogHasExpectedCoverageAndAliases() {
        assertEquals(28, BrandCatalog.entries.size)
        assertEquals("GM", BrandCatalog.byOem("CHEVY")!!.oem)
        assertEquals("PEUGEOT", BrandCatalog.byOem("CITROEN")!!.oem)
        assertEquals("NISSAN", BrandCatalog.byOem("INFINITI")!!.oem)
        assertEquals(4, BrandCatalog.capturedCorpus.size)
    }

    @Test
    fun capturedCorpusCrackResultIsDeterministic() {
        val one = SeedKeyCracker.crack(BrandCatalog.capturedCorpus)
        val two = SeedKeyCracker.crack(BrandCatalog.capturedCorpus)
        assertEquals(one, two)
    }
}

