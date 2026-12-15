package com.haoan.ahmujw.ui.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.core.storage.StoredCookie
import com.haoan.ahmujw.ui.components.AhmuIcons
import kotlinx.coroutines.delay

enum class LoginMode {
    PRIMARY_MOBILE,
    WEBVPN_JWGL
}

private enum class UnifiedLoginStage {
    DIRECT_CAS_JWWX,
    WAITING_CAS_LOGIN,
    RELAY_JWGL,
    RELAY_JWWX,
    FALLBACK_DIRECT_JWWX
}

/**
 * In-app WebView bridge for AHMU Unified Identity Authentication:
 * - [LoginMode.PRIMARY_MOBILE]: Direct AHMU Unified Auth (`identity.ahmu.edu.cn` -> `sso.ahmu.edu.cn`)
 *   for durable mobile `jwwx` login (timetable, grades, exams, empty rooms) and long-lived background renewal.
 * - [LoginMode.WEBVPN_JWGL]: WebVPN-routed desktop `jwgl` login (`webvpn.ahmu.edu.cn` -> proxied `jwgl`)
 *   used on-demand for study plan, school calendar, and elective status.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun UnifiedLoginWebView(
    mode: LoginMode = LoginMode.PRIMARY_MOBILE,
    hasJwwxSession: Boolean = false,
    probeCampusReachable: (suspend () -> Boolean)? = null,
    onJwwxSecretKeyCaptured: (String) -> Unit,
    onJwglCookiesCaptured: (List<StoredCookie>, Boolean) -> Unit,
    onAllCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    var pageTitle by remember {
        mutableStateOf(if (mode == LoginMode.WEBVPN_JWGL) "连接电脑版教务" else "统一身份认证登录")
    }
    var isLoading by remember { mutableStateOf(true) }
    var useDirectCampusJwgl by remember(mode) { mutableStateOf(false) }
    var initialRouteReady by remember(mode) { mutableStateOf(mode == LoginMode.PRIMARY_MOBILE) }
    var stage by remember(mode) {
        mutableStateOf(
            if (mode == LoginMode.PRIMARY_MOBILE) UnifiedLoginStage.DIRECT_CAS_JWWX
            else UnifiedLoginStage.WAITING_CAS_LOGIN
        )
    }
    var jwglCaptured by remember(mode) { mutableStateOf(false) }
    var jwwxCaptured by remember(mode) { mutableStateOf(hasJwwxSession && mode == LoginMode.WEBVPN_JWGL) }
    var allowSkip by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(mode) {
        if (mode == LoginMode.WEBVPN_JWGL) {
            val direct = runCatching { probeCampusReachable?.invoke() == true }.getOrDefault(false)
            useDirectCampusJwgl = direct
            if (direct) {
                pageTitle = "校园网直连电脑教务"
            }
            initialRouteReady = true
        }
    }

    // Safety timer during automatic relay so the user is never stuck if school servers stall
    LaunchedEffect(stage) {
        if (stage == UnifiedLoginStage.RELAY_JWGL) {
            allowSkip = false
            delay(6_000L)
            if (stage == UnifiedLoginStage.RELAY_JWGL && !jwglCaptured && hasJwwxSession) {
                allowSkip = true
            }
            delay(4_000L)
            if (stage == UnifiedLoginStage.RELAY_JWGL && !jwglCaptured) {
                if (hasJwwxSession) {
                    val partialCookies = collectAuthCookies()
                    if (partialCookies.isNotEmpty()) {
                        onJwglCookiesCaptured(partialCookies, !useDirectCampusJwgl)
                    }
                    onAllCompleted()
                } else {
                    stage = UnifiedLoginStage.RELAY_JWWX
                    webViewRef?.apply {
                        settings.userAgentString = AuthFlowRules.MOBILE_SAFARI_UA
                        loadUrl(AuthFlowRules.JWWX_OIDC_WEBVPN_URL)
                    }
                }
            }
        } else if (stage == UnifiedLoginStage.RELAY_JWWX) {
            delay(6_000L)
            allowSkip = true
            delay(5_000L)
            if (stage == UnifiedLoginStage.RELAY_JWWX && !jwwxCaptured) {
                stage = UnifiedLoginStage.FALLBACK_DIRECT_JWWX
                webViewRef?.apply {
                    settings.userAgentString = AuthFlowRules.MOBILE_SAFARI_UA
                    loadUrl(AuthFlowRules.JWWX_OIDC_DIRECT_URL)
                }
            }
        } else {
            allowSkip = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    val isRelaying = stage == UnifiedLoginStage.RELAY_JWGL || stage == UnifiedLoginStage.RELAY_JWWX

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
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (allowSkip && (jwglCaptured || jwwxCaptured || hasJwwxSession)) {
                    Text(
                        text = if (mode == LoginMode.WEBVPN_JWGL) "先返回" else "先进入首页",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onAllCompleted() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (initialRouteReady) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.userAgentString = if (mode == LoginMode.WEBVPN_JWGL && useDirectCampusJwgl) {
                                AuthFlowRules.DESKTOP_CHROME_UA
                            } else {
                                AuthFlowRules.MOBILE_SAFARI_UA
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            fun handleCapturedSecretKey(secretKey: String) {
                                if (jwwxCaptured) return
                                jwwxCaptured = true
                                CookieManager.getInstance().flush()
                                onJwwxSecretKeyCaptured(secretKey)
                                onAllCompleted()
                            }

                            fun startJwwxRelay(view: WebView) {
                                stage = UnifiedLoginStage.RELAY_JWWX
                                view.settings.userAgentString = AuthFlowRules.MOBILE_SAFARI_UA
                                view.loadUrl(AuthFlowRules.JWWX_OIDC_WEBVPN_URL)
                            }

                            fun startJwglRelay(view: WebView) {
                                stage = UnifiedLoginStage.RELAY_JWGL
                                view.settings.userAgentString = AuthFlowRules.DESKTOP_CHROME_UA
                                view.loadUrl(AuthFlowRules.JWGL_HOME_WEBVPN_URL)
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val w = view ?: return false
                                    val url = request?.url?.toString().orEmpty()

                                    AuthFlowRules.extractSecretKey(url)?.let { secretKey ->
                                        handleCapturedSecretKey(secretKey)
                                        return true
                                    }

                                    // Unwrap WebVPN-proxied jwwx OIDC callback so mobile jwwx connects directly
                                    val unwrapped = AuthFlowRules.unwrapJwwxCallbackIfNeeded(url)
                                    if (unwrapped != null) {
                                        w.loadUrl(unwrapped)
                                        return true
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
                                    AuthFlowRules.extractSecretKey(currentUrl)?.let { secretKey ->
                                        handleCapturedSecretKey(secretKey)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    val w = view ?: return
                                    val currentUrl = url.orEmpty()
                                    val title = w.title
                                    if (!title.isNullOrBlank() && !isRelaying) {
                                        pageTitle = title
                                    }

                                    // 1. Check secretKey anywhere (including hash fragment)
                                    AuthFlowRules.extractSecretKey(currentUrl)?.let { secretKey ->
                                        handleCapturedSecretKey(secretKey)
                                        return
                                    }

                                    // 2. Unwrap WebVPN-proxied jwwx callback if landed directly
                                    val unwrapped = AuthFlowRules.unwrapJwwxCallbackIfNeeded(currentUrl)
                                    if (unwrapped != null) {
                                        w.loadUrl(unwrapped)
                                        return
                                    }

                                    // 3. Auto-skip x.ahmu.edu.cn portal if ever reached
                                    if (AuthFlowRules.isXAhmuPortalUrl(currentUrl)) {
                                        w.loadUrl(AuthFlowRules.JWWX_OIDC_DIRECT_URL)
                                        return
                                    }

                                    // 4. Landed on WebVPN portal home -> start automatic desktop/mobile relay
                                    if (mode == LoginMode.WEBVPN_JWGL && AuthFlowRules.isWebVpnPortalHomeUrl(currentUrl)) {
                                        if (!jwglCaptured) {
                                            startJwglRelay(w)
                                        } else if (!hasJwwxSession && !jwwxCaptured) {
                                            startJwwxRelay(w)
                                        }
                                        return
                                    }

                                    // 5. Auto-trigger "从教学平台登录" -> "统一认证平台登录"
                                    if (AuthFlowRules.isJwglLoginWallUrl(currentUrl)) {
                                        w.evaluateJavascript(AuthFlowRules.JS_CLICK_LOCAL_LOGIN, null)
                                        return
                                    }
                                    if (AuthFlowRules.isKeycloakPickerUrl(currentUrl)) {
                                        w.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                                        return
                                    }

                                    // 6. Desktop jwgl home reached -> capture cookies & complete (or relay jwwx if missing)
                                    if (mode == LoginMode.WEBVPN_JWGL && !jwglCaptured && AuthFlowRules.isJwglHomeUrl(currentUrl)) {
                                        val cookies = collectAuthCookies()
                                        if (cookies.isNotEmpty()) {
                                            jwglCaptured = true
                                            val usedWebVpn = AuthFlowRules.isWebVpnUrl(currentUrl)
                                            onJwglCookiesCaptured(cookies, usedWebVpn)
                                            if (hasJwwxSession || jwwxCaptured) {
                                                onAllCompleted()
                                            } else {
                                                startJwwxRelay(w)
                                            }
                                        }
                                        return
                                    }

                                    // 7. If automatic relay unexpectedly hits a CAS password wall, lift the overlay
                                    if (stage == UnifiedLoginStage.RELAY_JWWX && AuthFlowRules.isCasLoginWallUrl(currentUrl)) {
                                        w.evaluateJavascript(AuthFlowRules.JS_IS_CAS_PASSWORD_WALL) { raw ->
                                            if (raw?.trim() == "true") {
                                                stage = UnifiedLoginStage.FALLBACK_DIRECT_JWWX
                                                pageTitle = "请再确认一次登录"
                                                allowSkip = true
                                            }
                                        }
                                    }
                                }
                            }
                            loadUrl(
                                when {
                                    mode == LoginMode.PRIMARY_MOBILE -> AuthFlowRules.JWWX_OIDC_DIRECT_URL
                                    useDirectCampusJwgl -> AuthFlowRules.JWGL_HOME_DIRECT_URL
                                    else -> AuthFlowRules.WEBVPN_ENTRY_URL
                                }
                            )
                        }
                    }
                )
                }

                // Sleek translucent overlay during automatic post-login relay (steps 1 & 2)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isRelaying,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "正在完成教务连接",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            RelayProgressRow(
                                label = if (jwglCaptured) "电脑版教务已就绪" else "正在自动连接电脑版教务…",
                                done = jwglCaptured,
                                active = stage == UnifiedLoginStage.RELAY_JWGL
                            )
                            RelayProgressRow(
                                label = if (jwwxCaptured) "手机版教务已就绪" else "正在自动连接手机版教务…",
                                done = jwwxCaptured,
                                active = stage == UnifiedLoginStage.RELAY_JWWX
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "全程自动完成，无需再次输入密码",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelayProgressRow(
    label: String,
    done: Boolean,
    active: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(18.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                done -> Text(
                    text = "✓",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                active -> CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp
                )
                else -> Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (active || done) FontWeight.Medium else FontWeight.Normal,
            color = if (active) MaterialTheme.colorScheme.primary
            else if (done) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
