package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedProcedureStoreTest {

    @Test fun emptyStoreValidatesNothing() {
        assertEquals(0, VerifiedProcedureStore.installFromJson(
            """{"schemaVersion":1,"procedures":[]}"""))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, 2008, "1GC123"))
    }

    @Test fun entryWithoutRegisteredAlgorithmNeverValidates() {
        // Even with evidence + golden vectors, an unregistered
        // algorithmId (registry is empty) must not validate.
        val json = """{"schemaVersion":1,"procedures":[{
            "id":"x","oem":"GM","vinPattern":"^1GC","modelYears":[2007,2013],
            "ecu":"BCM","algorithmId":"invented","pinMethod":"none",
            "learningRoutineIdHex":"0101",
            "goldenVectors":[{"seedHex":"0102","keyHex":"0304"}],
            "evidence":"claimed"}]}"""
        assertEquals(0, VerifiedProcedureStore.installFromJson(json))
        assertFalse(ValidatedKeyProfiles.isValidated(VehicleOem.GM, 2008))
    }

    @Test fun wrongSchemaIgnored() {
        assertEquals(0, VerifiedProcedureStore.installFromJson(
            """{"schemaVersion":99,"procedures":[]}"""))
    }

    @Test fun metadataRequiresExplicitVehicleAndServiceScope() {
        val valid = VerifiedProcedureEntry(
            id = "test",
            oem = "GM",
            vinPattern = "^1GC.*$",
            modelYears = listOf(2003, 2014),
            ecu = "BCM",
            algorithmId = "not-registered",
            seedRequestSubFunction = "03",
            keySendSubFunction = "04",
            learningRoutineIdHex = "0101",
            evidence = "test evidence"
        )

        assertTrue(VerifiedProcedureStore.hasValidMetadata(valid))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(modelYears = emptyList())))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(modelYears = listOf(0, 2014))))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(modelYears = listOf(2014, 2003))))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(ecu = "")))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(seedRequestSubFunction = "103")))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(learningRoutineIdHex = "10000")))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(vinPattern = "")))
        assertTrue(VerifiedProcedureStore.hasValidMetadata(valid.copy(
            pinMethod = "readMemoryByAddress",
            pinAddressHex = "00000001"
        )))
        assertFalse(VerifiedProcedureStore.hasValidMetadata(valid.copy(
            pinMethod = "readMemoryByAddress",
            pinAddressHex = "FFFFFFFF"
        )))
    }

    @Test fun vinPatternMustMatchTheWholeVin() {
        assertTrue(VerifiedProcedureStore.matchesVinPattern("^1GC.*$", "1GC12345678901234"))
        assertFalse(VerifiedProcedureStore.matchesVinPattern("^1GC.*$", "prefix1GC123456789"))
    }
}
