package com.haoan.ahmujw.core.auth

import com.haoan.ahmujw.core.network.WebVpnCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFlowRulesTest {

    @Test
    fun `extractSecretKey parses query and hash fragment secretKey`() {
        val hashUrl = "http://jwwx.ahmu.edu.cn/app-web/#/oidc-app-login?secretKey=abc123XYZ_99&from=oidc"
        assertEquals("abc123XYZ_99", AuthFlowRules.extractSecretKey(hashUrl))

        val plainUrl = "http://jwwx.ahmu.edu.cn/app-web/login?secretKey=token-42"
        assertEquals("token-42", AuthFlowRules.extractSecretKey(plainUrl))

        assertNull(AuthFlowRules.extractSecretKey("http://jwwx.ahmu.edu.cn/app-web/#/tabs/home"))
    }

    @Test
    fun `unwrapJwwxCallbackIfNeeded decodes WebVPN-wrapped jwwx OIDC redirect back to direct URL`() {
        val directCallback =
            "http://jwwx.ahmu.edu.cn/app-ws/ws/app-service/oidc/index?state=oidc-index&code=demo-code-123"
        val wrapped = WebVpnCodec.encodeUrl(directCallback)

        assertEquals(directCallback, AuthFlowRules.unwrapJwwxCallbackIfNeeded(wrapped))
    }

    @Test
    fun `unwrapJwwxCallbackIfNeeded strips default port 80 and ignores non-jwwx WebVPN URLs`() {
        val directWithPort = "http://jwwx.ahmu.edu.cn:80/app-ws/ws/app-service/oidc/index?code=xyz"
        val wrapped = WebVpnCodec.encodeUrl(directWithPort)
        assertEquals(
            "http://jwwx.ahmu.edu.cn/app-ws/ws/app-service/oidc/index?code=xyz",
            AuthFlowRules.unwrapJwwxCallbackIfNeeded(wrapped)
        )

        // Desktop jwgl URL must remain under WebVPN (not unwrapped!)
        assertNull(AuthFlowRules.unwrapJwwxCallbackIfNeeded(AuthFlowRules.JWGL_HOME_WEBVPN_URL))
        assertNull(AuthFlowRules.unwrapJwwxCallbackIfNeeded(AuthFlowRules.JWWX_OIDC_WEBVPN_URL))
        assertNull(AuthFlowRules.unwrapJwwxCallbackIfNeeded(directWithPort))
    }

    @Test
    fun `login wall and portal URL classifiers distinguish CAS from Keycloak picker`() {
        val proxiedCas =
            "https://webvpn.ahmu.edu.cn/http/77726476706e69737468656265737421e3e44ed226386545300d8db9d6562d/sso/login?service=https%3A%2F%2Fwebvpn.ahmu.edu.cn%2Flogin%3Fcas_login%3Dtrue"
        val directCas = "http://sso.ahmu.edu.cn/sso/login?service=https%3A%2F%2Fidentity.ahmu.edu.cn%2F..."
        val keycloakPicker = AuthFlowRules.JWWX_OIDC_DIRECT_URL
        val proxiedKeycloak = AuthFlowRules.JWWX_OIDC_WEBVPN_URL

        assertTrue(AuthFlowRules.isCasLoginWallUrl(proxiedCas))
        assertTrue(AuthFlowRules.isCasLoginWallUrl(directCas))
        assertFalse(AuthFlowRules.isCasLoginWallUrl(keycloakPicker))
        assertFalse(AuthFlowRules.isCasLoginWallUrl(proxiedKeycloak))

        assertTrue(AuthFlowRules.isKeycloakPickerUrl(keycloakPicker))
        assertTrue(AuthFlowRules.isKeycloakPickerUrl(proxiedKeycloak))

        assertTrue(AuthFlowRules.isWebVpnPortalHomeUrl("https://webvpn.ahmu.edu.cn/"))
        assertTrue(AuthFlowRules.isWebVpnPortalHomeUrl("https://webvpn.ahmu.edu.cn"))
        assertFalse(AuthFlowRules.isWebVpnPortalHomeUrl(proxiedCas))
        assertFalse(AuthFlowRules.isWebVpnPortalHomeUrl(AuthFlowRules.JWGL_HOME_WEBVPN_URL))

        assertTrue(AuthFlowRules.isJwglHomeUrl(AuthFlowRules.JWGL_HOME_WEBVPN_URL))
        assertTrue(AuthFlowRules.isJwglHomeUrl(AuthFlowRules.JWGL_HOME_DIRECT_URL))
        assertTrue(AuthFlowRules.isWebVpnUrl(AuthFlowRules.JWGL_HOME_WEBVPN_URL))
        assertFalse(AuthFlowRules.isWebVpnUrl(AuthFlowRules.JWGL_HOME_DIRECT_URL))
        assertTrue(AuthFlowRules.isXAhmuPortalUrl("https://x.ahmu.edu.cn/"))
    }

    @Test
    fun `direct campus probe validates ahmu responses and rejects captive portals`() {
        assertTrue(AuthFlowRules.isDirectCampusProbeResponse(200, null))
        assertTrue(AuthFlowRules.isDirectCampusProbeResponse(302, "/eams/login.action"))
        assertTrue(AuthFlowRules.isDirectCampusProbeResponse(302, "https://jwgl.ahmu.edu.cn/eams/loginExt.action"))
        assertTrue(AuthFlowRules.isDirectCampusProbeResponse(302, "https://identity.ahmu.edu.cn/auth/realms/ahmu"))
        assertTrue(AuthFlowRules.isDirectCampusProbeResponse(302, "https://sso.ahmu.edu.cn/sso/login"))

        assertFalse(AuthFlowRules.isDirectCampusProbeResponse(302, "http://10.0.0.1/portal"))
        assertFalse(AuthFlowRules.isDirectCampusProbeResponse(302, "https://wifi-portal.example.com/login"))
        assertFalse(AuthFlowRules.isDirectCampusProbeResponse(502, null))
        assertFalse(AuthFlowRules.isDirectCampusProbeResponse(404, null))
    }
}
