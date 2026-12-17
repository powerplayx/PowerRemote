package com.powerremote.app.ir

import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.guidedTestButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrAcPresetsTest {
    @Test
    fun coolMediumFrameMatchesCapturedMitsubishiHeavy88Example() {
        val signal = IrProtocols.mitsubishiHeavy88(
            powerOn = true,
            mode = IrProtocols.Mhi88Mode.COOL,
            fan = IrProtocols.Mhi88FanSpeed.MEDIUM,
            temperatureC = 24,
            verticalSwing = 5,
        )

        assertEquals(38_000, signal.carrierHz)
        assertEquals("MHI-88", signal.protocol)
        assertTrue(signal.isValid)
        assertEquals(180, signal.pattern.size)
        assertEquals(
            listOf(
                0xAD, 0x51, 0x3C, 0xD9, 0x26,
                0x02, 0xFD, 0x70, 0x8F, 0x79, 0x86,
            ),
            decodeMhi88Bytes(signal.pattern),
        )
    }

    @Test
    fun powerOffAndCoolHighEncodePowerModeFanAndTemperature() {
        val powerOff = IrProtocols.mitsubishiHeavy88(
            powerOn = false,
            mode = IrProtocols.Mhi88Mode.COOL,
            fan = IrProtocols.Mhi88FanSpeed.LOW,
            temperatureC = 24,
            verticalSwing = 5,
        )
        assertEquals(
            listOf(
                0xAD, 0x51, 0x3C, 0xD9, 0x26,
                0x02, 0xFD, 0x50, 0xAF, 0x71, 0x8E,
            ),
            decodeMhi88Bytes(powerOff.pattern),
        )

        val coolHigh = IrProtocols.mitsubishiHeavy88(
            powerOn = true,
            mode = IrProtocols.Mhi88Mode.COOL,
            fan = IrProtocols.Mhi88FanSpeed.HIGH,
            temperatureC = 24,
            verticalSwing = 5,
        )
        assertEquals(
            listOf(
                0xAD, 0x51, 0x3C, 0xD9, 0x26,
                0x02, 0xFD, 0x90, 0x6F, 0x79, 0x86,
            ),
            decodeMhi88Bytes(coolHigh.pattern),
        )
    }

    @Test
    fun jetFlowPresetExposesSixGeneratedAcStates() {
        val preset = IrAcPresets.protocolPresets().single()

        assertEquals("Mitsubishi Heavy Jet Flow", preset.name)
        assertEquals("Mitsubishi", preset.brand)
        assertEquals(DeviceCategory.AC, preset.category)
        assertEquals(
            listOf(
                ButtonKind.AC_OFF,
                ButtonKind.AC_DRY,
                ButtonKind.AC_COOL_HI,
                ButtonKind.AC_COOL_LO,
                ButtonKind.AC_HEAT_HI,
                ButtonKind.AC_HEAT_LO,
            ),
            preset.buttons.map { it.kind },
        )
        assertTrue(preset.buttons.all { it.signal.carrierHz == 38_000 && it.signal.isValid })
        assertEquals(ButtonKind.AC_OFF, preset.guidedTestButton()?.kind)
    }

    private fun decodeMhi88Bytes(pattern: List<Int>): List<Int> {
        assertEquals(3_140, pattern[0])
        assertEquals(1_630, pattern[1])
        var index = 2
        val bytes = ArrayList<Int>(11)
        repeat(11) {
            var value = 0
            for (bit in 0 until 8) {
                assertEquals(370, pattern[index])
                val space = pattern[index + 1]
                assertTrue(space == 420 || space == 1_220)
                if (space == 420) value = value or (1 shl bit)
                index += 2
            }
            bytes.add(value)
        }
        assertEquals(370, pattern[index])
        assertEquals(100_000, pattern[index + 1])
        assertEquals(index + 2, pattern.size)
        return bytes
    }
}
