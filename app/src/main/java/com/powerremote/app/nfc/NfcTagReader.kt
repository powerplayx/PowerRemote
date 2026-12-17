package com.powerremote.app.nfc

import android.nfc.Tag
import android.nfc.tech.Ndef
import java.util.Locale

data class NfcTagSummary(
    val uid: String,
    val technologies: List<String>,
    val records: List<NfcRecordPreview>,
    val hasNdefMessage: Boolean,
)

/** Reads the cached NDEF message (or connects if needed) from a discovered tag. */
object NfcTagReader {
    fun read(tag: Tag): NfcTagSummary {
        val uid = tag.id
            ?.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }
            .orEmpty()
        val technologies = tag.techList
            .map { it.substringAfterLast('.') }
            .filter { it.isNotBlank() }
            .distinct()
        val ndef = Ndef.get(tag)
        val message = ndef?.cachedNdefMessage ?: runCatching {
            ndef?.let { tech ->
                try {
                    tech.connect()
                    tech.ndefMessage
                } finally {
                    runCatching { tech.close() }
                }
            }
        }.getOrNull()
        val records = message?.records
            ?.map { record -> NfcNdefParser.describe(record.tnf.toInt(), record.type, record.payload) }
            .orEmpty()
        return NfcTagSummary(
            uid = uid,
            technologies = technologies,
            records = records,
            hasNdefMessage = message != null,
        )
    }
}
