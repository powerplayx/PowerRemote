package com.powerremote.app.tv

import com.powerremote.app.data.ClientIdentity
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.InputStream
import java.net.InetAddress
import java.security.KeyFactory
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * A tiny in-process Android TV Remote v2 peer used by the integration tests.
 * It speaks the same TLS + protobuf framing as a real TV but replaces the
 * human in front of the TV: it chooses the pairing code, records keys, and
 * answers commands.
 */
class MockTvServer : Closeable {
    val identity: ClientIdentity = TvIdentity.generate(commonName = "PowerRemote Mock TV")
    private val context: SSLContext = createMockTlsContext(identity)
    private val sockets = ArrayList<SSLServerSocket>()

    fun bindPairing(): SSLServerSocket = openServerSocket(TvTls.PAIRING_PORT)

    fun bindRemote(): SSLServerSocket = openServerSocket(TvTls.REMOTE_PORT)

    private fun openServerSocket(port: Int): SSLServerSocket {
        val socket = context.serverSocketFactory.createServerSocket(
            port,
            5,
            InetAddress.getByName("127.0.0.1"),
        ) as SSLServerSocket
        socket.needClientAuth = true
        socket.soTimeout = 15_000
        sockets += socket
        return socket
    }

    /**
     * Serves the pairing handshake. The code is published through [code] once
     * the client's options message arrives; [failure] carries any assertion
     * failure from the server thread.
     */
    fun servePairing(
        socket: SSLServerSocket,
        code: java.util.concurrent.CompletableFuture<String>,
        failure: java.util.concurrent.CompletableFuture<Throwable>,
    ): Thread = thread(isDaemon = true, name = "mock-tv-pairing") {
        try {
            socket.accept().use { raw ->
                val tls = raw as SSLSocket
                tls.startHandshake()
                val clientCert = tls.session.peerCertificates.first() as X509Certificate
                val serverCert = TvTls.parseCertificate(identity.certPem)
                val (clientModulus, clientExponent) = TvTls.publicNumbers(clientCert)
                val (serverModulus, serverExponent) = TvTls.publicNumbers(serverCert)
                val input = tls.inputStream
                val output = tls.outputStream
                var expectedSecret: ByteArray? = null
                var codeChosen = false
                for (step in 0 until 10) {
                    val frame = Proto.readFrame(input) ?: break
                    val message = Proto.parse(frame)
                    when {
                        message.hasField(10) -> {
                            val request = message.messageValue(10)
                            assertEquals("atvremote", request?.stringValue(1))
                            output.write(frameProto(outer(11, ProtoWriter())))
                            output.flush()
                        }
                        message.hasField(20) -> {
                            // options from the phone -> reply with the TV's options
                            val tail = "2C3D"
                            val secret = TvIdentity.pairingHash(
                                clientModulus,
                                clientExponent,
                                serverModulus,
                                serverExponent,
                                "00" + tail,
                            )
                            val firstByte = "%02X".format(secret[0].toInt() and 0xFF)
                            val pairingCode = firstByte + tail
                            expectedSecret = TvIdentity.pairingHash(
                                clientModulus,
                                clientExponent,
                                serverModulus,
                                serverExponent,
                                pairingCode,
                            )
                            codeChosen = true
                            code.complete(pairingCode)
                            val options = ProtoWriter()
                                .message(1, ProtoWriter().varint(1, 3).varint(2, 6))
                                .varint(3, 1)
                            output.write(frameProto(outer(20, options)))
                            output.flush()
                        }
                        message.hasField(30) -> {
                            output.write(frameProto(outer(31, ProtoWriter())))
                            output.flush()
                        }
                        message.hasField(40) -> {
                            assertTrue("code was not chosen before the secret", codeChosen)
                            val secret = message.messageValue(40)?.bytesValue(1)
                            assertNotNull("secret missing", secret)
                            assertTrue(
                                "pairing secret does not match the generated code",
                                secret!!.contentEquals(expectedSecret),
                            )
                            output.write(frameProto(outer(41, ProtoWriter())))
                            output.flush()
                            return@use
                        }
                        else -> error("Unexpected pairing field set ${message.keys}")
                    }
                }
                error("Pairing loop ended without a secret")
            }
        } catch (error: Throwable) {
            failure.complete(error)
            code.completeExceptionally(error)
        }
    }

    data class RemoteRecord(
        var configureFeatures: Int = -1,
        var configureDeviceInfoOk: Boolean = false,
        var setActiveFeatures: Int = -1,
        var pingResponses: MutableList<Long> = mutableListOf(),
        var setActiveReplyFeatures: Int = -1,
        var keyCodes: MutableList<Int> = mutableListOf(),
        var appLinks: MutableList<String> = mutableListOf(),
        var texts: MutableList<String> = mutableListOf(),
    )

