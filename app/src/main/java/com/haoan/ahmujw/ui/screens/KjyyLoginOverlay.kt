package com.haoan.ahmujw.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCircleButton
import kotlinx.coroutines.delay

/**
 * In-app WebView bridge for manual AHMU Unified Auth login to `kjyy.ahmu.edu.cn`.
 * Captures the bearer token from `sessionStorage` locally without storing any user password.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KjyyLoginOverlay(
    themeMode: ThemeMode,
    effectiveGlass: GlassLevel,
    onTokenCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var captured by remember { mutableStateOf(false) }

    // Poll sessionStorage token once user lands back on kjyy.ahmu.edu.cn/h5/
    LaunchedEffect(webViewRef, captured) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (!captured) {
            delay(900L)
            val currentUrl = wv.url.orEmpty()
            if (currentUrl.contains("kjyy.ahmu.edu.cn/h5/")) {
                wv.evaluateJavascript("sessionStorage.getItem('token') || ''") { raw ->
                    val cleaned = raw?.trim()?.trim('"')?.removePrefix("bearer")?.removePrefix("Bearer")?.trim().orEmpty()
                    if (cleaned.length > 20 && cleaned != "null" && !captured) {
                        captured = true
                        onTokenCaptured(cleaned)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCircleButton(
                onClick = onDismiss,
                backdrop = null,
                glassLevel = effectiveGlass,
                themeMode = themeMode,
                size = 38.dp
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(AhmuIcons.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("登录空间预约", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("通过学校统一身份认证登录后长期保存", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.userAgentString = AuthFlowRules.MOBILE_SAFARI_UA
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                        }
                    }
                    loadUrl("https://kjyy.ahmu.edu.cn/h5/index.html#/home")
                    webViewRef = this
                }
            }
        )
    }
}
