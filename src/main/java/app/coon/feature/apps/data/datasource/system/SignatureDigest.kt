package app.coon.feature.apps.data.datasource.system

import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.security.auth.x500.X500Principal

/** Hàm dùng chung cho chữ ký APK: SHA-256 hex, parse X.509, đọc CN — dùng bởi datasource và installer. */
internal object SignatureDigest {
    fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun certificate(bytes: ByteArray): X509Certificate? =
        runCatching {
            CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate
        }.getOrNull()

    fun cn(certificate: X509Certificate): String? =
        Regex("CN=([^,]+)").find(certificate.subjectX500Principal.getName(X500Principal.RFC2253))?.groupValues?.get(1)
}
