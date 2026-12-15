package com.haoan.ahmujw.core.network

import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.core.storage.JwglSession
import com.haoan.ahmujw.core.storage.StoredCookie
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class SessionExpiredException(message: String) : IOException(message)

/**
 * Persistent in-memory + encrypted-store backed OkHttp CookieJar for `jwgl` & `webvpn`.
 */
class PersistentSessionCookieJar(
    private val sessionStore: EncryptedSessionStore
) : CookieJar {
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    @Volatile
    private var loadedFromStore = false

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        ensureLoaded()
        val host = url.host
        val list = cookieStore.getOrPut(host) { mutableListOf() }
        synchronized(list) {
            for (incoming in cookies) {
                list.removeAll { it.name == incoming.name && it.path == incoming.path }
                if (incoming.expiresAt > System.currentTimeMillis()) {
                    list.add(incoming)
                }
            }
        }
        persistAsyncSafe()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        ensureLoaded()
        val now = System.currentTimeMillis()
        val result = mutableListOf<Cookie>()
        cookieStore.values.forEach { list ->
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                list.filterTo(result) { it.matches(url) }
            }
        }
        return result
    }

    fun replaceAllFromWebView(rawCookies: List<StoredCookie>, useWebVpn: Boolean) {
        cookieStore.clear()
        for (item in rawCookies) {
            val cleanDomain = item.domain.trimStart('.')
            val builder = Cookie.Builder()
                .name(item.name)
                .value(item.value)
                .domain(cleanDomain)
                .path(item.path.ifBlank { "/" })
                .expiresAt(item.expiresAtMs)
            if (item.secure) builder.secure()
            if (item.httpOnly) builder.httpOnly()
            val built = builder.build()
            cookieStore.getOrPut(cleanDomain) { mutableListOf() }.add(built)
        }
        loadedFromStore = true
        runBlocking {
            sessionStore.saveJwglSession(JwglSession(cookies = rawCookies, useWebVpn = useWebVpn))
        }
    }

    fun clearAll() {
        synchronized(this) {
            cookieStore.clear()
            loadedFromStore = false
        }
    }

    private fun ensureLoaded() {
        if (loadedFromStore) return
        synchronized(this) {
            if (loadedFromStore) return
            val stored = runBlocking { sessionStore.loadJwglSession() }
            stored?.cookies?.forEach { item ->
                val cleanDomain = item.domain.trimStart('.')
                val builder = Cookie.Builder()
                    .name(item.name)
                    .value(item.value)
                    .domain(cleanDomain)
                    .path(item.path.ifBlank { "/" })
                    .expiresAt(item.expiresAtMs)
                if (item.secure) builder.secure()
                if (item.httpOnly) builder.httpOnly()
                cookieStore.getOrPut(cleanDomain) { mutableListOf() }.add(builder.build())
            }
            loadedFromStore = true
        }
    }

    private fun persistAsyncSafe() {
        val snapshot = mutableListOf<StoredCookie>()
        cookieStore.values.forEach { list ->
            synchronized(list) {
                list.forEach { c ->
                    snapshot.add(
                        StoredCookie(
                            name = c.name,
                            value = c.value,
                            domain = c.domain,
                            path = c.path,
                            expiresAtMs = c.expiresAt,
                            secure = c.secure,
                            httpOnly = c.httpOnly
                        )
                    )
                }
            }
        }
        runBlocking {
            val prev = sessionStore.loadJwglSession()
            sessionStore.saveJwglSession(
                JwglSession(cookies = snapshot, useWebVpn = prev?.useWebVpn ?: true)
            )
        }
    }
}

/**
 * Dual-channel HTTP client supporting mobile `jwwx` JSON endpoints and desktop `jwgl` HTML pages
 * (automatically translating URLs via [WebVpnCodec] when off-campus).
 */
