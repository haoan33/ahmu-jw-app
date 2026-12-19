package com.haoan.ahmujw.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.core.auth.RefreshTarget
import com.haoan.ahmujw.core.auth.SilentRefreshOutcome
import com.haoan.ahmujw.core.network.AhmuHttpClient
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.core.storage.JwglSession
import com.haoan.ahmujw.core.storage.KjyySession
import com.haoan.ahmujw.core.storage.StoredCookie
import com.haoan.ahmujw.data.remote.jwwx.JwwxApiService
import com.haoan.ahmujw.data.remote.kjyy.KjyyApiService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Headless background WebView refresher.
 *
 * When a short-lived `jwwx` token or `jwgl`/WebVPN cookie expires while the long-lived
 * AHMU Unified Identity Auth (CAS) session in Android's WebView CookieManager is still valid,
 * this refresher silently navigates through the auto-redirect chain and renews credentials
 * with zero UI interruption. Only when the CAS password/captcha wall is actually encountered
 * does it report [SilentRefreshOutcome.NEEDS_USER_LOGIN].
 */
class SilentAuthRefresher(
    private val context: Context,
    private val sessionStore: EncryptedSessionStore,
    private val httpClient: AhmuHttpClient,
    private val jwwxApi: JwwxApiService,
    private val kjyyApi: KjyyApiService? = null
) {
    private val singleFlightMutex = Mutex()

    @Volatile
    private var lastJwwxNeedsLoginAtMs: Long = 0L

    @Volatile
    private var lastJwglNeedsLoginAtMs: Long = 0L

    @Volatile
    private var lastKjyyNeedsLoginAtMs: Long = 0L

    fun resetNeedsLoginCooldown() {
        lastJwwxNeedsLoginAtMs = 0L
        lastJwglNeedsLoginAtMs = 0L
        lastKjyyNeedsLoginAtMs = 0L
    }

    suspend fun clearWebViewSessionData() {
        resetNeedsLoginCooldown()
        withContext(Dispatchers.Main) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    suspend fun refresh(target: RefreshTarget): SilentRefreshOutcome = singleFlightMutex.withLock {
        val now = System.currentTimeMillis()
        val lastAt = when (target) {
            RefreshTarget.JWWX -> lastJwwxNeedsLoginAtMs
            RefreshTarget.JWGL -> lastJwglNeedsLoginAtMs
            RefreshTarget.KJYY -> lastKjyyNeedsLoginAtMs
        }
        if (lastAt > 0L && (now - lastAt) < NEEDS_LOGIN_COOLDOWN_MS) {
            return@withLock SilentRefreshOutcome.NEEDS_USER_LOGIN
        }

        val outcome = when (target) {
            RefreshTarget.JWGL -> refreshJwglAutoRoute()
            RefreshTarget.JWWX -> refreshJwwxWithFallback()
            RefreshTarget.KJYY -> refreshKjyyViaCas()
        }

        when (outcome) {
            SilentRefreshOutcome.REFRESHED -> {
                when (target) {
                    RefreshTarget.JWWX -> lastJwwxNeedsLoginAtMs = 0L
                    RefreshTarget.JWGL -> lastJwglNeedsLoginAtMs = 0L
                    RefreshTarget.KJYY -> lastKjyyNeedsLoginAtMs = 0L
                }
            }
            SilentRefreshOutcome.NEEDS_USER_LOGIN -> {
                val ts = System.currentTimeMillis()
                when (target) {
                    RefreshTarget.JWWX -> lastJwwxNeedsLoginAtMs = ts
                    RefreshTarget.JWGL -> lastJwglNeedsLoginAtMs = ts
                    RefreshTarget.KJYY -> lastKjyyNeedsLoginAtMs = ts
                }
            }
            SilentRefreshOutcome.FAILED -> Unit
        }
        outcome
    }

    private suspend fun refreshJwglAutoRoute(): SilentRefreshOutcome {
        val onCampus = withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable() }
        return if (onCampus) {
            refreshJwglDirect()
        } else {
            refreshJwglViaWebVpn()
        }
    }

    private suspend fun refreshJwglDirect(): SilentRefreshOutcome {
        val cookiesResult = runHeadlessFlow<List<StoredCookie>>(
            startUrl = AuthFlowRules.JWGL_HOME_DIRECT_URL,
            userAgent = AuthFlowRules.DESKTOP_CHROME_UA,
            timeoutMs = FLOW_TIMEOUT_MS,
            onShouldOverride = { _, _ -> false },
            onUrlVisited = { _, _ -> null },
            onPageFinished = { view, url, finishWithSuccess, finishWithNeedsLogin ->
                when {
                    AuthFlowRules.isJwglHomeUrl(url) -> {
                        val cookies = collectAuthCookies()
                        if (cookies.isNotEmpty()) {
                            finishWithSuccess(cookies)
                        }
                    }
                    AuthFlowRules.isJwglLoginWallUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_CLICK_LOCAL_LOGIN, null)
                    }
                    AuthFlowRules.isKeycloakPickerUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                    }
                    AuthFlowRules.isCasLoginWallUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_IS_CAS_PASSWORD_WALL) { raw ->
                            if (raw?.trim() == "true") {
                                finishWithNeedsLogin()
                            }
                        }
                    }
                }
            }
        )

        return when (cookiesResult) {
            is HeadlessResult.Success -> {
                httpClient.cookieJar.replaceAllFromWebView(cookiesResult.data, useWebVpn = false)
                sessionStore.saveJwglSession(JwglSession(cookies = cookiesResult.data, useWebVpn = false))
                SilentRefreshOutcome.REFRESHED
            }
            HeadlessResult.NeedsUserLogin -> SilentRefreshOutcome.NEEDS_USER_LOGIN
            HeadlessResult.Failed -> SilentRefreshOutcome.FAILED
        }
    }

    private suspend fun refreshJwglViaWebVpn(): SilentRefreshOutcome {
        val cookiesResult = runHeadlessFlow<List<StoredCookie>>(
            startUrl = AuthFlowRules.JWGL_HOME_WEBVPN_URL,
            userAgent = AuthFlowRules.DESKTOP_CHROME_UA,
            timeoutMs = FLOW_TIMEOUT_MS,
            onShouldOverride = { _, _ -> false },
            onUrlVisited = { _, _ -> null },
            onPageFinished = { view, url, finishWithSuccess, finishWithNeedsLogin ->
                when {
                    AuthFlowRules.isJwglHomeUrl(url) -> {
                        val cookies = collectAuthCookies()
                        if (cookies.isNotEmpty()) {
                            finishWithSuccess(cookies)
                        }
                    }
                    AuthFlowRules.isWebVpnPortalHomeUrl(url) -> {
                        view.loadUrl(AuthFlowRules.JWGL_HOME_WEBVPN_URL)
                    }
                    AuthFlowRules.isJwglLoginWallUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_CLICK_LOCAL_LOGIN, null)
                    }
                    AuthFlowRules.isKeycloakPickerUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                    }
                    AuthFlowRules.isCasLoginWallUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_IS_CAS_PASSWORD_WALL) { raw ->
                            if (raw?.trim() == "true") {
                                finishWithNeedsLogin()
                            }
                        }
                    }
                }
            }
        )

        return when (cookiesResult) {
            is HeadlessResult.Success -> {
                httpClient.cookieJar.replaceAllFromWebView(cookiesResult.data, useWebVpn = true)
                sessionStore.saveJwglSession(JwglSession(cookies = cookiesResult.data, useWebVpn = true))
                SilentRefreshOutcome.REFRESHED
            }
            HeadlessResult.NeedsUserLogin -> SilentRefreshOutcome.NEEDS_USER_LOGIN
            HeadlessResult.Failed -> SilentRefreshOutcome.FAILED
        }
    }

    private suspend fun refreshJwwxWithFallback(): SilentRefreshOutcome {
        // Primary path: direct AHMU Unified Identity Auth (Keycloak + CAS) — durable long-lived
        // session without relying on short-lived WebVPN tickets.
        val primary = captureJwwxSecretKey(startUrl = AuthFlowRules.JWWX_OIDC_DIRECT_URL)
        if (primary is HeadlessResult.Success) {
            return exchangeAndPersistJwwx(primary.data)
        }

        // Secondary fallback: if the user signed in via WebVPN (e.g. from StudyPlan/Elective)
        // and WebVPN happens to hold an active session, try the WebVPN-proxied OIDC path too.
        val fallback = captureJwwxSecretKey(startUrl = AuthFlowRules.JWWX_OIDC_WEBVPN_URL)
        return when (fallback) {
            is HeadlessResult.Success -> exchangeAndPersistJwwx(fallback.data)
            HeadlessResult.NeedsUserLogin -> SilentRefreshOutcome.NEEDS_USER_LOGIN
            HeadlessResult.Failed -> {
                if (primary == HeadlessResult.NeedsUserLogin) SilentRefreshOutcome.NEEDS_USER_LOGIN
                else SilentRefreshOutcome.FAILED
            }
        }
    }

    private suspend fun captureJwwxSecretKey(startUrl: String): HeadlessResult<String> {
        return runHeadlessFlow(
            startUrl = startUrl,
            userAgent = AuthFlowRules.MOBILE_SAFARI_UA,
            timeoutMs = FLOW_TIMEOUT_MS,
            onShouldOverride = { view, url ->
                val unwrapped = AuthFlowRules.unwrapJwwxCallbackIfNeeded(url)
                if (unwrapped != null) {
                    view.loadUrl(unwrapped)
                    true
                } else {
                    false
                }
            },
            onUrlVisited = { _, url -> AuthFlowRules.extractSecretKey(url) },
            onPageFinished = { view, url, finishWithSuccess, finishWithNeedsLogin ->
                AuthFlowRules.extractSecretKey(url)?.let { key ->
                    finishWithSuccess(key)
                    return@runHeadlessFlow
                }
                val unwrapped = AuthFlowRules.unwrapJwwxCallbackIfNeeded(url)
                if (unwrapped != null) {
                    view.loadUrl(unwrapped)
                    return@runHeadlessFlow
                }
                when {
                    AuthFlowRules.isWebVpnPortalHomeUrl(url) -> {
                        view.loadUrl(AuthFlowRules.JWWX_OIDC_WEBVPN_URL)
                    }
                    AuthFlowRules.isXAhmuPortalUrl(url) -> {
                        view.loadUrl(AuthFlowRules.JWWX_OIDC_DIRECT_URL)
                    }
                    AuthFlowRules.isKeycloakPickerUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                    }
                    AuthFlowRules.isCasLoginWallUrl(url) -> {
                        view.evaluateJavascript(AuthFlowRules.JS_IS_CAS_PASSWORD_WALL) { raw ->
                            if (raw?.trim() == "true") {
                                finishWithNeedsLogin()
                            }
                        }
                    }
                }
            }
        )
    }

    private suspend fun exchangeAndPersistJwwx(secretKey: String): SilentRefreshOutcome {
        return runCatching {
            val freshSession = jwwxApi.exchangeOidcSecretKey(secretKey)
            sessionStore.saveJwwxSession(freshSession)
            SilentRefreshOutcome.REFRESHED
        }.getOrElse {
            SilentRefreshOutcome.FAILED
        }
    }

    /**
     * Reuses the long-lived AHMU Unified Identity Auth (`sso.ahmu.edu.cn`) WebView cookie session
     * to silently obtain a fresh `kjyy` bearer token without prompting the user to log in again.
     */
    private suspend fun refreshKjyyViaCas(): SilentRefreshOutcome {
        val api = kjyyApi ?: return SilentRefreshOutcome.FAILED
        val casResult = captureKjyyCasCode(AuthFlowRules.KJYY_CAS_LOGIN_HTTPS_URL).let { first ->
            if (first is HeadlessResult.Failed) captureKjyyCasCode(AuthFlowRules.KJYY_CAS_LOGIN_HTTP_URL)
            else first
        }
        return when (casResult) {
            is HeadlessResult.Success -> {
                runCatching {
                    val token = api.exchangeCasCodeForToken(casResult.data)
                    sessionStore.saveKjyySession(KjyySession(token = token, savedAtEpochMs = System.currentTimeMillis()))
                    SilentRefreshOutcome.REFRESHED
                }.getOrElse {
                    SilentRefreshOutcome.FAILED
                }
            }
            HeadlessResult.NeedsUserLogin -> SilentRefreshOutcome.NEEDS_USER_LOGIN
            HeadlessResult.Failed -> SilentRefreshOutcome.FAILED
        }
    }

    private suspend fun captureKjyyCasCode(startUrl: String): HeadlessResult<String> {
        return runHeadlessFlow(
            startUrl = startUrl,
            userAgent = AuthFlowRules.MOBILE_SAFARI_UA,
            timeoutMs = FLOW_TIMEOUT_MS,
            onShouldOverride = { _, _ -> false },
            onUrlVisited = { _, url -> AuthFlowRules.extractKjyyCasCode(url) },
            onPageFinished = { view, url, finishWithSuccess, finishWithNeedsLogin ->
                AuthFlowRules.extractKjyyCasCode(url)?.let { code ->
                    finishWithSuccess(code)
                    return@runHeadlessFlow
                }
                if (AuthFlowRules.isCasLoginWallUrl(url)) {
                    view.evaluateJavascript(AuthFlowRules.JS_IS_CAS_PASSWORD_WALL) { raw ->
                        if (raw?.trim() == "true") {
                            finishWithNeedsLogin()
                        }
                    }
                }
            }
        )
    }

    private sealed interface HeadlessResult<out T> {
        data class Success<T>(val data: T) : HeadlessResult<T>
        data object NeedsUserLogin : HeadlessResult<Nothing>
        data object Failed : HeadlessResult<Nothing>
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun <T> runHeadlessFlow(
        startUrl: String,
        userAgent: String,
        timeoutMs: Long,
        onShouldOverride: (WebView, String) -> Boolean,
        onUrlVisited: (WebView, String) -> T?,
        onPageFinished: (
            view: WebView,
            url: String,
            finishWithSuccess: (T) -> Unit,
            finishWithNeedsLogin: () -> Unit
        ) -> Unit
    ): HeadlessResult<T> {
        val resultDeferred = CompletableDeferred<HeadlessResult<T>>()
        var webView: WebView? = null

        try {
            withContext(Dispatchers.Main) {
                runCatching {
                    val wv = WebView(context.applicationContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = userAgent
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onJsAlert(v: WebView?, u: String?, m: String?, r: JsResult?): Boolean {
                                r?.cancel()
                                return true
                            }
                            override fun onJsConfirm(v: WebView?, u: String?, m: String?, r: JsResult?): Boolean {
                                r?.cancel()
                                return true
                            }
                            override fun onJsPrompt(
                                v: WebView?,
                                u: String?,
                                m: String?,
                                d: String?,
                                r: JsPromptResult?
                            ): Boolean {
                                r?.cancel()
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                if (resultDeferred.isCompleted) return true
                                val w = view ?: return false
                                val url = request?.url?.toString().orEmpty()
                                onUrlVisited(w, url)?.let { hit ->
                                    resultDeferred.complete(HeadlessResult.Success(hit))
                                    return true
                                }
                                return onShouldOverride(w, url)
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                if (resultDeferred.isCompleted) return
                                val w = view ?: return
                                onUrlVisited(w, url.orEmpty())?.let { hit ->
                                    resultDeferred.complete(HeadlessResult.Success(hit))
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (resultDeferred.isCompleted) return
                                val w = view ?: return
                                onPageFinished(
                                    w,
                                    url.orEmpty(),
                                    { data -> resultDeferred.complete(HeadlessResult.Success(data)) },
                                    { resultDeferred.complete(HeadlessResult.NeedsUserLogin) }
                                )
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true && !resultDeferred.isCompleted) {
                                    resultDeferred.complete(HeadlessResult.Failed)
                                }
                            }
                        }
                        loadUrl(startUrl)
                    }
                    webView = wv
                }.onFailure {
                    resultDeferred.complete(HeadlessResult.Failed)
                }
            }

            return withTimeoutOrNull(timeoutMs) { resultDeferred.await() } ?: HeadlessResult.Failed
        } finally {
            withContext(Dispatchers.Main) {
                runCatching {
                    CookieManager.getInstance().flush()
                    webView?.apply {
                        stopLoading()
                        loadUrl("about:blank")
                        destroy()
                    }
                }
            }
        }
    }

    private companion object {
        const val FLOW_TIMEOUT_MS = 14_000L
        const val NEEDS_LOGIN_COOLDOWN_MS = 15_000L
    }
}

internal fun collectAuthCookies(): List<StoredCookie> {
    val cm = CookieManager.getInstance()
    cm.flush()
    val jwglWebVpnBasePath = Uri.parse(AuthFlowRules.JWGL_HOME_WEBVPN_URL).path
        ?.substringBeforeLast('/')
        ?.let { "$it/" }
        ?: "/"
    val targets = listOf(
        "https://webvpn.ahmu.edu.cn/" to "/",
        AuthFlowRules.JWGL_HOME_WEBVPN_URL to jwglWebVpnBasePath,
        "https://jwgl.ahmu.edu.cn/" to "/",
        "https://jwgl.ahmu.edu.cn/eams/homeExt.action" to "/eams/"
    )
    val seen = HashSet<Triple<String, String, String>>()
    val out = mutableListOf<StoredCookie>()
    for ((u, cookiePath) in targets) {
        val host = Uri.parse(u).host ?: continue
        val raw = cm.getCookie(u) ?: continue
        raw.split(';').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotEmpty() && seen.add(Triple(host, name, value))) {
                    out.add(StoredCookie(name = name, value = value, domain = host, path = cookiePath))
                }
            }
        }
    }
    return out
}
