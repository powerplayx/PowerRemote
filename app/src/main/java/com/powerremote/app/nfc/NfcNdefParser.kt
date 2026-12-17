package com.powerremote.app.nfc

import java.util.Locale

data class NfcRecordPreview(
    val title: String,
    val value: String,
)

/**
 * Pure NDEF record formatting for the NFC reader. Kept free of Android imports
 * so the record handling can be unit-tested on the JVM.
 */
object NfcNdefParser {
    private const val TNF_EMPTY = 0
    private const val TNF_WELL_KNOWN = 1
    private const val TNF_MIME_MEDIA = 2
    private const val TNF_ABSOLUTE_URI = 3
    private const val TNF_EXTERNAL_TYPE = 4
    private const val MAX_PREVIEW_CHARS = 600

    private val uriPrefixes = arrayOf(
        "",
        "http://www.",
        "https://www.",
        "http://",
        "https://",
        "tel:",
        "mailto:",
        "ftp://anonymous:anonymous@",
        "ftp://ftp.",
        "ftps://",
        "sftp://",
        "smb://",
        "nfs://",
        "ftp://",
        "dav://",
        "news:",
        "telnet://",
        "imap:",
        "rtsp://",
        "urn:",
        "pop:",
        "sip:",
        "sips:",
        "tftp:",
        "btspp://",
        "btl2cap://",
        "btgoep://",
        "tcpobex://",
        "irdaobex://",
        "file://",
        "urn:epc:id:",
        "urn:epc:tag:",
        "urn:epc:pat:",
        "urn:epc:raw:",
        "urn:epc:",
        "urn:nfc:",
    )

    fun describe(tnf: Int, type: ByteArray, payload: ByteArray): NfcRecordPreview {
        if (tnf == TNF_EMPTY) return NfcRecordPreview("Empty", "No data")
        if (tnf == TNF_ABSOLUTE_URI) {
            val uri = type.toString(Charsets.UTF_8).trim()
            return NfcRecordPreview("URI", uri.ifEmpty { "(empty)" })
        }
        if (tnf == TNF_WELL_KNOWN) {
            return when (type.toString(Charsets.US_ASCII)) {
                "T" -> NfcRecordPreview("Text", decodeText(payload) ?: "(unreadable text record)")
                "U" -> NfcRecordPreview("Link", decodeUri(payload) ?: "(unreadable URI record)")
                "Sp" -> NfcRecordPreview("Smart poster", "NDEF smart poster (${payload.size} bytes)")
                else -> NfcRecordPreview(
                    title = "Well-known: ${typeLabel(type)}",
                    value = previewPayload(payload),
                )
            }
        }
        if (tnf == TNF_MIME_MEDIA) {
            val mime = type.toString(Charsets.UTF_8).ifBlank { "application/octet-stream" }
            return NfcRecordPreview("MIME: $mime", previewPayload(payload))
        }
        if (tnf == TNF_EXTERNAL_TYPE) {
            return NfcRecordPreview(
                title = "External: ${typeLabel(type)}",
                value = previewPayload(payload),
            )
        }
        return NfcRecordPreview("Tag data", previewPayload(payload))
    }

    fun decodeText(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val status = payload[0].toInt() and 0xFF
        val languageLength = status and 0x3F
        val offset = 1 + languageLength
        if (offset > payload.size) return null
        val charset = if ((status and 0x80) != 0) Charsets.UTF_8 else Charsets.UTF_16
        return runCatching {
            String(payload, offset, payload.size - offset, charset)
        }.getOrNull()
    }

    fun decodeUri(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = uriPrefixes.getOrElse(prefixCode) { "" }
        val suffix = String(payload, 1, payload.size - 1, Charsets.UTF_8)
        return prefix + suffix
    }

    private fun previewPayload(payload: ByteArray): String {
        if (payload.isEmpty()) return "(empty)"
        val text = payload.toString(Charsets.UTF_8)
        val readable = text.count { character ->
            character == '\n' || character == '\r' || character == '\t' ||
                (!character.isISOControl() && character != '\uFFFD')
        }
        if (text.isNotEmpty() && readable.toDouble() / text.length >= 0.9) {
            return truncate(text.trim())
        }
        val shown = payload.take(28).joinToString(" ") {
            String.format(Locale.US, "%02X", it.toInt() and 0xFF)
        }
        val suffix = if (payload.size > 28) " …" else ""
        return "${payload.size} bytes · $shown$suffix"
    }

    private fun typeLabel(type: ByteArray): String {
        if (type.isEmpty()) return "(none)"
        val text = type.toString(Charsets.UTF_8).trim()
        return if (text.isNotEmpty() && text.all { it.isLetterOrDigit() || it in "._:-/" }) {
            text
        } else {
            type.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }
        }
    }

    private fun truncate(value: String): String =
        if (value.length <= MAX_PREVIEW_CHARS) value else value.take(MAX_PREVIEW_CHARS - 1) + "…"
}
