package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
}
