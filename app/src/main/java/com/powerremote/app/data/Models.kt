package com.powerremote.app.data

enum class DeviceCategory(val label: String, val shortLabel: String) {
    TV("Television", "TV"),
    AC("Air conditioner", "AC"),
    AUDIO("Audio", "Audio"),
    PROJECTOR("Projector", "Projector"),
    FAN("Fan", "Fan"),
    CUSTOM("Other", "Other"),
}

enum class AppTheme(val label: String, val description: String) {
    BLUE("Blue", "Deep navy with electric-blue accents"),
    DARK("Dark", "Graphite black with cool-blue accents"),
}

enum class ButtonKind {
    POWER,
    MUTE,
    VOL_UP,
    VOL_DOWN,
    CH_UP,
    CH_DOWN,
    DPAD_UP,
    DPAD_DOWN,
    DPAD_LEFT,
    DPAD_RIGHT,
    OK,
    BACK,
    HOME,
    MENU,
    SOURCE,
    GUIDE,
    INFO,
    EXIT,
    PLAY,
    PAUSE,
    PLAY_PAUSE,
    REWIND,
    FAST_FORWARD,
    STOP,
    PREV,
    NEXT,
    AC_OFF,
    AC_DRY,
    AC_COOL_HI,
    AC_COOL_LO,
    AC_HEAT_HI,
    AC_HEAT_LO,
    LEARNED;

    companion object {
        fun fromName(value: String?): ButtonKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LEARNED
    }
}

/**
 * A carrier frequency plus an alternating on/off microsecond pattern.
 * Patterns always start with a mark and are normalised to an even length so
 * they end with a space on every Android IR blaster.
 */
data class IrSignal(
    val carrierHz: Int = 38_000,
    val pattern: List<Int> = emptyList(),
    val protocol: String = "RAW",
) {
    fun normalized(): IrSignal {
        val cleaned = pattern.filter { it > 0 }.map { it.coerceAtMost(1_000_000) }
        if (cleaned.isEmpty()) return this
        val even = if (cleaned.size % 2 == 0) cleaned else cleaned + DEFAULT_TRAILING_GAP_US
        return copy(
            carrierHz = if (carrierHz in 15_000..60_000) carrierHz else 38_000,
            pattern = even,
            protocol = protocol.ifBlank { "RAW" }.uppercase(),
        )
    }

    val durationMs: Int
        get() = (pattern.sumOf { it.toLong() } / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    val isValid: Boolean
        get() = pattern.size >= 2 && pattern.size % 2 == 0 && pattern.all { it > 0 } &&
            carrierHz in 15_000..60_000

    companion object {
        const val DEFAULT_TRAILING_GAP_US = 30_000
    }
}

data class IrButton(
    val id: String,
    val label: String,
    val kind: ButtonKind,
    val signal: IrSignal,
)

data class IrRemote(
    val id: String,
    val name: String,
    val brand: String,
    val category: DeviceCategory,
    val buttons: List<IrButton>,
    val custom: Boolean,
    val createdAt: Long,
)

data class IrPreset(
    val id: String,
    val name: String,
    val brand: String,
    val category: DeviceCategory,
    val subtitle: String,
    val buttons: List<IrButton>,
)

data class ClientIdentity(
    val certPem: String,
    val keyPem: String,
)

data class TvDevice(
    val id: String,
    val name: String,
    val host: String,
    val vendor: String = "",
    val model: String = "",
    val btId: String = "",
    val createdAt: Long = 0L,
)

data class AppState(
    val tvs: List<TvDevice> = emptyList(),
    val remotes: List<IrRemote> = emptyList(),
    val identity: ClientIdentity? = null,
    val bridgeUrl: String = "",
    val preferBridge: Boolean = false,
    val theme: AppTheme = AppTheme.BLUE,
) {
    val learnedButtonCount: Int
        get() = remotes.filter { it.custom }.sumOf { remote -> remote.buttons.size }

    val customRemoteCount: Int
        get() = remotes.count { it.custom }
}

data class DiscoveredTv(
    val name: String,
    val host: String,
    val btId: String = "",
)

/** Small helper for constructing the preset buttons shared by the library and saved remotes. */
fun irButton(
    id: String,
    label: String,
    kind: ButtonKind,
    signal: IrSignal,
): IrButton = IrButton(id = id, label = label, kind = kind, signal = signal.normalized())
