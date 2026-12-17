package com.powerremote.app.ir

import com.powerremote.app.data.IrSignal

/**
 * Generates complete, repeat-aware mark/space patterns for the IR protocols
 * used by the built-in TV library and the Mitsubishi Heavy air-conditioner
 * preset. Every pattern starts with a mark, ends with a space and is therefore
 * valid both for ConsumerIrManager and the Wi-Fi bridge. Durations are in
 * microseconds.
 */
object IrProtocols {
    const val NEC_CARRIER = 38_000
    const val SAMSUNG_CARRIER = 38_000
    const val SIRC_CARRIER = 40_000
    const val MITSUBISHI_HEAVY_88_CARRIER = 38_000

    fun nec(
        address: Int,
        command: Int,
        repeats: Int = 1,
        extendedAddress: Int? = null,
    ): IrSignal {
        val repeatCount = repeats.coerceIn(1, 5)
        val addressLow = address and 0xFF
        val addressHigh = (extendedAddress ?: addressLow.inv()) and 0xFF
        val commandByte = command and 0xFF
        val bytes = intArrayOf(addressLow, addressHigh, commandByte, commandByte.inv() and 0xFF)
        val pattern = ArrayList<Int>(68 * repeatCount)
        repeat(repeatCount) {
            pattern += 9_000
            pattern += 4_500
            for (byte in bytes) {
                for (bit in 0 until 8) {
                    pattern += 560
                    pattern += if ((byte shr bit) and 1 == 1) 1_690 else 560
                }
            }
            pattern += 560
            pattern += 40_000
        }
        return IrSignal(carrierHz = NEC_CARRIER, pattern = pattern, protocol = "NEC")
    }

    /** Samsung32: address appears twice, then the command and its complement. */
    fun samsung(address: Int, command: Int, repeats: Int = 1): IrSignal {
        val repeatCount = repeats.coerceIn(1, 5)
        val addressByte = address and 0xFF
        val commandByte = command and 0xFF
        val bytes = intArrayOf(addressByte, addressByte, commandByte, commandByte.inv() and 0xFF)
        val pattern = ArrayList<Int>(68 * repeatCount)
        repeat(repeatCount) {
            pattern += 4_500
            pattern += 4_500
            for (byte in bytes) {
                for (bit in 0 until 8) {
                    pattern += 560
                    pattern += if ((byte shr bit) and 1 == 1) 1_690 else 560
                }
            }
            pattern += 560
            pattern += 40_000
        }
        return IrSignal(carrierHz = SAMSUNG_CARRIER, pattern = pattern, protocol = "SAMSUNG32")
    }

    /** Sony SIRC 12-bit: 7 command bits followed by 5 address bits, LSB first. */
    fun sirc12(address: Int, command: Int, repeats: Int = 3): IrSignal {
        val repeatCount = repeats.coerceIn(1, 5)
        val commandBits = (command and 0x7F)
        val addressBits = (address and 0x1F)
        val bits = ArrayList<Int>(12)
        for (bit in 0 until 7) bits += (commandBits shr bit) and 1
        for (bit in 0 until 5) bits += (addressBits shr bit) and 1
        val pattern = ArrayList<Int>(28 * repeatCount)
        for (frame in 0 until repeatCount) {
            pattern += 2_400
            pattern += 600
            for (bit in bits) {
                pattern += if (bit == 1) 1_200 else 600
                pattern += 600
            }
            // Stretch the last space into the inter-frame gap without adding a second space.
            pattern[pattern.lastIndex] += if (frame == repeatCount - 1) 25_000 else 15_000
        }
        return IrSignal(carrierHz = SIRC_CARRIER, pattern = pattern, protocol = "SIRC12")
    }

    /**
     * Mitsubishi Heavy 88-bit protocol (MHI-88) as implemented by
     * IRremoteESP8266 for the RKX502A001C/RKX502A007 remote family and
     * SRKxxZJ-S / DXK-series air conditioners. The frame is 11 bytes, LSB
     * first, with a 38 kHz carrier and the signature bytes AD 51 3C D9 26.
     * Bytes 5, 7 and 9 hold the settings; bytes 6, 8 and 10 are their bitwise
     * complements.
     *
     * Byte 5: bit 1 = vertical swing low bit, bits 2-3 and 6-7 = horizontal
     * swing, bit 5 = clean.
     * Byte 7: bits 3-4 = vertical swing high bits, bits 5-7 = fan speed.
     * Byte 9: bits 0-2 = mode, bit 3 = power, bits 4-7 = temperature - 17.
     */
    enum class Mhi88Mode(val bits: Int) {
        AUTO(0),
        COOL(1),
        DRY(2),
        FAN(3),
        HEAT(4),
    }

