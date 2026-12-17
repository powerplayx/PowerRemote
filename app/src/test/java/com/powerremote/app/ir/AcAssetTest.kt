package com.powerremote.app.ir

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class AcAssetTest {
    @Test
    fun bundledAcLibraryIsPresentAndContainsExpectedPresets() {
        val asset = File("src/main/assets/ir_presets.json")
        assertTrue("missing ${asset.absolutePath}", asset.isFile)
        val text = asset.readText(Charsets.UTF_8)
        assertTrue(text.contains("\"ac_hisense_generic\""))
        assertTrue(text.contains("\"ac_daikin_ftxm20m\""))
        assertTrue(text.contains("\"AC_COOL_HI\""))
        assertTrue(text.contains("\"AC_HEAT_HI\""))
        // Fourteen captured full-state presets are bundled in the asset.
        val presetCount = Regex("\"brand\":\"[^\"]+\",\"model\":\"[^\"]+\",\"label\":").findAll(text).count()
        assertTrue("expected at least 12 presets but found $presetCount", presetCount >= 12)
    }
}
