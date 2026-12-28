package com.github.diogocerqueiralima.identity.service.infrastructure.adapters

import com.github.diogocerqueiralima.identity.service.domain.model.certificate.CertificateSigningRequest
import com.github.diogocerqueiralima.identity.service.domain.model.certificate.CertificateSubject
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.AuthorityKeyIdentifier
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.SubjectKeyIdentifier
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Checks that the issued certificates can be chained back to the CA certificate, as the MQTT broker does.
 *
 * Software keys stand in for the ones of the TPM.
 */
class HardwareCertificateSignerTest {

    private val extensionUtils = JcaX509ExtensionUtils()
    private val caKeys = keyPair()
    private val deviceKeys = keyPair()

    @Test
    fun `issues a certificate that points back to the CA certificate`() {
        // 1. A key identifier that cannot be computed from the key, so it can only come from the CA certificate
        val keyIdentifier = byteArrayOf(1, 2, 3, 4)
        val ca = caCertificate(SubjectKeyIdentifier(keyIdentifier))

        val certificate = sign(ca)

        certificate.verify(ca.publicKey)
        assertContentEquals(ca.subjectX500Principal.encoded, certificate.issuerX500Principal.encoded)
        assertContentEquals(keyIdentifier, authorityKeyIdentifierOf(certificate))
    }

    @Test
    fun `computes the key identifiers when the CA certificate has none`() {
        val ca = caCertificate(null)

        val certificate = sign(ca)

        assertContentEquals(
            extensionUtils.createSubjectKeyIdentifier(ca.publicKey).keyIdentifier,
            authorityKeyIdentifierOf(certificate)
        )
        val subjectKeyIdentifier = SubjectKeyIdentifier.getInstance(
            JcaX509ExtensionUtils.parseExtensionValue(certificate.getExtensionValue(Extension.subjectKeyIdentifier.id))
        )
        assertEquals(20, subjectKeyIdentifier.keyIdentifier.size)
    }

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    /**
     * A self-signed CA, whose name does not follow the order of the names of the issued certificates.
     */
    private fun caCertificate(subjectKeyIdentifier: SubjectKeyIdentifier?): X509Certificate {
        val name = X500Name("C=PT, O=Test, CN=Test CA")
        val now = Instant.now()
        val builder = JcaX509v3CertificateBuilder(
            name, BigInteger.ONE, Date.from(now), Date.from(now.plus(1, ChronoUnit.DAYS)), name, caKeys.public
        )
        builder.addExtension(Extension.basicConstraints, true, BasicConstraints(true))
        subjectKeyIdentifier?.let { builder.addExtension(Extension.subjectKeyIdentifier, false, it) }

        val signer = JcaContentSignerBuilder("SHA256withECDSA").build(caKeys.private)
        return JcaX509CertificateConverter().getCertificate(builder.build(signer))
    }

    private fun sign(ca: X509Certificate): X509Certificate {
        val csr = CertificateSigningRequest(CertificateSubject("device", "Test", "PT"), deviceKeys.public)
        val now = Instant.now()

        val pem = HardwareCertificateSigner(
            KeyPair(ca.publicKey, caKeys.private),
            ca,
            "https://ca.example"
        ).sign(csr, BigInteger.TWO, now, now.plus(1, ChronoUnit.DAYS))

        return CertificateFactory.getInstance("X.509")
            .generateCertificate(pem.byteInputStream()) as X509Certificate
    }

    private fun authorityKeyIdentifierOf(certificate: X509Certificate): ByteArray =
        AuthorityKeyIdentifier.getInstance(
            JcaX509ExtensionUtils.parseExtensionValue(
                certificate.getExtensionValue(Extension.authorityKeyIdentifier.id)
            )
        ).keyIdentifierOctets

}
