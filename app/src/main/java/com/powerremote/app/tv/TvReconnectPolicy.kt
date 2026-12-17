package com.powerremote.app.tv

/**
 * Backoff for automatic TV-session retries while the app is in the foreground.
 * Attempts wait 2, 4, 8, 16 and then 30 seconds.
 */
object TvReconnectPolicy {
    private const val INITIAL_DELAY_MS = 2_000L
    private const val MAX_DELAY_MS = 30_000L
    private const val MAX_SHIFT = 4

    fun delayMs(attempt: Int): Long {
        val shift = attempt.coerceIn(0, MAX_SHIFT)
        return (INITIAL_DELAY_MS shl shift).coerceAtMost(MAX_DELAY_MS)
    }
}