    /**
     * Serves the remote session. It deliberately pauses just before
     * remote_start so the test can prove that a key pressed while the session
     * is still connecting is queued and then flushed.
     */
    fun serveRemote(
        socket: SSLServerSocket,
        allowStart: CountDownLatch,
        record: RemoteRecord,
        done: java.util.concurrent.CompletableFuture<Throwable?>,
    ): Thread = thread(isDaemon = true, name = "mock-tv-remote") {
        try {
            socket.accept().use { raw ->
                val tls = raw as SSLSocket
                tls.startHandshake()
                val input = tls.inputStream
                val output = tls.outputStream

                // 1. The TV introduces its capabilities.
                val deviceInfo = ProtoWriter()
                    .string(1, "MockTV")
                    .string(2, "Research")
                    .string(3, "1.2.3")
                output.write(
                    frameProto(
                        ProtoWriter()
                            .message(
                                1,
                                ProtoWriter()
                                    .varint(1, 639) // all features, including voice
                                    .message(2, deviceInfo),
                            )
                            .toByteArray(),
                    ),
                )
                output.flush()

                // 2. Phone configures the session.
                val configureReply = Proto.parse(Proto.readFrame(input)!!).messageValue(1)
                assertNotNull("missing remote_configure reply", configureReply)
                record.configureFeatures = configureReply!!.longValue(1)?.toInt() ?: -1
                val replyInfo = configureReply.messageValue(2)
                record.configureDeviceInfoOk = replyInfo?.longValue(3) == 1L &&
                    replyInfo.stringValue(4) == "1" &&
                    replyInfo.stringValue(5) == "atvremote" &&
                    replyInfo.stringValue(6) == "1.0.0"

                // 3. TV asks the phone to be active.
                output.write(
                    frameProto(ProtoWriter().message(2, ProtoWriter().varint(1, 639)).toByteArray()),
                )
                output.flush()
                val activeReply = Proto.parse(Proto.readFrame(input)!!)
                record.setActiveReplyFeatures = activeReply.messageValue(2)?.longValue(1)?.toInt() ?: -1

                // 4. Ping before remote_start.
                sendPing(output, 111)
                val pong = Proto.parse(Proto.readFrame(input)!!)
                record.pingResponses += pong.messageValue(9)?.longValue(1) ?: -1

                // Give the test a chance to queue a key while still connecting.
                assertTrue("timed out waiting to release remote_start", allowStart.await(8, TimeUnit.SECONDS))
                output.write(
                    frameProto(ProtoWriter().message(40, ProtoWriter().varint(1, 1)).toByteArray()),
                )
                output.flush()

                // 5. Queued key from the connecting phase arrives first.
                val firstKey = Proto.parse(Proto.readFrame(input)!!)
                firstKey.messageValue(10)?.longValue(1)?.toInt()?.let { record.keyCodes += it }

                // 6. Collect a launch, text and key pressed after connect.
                while (record.appLinks.isEmpty() || record.texts.isEmpty() || record.keyCodes.size < 2) {
                    val message = Proto.parse(Proto.readFrame(input) ?: break)
                    when {
                        message.hasField(90) -> record.appLinks += message.messageValue(90)?.stringValue(1).orEmpty()
                        message.hasField(21) -> {
                            val batch = message.messageValue(21)
                            val edit = batch?.messageValue(3)
                            val field = edit?.messageValue(2)
                            record.texts += field?.stringValue(3).orEmpty()
                        }
                        message.hasField(10) -> {
                            record.keyCodes += message.messageValue(10)?.longValue(1)?.toInt() ?: -1
                        }
                        else -> Unit
                    }
                }

                // 7. Report volume and send another ping.
                output.write(
                    frameProto(
                        ProtoWriter()
                            .message(
                                50,
                                ProtoWriter()
                                    .varint(6, 100)
                                    .varint(7, 35)
                                    .varint(8, 0),
                            )
                            .toByteArray(),
                    ),
                )
                output.flush()
                sendPing(output, 222)
                val secondPong = Proto.parse(Proto.readFrame(input)!!)
                record.pingResponses += secondPong.messageValue(9)?.longValue(1) ?: -1
            }
            done.complete(null)
        } catch (error: Throwable) {
            done.complete(error)
        }
    }

    private fun sendPing(output: java.io.OutputStream, value: Long) {
        output.write(frameProto(ProtoWriter().message(8, ProtoWriter().varint(1, value)).toByteArray()))
        output.flush()
    }

    override fun close() {
        sockets.forEach { runCatching { it.close() } }
        sockets.clear()
    }

    private fun outer(field: Int, body: ProtoWriter): ByteArray =
        ProtoWriter()
            .varint(1, 2)
            .varint(2, 200)
            .message(field, body)
            .toByteArray()

}

/** Builds a TLS server context that accepts the self-signed client certificates phones use. */
internal fun createMockTlsContext(identity: ClientIdentity): SSLContext {
    val certificate = CertificateFactory.getInstance("X.509").generateCertificate(
        ByteArrayInputStream(TvIdentity.pemToDer(identity.certPem)),
    ) as X509Certificate
    val privateKey = KeyFactory.getInstance("RSA").generatePrivate(
        PKCS8EncodedKeySpec(TvIdentity.pemToDer(identity.keyPem)),
    )
    val password = "mock-tv".toCharArray()
    val keyStore = KeyStore.getInstance("PKCS12").apply {
        load(null, null)
        setKeyEntry("mock-tv", privateKey, password, arrayOf(certificate))
    }
    val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
    keyManagerFactory.init(keyStore, password)
    val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
    return SSLContext.getInstance("TLS").apply {
        init(keyManagerFactory.keyManagers, arrayOf<TrustManager>(trustAll), SecureRandom())
    }
}
