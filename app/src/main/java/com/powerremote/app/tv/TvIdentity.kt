package com.powerremote.app.tv

import com.powerremote.app.data.ClientIdentity
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.Random

/**
 * The TV remote protocol authenticates clients with a self-signed RSA
 * certificate. We build the small X.509 v3 certificate directly in DER instead
 * of pulling in BouncyCastle; the TV only needs the public key to derive the
 * pairing code, so a compact certificate is enough.
 */
object TvIdentity {
    private const val OID_RSA_SHA256 = "1.2.840.113549.1.1.11"
    private const val OID_COMMON_NAME = "2.5.4.3"
    private val NOT_BEFORE = "20260101000000Z"
    private val NOT_AFTER = "20501231235959Z"

    fun generate(bits: Int = 2048, commonName: String = "PowerRemote"): ClientIdentity {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(bits)
        val keyPair = generator.generateKeyPair()

        val signatureAlgorithm = Der.sequence(
            Der.oid(OID_RSA_SHA256),
            Der.nullValue(),
        )
        val name = Der.sequence(
            Der.set(
                Der.sequence(
                    Der.oid(OID_COMMON_NAME),
                    Der.utf8String(commonName),
                ),
            ),
        )
        val serial = BigInteger(64, Random()).abs() + BigInteger.ONE
        val tbsCertificate = Der.sequence(
            Der.explicit(0, Der.integer(BigInteger.valueOf(2))),
            Der.integer(serial),
            signatureAlgorithm,
            name,
            Der.sequence(
                Der.generalizedTime(NOT_BEFORE),
                Der.generalizedTime(NOT_AFTER),
            ),
            name,
            Der.bytes(keyPair.public.encoded),
        )
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(keyPair.private)
        signer.update(tbsCertificate)
        val signature = Der.bitString(signer.sign())
        val certificate = Der.sequence(tbsCertificate, signatureAlgorithm, signature)

        return ClientIdentity(
            certPem = pem("CERTIFICATE", certificate),
            keyPem = pem("PRIVATE KEY", keyPair.private.encoded),
        )
    }

    /**
     * SHA-256(client modulus || client exponent || server modulus || server
     * exponent || pairing code[2..]) as specified by the Android TV Remote
     * pairing protocol. The first byte must match the first two hex digits of
     * the code shown on the TV.
     */
    fun pairingHash(
        clientModulus: BigInteger,
        clientExponent: BigInteger,
        serverModulus: BigInteger,
        serverExponent: BigInteger,
        code: String,
    ): ByteArray {
        require(code.length == 6) { "Pairing code must be 6 characters" }
        val normalized = code.uppercase()
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(unsignedBytes(clientModulus))
        digest.update(unsignedBytes(clientExponent))
        digest.update(unsignedBytes(serverModulus))
        digest.update(unsignedBytes(serverExponent))
        digest.update(hexBytes(normalized.substring(2)))
        return digest.digest()
    }

    /** Positive big-endian minimal-length encoding, as used by the reference implementation. */
    fun unsignedBytes(value: BigInteger): ByteArray {
        val bytes = value.toByteArray()
        return if (bytes.size > 1 && bytes[0] == 0.toByte()) bytes.copyOfRange(1, bytes.size) else bytes
    }

    fun hexBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Hex text must have an even length" }
        return ByteArray(hex.length / 2) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun pem(label: String, der: ByteArray): String {
        val base64 = Base64.getEncoder().encodeToString(der)
        val body = base64.chunked(64).joinToString("\n")
        return "-----BEGIN $label-----\n$body\n-----END $label-----"
    }

    fun pemToDer(pem: String): ByteArray {
        val body = pem.lineSequence()
            .filterNot { it.startsWith("-----") }
            .joinToString("")
            .trim()
        return Base64.getDecoder().decode(body)
    }
}

/** Tiny DER encoder: enough for an X.509 certificate and its RSA signature. */
private object Der {
    fun sequence(vararg parts: ByteArray): ByteArray = tlv(0x30, concat(parts))

    fun set(vararg parts: ByteArray): ByteArray = tlv(0x31, concat(parts))

    fun integer(value: BigInteger): ByteArray = tlv(0x02, value.toByteArray())

    fun utf8String(value: String): ByteArray = tlv(0x0C, value.toByteArray(Charsets.UTF_8))

    fun generalizedTime(value: String): ByteArray = tlv(0x18, value.toByteArray(Charsets.US_ASCII))

    fun nullValue(): ByteArray = byteArrayOf(0x05, 0x00)

    fun bytes(value: ByteArray): ByteArray = value

    fun bitString(value: ByteArray): ByteArray = tlv(0x03, byteArrayOf(0x00) + value)

    fun explicit(tagNumber: Int, value: ByteArray): ByteArray = tlv(0xA0 or tagNumber, value)

    fun oid(dotted: String): ByteArray {
        val parts = dotted.split('.').map { it.toLong() }
        require(parts.size >= 2) { "OID needs at least two arcs" }
        val out = ByteArrayOutputStream()
        out.write((parts[0] * 40 + parts[1]).toInt())
        for (part in parts.drop(2)) {
            var remaining = part
            val encoded = ArrayList<Int>()
            encoded.add((remaining and 0x7F).toInt())
            remaining = remaining ushr 7
            while (remaining > 0) {
                encoded.add(0, ((remaining and 0x7F) or 0x80).toInt())
                remaining = remaining ushr 7
            }
            encoded.forEach { out.write(it) }
        }
        return tlv(0x06, out.toByteArray())
    }

    private fun tlv(tag: Int, body: ByteArray): ByteArray =
        byteArrayOf(tag.toByte()) + encodeLength(body.size) + body

    private fun encodeLength(length: Int): ByteArray {
        if (length < 0x80) return byteArrayOf(length.toByte())
        var remaining = length
        val bytes = ArrayList<Int>()
        while (remaining > 0) {
            bytes.add(0, remaining and 0xFF)
            remaining = remaining ushr 8
        }
        return byteArrayOf((0x80 or bytes.size).toByte()) + bytes.map { it.toByte() }.toByteArray()
    }

    private fun concat(parts: Array<out ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach { out.write(it) }
        return out.toByteArray()
    }
}
