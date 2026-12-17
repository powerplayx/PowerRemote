package com.powerremote.app.data

import java.io.ByteArrayInputStream
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IrBackupCodecTest {
    @Test
    fun roundTripPreservesSavedRemotesAndLearnedButtons() {
        val tv = remote(
            id = "tv-custom",
            name = "Living room TV",
            custom = true,
            button("power", "Power"),
            button("favorite", "My favorite", listOf(9000, 4500, 560)),
        )
        val ac = IrRemote(
            id = "ac-jet-flow",
            name = "Mitsubishi Heavy Jet Flow",
            brand = "Mitsubishi",
            category = DeviceCategory.AC,
            buttons = listOf(
                button("cool", "Cool high", listOf(3_140, 1_630, 370, 420, 370, 1_220)),
            ),
            custom = false,
            createdAt = 123L,
        )
        val remotes = listOf(tv, ac)

        val json = IrBackupCodec.encode(remotes, appVersion = "0.80", exportedAt = 456L)
        val decoded = IrBackupCodec.decode(json)

        assertEquals("0.80", decoded.appVersion)
        assertEquals(456L, decoded.exportedAt)
        assertEquals(remotes, decoded.remotes)
        val streamed = ByteArrayInputStream(json.toByteArray(Charsets.UTF_8)).use {
            IrBackupCodec.decode(it)
        }
        assertEquals(remotes, streamed.remotes)
        assertTrue(json.contains("\"kind\":\"${IrBackupCodec.KIND}\""))
    }

    @Test
    fun importMergeKeepsOtherRemotesAndUpdatesMatchingIds() {
        val oldOne = remote("one", "Old one")
        val oldTwo = remote("two", "Keep me")
        val updatedOne = remote("one", "New one")
        val newThree = remote("three", "New three")

        val merged = mergeIrRemotes(
            existing = listOf(oldOne, oldTwo),
            imported = listOf(updatedOne, newThree),
        )

        assertEquals(listOf(updatedOne, oldTwo, newThree), merged.remotes)
        assertEquals(1, merged.added)
        assertEquals(1, merged.updated)
    }

    @Test
    fun invalidBackupFilesAreRejected() {
        val valid = IrBackupCodec.encode(listOf(remote("one", "One")), "0.80", 1L)

        assertThrows(IllegalArgumentException::class.java) {
            IrBackupCodec.decode(JSONObject(valid).put("kind", "something-else").toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            IrBackupCodec.decode(JSONObject(valid).put("version", 2).toString())
        }
        val invalidCarrier = JSONObject(valid).apply {
            getJSONArray("remotes")
                .getJSONObject(0)
                .getJSONArray("buttons")
                .getJSONObject(0)
                .getJSONObject("signal")
                .put("carrierHz", 1_000)
        }.toString()
        assertThrows(IllegalArgumentException::class.java) {
            IrBackupCodec.decode(invalidCarrier)
        }
        val duplicate = JSONObject(valid).apply {
            put("remotes", getJSONArray("remotes").put(getJSONArray("remotes").getJSONObject(0)))
        }.toString()
        assertThrows(IllegalArgumentException::class.java) {
            IrBackupCodec.decode(duplicate)
        }
    }

    @Test
    fun oversizedStreamIsRejectedBeforeParsing() {
        val oversized = ByteArray(IrBackupCodec.MAX_FILE_BYTES + 1)

        val error = assertThrows(IllegalArgumentException::class.java) {
            ByteArrayInputStream(oversized).use { IrBackupCodec.decode(it) }
        }

        assertTrue(error.message.orEmpty().contains("too large"))
    }

    private fun remote(
        id: String,
        name: String,
        custom: Boolean = true,
        vararg buttons: IrButton,
    ) = IrRemote(
        id = id,
        name = name,
        brand = "Test",
        category = DeviceCategory.TV,
        buttons = buttons.toList().ifEmpty { listOf(button("$id-button", "Power")) },
        custom = custom,
        createdAt = 123L,
    )

    private fun button(
        id: String,
        label: String,
        pattern: List<Int> = listOf(9_000, 4_500, 560, 560),
    ) = IrButton(
        id = id,
        label = label,
        kind = ButtonKind.POWER,
        signal = IrSignal(carrierHz = 38_000, pattern = pattern, protocol = "NEC").normalized(),
    )
}
