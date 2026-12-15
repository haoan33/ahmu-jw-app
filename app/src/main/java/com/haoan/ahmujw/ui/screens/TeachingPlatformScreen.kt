package com.haoan.ahmujw.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val JS_SAMPLE_EDGE_COLORS = """
(function(){
  function pickBg(el){
    while(el && el !== document.documentElement){
      var bg = getComputedStyle(el).backgroundColor;
      if(bg && bg !== 'transparent' && bg !== 'rgba(0, 0, 0, 0)'){
        var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/);
        if(m && (m[4] === undefined || parseFloat(m[4]) > 0.25)) return bg;
      }
      el = el.parentElement;
    }
    var bodyBg = document.body ? getComputedStyle(document.body).backgroundColor : '';
    if(bodyBg && bodyBg !== 'transparent' && bodyBg !== 'rgba(0, 0, 0, 0)') return bodyBg;
    var rootBg = document.documentElement ? getComputedStyle(document.documentElement).backgroundColor : '';
    if(rootBg && rootBg !== 'transparent' && rootBg !== 'rgba(0, 0, 0, 0)') return rootBg;
    return 'rgb(255,255,255)';
  }
  var cx = Math.floor(window.innerWidth / 2);
  var topEl = document.elementFromPoint(cx, 6);
  var botEl = document.elementFromPoint(cx, Math.max(6, window.innerHeight - 6));
  return pickBg(topEl || document.body) + '|' + pickBg(botEl || document.body);
})();
"""

