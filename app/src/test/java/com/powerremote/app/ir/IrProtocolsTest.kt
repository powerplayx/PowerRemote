package com.powerremote.app.ir

import com.powerremote.app.data.IrSignal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IrProtocolsTest {
    @Test
    fun necPowerFrameHasStandardTimingAndPayload() {
        val signal = IrProtocols.nec(address = 0x04, command = 0x08)
        assertEquals(38_000, signal.carrierHz)
        assertEquals("NEC", signal.protocol)
        assertEquals(68, signal.pattern.size)
        assertEquals(9_000, signal.pattern.first())
        assertEquals(40_000, signal.pattern.last())

        val bytes = decodePulseDistance(signal.pattern, 9_000, 4_500, 560, 560, 1_690, 32)
        assertEquals(listOf(0x04, 0xFB, 0x08, 0xF7), bytes)
    }

    @Test
    fun necExtendedAddressUsesBothAddressBytes() {
        val signal = IrProtocols.nec(address = 0x04, command = 0x08, extendedAddress = 0x12)
        val bytes = decodePulseDistance(signal.pattern, 9_000, 4_500, 560, 560, 1_690, 32)
        assertEquals(listOf(0x04, 0x12, 0x08, 0xF7), bytes)
    }

    @Test
    fun samsungPowerFrameMatchesE0E040BFOnTheWire() {
        val signal = IrProtocols.samsung(address = 0x07, command = 0x02)
        assertEquals("SAMSUNG32", signal.protocol)
        assertEquals(4_500, signal.pattern[0])
        assertEquals(4_500, signal.pattern[1])
        val bytes = decodePulseDistance(signal.pattern, 4_500, 4_500, 560, 560, 1_690, 32)
        assertEquals(listOf(0x07, 0x07, 0x02, 0xFD), bytes)
        val wireHex = bytes.joinToString("") { bitReverse(it).toString(16).padStart(2, '0') }.uppercase()
        assertEquals("E0E040BF", wireHex)
    }

    @Test
    fun samsungVolumeUpMatchesKnownCode() {
        val signal = IrProtocols.samsung(address = 0x07, command = 0x07)
        val bytes = decodePulseDistance(signal.pattern, 4_500, 4_500, 560, 560, 1_690, 32)
        val wireHex = bytes.joinToString("") { bitReverse(it).toString(16).padStart(2, '0') }.uppercase()
        assertEquals("E0E0E01F", wireHex)
    }

    @Test
    fun sirc12RepeatsThreeFramesAndDecodesLsbFirst() {
        val signal = IrProtocols.sirc12(address = 0x01, command = 0x15)
        assertEquals(40_000, signal.carrierHz)
        assertEquals("SIRC12", signal.protocol)
        assertEquals(26 * 3, signal.pattern.size)

        var index = 0
        repeat(3) {
            assertEquals(2_400, signal.pattern[index])
            assertEquals(600, signal.pattern[index + 1])
            index += 2
            var value = 0
            for (bit in 0 until 12) {
                val mark = signal.pattern[index]
                assertTrue(mark == 600 || mark == 1_200)
                assertEquals(600, signal.pattern[index + 1].coerceAtMost(600))
                if (mark == 1_200) value = value or (1 shl bit)
                index += 2
            }
            assertEquals(0x15, value and 0x7F)
            assertEquals(0x01, (value shr 7) and 0x1F)
        }
        assertTrue(signal.pattern.last() > 25_000)
    }

    @Test
    fun normalizationMakesOddPatternsSendable() {
        val odd = IrSignal(38_000, listOf(9000, 4500, 560))
        val normalized = odd.normalized()
        assertEquals(4, normalized.pattern.size)
        assertEquals(30_000, normalized.pattern.last())
        assertTrue(normalized.isValid)

        val badCarrier = IrSignal(1_000, listOf(900, 900)).normalized()
        assertEquals(38_000, badCarrier.carrierHz)
        assertFalse(IrSignal(38_000, listOf(0, 0)).normalized().isValid)
    }

    @Test
    fun rawParserAcceptsPlainTimingsAndAddsTrailingGap() {
        val signal = RawIrParser.parse("9000, 4500 560 560 560")
        assertEquals(38_000, signal.carrierHz)
        assertEquals(listOf(9000, 4500, 560, 560, 560, 30_000), signal.pattern)
    }

    @Test
    fun rawParserAcceptsFlipperBlockAndFrequency() {
        val block = """
            # a captured power button
            frequency: 40000
            duty_cycle: 0.33
            data: 2400 600 1200 600 600 25000
        """.trimIndent()
        val signal = RawIrParser.parse(block)
        assertEquals(40_000, signal.carrierHz)
        assertEquals(listOf(2400, 600, 1200, 600, 600, 25_000), signal.pattern)
    }

    @Test
    fun rawParserRejectsInvalidInput() {
        assertThrows(IrInputException::class.java) { RawIrParser.parse("  ") }
        assertThrows(IrInputException::class.java) { RawIrParser.parse("9000") }
        assertThrows(IrInputException::class.java) { RawIrParser.parse("frequency: 1000\ndata: 900 450") }
        assertThrows(IrInputException::class.java) { RawIrParser.parse("9000 5") }
    }

    @Test
    fun tvPresetsCoverCoreButtonsAndProtocols() {
        val presets = IrPresets.tvPresets()
        assertEquals(listOf("Samsung TV", "LG TV", "Sony TV"), presets.map { it.name })
        val samsung = presets.first()
        assertTrue(samsung.buttons.any { it.label == "Power" && it.signal.protocol == "SAMSUNG32" })
        assertTrue(samsung.buttons.any { it.label == "Volume up" && it.signal.isValid })
        val lg = presets[1]
        assertTrue(lg.buttons.any { it.label == "Up" && it.signal.protocol == "NEC" })
        val sony = presets[2]
        assertTrue(sony.buttons.any { it.label == "Home" && it.signal.protocol == "SIRC12" })
        assertTrue(presets.all { preset -> preset.buttons.all { it.signal.isValid } })
    }

    private fun decodePulseDistance(
        pattern: List<Int>,
        headerMark: Int,
        headerSpace: Int,
        bitMark: Int,
        zeroSpace: Int,
        oneSpace: Int,
        bitCount: Int,
    ): List<Int> {
        assertEquals(headerMark, pattern[0])
        assertEquals(headerSpace, pattern[1])
        var index = 2
        val bytes = ArrayList<Int>()
        repeat(bitCount / 8) {
            var value = 0
            for (bit in 0 until 8) {
                assertEquals(bitMark, pattern[index])
                val space = pattern[index + 1]
                assertTrue(space == zeroSpace || space == oneSpace)
                if (space == oneSpace) value = value or (1 shl bit)
                index += 2
            }
            bytes.add(value)
        }
        assertEquals(bitMark, pattern[index])
        assertTrue(pattern[index + 1] >= 40_000)
        assertEquals(index + 2, pattern.size)
        return bytes
    }

    private fun bitReverse(value: Int): Int {
        var result = 0
        for (bit in 0 until 8) {
            if ((value shr bit) and 1 == 1) result = result or (1 shl (7 - bit))
        }
        return result
    }
}
