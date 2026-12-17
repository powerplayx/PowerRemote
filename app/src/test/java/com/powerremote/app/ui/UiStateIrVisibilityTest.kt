package com.powerremote.app.ui

import com.powerremote.app.data.AppState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiStateIrVisibilityTest {
    @Test
    fun irUiIsHiddenWithoutEmitterOrBridge() {
        assertFalse(UiState().irAvailable)
    }

    @Test
    fun builtInEmitterShowsIrUi() {
        assertTrue(UiState(emitterAvailable = true).irAvailable)
    }

    @Test
    fun savedBridgeShowsIrUi() {
        assertTrue(
            UiState(
                app = AppState(bridgeUrl = "http://192.168.1.50:8080"),
            ).irAvailable,
        )
    }

    @Test
    fun blankBridgeDoesNotShowIrUi() {
        assertFalse(
            UiState(
                app = AppState(bridgeUrl = "   "),
            ).irAvailable,
        )
    }

    @Test
    fun nfcHardwareAvailabilityIsExposed() {
        assertFalse(UiState().nfcHardwareAvailable)
        assertTrue(UiState(nfcHardwareAvailable = true).nfcHardwareAvailable)
    }
}
