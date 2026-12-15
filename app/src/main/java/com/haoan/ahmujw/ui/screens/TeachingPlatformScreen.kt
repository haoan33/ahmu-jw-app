package com.haoan.ahmujw.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.PixelCopy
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Extracts the dominant background color from a small edge strip bitmap using quantized buckets
 * (ignores thin text/icons) and returns the exact average RGB of pixels in the winning bucket.
 */
private fun extractDominantEdgeColor(bitmap: Bitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    val counts = HashMap<Int, Int>(16)
    val sumR = HashMap<Int, Long>(16)
    val sumG = HashMap<Int, Long>(16)
    val sumB = HashMap<Int, Long>(16)
    var bestBucket = -1
    var bestCount = 0

    for (px in pixels) {
        val a = (px ushr 24) and 0xFF
        if (a < 180) continue
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        val bucket = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
        val c = (counts[bucket] ?: 0) + 1
        counts[bucket] = c
        sumR[bucket] = (sumR[bucket] ?: 0L) + r
        sumG[bucket] = (sumG[bucket] ?: 0L) + g
        sumB[bucket] = (sumB[bucket] ?: 0L) + b
        if (c > bestCount) {
            bestCount = c
            bestBucket = bucket
        }
    }
    if (bestBucket == -1 || bestCount <= 0) return null
    val avgR = ((sumR[bestBucket] ?: 0L) / bestCount).toInt().coerceIn(0, 255)
    val avgG = ((sumG[bestBucket] ?: 0L) / bestCount).toInt().coerceIn(0, 255)
    val avgB = ((sumB[bestBucket] ?: 0L) / bestCount).toInt().coerceIn(0, 255)
    return Color(avgR, avgG, avgB)
}

/**
 * Computes average perceptual luminance across the central region of the button's background patch
 * so the `<` arrow icon stays crisp on both bright pages and dark/colored cards.
 */
