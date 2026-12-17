package com.powerremote.app.tv

import java.io.File
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.concurrent.thread

/**
 * Development-only fixture for manually walking through the Android TV UI
 * against a live loopback TV. It is skipped in normal test runs and starts
 * only when POWERREMOTE_UI_FIXTURE=true is set in the environment.
 *
 * Files written under app/build/ui-fixture:
 *   ready.txt       the fixture is listening on 6466 and 6467
 *   code.txt        the current six-character pairing code
 *   events.log      pairing steps and remote commands received from the app
 *   stop.txt        create this file to shut the fixture down cleanly
 *
 * From the Android emulator reach it at 10.0.2.2; from a physical phone on
 * the same LAN use the host's Wi-Fi address (and allow Java through the
 * firewall for private networks).
 */
class MockTvUiFixtureTest {
    @Test
    fun serveUiFixture() {
        assumeTrue(System.getenv("POWERREMOTE_UI_FIXTURE") == "true")
        val directory = File("build/ui-fixture").apply { mkdirs() }
        val codeFile = File(directory, "code.txt")
        val logFile = File(directory, "events.log")
        val readyFile = File(directory, "ready.txt")
        val stopFile = File(directory, "stop.txt")
        stopFile.delete()
        readyFile.delete()
        codeFile.writeText("")
        logFile.writeText("")
        val logLock = Any()

        fun log(message: String) {
            synchronized(logLock) {
                logFile.appendText("${System.currentTimeMillis()} $message\n")
            }
        }

        val serverIdentity = TvIdentity.generate(commonName = "PowerRemote UI Fixture TV")
        val context = createMockTlsContext(serverIdentity)
        val pairSocket = context.serverSocketFactory.createServerSocket(
            TvTls.PAIRING_PORT,
            10,
            InetAddress.getByName("0.0.0.0"),
        ) as SSLServerSocket
        val remoteSocket = context.serverSocketFactory.createServerSocket(
            TvTls.REMOTE_PORT,
            10,
            InetAddress.getByName("0.0.0.0"),
        ) as SSLServerSocket
        pairSocket.soTimeout = 1_000
        remoteSocket.soTimeout = 1_000
        pairSocket.needClientAuth = true
        remoteSocket.needClientAuth = true

        val serverCert = TvTls.parseCertificate(serverIdentity.certPem)
        val (serverModulus, serverExponent) = TvTls.publicNumbers(serverCert)
        val pingCounter = AtomicLong(10)

        fun outer(field: Int, body: ProtoWriter): ByteArray =
            ProtoWriter().varint(1, 2).varint(2, 200).message(field, body).toByteArray()

        val pairingThread = thread(isDaemon = true, name = "fixture-pairing") {
            while (!stopFile.exists()) {
                val socket = try {
                    pairSocket.accept() as SSLSocket
                } catch (timeout: SocketTimeoutException) {
                    continue
                } catch (error: Exception) {
                    log("pairing accept ended: ${error.message}")
                    break
                }
                try {
                    socket.use { tls ->
                        tls.startHandshake()
                        val clientCert = tls.session.peerCertificates.first() as X509Certificate
                        val (clientModulus, clientExponent) = TvTls.publicNumbers(clientCert)
                        val input = tls.inputStream
                        val output = tls.outputStream
                        var expectedSecret: ByteArray? = null
                        log("pairing: TLS session started")
                        for (step in 0 until 12) {
                            val frame = Proto.readFrame(input) ?: break
                            val message = Proto.parse(frame)
                            when {
                                message.hasField(10) -> {
                                    log("pairing: request '${message.messageValue(10)?.stringValue(2)}'")
                                    output.write(frameProto(outer(11, ProtoWriter())))
                                    output.flush()
                                }
                                message.hasField(20) -> {
                                    val tail = "7E4A"
                                    val seed = TvIdentity.pairingHash(
                                        clientModulus, clientExponent, serverModulus, serverExponent, "00$tail",
                                    )
                                    val tvCode = "%02X".format(seed[0].toInt() and 0xFF) + tail
                                    expectedSecret = TvIdentity.pairingHash(
                                        clientModulus, clientExponent, serverModulus, serverExponent, tvCode,
                                    )
                                    codeFile.writeText(tvCode)
                                    log("pairing: displayed code $tvCode")
                                    val options = ProtoWriter()
                                        .message(1, ProtoWriter().varint(1, 3).varint(2, 6))
                                        .varint(3, 1)
                                    output.write(frameProto(outer(20, options)))
                                    output.flush()
                                }
                                message.hasField(30) -> {
                                    log("pairing: configuration accepted")
                                    output.write(frameProto(outer(31, ProtoWriter())))
                                    output.flush()
                                }
                                message.hasField(40) -> {
                                    val secret = message.messageValue(40)?.bytesValue(1)
                                    val ok = secret != null && expectedSecret != null && secret.contentEquals(expectedSecret)
                                    log("pairing: secret received, matches=$ok")
                                    if (ok) {
                                        output.write(frameProto(outer(41, ProtoWriter())))
                                        output.flush()
                                    }
                                    return@use
                                }
                                else -> log("pairing: unexpected fields ${message.keys}")
                            }
                        }
                    }
                } catch (error: Exception) {
                    log("pairing session ended: ${error.message}")
                }
            }
        }

        val remoteThread = thread(isDaemon = true, name = "fixture-remote") {
            while (!stopFile.exists()) {
                val socket = try {
                    remoteSocket.accept() as SSLSocket
                } catch (timeout: SocketTimeoutException) {
                    continue
                } catch (error: Exception) {
                    log("remote accept ended: ${error.message}")
                    break
                }
                try {
                    socket.use { tls ->
                        tls.startHandshake()
                        val input = tls.inputStream
                        val output = tls.outputStream
                        val writeLock = Any()
                        fun send(message: ByteArray) {
                            synchronized(writeLock) {
                                output.write(frameProto(message))
                                output.flush()
                            }
                        }
                        send(
                            ProtoWriter().message(
                                1,
                                ProtoWriter()
                                    .varint(1, 639)
                                    .message(
                                    2,
                                    ProtoWriter()
                                            .string(1, "Mock TV")
                                            .string(2, "PowerRemote Lab")
                                            .string(3, "9.9"),
                                    ),
                            ).toByteArray(),
                        )
                        val configure = Proto.parse(Proto.readFrame(input)!!).messageValue(1)
                        log("remote: configure reply features=${configure?.longValue(1)}")
                        send(ProtoWriter().message(2, ProtoWriter().varint(1, 615)).toByteArray())
                        val active = Proto.parse(Proto.readFrame(input)!!)
                        log("remote: active reply features=${active.messageValue(2)?.longValue(1)}")
                        send(ProtoWriter().message(40, ProtoWriter().varint(1, 1)).toByteArray())
                        send(
                            ProtoWriter().message(
                                50,
                                ProtoWriter().varint(6, 100).varint(7, 35).varint(8, 0),
                            ).toByteArray(),
                        )
                        log("remote: session started")
                        val alive = AtomicBoolean(true)
                        val pinger = thread(isDaemon = true, name = "fixture-pinger") {
                            while (alive.get()) {
                                try {
                                    Thread.sleep(3_000)
                                    if (!alive.get()) break
                                    val value = pingCounter.getAndIncrement()
                                    send(ProtoWriter().message(8, ProtoWriter().varint(1, value)).toByteArray())
                                } catch (error: Exception) {
                                    break
                                }
                            }
                        }
                        try {
                            while (true) {
                                val frame = Proto.readFrame(input) ?: break
                                val message = Proto.parse(frame)
                                when {
                                    message.hasField(10) -> {
                                        val key = message.messageValue(10)
                                        log("remote: key=${key?.longValue(1)} direction=${key?.longValue(2)}")
                                    }
                                    message.hasField(90) -> {
                                        log("remote: app=${message.messageValue(90)?.stringValue(1)}")
                                    }
                                    message.hasField(21) -> {
                                        val field = message.messageValue(21)?.messageValue(3)?.messageValue(2)
                                        log("remote: text='${field?.stringValue(3)}'")
                                    }
                                    message.hasField(9) -> Unit // ping response
                                    else -> log("remote: fields=${message.keys}")
                                }
                            }
                        } catch (error: Exception) {
                            log("remote: read ended: ${error.message}")
                        } finally {
                            alive.set(false)
                            pinger.interrupt()
                        }
                        log("remote: disconnected")
                    }
                } catch (error: Exception) {
                    log("remote session ended: ${error.message}")
                }
            }
        }

        readyFile.writeText("ready")
        val deadline = System.currentTimeMillis() + 600_000
        while (!stopFile.exists() && System.currentTimeMillis() < deadline) {
            Thread.sleep(250)
        }
        log("fixture stopping")
        runCatching { pairSocket.close() }
        runCatching { remoteSocket.close() }
        pairingThread.join(2_000)
        remoteThread.join(2_000)
        assertTrue(readyFile.exists())
    }
}
