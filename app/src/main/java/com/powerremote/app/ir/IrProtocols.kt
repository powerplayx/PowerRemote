package com.powerremote.app.ir

import com.powerremote.app.data.IrSignal

/**
 * Generates complete, repeat-aware mark/space patterns for the IR protocols
 * used by the built-in TV library. Every pattern starts with a mark, ends with
 * a space and is therefore valid both for ConsumerIrManager and the Wi-Fi
 * bridge. Durations are in microseconds.
 */
object IrProtocols {
    const val NEC_CARRIER = 38_000
    const val SAMSUNG_CARRIER = 38_000
    const val SIRC_CARRIER = 40_000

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
