package com.haoan.ahmujw.ui.auth

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haoan.ahmujw.core.network.WebVpnCodec
import com.haoan.ahmujw.core.storage.StoredCookie
import com.haoan.ahmujw.ui.components.AhmuIcons

enum class LoginChannel {
    JWWX_MOBILE,
    JWGL_WEBVPN,
    JWGL_DIRECT
}

/**
 * In-app WebView bridge for AHMU Unified Identity Authentication (with user-entered
 * password and graphical captcha). Automatically captures either the `jwwx` `secretKey`
 * redirect or `jwgl`/`webvpn` session cookies upon login success.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun UnifiedLoginWebView(
    channel: LoginChannel,
    onJwwxSecretKeyCaptured: (String) -> Unit,
    onJwglCookiesCaptured: (List<StoredCookie>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var pageTitle by remember { mutableStateOf("统一身份认证登录") }
    var isLoading by remember { mutableStateOf(true) }
    var capturedOnce by remember { mutableStateOf(false) }

    val startUrl = when (channel) {
        LoginChannel.JWWX_MOBILE -> "https://x.ahmu.edu.cn/"
        LoginChannel.JWGL_WEBVPN -> "https://webvpn.ahmu.edu.cn/"
        LoginChannel.JWGL_DIRECT -> "https://jwgl.ahmu.edu.cn/eams/homeExt.action"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(AhmuIcons.ArrowBack, contentDescription = "返回")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = pageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            if (channel == LoginChannel.JWWX_MOBILE) {
                                settings.userAgentString =
                                    "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (!capturedOnce && url.contains("secretKey=")) {
                                        val secretKey = extractSecretKey(url)
                                        if (!secretKey.isNullOrBlank()) {
                                            capturedOnce = true
                                            onJwwxSecretKeyCaptured(secretKey)
                                            return true
                                        }
                                    }
                                    return false
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    val currentUrl = url.orEmpty()
                                    if (!capturedOnce && channel == LoginChannel.JWWX_MOBILE && currentUrl.contains("secretKey=")) {
                                        val secretKey = extractSecretKey(currentUrl)
                                        if (!secretKey.isNullOrBlank()) {
                                            capturedOnce = true
                                            onJwwxSecretKeyCaptured(secretKey)
                                        }
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    val currentUrl = url.orEmpty()
                                    val title = view?.title
                                    if (!title.isNullOrBlank()) {
                                        pageTitle = title
                                    }

                                    // Check hash fragment secretKey (e.g. #/oidc-app-login?secretKey=...)
                                    if (!capturedOnce && channel == LoginChannel.JWWX_MOBILE && currentUrl.contains("secretKey=")) {
                                        val secretKey = extractSecretKey(currentUrl)
                                        if (!secretKey.isNullOrBlank()) {
                                            capturedOnce = true
                                            onJwwxSecretKeyCaptured(secretKey)
                                            return
                                        }
                                    }

                                    // When logged into WebVPN portal home, automatically jump to jwgl entry
                                    if (channel == LoginChannel.JWGL_WEBVPN &&
                                        currentUrl.trimEnd('/') == WebVpnCodec.WEBVPN_ORIGIN
                                    ) {
                                        view?.loadUrl(WebVpnCodec.encodeUrl("https://jwgl.ahmu.edu.cn/eams/homeExt.action"))
                                        return
                                    }

                                    // Auto-trigger "从教学平台登录" -> "统一认证平台登录" on jwgl login wall
                                    if (currentUrl.contains("NWJENWJNJC.action") || currentUrl.contains("/eams/login")) {
                                        view?.evaluateJavascript(
                                            "(function(){var a=document.querySelector('a[href*=\"localLogin.action\"]');if(a)a.click();})();",
                                            null
                                        )
                                    } else if (currentUrl.contains("/openid-connect/auth")) {
                                        view?.evaluateJavascript(
                                            "(function(){var a=document.querySelector('a[href*=\"cas-client/login\"]');if(a)a.click();})();",
                                            null
                                        )
                                    }

                                    // Capture cookies once inside jwgl homeExt.action
                                    if (!capturedOnce && currentUrl.contains("/eams/homeExt.action")) {
                                        val useWebVpn = currentUrl.contains(WebVpnCodec.WEBVPN_HOST)
                                        val cookies = collectCookiesForHosts(
                                            listOf(
                                                "https://webvpn.ahmu.edu.cn/",
                                                "https://jwgl.ahmu.edu.cn/"
                                            )
                                        )
                                        if (cookies.isNotEmpty()) {
                                            capturedOnce = true
                                            onJwglCookiesCaptured(cookies, useWebVpn)
                                        }
                                    }
                                }
                            }
                            loadUrl(startUrl)
                        }
                    }
                )
            }
        }
    }
}

private fun extractSecretKey(url: String): String? {
    val parsed = Uri.parse(url)
    parsed.getQueryParameter("secretKey")?.takeIf { it.isNotBlank() }?.let { return it }
    val match = Regex("""secretKey=([^&#]+)""").find(url)
    return match?.groupValues?.getOrNull(1)
}

private fun collectCookiesForHosts(urls: List<String>): List<StoredCookie> {
    val cm = CookieManager.getInstance()
    val out = mutableListOf<StoredCookie>()
    for (u in urls) {
        val host = Uri.parse(u).host ?: continue
        val raw = cm.getCookie(u) ?: continue
        raw.split(';').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotEmpty()) {
                    out.add(StoredCookie(name = name, value = value, domain = host))
                }
            }
        }
    }
    return out
}
