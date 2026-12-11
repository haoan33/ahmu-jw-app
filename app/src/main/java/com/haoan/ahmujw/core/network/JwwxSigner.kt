package com.haoan.ahmujw.core.network

import java.security.MessageDigest
import kotlin.random.Random

/**
 * Generates MD5 request signatures and sorted form bodies required by the
 * `jwwx.ahmu.edu.cn/app-ws/ws/app-service/` API.
 */
object JwwxSigner {
    const val DEFAULT_LOGIN_SECRET = "supwisdom_eams_app_secret"

    /**
     * Computes uppercase MD5 over:
     * `secret + "|" + sortedParamValuesJoinedByPipe + "|" + timestamp + "|" + random`.
     */
    fun computeSign(
        params: Map<String, String>,
        secret: String,
        timestampMs: Long,
        randomInt: Int
    ): String {
        val sb = StringBuilder(secret).append('|')
        params.keys.sorted().forEach { key ->
            sb.append(params[key].orEmpty()).append('|')
        }
        sb.append(timestampMs).append('|').append(randomInt)
        return md5HexUpper(sb.toString())
    }

    /**
     * Builds the exact `&key=value` sorted form-urlencoded payload expected by `jwwx`,
     * automatically attaching `sign`, `timestamp`, and `random`.
     */
    fun buildSignedFormBody(
        params: Map<String, String>,
        secret: String,
        timestampMs: Long = System.currentTimeMillis(),
        randomInt: Int = Random.nextInt(0, 100_000)
    ): String {
        val signedParams = LinkedHashMap<String, String>(params.size + 3)
        signedParams.putAll(params)
        signedParams["sign"] = computeSign(params, secret, timestampMs, randomInt)
        signedParams["timestamp"] = timestampMs.toString()
        signedParams["random"] = randomInt.toString()

        val sb = StringBuilder()
        signedParams.keys.sorted().forEach { key ->
            sb.append('&').append(key).append('=').append(signedParams[key].orEmpty())
        }
        return sb.toString()
    }

    internal fun md5HexUpper(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val v = byte.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    private const val HEX_CHARS = "0123456789ABCDEF"
}
