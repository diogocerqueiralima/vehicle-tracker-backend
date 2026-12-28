package com.github.diogocerqueiralima.identity.service.infrastructure.adapters

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.identity.service.domain.model.certificate.CertificateSigningRequest
import com.github.diogocerqueiralima.identity.service.domain.ports.outbound.CertificateSigner
import com.github.diogocerqueiralima.identity.service.presentation.config.ApplicationURIs
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.AuthorityKeyIdentifier
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.CRLDistPoint
import org.bouncycastle.asn1.x509.DistributionPoint
import org.bouncycastle.asn1.x509.DistributionPointName
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.GeneralName
import org.bouncycastle.asn1.x509.GeneralNames
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.asn1.x509.SubjectKeyIdentifier
import org.bouncycastle.cert.CertIOException
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.openssl.jcajce.JcaPEMWriter
import org.bouncycastle.operator.OperatorCreationException
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.io.IOException
import java.io.StringWriter
import java.math.BigInteger
import java.security.KeyPair
import java.security.cert.X509Certificate
import java.time.Instant
import java.util.Date

private val log = LoggerFactory.getLogger(HardwareCertificateSigner::class.java)

/**
 * Signs certificates as the Certificate Authority.
 *
 * @property keyPair the key pair of the CA, whose private key stays in the TPM
 * @property caCertificate the certificate of the CA, which the issued certificates point back to
 * @property crlBaseUrl base URL of the CRL distribution point, without the CRL path
 */
@Component
class HardwareCertificateSigner(
    private val keyPair: KeyPair,
    private val caCertificate: X509Certificate,
    @Value("\${ca.crl.base-url}") private val crlBaseUrl: String
) : CertificateSigner {

    /**
     * {@inheritDoc}
     *
     * This method uses the CA's private key stored in a trusted module platform (TPM) to sign the certificate.
     */
    override fun sign(
        csr: CertificateSigningRequest, serialNumber: BigInteger,
        notBefore: Instant, notAfter: Instant
    ): String {

        try {

            // 1. Extract the public key and subject information from the certificate signing request
            val privateKey = keyPair.private
            val subject = csr.subject
            val extensionUtils = JcaX509ExtensionUtils()

            // 2. Build the X.509 certificate
            // 2.1 The issuer is the encoded subject of the CA certificate, as verifiers compare both names
            val certBuilder = JcaX509v3CertificateBuilder(
                X500Name.getInstance(caCertificate.subjectX500Principal.encoded),
                serialNumber,
                Date.from(notBefore),
                Date.from(notAfter),
                X500Name(subject.toString()),
                csr.publicKey
            )

            // 3. Add extensions to the certificate

            // 3.1 Basic Constraints: Not a CA

            certBuilder.addExtension(Extension.basicConstraints, true, BasicConstraints(false))
            certBuilder.addExtension(
                Extension.keyUsage, true, KeyUsage(KeyUsage.digitalSignature or KeyUsage.keyEncipherment)
            )

            // 3.2 Subject Alternative Name: Add the Common Name as an alternative name

            val names = arrayOf(GeneralName(GeneralName.rfc822Name, subject.commonName))
            certBuilder.addExtension(Extension.subjectAlternativeName, false, GeneralNames(names))

            // 3.3 Subject Key Identifier and Authority Key Identifier

            certBuilder.addExtension(
                Extension.subjectKeyIdentifier,
                false,
                extensionUtils.createSubjectKeyIdentifier(csr.publicKey)
            )

            certBuilder.addExtension(
                Extension.authorityKeyIdentifier, false, authorityKeyIdentifier(extensionUtils)
            )

            // 3.4 CRL Distribution Points: Add a placeholder CRL distribution point

            val distributionPoints = arrayOf(
                DistributionPoint(
                    DistributionPointName(
                        GeneralNames(
                            GeneralName(
                                GeneralName.uniformResourceIdentifier,
                                crlBaseUrl.trimEnd('/') + ApplicationURIs.CRL_DISTRIBUTION_POINT_URI
                            )
                        )
                    ),
                    null,
                    null
                )
            )

            certBuilder.addExtension(
                Extension.cRLDistributionPoints, false, CRLDistPoint(distributionPoints)
            )

            // 4. Sign the certificate using the CA's private key

            val signer = JcaContentSignerBuilder("SHA256withECDSA").build(privateKey)

            val holder = certBuilder.build(signer)

            // 5. Convert the certificate to PEM format and return the signed certificate

            val pem = convertToPem(holder)

            log.info("Certificate signed successfully for Subject={}", subject)
            return pem

        } catch (e: Exception) {

            when (e) {
                is CertIOException, is OperatorCreationException -> {
                    log.error("Error signing certificate", e)
                    throw OperationFailedException("Could not sign the certificate.")
                }
                else -> throw e
            }

        }

    }

    /**
     * Builds the identifier of the CA key. Verifiers look for a CA whose Subject Key Identifier is this value,
     * so it is copied from the CA certificate, or computed from its public key if it does not have one.
     *
     * @param extensionUtils the factory of the key identifiers
     * @return the Authority Key Identifier of the issued certificates
     */
    private fun authorityKeyIdentifier(extensionUtils: JcaX509ExtensionUtils): AuthorityKeyIdentifier {

        val extension = caCertificate.getExtensionValue(Extension.subjectKeyIdentifier.id)
            ?: return extensionUtils.createAuthorityKeyIdentifier(caCertificate.publicKey)

        val subjectKeyIdentifier = SubjectKeyIdentifier.getInstance(
            JcaX509ExtensionUtils.parseExtensionValue(extension)
        )

        return AuthorityKeyIdentifier(subjectKeyIdentifier.keyIdentifier)
    }

    /**
     * Converts an [X509CertificateHolder] to PEM format.
     *
     * @param holder the [X509CertificateHolder] to convert
     * @return the PEM-encoded certificate
     */
    private fun convertToPem(holder: X509CertificateHolder): String {

        try {

            val sw = StringWriter()

            JcaPEMWriter(sw).use { it.writeObject(holder) }

            return sw.toString()

        } catch (e: IOException) {
            log.error("Error converting certificate to PEM format", e)
            throw OperationFailedException("It was not possible to convert the certificate to PEM format.")
        }

    }

}
