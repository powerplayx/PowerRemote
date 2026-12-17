package com.powerremote.app.data

/**
 * The button a guided test should send: Power for TVs, Power off for air
 * conditioners, and the first available button as a fallback.
 */
fun IrPreset.guidedTestButton(): IrButton? {
    val preferred = when (category) {
        DeviceCategory.TV -> ButtonKind.POWER
        DeviceCategory.AC -> ButtonKind.AC_OFF
        else -> ButtonKind.POWER
    }
    return buttons.firstOrNull { it.kind == preferred } ?: buttons.firstOrNull()
}

/** Source key shared by the guided wizard and the transmission state. */
fun guidedIrSourceKey(presetId: String): String = "guided:$presetId"
