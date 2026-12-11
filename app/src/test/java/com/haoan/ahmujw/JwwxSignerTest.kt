package com.haoan.ahmujw.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JwwxSignerTest {

    @Test
    fun `computeSign sorts keys alphabetically and hashes pipe-joined values`() {
        val params = mapOf(
            "token" to "demo-token",
            "biz_type_id" to "1",
            "kind" to "all"
        )
        val ts = 1797006947100L
        val rnd = 58023
        val secret = "demo-secret"

        // Sorted keys: biz_type_id, kind, token => "demo-secret|1|all|demo-token|1797006947100|58023"
        val expected = JwwxSigner.md5HexUpper("demo-secret|1|all|demo-token|1797006947100|58023")
        val actual = JwwxSigner.computeSign(params, secret, ts, rnd)

        assertEquals(32, actual.length)
        assertEquals(expected, actual)
    }

    @Test
    fun `buildSignedFormBody outputs sorted ampersand-prefixed pairs`() {
        val body = JwwxSigner.buildSignedFormBody(
            params = mapOf("secretKey" to "demo-key"),
            secret = JwwxSigner.DEFAULT_LOGIN_SECRET,
            timestampMs = 1700000000000L,
            randomInt = 12345
        )
        val expectedSign = JwwxSigner.computeSign(
            params = mapOf("secretKey" to "demo-key"),
            secret = JwwxSigner.DEFAULT_LOGIN_SECRET,
            timestampMs = 1700000000000L,
            randomInt = 12345
        )

        assertEquals(
            "&random=12345&secretKey=demo-key&sign=$expectedSign&timestamp=1700000000000",
            body
        )
        assertTrue(body.startsWith("&random="))
    }
}
