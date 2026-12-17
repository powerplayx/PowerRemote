package com.powerremote.app.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import com.powerremote.app.data.IrSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class TransmitMode { BUILT_IN, BRIDGE }

sealed interface TransmitOutcome {
    data class Sent(val mode: TransmitMode) : TransmitOutcome
    data class Preview(val reason: String) : TransmitOutcome
    data class Failed(val message: String) : TransmitOutcome
}

/**
 * Picks the best available infrared path:
 *   1. the phone's built-in ConsumerIrManager emitter,
 *   2. a Wi-Fi IR bridge on the local network,
 *   3. preview mode when the phone has no emitter and no bridge is set.
 *
 * Preview mode never pretends a signal was sent; the UI labels it clearly and
 * still shows the generated waveform so the remote remains useful for testing
 * layouts and timings on hardware without an IR blaster.
 */
class IrTransmitter(
    context: Context,
    private val bridgeClient: IrBridgeClient = IrBridgeClient(),
) {
    private val consumerIr = context.applicationContext
        .getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val hasEmitter: Boolean = runCatching { consumerIr?.hasIrEmitter() == true }.getOrDefault(false)

    suspend fun transmit(
        rawSignal: IrSignal,
        bridgeUrl: String,
        preferBridge: Boolean,
    ): TransmitOutcome = withContext(Dispatchers.IO) {
        val signal = rawSignal.normalized()
        if (!signal.isValid) {
            return@withContext TransmitOutcome.Failed("This signal has no usable pulse timings.")
        }
        val bridge = bridgeUrl.trim()
        if (preferBridge && bridge.isNotEmpty()) {
            return@withContext bridgeClient.transmit(bridge, signal).fold(
                onSuccess = { TransmitOutcome.Sent(TransmitMode.BRIDGE) },
                onFailure = { TransmitOutcome.Failed(it.message ?: "The bridge could not send the signal.") },
            )
        }
        if (hasEmitter) {
            val builtInResult = runCatching {
                consumerIr?.transmit(signal.carrierHz, signal.pattern.toIntArray())
                    ?: error("IR emitter is unavailable")
            }
            if (builtInResult.isSuccess) {
                return@withContext TransmitOutcome.Sent(TransmitMode.BUILT_IN)
            }
            if (bridge.isNotEmpty()) {
                return@withContext bridgeClient.transmit(bridge, signal).fold(
                    onSuccess = { TransmitOutcome.Sent(TransmitMode.BRIDGE) },
                    onFailure = {
                        TransmitOutcome.Failed(
                            "The phone emitter failed and the bridge didn't answer: ${it.message}",
                        )
                    },
                )
            }
            return@withContext TransmitOutcome.Failed(
                "The built-in IR emitter rejected this signal. ${builtInResult.exceptionOrNull()?.message.orEmpty()}".trim(),
            )
        }
        if (bridge.isNotEmpty()) {
            return@withContext bridgeClient.transmit(bridge, signal).fold(
                onSuccess = { TransmitOutcome.Sent(TransmitMode.BRIDGE) },
                onFailure = { TransmitOutcome.Failed(it.message ?: "The bridge could not send the signal.") },
            )
        }
        TransmitOutcome.Preview("This phone has no IR blaster. Add a Wi-Fi IR bridge in Settings to send real signals.")
    }
}
