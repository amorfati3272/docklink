package com.example.core.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date

class SelfSignedX509GeneratorTest {

    @Test
    fun generatesValidSelfSignedV3CertificateForAdbAndMoonlight() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L)
        val notAfter = Date(now + 10L * 365L * 86_400_000L)
        val serial = BigInteger("12345678901234567890")

        val adbCert = SelfSignedX509Generator.generate(
            keyPair = kp,
            serialNumber = serial,
            notBefore = notBefore,
            notAfter = notAfter,
            rdns = listOf("CN" to "DockLink", "O" to "DockLink", "C" to "US")
        )
        assertEquals(3, adbCert.version)
        assertEquals(serial, adbCert.serialNumber)
        assertEquals("SHA256withRSA", adbCert.sigAlgName)
        assertTrue(adbCert.subjectX500Principal.name.contains("CN=DockLink"))
        assertEquals(adbCert.subjectX500Principal, adbCert.issuerX500Principal)
        adbCert.verify(kp.public)
        adbCert.checkValidity(Date(now))

        // Verify DER round-trip through CertificateFactory
        val reparsed = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(adbCert.encoded)) as X509Certificate
        reparsed.verify(kp.public)

        val moonlightCert = SelfSignedX509Generator.generate(
            keyPair = kp,
            serialNumber = BigInteger.valueOf(now),
            notBefore = notBefore,
            notAfter = notAfter,
            rdns = listOf("CN" to "NVIDIA GameStream Client")
        )
        assertEquals("CN=NVIDIA GameStream Client", moonlightCert.subjectX500Principal.name)
        moonlightCert.verify(kp.public)
    }
}
