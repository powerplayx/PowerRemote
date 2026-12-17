package com.powerremote.app.data

import android.content.Context
import com.powerremote.app.ir.IrAcPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads the bundled air-conditioner raw-state library plus the small set of
 * protocol-generated AC remotes. Air conditioners send their complete state in
 * every frame, so each button sends a power-off, dry, cool or heat state rather
 * than a short NEC-style key code.
 */
class AcPresetStore(private val context: Context) {
    suspend fun load(): List<IrPreset> = withContext(Dispatchers.IO) {
        val captured = runCatching {
            val raw = context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(raw)
        }.getOrDefault(emptyList())
        captured + IrAcPresets.protocolPresets()
    }

    private fun parse(raw: String): List<IrPreset> {
        val root = JSONObject(raw)
        val presets = root.optJSONArray("presets") ?: return emptyList()
        val result = ArrayList<IrPreset>(presets.length())
        for (index in 0 until presets.length()) {
            val item = presets.optJSONObject(index) ?: continue
            val id = item.optString("id")
            val brand = item.optString("brand")
            val model = item.optString("model")
            val buttonsJson = item.optJSONArray("buttons") ?: continue
            val buttons = ArrayList<IrButton>(buttonsJson.length())
            for (buttonIndex in 0 until buttonsJson.length()) {
                val button = buttonsJson.optJSONObject(buttonIndex) ?: continue
                val kind = ButtonKind.fromName(button.optString("kind"))
                val patternJson = button.optJSONArray("pattern") ?: continue
                val pattern = ArrayList<Int>(patternJson.length())
                for (pulse in 0 until patternJson.length()) {
                    val value = patternJson.optInt(pulse, 0)
                    if (value > 0) pattern.add(value)
                }
                if (pattern.size < 2) continue
                val signal = IrSignal(
                    carrierHz = button.optInt("carrierHz", 38_000),
                    pattern = pattern,
                    protocol = button.optString("protocol", "RAW"),
                ).normalized()
                buttons.add(
                    IrButton(
                        id = "${id}_${kind.name.lowercase()}",
                        label = button.optString("label").ifBlank { kind.name },
                        kind = kind,
                        signal = signal,
                    ),
                )
            }
            if (id.isBlank() || buttons.isEmpty()) continue
            result.add(
                IrPreset(
                    id = id,
                    name = "$brand $model".trim(),
                    brand = brand,
                    category = DeviceCategory.AC,
                    subtitle = "Full-state raw capture · ${buttons.size} presets",
                    buttons = buttons,
                ),
            )
        }
        return result
    }

    private companion object {
        const val ASSET_NAME = "ir_presets.json"
    }
}
