package com.haoan.ahmujw.core.network

import java.net.URI
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Encodes and decodes internal `ahmu.edu.cn` URLs to/from `webvpn.ahmu.edu.cn`
 * proxy paths using WrdVPN's 128-bit AES-CFB host encryption.
 */
object WebVpnCodec {
    const val WEBVPN_HOST = "webvpn.ahmu.edu.cn"
    const val WEBVPN_ORIGIN = "https://$WEBVPN_HOST"
    private const val KEY_AND_IV_TEXT = "wrdvpnisthebest!"
    private val KEY_BYTES = KEY_AND_IV_TEXT.toByteArray(Charsets.US_ASCII)
    private val IV_HEX = KEY_BYTES.toHexLower()

    /**
     * Converts an internal URL (e.g. `https://jwgl.ahmu.edu.cn/eams/myPlan.action`)
     * into its WebVPN proxy URL (`https://webvpn.ahmu.edu.cn/https/<hex>/eams/myPlan.action`).
     * URLs already pointing to [WEBVPN_HOST] are returned unchanged.
     */
    fun encodeUrl(rawUrl: String): String {
        val uri = URI(rawUrl)
        val host = uri.host ?: return rawUrl
        if (host.equals(WEBVPN_HOST, ignoreCase = true)) return rawUrl

        val scheme = (uri.scheme ?: "https").lowercase()
        val portPart = if (uri.port != -1) "-${uri.port}" else ""
        val encryptedHost = aes128CfbEncrypt(host.toByteArray(Charsets.UTF_8)).toHexLower()
        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        val fragment = uri.rawFragment?.let { "#$it" } ?: ""
        return "$WEBVPN_ORIGIN/$scheme$portPart/$IV_HEX$encryptedHost$path$query$fragment"
    }

    /**
     * Restores a WebVPN proxy URL back to its original internal URL.
     * Non-WebVPN URLs are returned unchanged.
     */
    fun decodeUrl(webVpnUrl: String): String {
        val uri = URI(webVpnUrl)
        if (!uri.host.equals(WEBVPN_HOST, ignoreCase = true)) return webVpnUrl

        val rawPath = uri.rawPath ?: return webVpnUrl
        val segments = rawPath.trimStart('/').split('/', limit = 3)
        if (segments.size < 2) return webVpnUrl

        val protoParts = segments[0].split('-', limit = 2)
        val scheme = protoParts[0]
        val portSuffix = if (protoParts.size == 2) ":${protoParts[1]}" else ""
        val token = segments[1]
        if (token.length <= 32) return webVpnUrl

        val ivHex = token.substring(0, 32)
        val cipherHex = token.substring(32)
        val ivBytes = ivHex.hexToBytes()
        val cipherBytes = cipherHex.hexToBytes()
        val host = String(aes128CfbDecrypt(cipherBytes, ivBytes), Charsets.UTF_8)
        val restPath = if (segments.size == 3) "/${segments[2]}" else "/"
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        val fragment = uri.rawFragment?.let { "#$it" } ?: ""
        return "$scheme://$host$portSuffix$restPath$query$fragment"
    }

    /**
     * Implements 128-bit CFB using AES/ECB/NoPadding so behavior is identical across
     * all JVM and Android security providers regardless of CFB8/CFB128 defaults.
     */
    private fun aes128CfbEncrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(KEY_BYTES, "AES"))
        val feedback = KEY_BYTES.copyOf()
        val out = ByteArray(plain.size)
        var offset = 0
        while (offset < plain.size) {
            val keystream = cipher.doFinal(feedback)
            val blockLen = minOf(16, plain.size - offset)
            for (i in 0 until blockLen) {
                out[offset + i] = (plain[offset + i].toInt() xor keystream[i].toInt()).toByte()
            }
            if (blockLen == 16) {
                System.arraycopy(out, offset, feedback, 0, 16)
            }
            offset += blockLen
        }
        return out
    }

    private fun aes128CfbDecrypt(cipherBytes: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(KEY_BYTES, "AES"))
        val feedback = iv.copyOf(16)
        val out = ByteArray(cipherBytes.size)
        var offset = 0
        while (offset < cipherBytes.size) {
            val keystream = cipher.doFinal(feedback)
            val blockLen = minOf(16, cipherBytes.size - offset)
            for (i in 0 until blockLen) {
                out[offset + i] = (cipherBytes[offset + i].toInt() xor keystream[i].toInt()).toByte()
            }
            if (blockLen == 16) {
                System.arraycopy(cipherBytes, offset, feedback, 0, 16)
            }
            offset += blockLen
        }
        return out
    }

    private fun ByteArray.toHexLower(): String =
        joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Hex string must have even length" }
        return ByteArray(length / 2) { idx ->
            substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }
}
