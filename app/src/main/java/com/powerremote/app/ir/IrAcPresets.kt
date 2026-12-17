package com.powerremote.app.ir

import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.IrPreset
import com.powerremote.app.data.irButton

/**
 * Protocol-generated air-conditioner presets. The captured presets remain in
 * `assets/ir_presets.json`; this file adds remotes whose complete state frames
 * can be generated from a protocol instead of stored as captured timings.
 */
object IrAcPresets {
    fun protocolPresets(): List<IrPreset> = listOf(mitsubishiHeavyJetFlow())

    private fun mitsubishiHeavyJetFlow(): IrPreset {
        val id = "ac_mitsubishi_heavy_jetflow"
        fun button(
            label: String,
            kind: ButtonKind,
            mode: IrProtocols.Mhi88Mode,
            fan: IrProtocols.Mhi88FanSpeed,
        ) = irButton(
            id = "${id}_${kind.name.lowercase()}",
            label = label,
            kind = kind,
            signal = IrProtocols.mitsubishiHeavy88(
                powerOn = kind != ButtonKind.AC_OFF,
                mode = mode,
                fan = fan,
                temperatureC = 24,
                verticalSwing = 5,
            ),
        )

        return IrPreset(
            id = id,
            name = "Mitsubishi Heavy Jet Flow",
            brand = "Mitsubishi",
            category = DeviceCategory.AC,
            subtitle = "MHI 88-bit · 38 kHz",
            buttons = listOf(
                button("Power off", ButtonKind.AC_OFF, IrProtocols.Mhi88Mode.COOL, IrProtocols.Mhi88FanSpeed.LOW),
                button("Dry", ButtonKind.AC_DRY, IrProtocols.Mhi88Mode.DRY, IrProtocols.Mhi88FanSpeed.LOW),
                button("Cool · High", ButtonKind.AC_COOL_HI, IrProtocols.Mhi88Mode.COOL, IrProtocols.Mhi88FanSpeed.HIGH),
                button("Cool · Low", ButtonKind.AC_COOL_LO, IrProtocols.Mhi88Mode.COOL, IrProtocols.Mhi88FanSpeed.LOW),
                button("Heat · High", ButtonKind.AC_HEAT_HI, IrProtocols.Mhi88Mode.HEAT, IrProtocols.Mhi88FanSpeed.HIGH),
                button("Heat · Low", ButtonKind.AC_HEAT_LO, IrProtocols.Mhi88Mode.HEAT, IrProtocols.Mhi88FanSpeed.LOW),
            ),
        )
    }
}
