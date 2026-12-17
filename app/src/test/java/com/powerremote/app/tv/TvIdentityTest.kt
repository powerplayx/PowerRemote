package com.powerremote.app.tv

import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvIdentityTest {
    @Test
    fun generatedCertificateIsValidSelfSignedX509() {
        val identity = TvIdentity.generate(commonName = "PowerRemoteTest")
        assertTrue(identity.certPem.startsWith("-----BEGIN CERTIFICATE-----"))
        assertTrue(identity.keyPem.startsWith("-----BEGIN PRIVATE KEY-----"))

        val certificate = CertificateFactory.getInstance("X.509").generateCertificate(
            ByteArrayInputStream(TvIdentity.pemToDer(identity.certPem)),
        ) as X509Certificate
        assertEquals("CN=PowerRemoteTest", certificate.subjectX500Principal.name)
        certificate.verify(certificate.publicKey)
        val publicKey = certificate.publicKey as RSAPublicKey
        assertEquals(2048, publicKey.modulus.bitLength())

        val privateKey = KeyFactory.getInstance("RSA").generatePrivate(
            PKCS8EncodedKeySpec(TvIdentity.pemToDer(identity.keyPem)),
        )
        assertTrue(privateKey.algorithm == "RSA")

        val checkDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse("2030-06-01")!!
        certificate.checkValidity(checkDate)
    }

    @Test
    fun pairingHashFollowsReferenceLayout() {
        val clientModulus = BigInteger("C3A1F0B2D4E5", 16)
        val clientExponent = BigInteger.valueOf(65537)
        val serverModulus = BigInteger("F1E2D3C4B5A69788", 16)
        val serverExponent = BigInteger.valueOf(65537)
        val code = "A1B2C3"
        val expected = MessageDigest.getInstance("SHA-256").run {
            update(TvIdentity.unsignedBytes(clientModulus))
            update(TvIdentity.unsignedBytes(clientExponent))
            update(TvIdentity.unsignedBytes(serverModulus))
            update(TvIdentity.unsignedBytes(serverExponent))
            update(byteArrayOf(0xB2.toByte(), 0xC3.toByte()))
            digest()
        }
        val actual = TvIdentity.pairingHash(clientModulus, clientExponent, serverModulus, serverExponent, code)
        assertArrayEquals(expected, actual)
        assertEquals(32, actual.size)
    }

    @Test
    fun pairingHashOnlyDependsOnLastFourCodeCharacters() {
        val modulus = BigInteger("D5E6F7A8B9C0", 16)
        val exponent = BigInteger.valueOf(3)
        val first = TvIdentity.pairingHash(modulus, exponent, modulus, exponent, "0A1234")
        val sameTail = TvIdentity.pairingHash(modulus, exponent, modulus, exponent, "FF1234")
        val otherTail = TvIdentity.pairingHash(modulus, exponent, modulus, exponent, "0A1235")
        assertArrayEquals(first, sameTail)
        assertFalse(first.contentEquals(otherTail))
    }

    @Test
    fun unsignedBytesDropsOnlyTheSignPaddingByte() {
        assertEquals("7F", TvIdentity.unsignedBytes(BigInteger.valueOf(0x7F)).joinToString("") { "%02X".format(it) })
        assertEquals("80", TvIdentity.unsignedBytes(BigInteger.valueOf(0x80)).joinToString("") { "%02X".format(it) })
        assertEquals("0100", TvIdentity.unsignedBytes(BigInteger.valueOf(0x100)).joinToString("") { "%02X".format(it) })
    }
}
