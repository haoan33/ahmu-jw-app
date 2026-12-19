package com.haoan.ahmujw.core.auth

import com.haoan.ahmujw.core.network.WebVpnCodec
import java.net.URI

enum class RefreshTarget {
    JWWX,
    JWGL,
    KJYY
}

enum class SilentRefreshOutcome {
    REFRESHED,
    NEEDS_USER_LOGIN,
    FAILED
}

/**
 * Pure, unit-testable URL & DOM rules for AHMU's unified identity authentication
 * (CAS `sso.ahmu.edu.cn` + Keycloak `identity.ahmu.edu.cn` + WebVPN `webvpn.ahmu.edu.cn`).
 *
 * Fixed network policy:
 * - Mobile `jwwx` data endpoints always connect directly (no WebVPN).
 * - Desktop `jwgl` pages always route through WebVPN.
 */
object AuthFlowRules {
    const val WEBVPN_ENTRY_URL = "https://webvpn.ahmu.edu.cn/"
    const val JWGL_HOME_DIRECT_URL = "https://jwgl.ahmu.edu.cn/eams/homeExt.action"
    const val TEACHING_PLATFORM_URL = "https://mobile.ahmu.edu.cn/"
    const val KJYY_CAS_LOGIN_HTTPS_URL =
        "https://sso.ahmu.edu.cn/sso/login?service=https%3A%2F%2Fkjyy.ahmu.edu.cn%2Fv4%2Flogin%2Fcas"
    const val KJYY_CAS_LOGIN_HTTP_URL =
        "http://sso.ahmu.edu.cn/sso/login?service=https%3A%2F%2Fkjyy.ahmu.edu.cn%2Fv4%2Flogin%2Fcas"
    val JWGL_HOME_WEBVPN_URL: String = WebVpnCodec.encodeUrl(JWGL_HOME_DIRECT_URL)

    const val JWWX_OIDC_DIRECT_URL =
        "https://identity.ahmu.edu.cn/auth/realms/ahmu/protocol/openid-connect/auth" +
            "?client_id=shuwei-mobile" +
            "&redirect_uri=http%3A%2F%2Fjwwx.ahmu.edu.cn%2Fapp-ws%2Fws%2Fapp-service%2Foidc%2Findex" +
            "&state=oidc-index&scope=openid&response_type=code&login=true"

    val JWWX_OIDC_WEBVPN_URL: String = WebVpnCodec.encodeUrl(JWWX_OIDC_DIRECT_URL)

    const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    const val MOBILE_SAFARI_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"

    const val ANDROID_MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    /** Auto-clicks "从教学平台登录" on jwgl login wall. */
    const val JS_CLICK_LOCAL_LOGIN =
        "(function(){var a=document.querySelector('a[href*=\"localLogin.action\"]');if(a){a.click();return true;}return false;})();"

    /** Auto-clicks "统一身份认证登录" on Keycloak OIDC picker (`identity.ahmu.edu.cn`). */
    const val JS_CLICK_CAS_CLIENT =
        "(function(){var a=document.querySelector('a[href*=\"cas-client/login\"]');if(a){a.click();return true;}return false;})();"

    /**
     * Checks whether the current DOM is the actual AHMU CAS password + captcha login form
     * (`sso.ahmu.edu.cn/sso/login`), avoiding false positives on Keycloak's hidden password tab.
     */
    const val JS_IS_CAS_PASSWORD_WALL =
        "(function(){var p=document.querySelector('input#password, input[name=\"password\"]');var c=document.querySelector('input#validateCode, input[name=\"lt\"]');return Boolean(p && c);})();"

    fun extractSecretKey(url: String): String? {
        if (!url.contains("secretKey=")) return null
        val match = Regex("""secretKey=([^&#\s]+)""").find(url)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    /** Extracts the one-time `cas` code from `kjyy.ahmu.edu.cn/h5/index.html#/cas?cas=...`. */
    fun extractKjyyCasCode(url: String): String? {
        if (!url.contains("kjyy.ahmu.edu.cn", ignoreCase = true)) return null
        if (!url.contains("cas=")) return null
        val match = Regex("""[?&]cas=([^&#\s]+)""").find(url)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    /**
     * If WebVPN wraps a redirect heading to `jwwx.ahmu.edu.cn` (e.g. OIDC callback
     * `/app-ws/ws/app-service/oidc/index?code=...`), decodes it back to the direct
     * `http://jwwx.ahmu.edu.cn/...` URL so mobile `jwwx` always connects directly without VPN.
     */
    fun unwrapJwwxCallbackIfNeeded(url: String): String? {
        if (!url.contains(WebVpnCodec.WEBVPN_HOST, ignoreCase = true)) return null
        val decoded = runCatching { WebVpnCodec.decodeUrl(url) }.getOrNull() ?: return null
        if (decoded == url) return null
        val parsed = runCatching { URI(decoded) }.getOrNull() ?: return null
        val host = parsed.host?.lowercase() ?: return null
        if (host != "jwwx.ahmu.edu.cn") return null

        val scheme = (parsed.scheme ?: "http").lowercase()
        val port = parsed.port
        val portPart = if (port != -1 && !((scheme == "http" && port == 80) || (scheme == "https" && port == 443))) {
            ":$port"
        } else {
            ""
        }
        val path = parsed.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val query = parsed.rawQuery?.let { "?$it" } ?: ""
        val fragment = parsed.rawFragment?.let { "#$it" } ?: ""
        return "$scheme://$host$portPart$path$query$fragment"
    }

    fun isWebVpnUrl(url: String): Boolean =
        url.contains(WebVpnCodec.WEBVPN_HOST, ignoreCase = true)

    /**
     * Validates that a direct reachability probe to `jwgl.ahmu.edu.cn` actually reached AHMU's
     * campus network rather than being hijacked by a third-party Wi-Fi captive portal.
     */
    fun isDirectCampusProbeResponse(httpCode: Int, locationHeader: String?): Boolean {
        if (httpCode in 200..299) return true
        if (httpCode in 300..399) {
            val loc = locationHeader?.trim().orEmpty()
            if (loc.isEmpty() || loc.startsWith("/")) return true
            val host = runCatching { URI(loc).host?.lowercase() }.getOrNull().orEmpty()
            return host == "ahmu.edu.cn" || host.endsWith(".ahmu.edu.cn")
        }
        return false
    }

    fun isWebVpnPortalHomeUrl(url: String): Boolean {
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        if (!parsed.host.equals(WebVpnCodec.WEBVPN_HOST, ignoreCase = true)) return false
        val path = (parsed.rawPath ?: "/").trimEnd('/')
        return path.isEmpty() || path == "/portal" || path == "/index"
    }

    fun isJwglLoginWallUrl(url: String): Boolean =
        url.contains("NWJENWJNJC.action", ignoreCase = true) ||
            url.contains("/eams/login", ignoreCase = true)

    fun isKeycloakPickerUrl(url: String): Boolean =
        url.contains("/openid-connect/auth", ignoreCase = true)

    fun isJwglHomeUrl(url: String): Boolean =
        url.contains("/eams/homeExt.action", ignoreCase = true)

    fun isCasLoginWallUrl(url: String): Boolean =
        url.contains("/sso/login", ignoreCase = true) && !isKeycloakPickerUrl(url)

    fun isXAhmuPortalUrl(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull() ?: return false
        return host.equals("x.ahmu.edu.cn", ignoreCase = true)
    }
}