private fun computeCenterPatchLuminance(bitmap: Bitmap): Float {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 6 || h < 6) return 1f
    val startX = w / 3
    val endX = (w * 2) / 3
    val startY = h / 3
    val endY = (h * 2) / 3
    var sumLum = 0f
    var n = 0
    val stepX = ((endX - startX) / 4).coerceAtLeast(1)
    val stepY = ((endY - startY) / 4).coerceAtLeast(1)
    var y = startY
    while (y <= endY && y < h) {
        var x = startX
        while (x <= endX && x < w) {
            val px = bitmap.getPixel(x, y)
            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            sumLum += 0.2126f * r + 0.7152f * g + 0.0722f * b
            n++
            x += stepX
        }
        y += stepY
    }
    return if (n > 0) sumLum / n else 1f
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun TeachingPlatformScreen(
    initialUrl: String = AuthFlowRules.TEACHING_PLATFORM_URL,
    urlSeq: Int = 0,
    preferences: AppPreferences,
    effectiveGlass: GlassLevel,
    onMarkBackHintShown: () -> Unit,
    onShowHintToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val appIsDark = isDarkPalette(preferences.themeMode)

    // Sibling cropped-patch backdrop feeds real live WebView content directly beneath the floating
    // button into Kyant0's Type 1 Liquid Glass lens, while keeping Chromium WebView completely
    // unwrapped so hardware scrolling never blanks out.
    val buttonBackdrop = rememberLayerBackdrop()

    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingWebCameraRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var localHintShown by remember(preferences.hasShownTeachingBackHint) {
        mutableStateOf(preferences.hasShownTeachingBackHint)
    }

    var topBarColor by remember { mutableStateOf(Color.White) }
    var bottomBarColor by remember { mutableStateOf(Color.White) }
    val animatedTopBarColor by animateColorAsState(
        targetValue = topBarColor,
        animationSpec = tween(180),
        label = "web_top_bar_color"
    )
    val animatedBottomBarColor by animateColorAsState(
        targetValue = bottomBarColor,
        animationSpec = tween(180),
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

    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val btnSizeDp = 44.dp
    val patchSizeDp = 92.dp
    val edgeMarginPx = with(density) { 14.dp.toPx() }
    val btnSizePx = with(density) { btnSizeDp.toPx() }
    val patchSizePx = with(density) { patchSizeDp.toPx() }
    val topSafePx = with(density) { (statusTopDp + 10.dp).toPx() }
    val bottomSafePx = with(density) { (navBottomDp + 16.dp).toPx() }
    val defaultBottomOffsetPx = with(density) { (navBottomDp + 74.dp).toPx() }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var rootPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var webViewPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var posInitialized by remember { mutableStateOf(false) }
    val btnOffsetX = remember { Animatable(0f) }
    val btnOffsetY = remember { Animatable(0f) }

    // Double-buffered live WebView patch bitmap for zero-tear glass refraction
    val patchBuffers = remember { arrayOfNulls<Bitmap>(2) }
    var patchBufIdx by remember { mutableStateOf(0) }
    var patchImageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var patchIsLight by remember { mutableStateOf(true) }
    var lastPatchCaptureMs by remember { mutableStateOf(0L) }
    var scrollSampleJob by remember { mutableStateOf<Job?>(null) }

    val latestContainerSize by rememberUpdatedState(containerSize)
    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnMarkHint by rememberUpdatedState(onMarkBackHintShown)
    val latestOnShowToast by rememberUpdatedState(onShowHintToast)

    fun captureButtonPatch(xPx: Float = btnOffsetX.value, yPx: Float = btnOffsetY.value, force: Boolean = false) {
        if (effectiveGlass == GlassLevel.OFF) return
        val wv = webViewRef ?: return
        if (!posInitialized || !wv.isAttachedToWindow || wv.width <= 0 || wv.height <= 0) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastPatchCaptureMs < 32L) return
        lastPatchCaptureMs = now

        val bmpSide = (patchSizePx * 0.5f).roundToInt().coerceIn(64, 220)
        val nextSlot = (patchBufIdx + 1) % 2
        val buf = patchBuffers[nextSlot]?.takeIf { !it.isRecycled && it.width == bmpSide && it.height == bmpSide }
            ?: Bitmap.createBitmap(bmpSide, bmpSide, Bitmap.Config.ARGB_8888).also {
                patchBuffers[nextSlot]?.recycle()
                patchBuffers[nextSlot] = it
            }

        val patchLeftInContainer = xPx + btnSizePx / 2f - patchSizePx / 2f
        val patchTopInContainer = yPx + btnSizePx / 2f - patchSizePx / 2f
        val relLeft = patchLeftInContainer - (webViewPosInRoot.x - rootPosInRoot.x)
        val relTop = patchTopInContainer - (webViewPosInRoot.y - rootPosInRoot.y)
        val fallbackArgb = bottomBarColor.toArgb()

        val ok = runCatching {
            val canvas = AndroidCanvas(buf)
            canvas.drawColor(fallbackArgb)
            val scale = bmpSide.toFloat() / patchSizePx
            canvas.scale(scale, scale)
            canvas.translate(-(relLeft + wv.scrollX.toFloat()), -(relTop + wv.scrollY.toFloat()))
            wv.draw(canvas)
            true
        }.getOrDefault(false)

        if (ok) {
            patchBufIdx = nextSlot
            patchImageBitmap = buf.asImageBitmap()
            patchIsLight = computeCenterPatchLuminance(buf) >= 0.48f
        }
    }

    fun sampleEdgeColorsViaPixelCopy(wv: WebView?) {
        val target = wv ?: return
        val window = (view.context as? Activity)?.window ?: return
        if (!target.isAttachedToWindow || !window.decorView.isAttachedToWindow) return
        if (target.width <= 32 || target.height <= 48) return

        val loc = IntArray(2)
        target.getLocationInWindow(loc)
        val winW = window.decorView.width
        val winH = window.decorView.height
        if (winW <= 32 || winH <= 48) return

        val xStart = (loc[0] + target.width / 10).coerceIn(0, winW - 8)
        val xEnd = (loc[0] + target.width * 9 / 10).coerceIn(xStart + 4, winW)

        // Top strip: right inside the top edge of the WebView (skips 2dp progress bar area if any)
        val topY = (loc[1] + 5).coerceIn(0, winH - 5)
        val topRect = AndroidRect(xStart, topY, xEnd, (topY + 4).coerceAtMost(winH))
        val topBmp = Bitmap.createBitmap(32, 4, Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(window, topRect, topBmp, { result ->
                if (result == PixelCopy.SUCCESS) {
                    extractDominantEdgeColor(topBmp)?.let { topBarColor = it }
                }
                topBmp.recycle()
            }, mainHandler)
        }.onFailure {
            topBmp.recycle()
        }

        // Bottom strip: right inside the bottom edge of the WebView
        val botY = (loc[1] + target.height - 6).coerceIn(topY + 4, winH - 4)
        val botRect = AndroidRect(xStart, botY, xEnd, (botY + 4).coerceAtMost(winH))
        val botBmp = Bitmap.createBitmap(32, 4, Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(window, botRect, botBmp, { result ->
                if (result == PixelCopy.SUCCESS) {
                    extractDominantEdgeColor(botBmp)?.let { bottomBarColor = it }
                }
                botBmp.recycle()
            }, mainHandler)
        }.onFailure {
            botBmp.recycle()
        }
    }

    fun schedulePageVisualSync(wv: WebView?, immediate: Boolean = false) {
        scope.launch {
            if (immediate) {
                sampleEdgeColorsViaPixelCopy(wv)
                captureButtonPatch(force = true)
            }
            delay(160L)
            sampleEdgeColorsViaPixelCopy(wv)
            captureButtonPatch(force = true)
            delay(360L)
            sampleEdgeColorsViaPixelCopy(wv)
            captureButtonPatch(force = true)
        }
    }

    fun handleShortTapBack() {
        if (!localHintShown) {
            localHintShown = true
            latestOnMarkHint()
            latestOnShowToast("长按返回按钮可直接回到主页")
        }
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            latestOnBack()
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
                delay(120L)
                captureButtonPatch(maxX, initY, force = true)
            } else {
                btnOffsetX.snapTo(btnOffsetX.value.coerceIn(edgeMarginPx, maxX))
                btnOffsetY.snapTo(btnOffsetY.value.coerceIn(topSafePx, maxY))
                captureButtonPatch(force = true)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            scrollSampleJob?.cancel()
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
            patchImageBitmap = null
            patchBuffers.indices.forEach { i ->
                patchBuffers[i]?.recycle()
                patchBuffers[i] = null
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .onGloballyPositioned { rootPosInRoot = it.positionInRoot() }
    ) {
        // Hidden sibling layer placed strictly behind the WebView, aligned 1:1 with the floating
        // button's coordinates, supplying real live webpage pixels to the Type 1 Liquid Glass lens.
        if (posInitialized && effectiveGlass != GlassLevel.OFF) {
            Box(
                modifier = Modifier
                    .offset {
                        val patchLeftPx = btnOffsetX.value + btnSizePx / 2f - patchSizePx / 2f
                        val patchTopPx = btnOffsetY.value + btnSizePx / 2f - patchSizePx / 2f
                        IntOffset(patchLeftPx.roundToInt(), patchTopPx.roundToInt())
                    }
                    .size(patchSizeDp)
                    .layerBackdrop(buttonBackdrop)
            ) {
                val bmp = patchImageBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(animatedBottomBarColor)
                    )
                }
            }
        }

        // Edge-to-edge native Chromium WebView with pixel-exact top/bottom system bar fusion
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
                    .onGloballyPositioned { webViewPosInRoot = it.positionInRoot() }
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

                            setOnScrollChangeListener { _, _, _, _, _ ->
                                captureButtonPatch(force = false)
                                scrollSampleJob?.cancel()
                                scrollSampleJob = scope.launch {
                                    delay(110L)
                                    sampleEdgeColorsViaPixelCopy(this@apply)
                                    captureButtonPatch(force = true)
                                }
                            }

                            setOnTouchListener { _, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    scrollSampleJob?.cancel()
                                    scrollSampleJob = scope.launch {
                                        delay(260L)
                                        sampleEdgeColorsViaPixelCopy(this@apply)
                                        captureButtonPatch(force = true)
                                    }
                                }
                                false
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    if (newProgress >= 100) {
                                        schedulePageVisualSync(view, immediate = false)
                                    }
                                }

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
                                    schedulePageVisualSync(view, immediate = false)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    val currentUrl = url.orEmpty()
                                    CookieManager.getInstance().flush()
                                    if (AuthFlowRules.isKeycloakPickerUrl(currentUrl)) {
                                        view?.evaluateJavascript(AuthFlowRules.JS_CLICK_CAS_CLIENT, null)
                                    }
                                    schedulePageVisualSync(view, immediate = true)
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

        // Draggable Type 1 Liquid Glass circular back button:
        // - Short tap: go back in WebView (with one-time hint on first tap)
        // - Long press: haptic feedback + jump directly back to Today homepage
        // - Drag: move freely with live glass refraction + magnetic snap to left/right edge
        if (posInitialized) {
            val activeIsLight = if (patchImageBitmap != null) patchIsLight else bottomIsLight
            val btnThemeMode = if (activeIsLight) ThemeMode.LIGHT else ThemeMode.DARK
            val iconTint = if (activeIsLight) Color(0xFF0F172A) else Color.White
            Box(
                modifier = Modifier
                    .offset { IntOffset(btnOffsetX.value.roundToInt(), btnOffsetY.value.roundToInt()) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            val touchSlop = viewConfiguration.touchSlop
                            val longPressMs = viewConfiguration.longPressTimeoutMillis
                            var dragging = false
                            var longPressed = false
                            var totalDelta = Offset.Zero

                            val longPressJob = scope.launch {
                                delay(longPressMs)
                                if (!dragging) {
                                    longPressed = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnBack()
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        longPressJob.cancel()
                                        if (!dragging && !longPressed) {
                                            change.consume()
                                            handleShortTapBack()
                                        }
                                        break
                                    }
                                    if (longPressed) {
                                        change.consume()
                                        continue
                                    }
                                    val delta = change.positionChange()
                                    if (!dragging) {
                                        totalDelta += delta
                                        if (totalDelta.getDistance() > touchSlop) {
                                            dragging = true
                                            longPressJob.cancel()
                                        }
                                    }
                                    if (dragging && delta != Offset.Zero) {
                                        change.consume()
                                        val cSize = latestContainerSize
                                        val maxX = (cSize.width - btnSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                        val maxY = (cSize.height - btnSizePx - bottomSafePx).coerceAtLeast(topSafePx)
                                        val nextX = (btnOffsetX.value + delta.x).coerceIn(edgeMarginPx, maxX)
                                        val nextY = (btnOffsetY.value + delta.y).coerceIn(topSafePx, maxY)
                                        scope.launch {
                                            btnOffsetX.snapTo(nextX)
                                            btnOffsetY.snapTo(nextY)
                                        }
                                        captureButtonPatch(nextX, nextY, force = false)
                                    }
                                }
                            } finally {
                                longPressJob.cancel()
                                if (dragging) {
                                    val cSize = latestContainerSize
                                    val maxX = (cSize.width - btnSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                    val snapTargetX = if (btnOffsetX.value + btnSizePx / 2f < cSize.width / 2f) {
                                        edgeMarginPx
                                    } else {
                                        maxX
                                    }
                                    scope.launch {
                                        btnOffsetX.animateTo(
                                            targetValue = snapTargetX,
                                            animationSpec = spring(
                                                dampingRatio = 0.74f,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) {
                                            captureButtonPatch(value, btnOffsetY.value, force = false)
                                        }
                                        captureButtonPatch(snapTargetX, btnOffsetY.value, force = true)
                                    }
                                }
                            }
                        }
                    }
            ) {
                GlassCircleButton(
                    onClick = {},
                    backdrop = if (effectiveGlass != GlassLevel.OFF) buttonBackdrop else null,
                    glassLevel = effectiveGlass,
                    themeMode = btnThemeMode,
                    size = btnSizeDp,
                    enableClick = false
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
