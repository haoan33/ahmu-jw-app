package com.haoan.ahmujw.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class WebVpnCodecTest {

    @Test
    fun `encodeUrl matches observed WebVPN jwgl proxy URL`() {
        val internal = "https://jwgl.ahmu.edu.cn/eams/homeExt.action"
        val expected =
            "https://webvpn.ahmu.edu.cn/https/77726476706e69737468656265737421fae046906931605d6b468ca88d1b203b/eams/homeExt.action"

        assertEquals(expected, WebVpnCodec.encodeUrl(internal))
    }

    @Test
    fun `decodeUrl restores original internal URL and query parameters`() {
        val original = "https://jwgl.ahmu.edu.cn/eams/schoolCalendar!search.action?semester.id=320"
        val encoded = WebVpnCodec.encodeUrl(original)
        val decoded = WebVpnCodec.decodeUrl(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun `encodeUrl preserves port and is idempotent`() {
        val original = "http://10.1.100.179:8080/portal/index"
        val encoded = WebVpnCodec.encodeUrl(original)
        assertEquals(encoded, WebVpnCodec.encodeUrl(encoded))
        assertEquals(original, WebVpnCodec.decodeUrl(encoded))
    }
}
