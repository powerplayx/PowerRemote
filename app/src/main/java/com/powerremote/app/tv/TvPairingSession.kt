package com.powerremote.app.tv

import com.powerremote.app.data.ClientIdentity
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import javax.net.ssl.SSLSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

open class TvProtocolException(message: String, cause: Throwable? = null) : IOException(message, cause)

class InvalidPairingCodeException : Exception("The pairing code did not match the TV")

/**
 * One pairing conversation with the Android TV Remote service (port 6467).
 *
 * Flow (protocol version 2):
 *   phone -> pairing_request(10)        TV -> pairing_request_ack(11)
 *   phone -> options(20)                TV -> options(20)
 *   phone -> configuration(30)          TV -> configuration_ack(31)
 *   [the TV shows a 6-character hexadecimal code]
 *   phone -> secret(40)                 TV -> secret_ack(41)
 *
 * The TLS socket stays open while the user reads the code off the TV, then
 * closes after the secret is acknowledged.
 */
class TvPairingSession(
    private val host: String,
    private val identity: ClientIdentity,
    private val clientName: String,
) : Closeable {
    private var socket: SSLSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private var serverCertificatePem: String = ""
    @Volatile
    private var closed = false

    /** Runs the first half of the handshake and returns the TV certificate (PEM). */
    suspend fun start(): String = withContext(Dispatchers.IO) {
        val tls = TvTls.connect(host, TvTls.PAIRING_PORT, identity, connectTimeoutMs = 7_000, readTimeoutMs = 12_000)
        if (closed) {
            runCatching { tls.close() }
            throw IOException("Pairing was cancelled")
        }
        socket = tls
        input = tls.inputStream
        output = tls.outputStream
        serverCertificatePem = TvIdentity.pem("CERTIFICATE", TvTls.peerCertificate(tls).encoded)

        send(
            ProtoWriter()
                .varint(1, 2)
                .varint(2, STATUS_OK)
                .message(
                    10,
                    ProtoWriter()
                        .string(1, "atvremote")
                        .string(2, clientName),
                ),
        )

        var steps = 0
        while (steps++ < 12) {
            val message = readMessage()
            val status = message.longValue(2)
            if (status != null && status != STATUS_OK) {
                throw TvProtocolException("The TV refused pairing (status $status)")
            }
            when {
                message.hasField(11) -> {
                    val encoding = ProtoWriter().varint(1, ENCODING_HEXADECIMAL).varint(2, SYMBOL_LENGTH)
                    send(
                        ProtoWriter()
                            .varint(1, 2)
                            .varint(2, STATUS_OK)
                            .message(
                                20,
                                ProtoWriter()
                                    .message(1, encoding)
                                    .varint(3, ROLE_INPUT),
                            ),
                    )
                }
                message.hasField(20) -> {
                    val encoding = ProtoWriter().varint(1, ENCODING_HEXADECIMAL).varint(2, SYMBOL_LENGTH)
                    send(
                        ProtoWriter()
                            .varint(1, 2)
                            .varint(2, STATUS_OK)
                            .message(
                                30,
                                ProtoWriter()
                                    .message(1, encoding)
                                    .varint(2, ROLE_INPUT),
                            ),
                    )
                }
                message.hasField(31) -> return@withContext serverCertificatePem
                else -> throw TvProtocolException("Unexpected pairing message from the TV")
            }
        }
        throw TvProtocolException("Pairing handshake did not complete")
    }

    /**
     * Checks the code against the public keys before anything is sent, then
     * submits the SHA-256 pairing secret and waits for the acknowledgement.
     * An [InvalidPairingCodeException] leaves the session open for another try.
     */
    suspend fun submitCode(code: String): Unit = withContext(Dispatchers.IO) {
        val normalized = code.trim().uppercase()
        if (!normalized.matches(Regex("[0-9A-F]{6}"))) {
            throw IllegalArgumentException("The code must be six hexadecimal characters")
        }
        val clientCertificate = TvTls.parseCertificate(identity.certPem)
        val serverCertificate = TvTls.parseCertificate(serverCertificatePem)
        val (clientModulus, clientExponent) = TvTls.publicNumbers(clientCertificate)
        val (serverModulus, serverExponent) = TvTls.publicNumbers(serverCertificate)
        val secret = TvIdentity.pairingHash(
            clientModulus,
            clientExponent,
            serverModulus,
            serverExponent,
            normalized,
        )
        if ((secret[0].toInt() and 0xFF) != normalized.substring(0, 2).toInt(16)) {
            throw InvalidPairingCodeException()
        }
        send(
            ProtoWriter()
                .varint(1, 2)
                .varint(2, STATUS_OK)
                .message(40, ProtoWriter().bytes(1, secret)),
        )
        var steps = 0
        while (steps++ < 8) {
            val message = readMessage()
            val status = message.longValue(2)
            if (status != null && status != STATUS_OK) {
                throw TvProtocolException("The TV rejected the pairing code (status $status)")
            }
            when {
                message.hasField(41) -> {
                    close()
                    return@withContext
                }
                message.hasField(40) -> {
                    // Some firmwares echo the secret before the ack; the ack is what matters.
                }
                else -> throw TvProtocolException("The TV closed the pairing before confirming it")
            }
        }
        throw TvProtocolException("No pairing confirmation from the TV")
    }

    override fun close() {
        closed = true
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    private fun send(body: ProtoWriter) {
        val stream = output ?: throw IOException("Pairing socket is not open")
        try {
            stream.write(frameProto(body.toByteArray()))
            stream.flush()
        } catch (error: IOException) {
            throw TvProtocolException("The TV closed the pairing connection", error)
        }
    }

    private fun readMessage(): Map<Int, List<ProtoValue>> {
        val stream = input ?: throw IOException("Pairing socket is not open")
        val frame = try {
            Proto.readFrame(stream)
        } catch (error: SocketTimeoutException) {
            throw TvProtocolException("The TV stopped responding during pairing", error)
        } catch (error: IOException) {
            if (closed) throw IOException("Pairing was cancelled", error)
            throw TvProtocolException("Lost the connection to the TV", error)
        } ?: run {
            if (closed) throw IOException("Pairing was cancelled")
            throw TvProtocolException("The TV closed the pairing connection")
        }
        return try {
            Proto.parse(frame)
        } catch (error: ProtoDecodeException) {
            throw TvProtocolException("The TV sent an unreadable pairing message", error)
        }
    }

    private companion object {
        const val STATUS_OK = 200L
        const val ENCODING_HEXADECIMAL = 3
        const val SYMBOL_LENGTH = 6
        const val ROLE_INPUT = 1
    }
}
