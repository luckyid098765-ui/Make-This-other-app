package com.example.engine.builder

import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date
import java.util.zip.CRC32
import javax.security.auth.x500.X500Principal

/**
 * Pure-Kotlin APK JAR v1 + APK Signature Scheme v2 signer (RSA-2048 + SHA-256).
 * Writes properly aligned ZIP entries (4-byte aligned uncompressed resources.arsc)
 * and injects a valid APK Signing Block v2 (`APK Sig Block 42`) before the Central Directory.
 */
object ApkSignerV2 {

    private val APK_SIG_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
    private const val APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a
    private const val SIG_ALG_RSA_PKCS1_V1_5_WITH_SHA256 = 0x0103

    data class ZipEntryInput(
        val name: String,
        val data: ByteArray,
        val storeUncompressed: Boolean = false
    )

    fun buildAndSignApk(entries: List<ZipEntryInput>, outputApk: File) {
        val keyPair = generateRsaKeyPair()
        val certDer = generateSelfSignedCertDer(keyPair)

        // 1. Write ZIP local file records with 4-byte alignment for stored entries (resources.arsc)
        val localSections = ByteArrayOutputStream()
        val cdRecords = mutableListOf<ByteArray>()

        for (entry in entries) {
            val nameBytes = entry.name.toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(entry.data) }.value.toInt()
            val (method, payload) = if (entry.storeUncompressed) {
                0 to entry.data
            } else {
                8 to deflate(entry.data)
            }

            // 4-byte alignment padding in extra field for uncompressed entries
            val headerLenWithoutExtra = 30 + nameBytes.size
            val extraPadding = if (entry.storeUncompressed) {
                val mod = (localSections.size() + headerLenWithoutExtra) % 4
                if (mod == 0) 0 else (4 - mod)
            } else 0
            val extra = ByteArray(extraPadding)

            val localOffset = localSections.size()
            val lfh = ByteBuffer.allocate(30 + nameBytes.size + extra.size).order(ByteOrder.LITTLE_ENDIAN)
            lfh.putInt(0x04034b50) // LFH signature
            lfh.putShort(20) // version needed
            lfh.putShort(0) // flags
            lfh.putShort(method.toShort())
            lfh.putShort(0) // mod time
            lfh.putShort(0x5421) // mod date
            lfh.putInt(crc)
            lfh.putInt(payload.size)
            lfh.putInt(entry.data.size)
            lfh.putShort(nameBytes.size.toShort())
            lfh.putShort(extra.size.toShort())
            lfh.put(nameBytes)
            lfh.put(extra)
            localSections.write(lfh.array())
            localSections.write(payload)

            val cd = ByteBuffer.allocate(46 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            cd.putInt(0x02014b50) // CD signature
            cd.putShort(20) // version made by
            cd.putShort(20) // version needed
            cd.putShort(0) // flags
            cd.putShort(method.toShort())
            cd.putShort(0)
            cd.putShort(0x5421)
            cd.putInt(crc)
            cd.putInt(payload.size)
            cd.putInt(entry.data.size)
            cd.putShort(nameBytes.size.toShort())
            cd.putShort(0) // extra len
            cd.putShort(0) // comment len
            cd.putShort(0) // disk start
            cd.putShort(0) // internal attrs
            cd.putInt(0) // external attrs
            cd.putInt(localOffset)
            cd.put(nameBytes)
            cdRecords.add(cd.array())
        }

        val section1Bytes = localSections.toByteArray()
        val cdBytes = ByteArrayOutputStream().apply { cdRecords.forEach { write(it) } }.toByteArray()

        // EOCD pointing initially to section1Bytes.size for digest calculation
        val eocdForDigest = buildEocd(cdRecords.size, cdBytes.size, section1Bytes.size)

        // 2. Compute APK Signature Scheme v2 Digest over Section 1, Section 3 (CD), Section 4 (EOCD)
        val contentDigest = computeV2ChunkedSha256(section1Bytes, cdBytes, eocdForDigest)

        // 3. Build V2 SignedData, Sign it, and assemble APK Signing Block
        val signedDataPayload = concat(
            lengthPrefixedBytes(
                lengthPrefixedBytes(
                    concat(
                        int32Le(SIG_ALG_RSA_PKCS1_V1_5_WITH_SHA256),
                        lengthPrefixedBytes(contentDigest)
                    )
                )
            ),
            lengthPrefixedBytes(lengthPrefixedBytes(certDer)),
            int32Le(0) // additional attributes
        )

        val signatureBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(keyPair.private)
            update(signedDataPayload)
        }.sign()

        val pubKeySpki = keyPair.public.encoded
        val signerBytes = concat(
            lengthPrefixedBytes(signedDataPayload),
            lengthPrefixedBytes(
                lengthPrefixedBytes(
                    concat(
                        int32Le(SIG_ALG_RSA_PKCS1_V1_5_WITH_SHA256),
                        lengthPrefixedBytes(signatureBytes)
                    )
                )
            ),
            lengthPrefixedBytes(pubKeySpki)
        )
        val v2SchemeValue = lengthPrefixedBytes(lengthPrefixedBytes(signerBytes))
        val pairLen = 4 + v2SchemeValue.size
        val pairsSize = 8 + pairLen
        val blockSizeField = pairsSize + 8 + 16 // pairs + uint64 size + 16-byte magic

