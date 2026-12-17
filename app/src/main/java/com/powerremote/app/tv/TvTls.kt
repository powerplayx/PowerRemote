package com.powerremote.app.tv

import com.powerremote.app.data.ClientIdentity
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * TLS plumbing for the Android TV Remote service. The TV uses a self-signed
 * certificate and authenticates the phone by its client certificate, so the
 * phone deliberately trusts the peer certificate it sees on the local network
 * and relies on the pairing secret (bound to both public keys) for identity.
 */
object TvTls {
    const val PAIRING_PORT = 6467
    const val REMOTE_PORT = 6466

    private val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    fun parseCertificate(pem: String): X509Certificate {
        val der = TvIdentity.pemToDer(pem)
        val factory = CertificateFactory.getInstance("X.509")
        return factory.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
    }

    fun publicNumbers(certificate: X509Certificate): Pair<java.math.BigInteger, java.math.BigInteger> {
        val key = certificate.publicKey
        if (key !is RSAPublicKey) throw IOException("The TV certificate does not contain an RSA key")
        return key.modulus to key.publicExponent
    }

    fun connect(
        host: String,
        port: Int,
        identity: ClientIdentity,
        connectTimeoutMs: Int = 7_000,
        readTimeoutMs: Int = 10_000,
    ): SSLSocket {
        val clientCertificate = parseCertificate(identity.certPem)
        val factory = KeyFactory.getInstance("RSA")
        val privateKey: PrivateKey = factory.generatePrivate(
            PKCS8EncodedKeySpec(TvIdentity.pemToDer(identity.keyPem)),
        )
        val password = "powerremote".toCharArray()
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("tv-client", privateKey, password, arrayOf(clientCertificate))
        }
        val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        keyManagerFactory.init(keyStore, password)
        val context = SSLContext.getInstance("TLS")
        context.init(keyManagerFactory.keyManagers, arrayOf<TrustManager>(trustAll), SecureRandom())
        val socket = context.socketFactory.createSocket() as SSLSocket
        socket.soTimeout = readTimeoutMs
        socket.tcpNoDelay = true
        socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
        try {
            socket.startHandshake()
        } catch (error: Exception) {
            runCatching { socket.close() }
            throw error
        }
        return socket
    }

    fun peerCertificate(socket: SSLSocket): X509Certificate {
        val peer = socket.session.peerCertificates.firstOrNull() as? X509Certificate
            ?: throw IOException("The TV did not present a certificate")
        return peer
    }
}
