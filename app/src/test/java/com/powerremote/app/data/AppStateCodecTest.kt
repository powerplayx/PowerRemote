package com.powerremote.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStateCodecTest {
    @Test
    fun roundTripKeepsTvsRemotesSignalsAndSecrets() {
        val signal = IrSignal(38_000, listOf(9000, 4500, 560, 1690, 560, 40_000), "NEC")
        val remote = IrRemote(
            id = "remote-1",
            name = "Living Room AC",
            brand = "Learned",
            category = DeviceCategory.AC,
            buttons = listOf(
                IrButton(id = "button-1", label = "Power", kind = ButtonKind.POWER, signal = signal),
                IrButton(
                    id = "button-2",
                    label = "Cool",
                    kind = ButtonKind.AC_COOL_HI,
                    signal = IrSignal(40_000, listOf(2400, 600, 600, 25_000), "RAW"),
                ),
            ),
            custom = true,
            createdAt = 123_456L,
        )
        val state = AppState(
            tvs = listOf(
                TvDevice(id = "tv-1", name = "Bedroom TV", host = "192.168.1.42", vendor = "Google", model = "Chromecast", createdAt = 1L),
            ),
            remotes = listOf(remote),
            identity = ClientIdentity(certPem = "-----BEGIN CERTIFICATE-----\nABC\n-----END CERTIFICATE-----", keyPem = "KEY"),
            bridgeUrl = "http://192.168.1.50:8080",
            preferBridge = true,
            theme = AppTheme.DARK,
        )

        val decoded = AppStateCodec.decode(AppStateCodec.encode(state))

        assertEquals(state, decoded)
        assertEquals(2, decoded.remotes.single().buttons.size)
        assertEquals(signal.pattern, decoded.remotes.single().buttons.first().signal.pattern)
        assertEquals(DeviceCategory.AC, decoded.remotes.single().category)
        assertTrue(decoded.preferBridge)
        assertEquals(AppTheme.DARK, decoded.theme)
    }

    @Test
    fun emptyStateRoundTripsToDefaults() {
        assertEquals(AppState(), AppStateCodec.decode(AppStateCodec.encode(AppState())))
    }

    @Test
    fun missingOrCorruptJsonFallsBackToEmptyState() {
        assertEquals(AppState(), AppStateCodec.decode(null))
        assertEquals(AppState(), AppStateCodec.decode(""))
        assertEquals(AppState(), AppStateCodec.decode("{not json"))
    }

    @Test
    fun olderSavedStateWithoutThemeDefaultsToBlue() {
        val legacy = """{"version":1,"bridgeUrl":"","preferBridge":false,"tvs":[],"remotes":[]}"""
        assertEquals(AppTheme.BLUE, AppStateCodec.decode(legacy).theme)
    }
}
