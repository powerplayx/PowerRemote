package com.powerremote.app.tv

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtoTest {
    @Test
    fun encodesAndDecodesNestedMessages() {
        val inner = ProtoWriter().varint(1, 26).varint(2, 3)
        val outer = ProtoWriter().message(10, inner).string(7, "PowerRemote")
        val decoded = Proto.parse(outer.toByteArray())

        val keyInject = decoded.messageValue(10)
        assertNotNull(keyInject)
        assertEquals(26L, keyInject!!.longValue(1))
        assertEquals(3L, keyInject.longValue(2))
        assertEquals("PowerRemote", decoded.stringValue(7))
    }

    @Test
    fun varintHandlesMultiByteValues() {
        val writer = ProtoWriter().varint(1, 300L).varint(2, 16_384L)
        val decoded = Proto.parse(writer.toByteArray())
        assertEquals(300L, decoded.longValue(1))
        assertEquals(16_384L, decoded.longValue(2))
    }

    @Test
    fun framesRoundTripAndEmptyStreamReturnsNull() {
        val message = ProtoWriter().varint(1, 2).toByteArray()
        val frame = frameProto(message)
        val read = Proto.readFrame(ByteArrayInputStream(frame))
        assertArrayEquals(message, read)
        assertNull(Proto.readFrame(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun truncatedFrameIsRejected() {
        assertThrows(IOException::class.java) {
            Proto.readFrame(ByteArrayInputStream(byteArrayOf(0x05, 0x01, 0x02)))
        }
    }

    @Test
    fun malformedMessageThrows() {
        assertThrows(ProtoDecodeException::class.java) {
            Proto.parse(byteArrayOf(0x0A, 0x05, 0x01))
        }
    }

    @Test
    fun missingFieldsReturnNull() {
        val decoded = Proto.parse(ProtoWriter().varint(1, 1).toByteArray())
        assertNull(decoded.stringValue(2))
        assertNull(decoded.messageValue(10))
    }

    @Test
    fun pairingRequestMatchesRemoteProtocolShape() {
        val body = ProtoWriter()
            .varint(1, 2)
            .varint(2, 200)
            .message(10, ProtoWriter().string(1, "atvremote").string(2, "PowerRemote"))
        val decoded = Proto.parse(body.toByteArray())
        assertEquals(2L, decoded.longValue(1))
        assertEquals(200L, decoded.longValue(2))
        val request = decoded.messageValue(10)!!
        assertEquals("atvremote", request.stringValue(1))
        assertEquals("PowerRemote", request.stringValue(2))
        assertTrue(decoded.hasField(10))
    }
}