class AhmuHttpClient(
    private val sessionStore: EncryptedSessionStore,
    val cookieJar: PersistentSessionCookieJar = PersistentSessionCookieJar(sessionStore)
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val campusProbeClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(2000, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    private var lastCampusProbeAtMs: Long = 0L

    @Volatile
    private var lastCampusProbeResult: Boolean = false

    /**
     * Permission-free campus network check: sends a tiny 1.5s probe directly to `jwgl.ahmu.edu.cn`
     * without requesting location or Wi-Fi SSID permissions. Cached briefly to avoid redundant hits.
     */
    fun isCampusJwglReachable(forceRefresh: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!forceRefresh && lastCampusProbeAtMs > 0L && (now - lastCampusProbeAtMs) < CAMPUS_PROBE_CACHE_MS) {
            return lastCampusProbeResult
        }
        val directProbeUrl = com.haoan.ahmujw.core.auth.AuthFlowRules.JWGL_HOME_DIRECT_URL
        val reachable = runCatching {
            val headReq = Request.Builder()
                .url(directProbeUrl)
                .header("User-Agent", DESKTOP_CHROME_UA)
                .head()
                .build()
            campusProbeClient.newCall(headReq).execute().use { resp ->
                if (resp.code == 405) {
                    val getReq = Request.Builder()
                        .url(directProbeUrl)
                        .header("User-Agent", DESKTOP_CHROME_UA)
                        .get()
                        .build()
                    campusProbeClient.newCall(getReq).execute().use { getResp ->
                        com.haoan.ahmujw.core.auth.AuthFlowRules.isDirectCampusProbeResponse(
                            getResp.code,
                            getResp.header("Location")
                        )
                    }
                } else {
                    com.haoan.ahmujw.core.auth.AuthFlowRules.isDirectCampusProbeResponse(
                        resp.code,
                        resp.header("Location")
                    )
                }
            }
        }.getOrDefault(false)
        lastCampusProbeResult = reachable
        lastCampusProbeAtMs = System.currentTimeMillis()
        return reachable
    }

    fun postJwwxForm(url: String, token: String, signedFormBody: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_SAFARI_UA)
            .header("Accept", "application/json, text/plain, */*")
            .header("Referer", JWWX_REFERER)
            .header("Origin", JWWX_ORIGIN)
            .header("token", token)
            .post(signedFormBody.toRequestBody(FORM_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("jwwx HTTP ${response.code} for $url")
            }
            return response.body?.string() ?: throw IOException("Empty jwwx response for $url")
        }
    }

    fun getJwglHtml(eamsPath: String, useWebVpn: Boolean = true): String {
        val cleanPath = if (eamsPath.startsWith("/")) eamsPath else "/$eamsPath"
        val directUrl = "$JWGL_ORIGIN$cleanPath"
        val targetUrl = if (useWebVpn) WebVpnCodec.encodeUrl(directUrl) else directUrl

        val request = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            val html = response.body?.string().orEmpty()
            if (isJwglLoginRedirect(finalUrl, html)) {
                throw SessionExpiredException("电脑版教务或 WebVPN 会话已过期，请重新登录")
            }
            if (!response.isSuccessful) {
                throw IOException("jwgl HTTP ${response.code} for $targetUrl")
            }
            return html
        }
    }

    private fun isJwglLoginRedirect(finalUrl: String, html: String): Boolean {
        if (finalUrl.contains("/sso/login", ignoreCase = true) ||
            finalUrl.contains("NWJENWJNJC.action", ignoreCase = true) ||
            finalUrl.contains("/eams/login", ignoreCase = true) ||
            finalUrl.contains("/localLogin.action", ignoreCase = true) ||
            finalUrl.contains("/openid-connect/auth", ignoreCase = true) ||
            finalUrl.contains("${WebVpnCodec.WEBVPN_HOST}/login", ignoreCase = true)
        ) {
            return true
        }
        return html.contains("统一身份认证") && html.contains("账号密码登录")
    }

    companion object {
        const val JWWX_ORIGIN = "http://jwwx.ahmu.edu.cn"
        const val JWWX_REFERER = "http://jwwx.ahmu.edu.cn/app-web/"
        const val JWWX_API_BASE = "http://jwwx.ahmu.edu.cn/app-ws/ws/app-service"
        const val JWGL_ORIGIN = "https://jwgl.ahmu.edu.cn"
        private const val CAMPUS_PROBE_CACHE_MS = 12_000L

        private const val MOBILE_SAFARI_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        private const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
    }
}