private fun parseCssRgbColor(raw: String): Color? {
    val clean = raw.trim().trim('"').trim('\'')
    val match = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(clean) ?: return null
    val r = match.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val g = match.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val b = match.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
    return Color(r, g, b)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TeachingPlatformScreen(
    initialUrl: String = AuthFlowRules.TEACHING_PLATFORM_URL,
    urlSeq: Int = 0,
    preferences: AppPreferences,
    effectiveGlass: GlassLevel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val appIsDark = isDarkPalette(preferences.themeMode)

    // Sibling backdrop keeps WebView untouched (never blank on Chromium scroll) while still driving
    // genuine Kyant0 Type 1 Liquid Glass optical rim, inner shadow, and elastic touch physics.
    val buttonBackdrop = rememberLayerBackdrop()

    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingWebCameraRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    var topBarColor by remember { mutableStateOf(Color.White) }
    var bottomBarColor by remember { mutableStateOf(Color.White) }
    val animatedTopBarColor by animateColorAsState(
        targetValue = topBarColor,
        animationSpec = tween(220),
        label = "web_top_bar_color"
    )
    val animatedBottomBarColor by animateColorAsState(
        targetValue = bottomBarColor,
        animationSpec = tween(220),
        label = "web_bottom_bar_color"
    )

    val topIsLight = animatedTopBarColor.luminance() >= 0.45f
    val bottomIsLight = animatedBottomBarColor.luminance() >= 0.45f

    // Dynamically match system status bar & navigation bar icon contrast to the live webpage edge color
    if (!view.isInEditMode) {
        LaunchedEffect(topIsLight, bottomIsLight) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = topIsLight
            controller.isAppearanceLightNavigationBars = bottomIsLight
        }
        DisposableEffect(appIsDark) {
            onDispose {
                val window = (view.context as? Activity)?.window ?: return@onDispose
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !appIsDark
                controller.isAppearanceLightNavigationBars = !appIsDark
            }
        }
    }

    fun sampleWebEdgeColors(wv: WebView?) {
        val target = wv ?: return
        target.evaluateJavascript(JS_SAMPLE_EDGE_COLORS) { raw ->
            val unquoted = raw?.trim()?.trim('"') ?: return@evaluateJavascript
            val parts = unquoted.split("|")
            parts.getOrNull(0)?.let(::parseCssRgbColor)?.let { topBarColor = it }
            parts.getOrNull(1)?.let(::parseCssRgbColor)?.let { bottomBarColor = it }
        }
    }

    val webCameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val req = pendingWebCameraRequest
        pendingWebCameraRequest = null
        if (req != null) {
            if (granted) req.grant(req.resources) else req.deny()
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileChooserCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileChooserCallback = null
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    LaunchedEffect(initialUrl, urlSeq) {
        val target = initialUrl.ifBlank { AuthFlowRules.TEACHING_PLATFORM_URL }
        val wv = webViewRef
        if (wv != null && wv.url != target) {
            isLoading = true
            wv.loadUrl(target)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingWebCameraRequest?.deny()
            pendingWebCameraRequest = null
            pendingFileChooserCallback?.onReceiveValue(null)
            pendingFileChooserCallback = null
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val btnSizeDp = 44.dp
    val edgeMarginPx = with(density) { 14.dp.toPx() }
    val btnSizePx = with(density) { btnSizeDp.toPx() }
    val topSafePx = with(density) { (statusTopDp + 10.dp).toPx() }
    val bottomSafePx = with(density) { (navBottomDp + 16.dp).toPx() }
    val defaultBottomOffsetPx = with(density) { (navBottomDp + 74.dp).toPx() }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var posInitialized by remember { mutableStateOf(false) }
    val btnOffsetX = remember { Animatable(0f) }
    val btnOffsetY = remember { Animatable(0f) }

    LaunchedEffect(containerSize) {
        if (containerSize.width > 0 && containerSize.height > 0) {
            val maxX = (containerSize.width - btnSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val maxY = (containerSize.height - btnSizePx - bottomSafePx).coerceAtLeast(topSafePx)
            if (!posInitialized) {
                val initY = (containerSize.height - btnSizePx - defaultBottomOffsetPx)
                    .coerceIn(topSafePx, maxY)
                btnOffsetX.snapTo(maxX)
                btnOffsetY.snapTo(initY)
                posInitialized = true
            } else {
                btnOffsetX.snapTo(btnOffsetX.value.coerceIn(edgeMarginPx, maxX))
                btnOffsetY.snapTo(btnOffsetY.value.coerceIn(topSafePx, maxY))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        // Sibling ambient backdrop layer for the floating Type 1 Liquid Glass back button
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(buttonBackdrop)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            animatedTopBarColor,
                            if (bottomIsLight) Color(0xFFE8EEF7) else Color(0xFF1D2432),
                            animatedBottomBarColor
                        )
                    )
                )
        )

        // Edge-to-edge native Chromium WebView with dynamic top/bottom system bar color fusion
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusTopDp)
                    .background(animatedTopBarColor)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.userAgentString = AuthFlowRules.ANDROID_MOBILE_CHROME_UA
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    val req = request ?: return
                                    val needsCamera = req.resources.any {
                                        it == PermissionRequest.RESOURCE_VIDEO_CAPTURE
                                    }
                                    if (!needsCamera) {
                                        req.grant(req.resources)
                                        return
                                    }
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        req.grant(req.resources)
                                    } else {
                                        pendingWebCameraRequest = req
                                        webCameraPermLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    pendingFileChooserCallback?.onReceiveValue(null)
                                    pendingFileChooserCallback = filePathCallback
                                    val accept = fileChooserParams?.acceptTypes
                                        ?.filter { it.isNotBlank() }
                                        ?.toTypedArray()
                                        ?.takeIf { it.isNotEmpty() }
                                        ?: arrayOf("*/*")
                                    return runCatching {
                                        fileChooserLauncher.launch(accept)
                                        true
                                    }.getOrElse {
                                        pendingFileChooserCallback = null
                                        false
                                    }
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    if (scheme == "http" || scheme == "https") {
                                        isLoading = true
                                        return false
                                    }
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    scope.launch {
                                        delay(280L)
                                        sampleWebEdgeColors(view)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    val currentUrl = url.orEmpty()
                                    CookieManager.getInstance().flush()
                                    if (AuthFlowRules.isKeycloakPickerUrl(currentUrl)) {
                                        view?.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                                    }
                                    sampleWebEdgeColors(view)
                                    scope.launch {
                                        delay(420L)
                                        sampleWebEdgeColors(view)
                                    }
                                }
                            }

                            loadUrl(initialUrl.ifBlank { AuthFlowRules.TEACHING_PLATFORM_URL })
                        }
                    }
                )

                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.TopCenter)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(navBottomDp)
                    .background(animatedBottomBarColor)
            )
        }

        // Draggable bottom-right Type 1 Liquid Glass circular back button with magnetic edge snap
        if (posInitialized) {
            val btnThemeMode = if (bottomIsLight) ThemeMode.LIGHT else ThemeMode.DARK
            val iconTint = if (bottomIsLight) Color(0xFF0F172A) else Color.White
            Box(
                modifier = Modifier
                    .offset { IntOffset(btnOffsetX.value.roundToInt(), btnOffsetY.value.roundToInt()) }
                    .pointerInput(containerSize) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val maxX = (containerSize.width - btnSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                val maxY = (containerSize.height - btnSizePx - bottomSafePx).coerceAtLeast(topSafePx)
                                scope.launch {
                                    btnOffsetX.snapTo((btnOffsetX.value + dragAmount.x).coerceIn(edgeMarginPx, maxX))
                                    btnOffsetY.snapTo((btnOffsetY.value + dragAmount.y).coerceIn(topSafePx, maxY))
                                }
                            },
                            onDragEnd = {
                                val maxX = (containerSize.width - btnSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                val snapTargetX = if (btnOffsetX.value + btnSizePx / 2f < containerSize.width / 2f) {
                                    edgeMarginPx
                                } else {
                                    maxX
                                }
                                scope.launch {
                                    btnOffsetX.animateTo(
                                        targetValue = snapTargetX,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        )
                    }
            ) {
                GlassCircleButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
                    },
                    backdrop = buttonBackdrop,
                    glassLevel = effectiveGlass,
                    themeMode = btnThemeMode,
                    size = btnSizeDp
                ) {
                    Icon(
                        imageVector = AhmuIcons.ArrowBack,
                        contentDescription = "返回",
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
