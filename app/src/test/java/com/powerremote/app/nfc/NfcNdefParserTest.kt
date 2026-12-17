package com.powerremote.app.nfc

import org.junit.Assert.assertEquals
import org.junit.Test

class NfcNdefParserTest {
    private val tnfWellKnown = 0x01
    private val tnfMimeMedia = 0x02
    private val tnfAbsoluteUri = 0x03

    @Test
    fun decodesUtf8TextRecord() {
        val payload = byteArrayOf(0x82.toByte()) + "enHello".toByteArray()
        assertEquals("Hello", NfcNdefParser.decodeText(payload))
        val preview = NfcNdefParser.describe(tnfWellKnown, "T".toByteArray(), payload)
        assertEquals("Text", preview.title)
        assertEquals("Hello", preview.value)
    }

    @Test
    fun decodesUriRecordWithPrefix() {
        val payload = byteArrayOf(0x01) + "example.com/path".toByteArray()
        assertEquals("http://www.example.com/path", NfcNdefParser.decodeUri(payload))
        val preview = NfcNdefParser.describe(tnfWellKnown, "U".toByteArray(), payload)
        assertEquals("Link", preview.title)
        assertEquals("http://www.example.com/path", preview.value)
    }

    @Test
    fun decodesMimeRecordAsText() {
        val preview = NfcNdefParser.describe(
            tnfMimeMedia,
            "text/plain".toByteArray(),
            "hello NFC".toByteArray(),
        )
        assertEquals("MIME: text/plain", preview.title)
        assertEquals("hello NFC", preview.value)
    }

    @Test
    fun displaysAbsoluteUriFromTypeField() {
        val preview = NfcNdefParser.describe(
            tnfAbsoluteUri,
            "https://example.com".toByteArray(),
            ByteArray(0),
        )
        assertEquals("URI", preview.title)
        assertEquals("https://example.com", preview.value)
    }

    @Test
    fun showsHexForBinaryPayload() {
        val preview = NfcNdefParser.describe(
            tnfMimeMedia,
            "application/octet-stream".toByteArray(),
            byteArrayOf(0xFF.toByte(), 0x00, 0xFE.toByte()),
        )
        assertEquals("3 bytes · FF 00 FE", preview.value)
    }

    @Test
    fun handlesEmptyTnfRecord() {
        val preview = NfcNdefParser.describe(0, ByteArray(0), ByteArray(0))
        assertEquals("Empty", preview.title)
        assertEquals("No data", preview.value)
    }

    @Test
    fun handlesMalformedTextPayload() {
        val payload = byteArrayOf(0x85.toByte())
        assertEquals(null, NfcNdefParser.decodeText(payload))
    }
}