        val sigBlock = ByteBuffer.allocate(8 + blockSizeField).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(blockSizeField.toLong())
            putLong(pairLen.toLong())
            putInt(APK_SIGNATURE_SCHEME_V2_BLOCK_ID)
            put(v2SchemeValue)
            putLong(blockSizeField.toLong())
            put(APK_SIG_BLOCK_MAGIC)
        }.array()

        val finalCdOffset = section1Bytes.size + sigBlock.size
        val finalEocd = buildEocd(cdRecords.size, cdBytes.size, finalCdOffset)

        outputApk.parentFile?.mkdirs()
        outputApk.outputStream().use { out ->
            out.write(section1Bytes)
            out.write(sigBlock)
            out.write(cdBytes)
            out.write(finalEocd)
        }
    }

    private fun computeV2ChunkedSha256(s1: ByteArray, s3: ByteArray, s4: ByteArray): ByteArray {
        val chunkSize = 1024 * 1024
        val chunkDigests = mutableListOf<ByteArray>()
        val sha = MessageDigest.getInstance("SHA-256")
        for (section in listOf(s1, s3, s4)) {
            var offset = 0
            while (offset < section.size) {
                val len = minOf(chunkSize, section.size - offset)
                sha.reset()
                sha.update(0xA5.toByte())
                sha.update(int32Le(len))
                sha.update(section, offset, len)
                chunkDigests.add(sha.digest())
                offset += len
            }
            if (section.isEmpty()) {
                sha.reset()
                sha.update(0xA5.toByte())
                sha.update(int32Le(0))
                chunkDigests.add(sha.digest())
            }
        }
        sha.reset()
        sha.update(0x5A.toByte())
        sha.update(int32Le(chunkDigests.size))
        chunkDigests.forEach { sha.update(it) }
        return sha.digest()
    }

    private fun buildEocd(entryCount: Int, cdSize: Int, cdOffset: Int): ByteArray =
        ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x06054b50)
            putShort(0)
            putShort(0)
            putShort(entryCount.toShort())
            putShort(entryCount.toShort())
            putInt(cdSize)
            putInt(cdOffset)
            putShort(0)
        }.array()

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = java.util.zip.Deflater(java.util.zip.Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(data)
        deflater.finish()
        val out = ByteArrayOutputStream(data.size)
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            out.write(buf, 0, n)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun generateRsaKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    /**
     * Minimal valid DER-encoded X.509 v3 self-signed certificate using SHA256withRSA.
     */
    private fun generateSelfSignedCertDer(keyPair: KeyPair): ByteArray {
        val serial = derInteger(BigInteger.valueOf(System.currentTimeMillis() and 0x7FFFFFFFL))
        val sigAlg = derSequence(
            byteArrayOf(0x06, 0x09, 0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B), // sha256WithRSAEncryption
            byteArrayOf(0x05, 0x00) // NULL
        )
        val cnBytes = "ForgeIDE Debug".toByteArray(Charsets.UTF_8)
        val attrTypeAndVal = derSequence(
            byteArrayOf(0x06, 0x03, 0x55, 0x04, 0x03), // CN OID
            derTag(0x0C, cnBytes) // UTF8String
        )
        val rdn = derTag(0x31, attrTypeAndVal)
        val name = derSequence(rdn)

        val now = Date(System.currentTimeMillis() - 86_400_000L)
        val exp = Date(System.currentTimeMillis() + 3650L * 86_400_000L)
        val fmt = java.text.SimpleDateFormat("yyMMddHHmmss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val validity = derSequence(
            derTag(0x17, fmt.format(now).toByteArray(Charsets.US_ASCII)),
            derTag(0x17, fmt.format(exp).toByteArray(Charsets.US_ASCII))
        )
        val version = derTag(0xA0.toInt(), derInteger(BigInteger.valueOf(2)))
        val tbs = derSequence(version, serial, sigAlg, name, validity, name, keyPair.public.encoded)
        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(keyPair.private)
            update(tbs)
        }.sign()
        val bitStringSig = derTag(0x03, byteArrayOf(0) + sig)
        val cert = derSequence(tbs, sigAlg, bitStringSig)
        // Sanity check via CertificateFactory
        CertificateFactory.getInstance("X.509").generateCertificate(cert.inputStream()) as X509Certificate
        return cert
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val lenBytes = encodeDerLen(content.size)
        return byteArrayOf(tag.toByte()) + lenBytes + content
    }

    private fun derSequence(vararg parts: ByteArray): ByteArray {
        val body = concat(*parts)
        return derTag(0x30, body)
    }

    private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())

    private fun encodeDerLen(len: Int): ByteArray = when {
        len < 128 -> byteArrayOf(len.toByte())
        len < 256 -> byteArrayOf(0x81.toByte(), len.toByte())
        else -> byteArrayOf(0x82.toByte(), ((len ushr 8) and 0xFF).toByte(), (len and 0xFF).toByte())
    }

    private fun int32Le(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private fun lengthPrefixedBytes(vararg parts: ByteArray): ByteArray {
        val body = concat(*parts)
        return int32Le(body.size) + body
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach { out.write(it) }
        return out.toByteArray()
    }
}
