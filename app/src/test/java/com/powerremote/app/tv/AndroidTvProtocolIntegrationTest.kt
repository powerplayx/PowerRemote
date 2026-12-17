package com.powerremote.app.tv

import com.powerremote.app.data.ClientIdentity
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * End-to-end checks of the Android TV Remote v2 implementation against a
 * loopback mock TV: real TLS with client certificates, framed protobuf
 * pairing, code validation, key queueing, pings, app links, text and volume.
 */
class AndroidTvProtocolIntegrationTest {
    @Test
    fun pairingRejectsWrongCodeThenCompletesWithCodeFromTv() = runBlocking {
        val server = MockTvServer()
        val pairingSocket = server.bindPairing()
        val code = CompletableFuture<String>()
        val failure = CompletableFuture<Throwable>()
        val serverThread = server.servePairing(pairingSocket, code, failure)
        try {
            val phone = TvIdentity.generate(commonName = "PowerRemote Test Phone")
            val session = TvPairingSession("127.0.0.1", phone, "PowerRemote Test")
            val serverCert = withTimeout(12_000) { session.start() }
            assertTrue(serverCert.contains("BEGIN CERTIFICATE"))

            val tvCode = withTimeout(12_000) { code.get(12, TimeUnit.SECONDS) }
            assertTrue("TV code was '$tvCode'", tvCode.matches(Regex("[0-9A-F]{6}")))

            val wrong = if (tvCode == "000000") "111111" else "000000"
            try {
                session.submitCode(wrong)
                fail("a wrong pairing code must be rejected before anything is sent")
            } catch (expected: InvalidPairingCodeException) {
                // expected; the pairing socket stays open for another attempt
            }

            session.submitCode(tvCode)
            serverThread.join(8_000)
            assertTrue("pairing server thread did not finish", !serverThread.isAlive)
            if (failure.isDone) throw failure.get()
        } finally {
            pairingSocket.close()
            server.close()
        }
    }

    @Test
    fun remoteSessionQueuesKeysAndExchangesCommands() = runBlocking {
        val server = MockTvServer()
        val remoteSocket = server.bindRemote()
        val record = MockTvServer.RemoteRecord()
        val allowStart = CountDownLatch(1)
        val done = CompletableFuture<Throwable?>()
        val serverThread = server.serveRemote(remoteSocket, allowStart, record, done)
        val phone: ClientIdentity = TvIdentity.generate(commonName = "PowerRemote Test Phone")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = AndroidTvClient("127.0.0.1", phone, scope)
        try {
            client.connect()
            withTimeout(5_000) {
                client.snapshot.first { it.status == TvConnectionStatus.CONNECTING }
            }
            // Pressed while the session is still negotiating; must be queued.
            client.sendKey(TvKeys.HOME)
            allowStart.countDown()

            val connected = withTimeout(10_000) {
                client.snapshot.first { it.status == TvConnectionStatus.CONNECTED }
            }
            assertEquals("MockTV", connected.model)
            assertEquals("Research", connected.vendor)
            assertEquals(true, connected.isOn)
            assertEquals(null, connected.volumeLevel)

            client.launchApp("https://www.youtube.com")
            client.sendText("hello tv")
            client.sendKey(TvKeys.VOLUME_UP)

            // The mock TV sends volume info and a second ping once it has seen
            // the launch, text and key messages. Await its completion first so
            // a server-side failure is reported with the useful record state.
            val serverError = try {
                done.get(8, TimeUnit.SECONDS)
            } catch (timeout: java.util.concurrent.TimeoutException) {
                throw AssertionError("Mock TV did not finish. record=$record snapshot=${client.snapshot.value}", timeout)
            }
            if (serverError != null) {
                throw AssertionError("Mock TV failed: $serverError. record=$record", serverError)
            }
            val withVolume = withTimeout(3_000) {
                client.snapshot.first { it.volumeLevel == 35 }
            }
            assertEquals(100, withVolume.volumeMax)
            assertEquals(false, withVolume.muted)

            serverThread.join(5_000)

            assertEquals(AndroidTvClient.ACTIVE_FEATURES, record.configureFeatures)
            assertTrue("device info reply did not match the protocol", record.configureDeviceInfoOk)
            assertEquals(AndroidTvClient.ACTIVE_FEATURES, record.setActiveReplyFeatures)
            assertEquals(listOf(111L, 222L), record.pingResponses)
            // HOME queued before remote_start, then VOLUME_UP after connect.
            assertEquals(listOf(TvKeys.HOME, TvKeys.VOLUME_UP), record.keyCodes)
            assertEquals(listOf("https://www.youtube.com"), record.appLinks)
            assertEquals(listOf("hello tv"), record.texts)
        } finally {
            client.disconnect()
            scope.cancel()
            remoteSocket.close()
            server.close()
        }
    }
}
