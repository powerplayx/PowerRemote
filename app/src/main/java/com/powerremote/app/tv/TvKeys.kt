package com.powerremote.app.tv

/** Android key codes used by the remote service, with friendly labels for quick actions. */
object TvKeys {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val MENU = 82
    const val SEARCH = 84
    const val MEDIA_PLAY_PAUSE = 85
    const val MEDIA_STOP = 86
    const val MEDIA_NEXT = 87
    const val MEDIA_PREVIOUS = 88
    const val MEDIA_REWIND = 89
    const val MEDIA_FAST_FORWARD = 90
    const val MUTE = 91
    const val CHANNEL_UP = 166
    const val CHANNEL_DOWN = 167
    const val SETTINGS = 176
    const val TV_INPUT = 178
    const val APP_SWITCH = 187

    const val DIRECTION_SHORT = 3
    const val DIRECTION_START_LONG = 1
    const val DIRECTION_END_LONG = 2
}

data class TvAppShortcut(
    val name: String,
    val link: String,
    val monogram: String,
    val accent: Long,
)

/** App links handled by common Android TV / Google TV apps. */
val TvAppShortcuts: List<TvAppShortcut> = listOf(
    TvAppShortcut("YouTube", "https://www.youtube.com", "YT", 0xFFFF4D4D),
    TvAppShortcut("Netflix", "https://www.netflix.com", "N", 0xFFE50914),
    TvAppShortcut("Prime Video", "https://www.primevideo.com", "PV", 0xFF00A8E1),
    TvAppShortcut("Disney+", "https://www.disneyplus.com", "D+", 0xFF3B82F6),
    TvAppShortcut("Spotify", "https://open.spotify.com", "S", 0xFF1DB954),
    TvAppShortcut("Plex", "https://watch.plex.tv", "P", 0xFFE5A00D),
)
