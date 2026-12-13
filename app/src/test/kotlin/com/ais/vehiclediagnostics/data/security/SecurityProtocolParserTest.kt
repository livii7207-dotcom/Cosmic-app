package com.ais.vehiclediagnostics.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Parsers merged from the brought-in corrected SecurityProtocol. */
class SecurityProtocolParserTest {

    private val protocol = SecurityProtocol(object : OBDConnection {
        override suspend fun sendCommand(command: String): String = ""
    })

    @Test fun pinAtPayloadStartParses() {
        assertEquals(0x1234, protocol.parsePinFromReadMemoryResponse("63 00 00 12 34"))
    }

    @Test fun pinWithElmNoiseAndCanHeaderParses() {
        assertEquals(
            0x1234,
            protocol.parsePinFromReadMemoryResponse("SEARCHING...\r7E8 06 63 00 00 12 34\r>")
        )
    }

    @Test fun buried63IsNotAPin() {
        // 0x63 inside data / a negative response must not yield a PIN.
        assertNull(protocol.parsePinFromReadMemoryResponse("7F 23 31"))
        assertNull(protocol.parsePinFromReadMemoryResponse("62 63 12 34"))
        assertNull(protocol.parsePinFromReadMemoryResponse("NO DATA"))
        assertNull(protocol.parsePinFromReadMemoryResponse("63"))
    }

    @Test fun requestHeaderConversion() {
        assertEquals("18DAF100", protocol.requestHeaderForResponseId("0x18DA00F1"))
        assertEquals("18DAF1EC", protocol.requestHeaderForResponseId("0x18DAECF1"))
        // Already in request form: unchanged.
        assertEquals("18DAF110", protocol.requestHeaderForResponseId("0x18DAF110"))
    }
}