    enum class Mhi88FanSpeed(val bits: Int) {
        LOW(2),
        MEDIUM(3),
        HIGH(4),
    }

    fun mitsubishiHeavy88(
        powerOn: Boolean,
        mode: Mhi88Mode,
        fan: Mhi88FanSpeed,
        temperatureC: Int = 24,
        verticalSwing: Int = 0,
    ): IrSignal {
        val temperature = temperatureC.coerceIn(17, 31) - 17
        val swing = verticalSwing.coerceIn(0, 7)
        val bytes = intArrayOf(
            0xAD, 0x51, 0x3C, 0xD9, 0x26,
            (swing and 0x01) shl 1,
            0,
            ((swing shr 1) and 0x03) shl 3 or (fan.bits shl 5),
            0,
            mode.bits or (if (powerOn) 0x08 else 0x00) or (temperature shl 4),
            0,
        )
        bytes[6] = bytes[5].inv() and 0xFF
        bytes[8] = bytes[7].inv() and 0xFF
        bytes[10] = bytes[9].inv() and 0xFF

        val pattern = ArrayList<Int>(180)
        pattern += 3_140
        pattern += 1_630
        for (byte in bytes) {
            for (bit in 0 until 8) {
                pattern += 370
                pattern += if ((byte shr bit) and 1 == 1) 420 else 1_220
            }
        }
        pattern += 370
        pattern += 100_000
        return IrSignal(
            carrierHz = MITSUBISHI_HEAVY_88_CARRIER,
            pattern = pattern,
            protocol = "MHI-88",
        ).normalized()
    }
}

class IrInputException(message: String) : IllegalArgumentException(message)

/**
 * Accepts plain alternating microsecond timings, or a Flipper-style raw block
 * (`frequency: 38000`, `data: 9000 4500 ...`). Flipper raw captures end on a
 * mark; a trailing space is appended during normalisation.
 */
object RawIrParser {
    private val frequencyRegex = Regex(
        "(?i)(?:frequency|freq|carrier(?:_?hz)?|hz)\\s*[:=]?\\s*(\\d{4,6})",
    )
    private val dataRegex = Regex("(?is)\\bdata\\s*[:=]\\s*([0-9\\s,;]+)")
    private val numberRegex = Regex("\\d+")

    fun parse(text: String): IrSignal {
        val raw = text.trim()
        if (raw.isBlank()) throw IrInputException("Enter pulse timings or paste a raw IR block.")
        var working = raw.lineSequence()
            .filterNot { it.trimStart().startsWith("#") }
            .joinToString("\n")
            .trim()

        var frequency = 38_000
        frequencyRegex.find(working)?.let { match ->
            val parsedFrequency = match.groupValues[1].toIntOrNull()
                ?: throw IrInputException("The carrier frequency is not a number.")
            frequency = parsedFrequency
            working = working.removeRange(match.range)
        }
        if (frequency !in 15_000..60_000) {
            throw IrInputException("Carrier frequency must be between 15,000 and 60,000 Hz.")
        }

        val dataMatch = dataRegex.find(working)
        val numberSource = dataMatch?.groupValues?.get(1) ?: working
        if (numberSource.isBlank()) {
            throw IrInputException("No pulse timings were found in that signal.")
        }
        val timings = numberRegex.findAll(numberSource)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
        if (timings.size < 2) {
            throw IrInputException("A signal needs at least one mark and one space.")
        }
        if (timings.size > 4_096) {
            throw IrInputException("That signal is too long (limit: 4,096 timings).")
        }
        if (timings.any { it !in 20..1_000_000 }) {
            throw IrInputException("Each timing must be between 20 and 1,000,000 microseconds.")
        }
        return IrSignal(carrierHz = frequency, pattern = timings, protocol = "RAW").normalized()
    }
}
