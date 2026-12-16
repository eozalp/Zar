package com.example.server

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.net.InetAddress
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

/**
 * Generates an on-device self-signed X.509 v3 RSA-2048 certificate using pure Java Security
 * + ASN.1 DER encoding (zero external crypto dependencies) for local Wi-Fi HTTPS sharing.
 */
object SelfSignedTlsHelper {

    @Volatile
    private var cachedContext: Pair<String, SSLContext>? = null

    @Synchronized
    fun createSslContext(lanIp: String): Result<SSLContext> = runCatching {
        cachedContext?.let { (ip, ctx) -> if (ip == lanIp) return@runCatching ctx }

        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048, SecureRandom())
        val keyPair = keyGen.generateKeyPair()

        val notBefore = Date(System.currentTimeMillis() - 86_400_000L)
        val notAfter = Date(System.currentTimeMillis() + 365L * 86_400_000L)
        val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)

        val sha256WithRsaAlgId = derSeq(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)), // sha256WithRSAEncryption
            derNull()
        )

        val cnAttr = derSeq(
            derOid(intArrayOf(2, 5, 4, 3)), // commonName
            derUtf8String("Zar Local ($lanIp)")
        )
        val nameDn = derSeq(derSet(cnAttr))

        val validity = derSeq(
            derUtcTime(notBefore),
            derUtcTime(notAfter)
        )

        // Build X.509 v3 SAN extension with IP address + DNS localhost
        val sanItems = ByteArrayOutputStream().apply {
            val ipBytes = runCatching { InetAddress.getByName(lanIp).address }.getOrNull()
            if (ipBytes != null && ipBytes.size == 4) {
                write(derTag(0x87, ipBytes)) // iPAddress [7]
            }
            write(derTag(0x82, "localhost".toByteArray(Charsets.US_ASCII))) // dNSName [2]
        }.toByteArray()

        val sanExtension = derSeq(
            derOid(intArrayOf(2, 5, 29, 17)), // subjectAltName
            derOctetString(derSeq(sanItems))
        )
        val extensionsExplicit = derTag(0xA3, derSeq(sanExtension))

        val tbsCert = derSeq(
            derTag(0xA0, derInteger(BigInteger.valueOf(2))), // v3 = 2
            derInteger(serial),
            sha256WithRsaAlgId,
            nameDn,
            validity,
            nameDn,
            keyPair.public.encoded,
            extensionsExplicit
        )

        val signature = Signature.getInstance("SHA256withRSA").apply {
            initSign(keyPair.private)
            update(tbsCert)
        }.sign()

        val certDer = derSeq(
            tbsCert,
            sha256WithRsaAlgId,
            derBitString(signature)
        )

        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate

        val pass = "zarlocal".toCharArray()
        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, pass)
            setKeyEntry("zar", keyPair.private, pass, arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, pass)
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, null, SecureRandom())
        }
        cachedContext = lanIp to sslContext
        sslContext
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        writeLength(out, content.size)
        out.write(content)
        return out.toByteArray()
    }

    private fun writeLength(out: ByteArrayOutputStream, len: Int) {
        when {
            len < 128 -> out.write(len)
            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }
            else -> {
                out.write(0x82)
                out.write((len shr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
    }

    private fun derSeq(vararg parts: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        parts.forEach { body.write(it) }
        return derTag(0x30, body.toByteArray())
    }

    private fun derSet(vararg parts: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        parts.forEach { body.write(it) }
        return derTag(0x31, body.toByteArray())
    }

    private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())

    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)

    private fun derOctetString(bytes: ByteArray): ByteArray = derTag(0x04, bytes)

    private fun derUtf8String(text: String): ByteArray = derTag(0x0C, text.toByteArray(Charsets.UTF_8))

    private fun derBitString(bytes: ByteArray): ByteArray {
        val content = ByteArray(bytes.size + 1)
        content[0] = 0
        System.arraycopy(bytes, 0, content, 1, bytes.size)
        return derTag(0x03, content)
    }

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derOid(nodes: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(nodes[0] * 40 + nodes[1])
        for (i in 2 until nodes.size) {
            var v = nodes[i]
            val stack = IntArray(8)
            var count = 0
            stack[count++] = v and 0x7F
            v = v ushr 7
            while (v > 0) {
                stack[count++] = (v and 0x7F) or 0x80
                v = v ushr 7
            }
            for (j in count - 1 downTo 0) {
                out.write(stack[j])
            }
        }
        return derTag(0x06, out.toByteArray())
    }
}
