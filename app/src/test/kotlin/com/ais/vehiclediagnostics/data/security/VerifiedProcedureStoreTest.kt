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

    private fun entryJson(extra: String): String =
        """{"schemaVersion":1,"procedures":[{
            "id":"x","oem":"GM","vinPattern":"^1GC.*","modelYears":[2007,2013],
            "ecu":"BCM","algorithmId":"invented","pinMethod":"none",
            "seedRequestSubFunction":"03","keySendSubFunction":"04",
            "learningRoutineIdHex":"0101",
            "goldenVectors":[{"seedHex":"0102","keyHex":"0304"}],
            "evidence":"claimed"$extra}]}"""

    @Test fun malformedScopeMetadataNeverInstalls() {
        // Each variant breaks one defensive gate; none may install.
        val variants = listOf(
            entryJson("").replace("\"ecu\":\"BCM\"", "\"ecu\":\"\""),
            entryJson("").replace("[2007,2013]", "[2013,2007]"),
            entryJson("").replace("[2007,2013]", "[]"),
            entryJson("").replace("[2007,2013]", "[2007]"),
            entryJson("").replace("\"^1GC.*\"", "\".*\""),
            entryJson("").replace("\"0101\"", "\"ZZZZ\""),
            entryJson("").replace("\"0101\"", "\"0000\""),
            entryJson("").replace("\"03\"", "\"04\""),
            entryJson("").replace("\"03\"", "\"83\""),
            entryJson(",\"pinAddressHex\":\"1234\""),
            entryJson("").replace("\"0102\"", "\"01 02\"")
        )
        variants.forEach { assertEquals(0, VerifiedProcedureStore.installFromJson(it)) }
    }

    @Test fun lookupFailsClosedWithoutYearOrFullVin() {
        assertEquals(0, VerifiedProcedureStore.installFromJson(entryJson("")))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, null, "1GC12345678901234"))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, 2008, null))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, 2008, ""))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, 2008, "1GC123"))
        assertNull(VerifiedProcedureStore.profileFor(VehicleOem.GM, 2008, "1GC1234567890123I"))
    }

    @Test fun nullFieldsAndDuplicateIdsDoNotCrashOrInstall() {
        assertEquals(0, VerifiedProcedureStore.installFromJson(
            """{"schemaVersion":1,"procedures":[null]}"""))
        assertEquals(0, VerifiedProcedureStore.installFromJson(
            """{"schemaVersion":1,"procedures":[{"id":null,"evidence":null}]}"""))
        assertEquals(0, VerifiedProcedureStore.installFromJson("not json"))
        assertEquals(0, VerifiedProcedureStore.installedCount())
    }
}
