package com.powerremote.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrGuidedTest {
    private fun button(label: String, kind: ButtonKind) = IrButton(
        id = kind.name,
        label = label,
        kind = kind,
        signal = IrSignal(carrierHz = 38_000, pattern = listOf(9000, 4500, 560, 1690)),
    )

    private fun preset(category: DeviceCategory, vararg buttons: IrButton) = IrPreset(
        id = "preset",
        name = "Test remote",
        brand = "Test",
        category = category,
        subtitle = "test",
        buttons = buttons.toList(),
    )

    @Test
    fun tvPresetTestsWithPower() {
        val power = button("Power", ButtonKind.POWER)
        val mute = button("Mute", ButtonKind.MUTE)
        val testButton = preset(DeviceCategory.TV, mute, power).guidedTestButton()
        assertEquals(ButtonKind.POWER, testButton?.kind)
    }

    @Test
    fun acPresetTestsWithAcPowerOff() {
        val power = button("Power", ButtonKind.POWER)
        val off = button("Power off", ButtonKind.AC_OFF)
        val testButton = preset(DeviceCategory.AC, power, off).guidedTestButton()
        assertEquals(ButtonKind.AC_OFF, testButton?.kind)
    }

    @Test
    fun fallsBackToFirstButtonWhenPreferredKindIsMissing() {
        val mute = button("Mute", ButtonKind.MUTE)
        val testButton = preset(DeviceCategory.AUDIO, mute).guidedTestButton()
        assertEquals(ButtonKind.MUTE, testButton?.kind)
    }

    @Test
    fun emptyPresetHasNoTestButton() {
        assertNull(preset(DeviceCategory.TV).guidedTestButton())
    }

    @Test
    fun guidedSourceKeyIsStableAndPresetSpecific() {
        assertEquals("guided:preset", guidedIrSourceKey("preset"))
    }
}
