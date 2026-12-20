package com.ais.vehiclediagnostics.data.obd.usbcan

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SlcanTxEncoderTest {

    private fun ascii(bytes: ByteArray): String = String(bytes, Charsets.US_ASCII)

    @Test fun standardFrameEncodes() {
        val frame = CanFrame(0x7DF, false, byteArrayOf(0x02, 0x01, 0x0C))
        assertEquals("t7DF302010C\r", ascii(SlcanTxEncoder.encode(frame)))
    }

    @Test fun extendedFrameEncodes() {
        val frame = CanFrame(0x18DAF110, true, byteArrayOf(0x02, 0x10, 0x03))
        assertEquals("T18DAF1103021003\r", ascii(SlcanTxEncoder.encode(frame)))
    }

    @Test fun emptyFrameEncodes() {
        assertEquals("t1230\r", ascii(SlcanTxEncoder.encode(CanFrame(0x123, false, ByteArray(0)))))
    }

    @Test fun roundTripsThroughDecoder() {
        val frames = listOf(
            CanFrame(0x000, false, ByteArray(0)),
            CanFrame(0x7FF, false, byteArrayOf(0xFF.toByte())),
            CanFrame(0x1FFF_FFFF, true, ByteArray(8) { it.toByte() })
        )
        val decoder = SlcanRxDecoder()
        for (frame in frames) {
            val parsed = decoder.feed(SlcanTxEncoder.encode(frame))
            assertEquals(1, parsed.size)
            assertEquals(frame.id, parsed[0].id)
            assertEquals(frame.extended, parsed[0].extended)
            assertArrayEquals(frame.data, parsed[0].data)
        }
    }

    @Test fun invalidFramesRejected() {
        val bad = listOf(
            CanFrame(0x800, false, ByteArray(0)),
            CanFrame(-1, false, ByteArray(0)),
            CanFrame(0x2000_0000, true, ByteArray(0)),
            CanFrame(0x123, false, ByteArray(9))
        )
        for (frame in bad) {
            try {
                SlcanTxEncoder.encode(frame)
                fail("expected rejection for id=${frame.id} len=${frame.data.size}")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test fun adapterCommands() {
        assertEquals("S6\r", ascii(SlcanTxEncoder.setBitrate(SlcanTxEncoder.Bitrate.BPS_500K)))
        assertEquals("S8\r", ascii(SlcanTxEncoder.setBitrate(SlcanTxEncoder.Bitrate.BPS_1M)))
        assertEquals("O\r", ascii(SlcanTxEncoder.openChannel()))
        assertEquals("L\r", ascii(SlcanTxEncoder.openListenOnly()))
        assertEquals("C\r", ascii(SlcanTxEncoder.closeChannel()))
    }

    private class FakeTransport(vararg replies: String) : SlcanTransport {
        val written = mutableListOf<String>()
        private val queue = ArrayDeque(replies.toList())
        override fun write(bytes: ByteArray) {
            written.add(String(bytes, Charsets.US_ASCII))
        }
        override fun read(timeoutMs: Long): ByteArray =
            if (queue.isEmpty()) ByteArray(0)
            else queue.removeFirst().toByteArray(Charsets.US_ASCII)
    }

    @Test fun requestReturnsMatchingResponseAndLogs() {
        val transport = FakeTransport("t1232AABB\r", "t7E83410C1A\r")
        val logs = mutableListOf<String>()
        val transceiver = SlcanTransceiver(transport) { logs.add(it) }
        var clock = 0L
        val response = transceiver.request(
            CanFrame(0x7DF, false, byteArrayOf(0x02, 0x01, 0x0C)),
            responseId = 0x7E8,
            timeoutMs = 1_000,
            nowMs = { clock += 10; clock }
        )
        assertEquals(0x7E8, response?.id)
        assertEquals(listOf("t7DF302010C\r"), transport.written)
        assertTrue(logs.any { it.startsWith("TX") })
        assertTrue(logs.any { it.startsWith("RX") && it.contains("0x7E8") })
    }

    @Test fun requestTimesOut() {
        val transport = FakeTransport()
        val transceiver = SlcanTransceiver(transport)
        var clock = 0L
        val response = transceiver.request(
            CanFrame(0x7DF, false, byteArrayOf(0x02, 0x01, 0x0C)),
            responseId = 0x7E8,
            timeoutMs = 100,
            nowMs = { clock += 60; clock }
        )
        assertNull(response)
    }

    @Test fun openSendsBitrateThenOpen() {
        val transport = FakeTransport()
        SlcanTransceiver(transport).open(SlcanTxEncoder.Bitrate.BPS_500K)
        assertEquals(listOf("S6\r", "O\r"), transport.written)
    }
}
