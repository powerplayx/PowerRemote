package com.powerremote.app.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class TvReconnectPolicyTest {
    @Test
    fun retriesBackOffFromTwoSeconds() {
        assertEquals(2_000L, TvReconnectPolicy.delayMs(0))
        assertEquals(4_000L, TvReconnectPolicy.delayMs(1))
        assertEquals(8_000L, TvReconnectPolicy.delayMs(2))
        assertEquals(16_000L, TvReconnectPolicy.delayMs(3))
    }

    @Test
    fun retriesCapAtThirtySeconds() {
        assertEquals(30_000L, TvReconnectPolicy.delayMs(4))
        assertEquals(30_000L, TvReconnectPolicy.delayMs(20))
    }
}
