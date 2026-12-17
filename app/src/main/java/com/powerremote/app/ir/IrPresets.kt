package com.powerremote.app.ir

import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.IrButton
import com.powerremote.app.data.IrPreset

/**
 * Built-in television remotes. Codes come from published protocol tables:
 * Samsung32 (address 0x07), LG NEC (address 0x04) and Sony SIRC12
 * (address 0x01). Each button is encoded on demand into a timed pattern.
 */
object IrPresets {
    fun tvPresets(): List<IrPreset> = listOf(samsungTv(), lgTv(), sonyTv())

    private fun preset(
        id: String,
        name: String,
        brand: String,
        subtitle: String,
        build: () -> List<IrButton>,
    ): IrPreset = IrPreset(
        id = id,
        name = name,
        brand = brand,
        category = DeviceCategory.TV,
        subtitle = subtitle,
        buttons = build().map { it.copy(signal = it.signal.normalized()) },
    )

    private fun samsungTv(): IrPreset = preset(
        id = "tv_samsung",
        name = "Samsung TV",
        brand = "Samsung",
        subtitle = "Samsung32 · address 0x07",
    ) {
        val address = 0x07
        fun key(label: String, kind: ButtonKind, command: Int) = IrButton(
            id = "tv_samsung_${kind.name.lowercase()}",
            label = label,
            kind = kind,
            signal = IrProtocols.samsung(address, command),
        )
        listOf(
            key("Power", ButtonKind.POWER, 0x02),
            key("Source", ButtonKind.SOURCE, 0x01),
            key("Mute", ButtonKind.MUTE, 0x0F),
            key("Volume up", ButtonKind.VOL_UP, 0x07),
            key("Volume down", ButtonKind.VOL_DOWN, 0x0B),
            key("Channel up", ButtonKind.CH_UP, 0x12),
            key("Channel down", ButtonKind.CH_DOWN, 0x10),
            key("Up", ButtonKind.DPAD_UP, 0x60),
            key("Down", ButtonKind.DPAD_DOWN, 0x61),
            key("Left", ButtonKind.DPAD_LEFT, 0x65),
            key("Right", ButtonKind.DPAD_RIGHT, 0x62),
            key("OK", ButtonKind.OK, 0x68),
            key("Back", ButtonKind.BACK, 0x58),
            key("Home", ButtonKind.HOME, 0x79),
            key("Menu", ButtonKind.MENU, 0x1A),
            key("Play", ButtonKind.PLAY, 0x47),
            key("Pause", ButtonKind.PAUSE, 0x4A),
            key("Stop", ButtonKind.STOP, 0x46),
            key("Previous", ButtonKind.PREV, 0x45),
            key("Next", ButtonKind.NEXT, 0x48),
            key("Guide", ButtonKind.GUIDE, 0x4F),
            key("Info", ButtonKind.INFO, 0x1F),
            key("Exit", ButtonKind.EXIT, 0x2D),
        )
    }

    private fun lgTv(): IrPreset = preset(
        id = "tv_lg",
        name = "LG TV",
        brand = "LG",
        subtitle = "NEC · address 0x04",
    ) {
        val address = 0x04
        fun key(label: String, kind: ButtonKind, command: Int) = IrButton(
            id = "tv_lg_${kind.name.lowercase()}",
            label = label,
            kind = kind,
            signal = IrProtocols.nec(address, command),
        )
        listOf(
            key("Power", ButtonKind.POWER, 0x08),
            key("Source", ButtonKind.SOURCE, 0x0B),
            key("Mute", ButtonKind.MUTE, 0x09),
            key("Volume up", ButtonKind.VOL_UP, 0x02),
            key("Volume down", ButtonKind.VOL_DOWN, 0x03),
            key("Channel up", ButtonKind.CH_UP, 0x00),
            key("Channel down", ButtonKind.CH_DOWN, 0x01),
            key("Up", ButtonKind.DPAD_UP, 0x40),
            key("Down", ButtonKind.DPAD_DOWN, 0x41),
            key("Left", ButtonKind.DPAD_LEFT, 0x07),
            key("Right", ButtonKind.DPAD_RIGHT, 0x06),
            key("OK", ButtonKind.OK, 0x44),
            key("Back", ButtonKind.BACK, 0x28),
            key("Home", ButtonKind.HOME, 0x7C),
            key("Menu", ButtonKind.MENU, 0x43),
            key("Play", ButtonKind.PLAY, 0xB0),
            key("Pause", ButtonKind.PAUSE, 0xBA),
            key("Stop", ButtonKind.STOP, 0xB1),
            key("Rewind", ButtonKind.REWIND, 0x8F),
            key("Fast forward", ButtonKind.FAST_FORWARD, 0x8E),
            key("Info", ButtonKind.INFO, 0xAA),
            key("Guide", ButtonKind.GUIDE, 0xAB),
            key("Exit", ButtonKind.EXIT, 0x5B),
        )
    }

    private fun sonyTv(): IrPreset = preset(
        id = "tv_sony",
        name = "Sony TV",
        brand = "Sony",
        subtitle = "SIRC12 · address 0x01",
    ) {
        val address = 0x01
        fun key(label: String, kind: ButtonKind, command: Int) = IrButton(
            id = "tv_sony_${kind.name.lowercase()}",
            label = label,
            kind = kind,
            signal = IrProtocols.sirc12(address, command),
        )
        listOf(
            key("Power", ButtonKind.POWER, 0x15),
            key("Source", ButtonKind.SOURCE, 0x25),
            key("Mute", ButtonKind.MUTE, 0x14),
            key("Volume up", ButtonKind.VOL_UP, 0x12),
            key("Volume down", ButtonKind.VOL_DOWN, 0x13),
            key("Channel up", ButtonKind.CH_UP, 0x10),
            key("Channel down", ButtonKind.CH_DOWN, 0x11),
            key("Up", ButtonKind.DPAD_UP, 0x74),
            key("Down", ButtonKind.DPAD_DOWN, 0x75),
            key("Left", ButtonKind.DPAD_LEFT, 0x34),
            key("Right", ButtonKind.DPAD_RIGHT, 0x33),
            key("OK", ButtonKind.OK, 0x65),
            key("Home", ButtonKind.HOME, 0x60),
        )
    }
}
