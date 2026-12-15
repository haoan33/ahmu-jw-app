package com.haoan.ahmujw.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.pow

/**
 * Pure pixel-level analyzer that maps normalized screen regions to the rendered wallpaper
 * (accounting for center-crop, landscape ambient-blur portrait framing, brightness, and opacity),
 * computes WCAG linear luminance and CIELAB perceptual lightness L*, and decides crisp ink styling
 * without harsh halos around dark text.
 */
object WallpaperColorSampler {

    data class RegionMetrics(
        val preferLightInk: Boolean,
        val meanLStar: Float,
        val p15LStar: Float,
        val p85LStar: Float,
        val worstContrast: Float,
        val scrimAlpha: Float
    )

    data class NormalizedRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    fun evaluateRegion(
        sampleGrid: IntArray,
        sampleWidth: Int,
        sampleHeight: Int,
        imageWidth: Int,
        imageHeight: Int,
        screenWidthPx: Float,
        screenHeightPx: Float,
        useAmbientBlurForPortrait: Boolean,
        bgBrightness: Float,
        bgOpacity: Float,
        isDarkTheme: Boolean,
        region: NormalizedRect
    ): RegionMetrics {
        if (sampleGrid.isEmpty() || sampleWidth <= 0 || sampleHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) {
            val fallbackLight = isDarkTheme
            return RegionMetrics(
                preferLightInk = fallbackLight,
                meanLStar = if (fallbackLight) 10f else 92f,
                p15LStar = if (fallbackLight) 10f else 92f,
                p85LStar = if (fallbackLight) 10f else 92f,
                worstContrast = 12f,
                scrimAlpha = 0f
            )
        }

        val safeScreenW = screenWidthPx.coerceAtLeast(1f)
        val safeScreenH = screenHeightPx.coerceAtLeast(1f)
        val screenRatio = safeScreenW / safeScreenH
        val imgRatio = imageWidth.toFloat() / imageHeight.toFloat()
        val brightness = bgBrightness.coerceIn(0.1f, 1.5f)
        val opacity = bgOpacity.coerceIn(0f, 1f)

        // Approximate average color of defaultBgBrush in light / dark mode
        val baseR = if (isDarkTheme) 15f / 255f else 230f / 255f
        val baseG = if (isDarkTheme) 23f / 255f else 239f / 255f
        val baseB = if (isDarkTheme) 42f / 255f else 253f / 255f

        val cols = 8
        val rows = 6
        val count = cols * rows
        val ys = FloatArray(count)
        val lStars = FloatArray(count)

        val centerWidthFrac = if (useAmbientBlurForPortrait) {
            (imgRatio / screenRatio).coerceIn(0.25f, 1.0f)
        } else {
            1.0f
        }
        val centerLeft = 0.5f - centerWidthFrac * 0.5f
        val centerRight = 0.5f + centerWidthFrac * 0.5f

        var idx = 0
        for (ry in 0 until rows) {
            val sy = region.top + (region.bottom - region.top) * ((ry + 0.5f) / rows)
            for (rx in 0 until cols) {
                val sx = region.left + (region.right - region.left) * ((rx + 0.5f) / cols)

                val rgb = if (useAmbientBlurForPortrait) {
                    val (cropU, cropV) = mapCropUv(sx, sy, imgRatio, screenRatio)
                    val wingColor = sampleBlurredRgb(sampleGrid, sampleWidth, sampleHeight, cropU, cropV)
                    if (sx in centerLeft..centerRight) {
                        val fx = ((sx - centerLeft) / centerWidthFrac).coerceIn(0f, 1f)
                        val featherAlpha = computePortraitFeatherAlpha(fx)
                        val fgColor = sampleBilinearRgb(sampleGrid, sampleWidth, sampleHeight, fx, sy)
                        floatArrayOf(
                            wingColor[0] * (1f - featherAlpha) + fgColor[0] * featherAlpha,
                            wingColor[1] * (1f - featherAlpha) + fgColor[1] * featherAlpha,
                            wingColor[2] * (1f - featherAlpha) + fgColor[2] * featherAlpha
                        )
                    } else {
                        wingColor
                    }
                } else {
                    val (u, v) = mapCropUv(sx, sy, imgRatio, screenRatio)
                    sampleBilinearRgb(sampleGrid, sampleWidth, sampleHeight, u, v)
                }

                val wallR = (rgb[0] * brightness).coerceIn(0f, 1f)
                val wallG = (rgb[1] * brightness).coerceIn(0f, 1f)
                val wallB = (rgb[2] * brightness).coerceIn(0f, 1f)

                val compR = baseR * (1f - opacity) + wallR * opacity
                val compG = baseG * (1f - opacity) + wallG * opacity
                val compB = baseB * (1f - opacity) + wallB * opacity

                val y = relativeLuminance(compR, compG, compB)
                ys[idx] = y
                lStars[idx] = luminanceToLStar(y)
                idx++
            }
        }

        val sortedYs = ys.sortedArray()
        val sortedLs = lStars.sortedArray()
        val meanL = lStars.average().toFloat()
        val medianL = sortedLs[count / 2]
        val p15Idx = (count * 0.15f).toInt().coerceIn(0, count - 1)
        val p85Idx = (count * 0.85f).toInt().coerceIn(0, count - 1)
        val p15L = sortedLs[p15Idx]
        val p85L = sortedLs[p85Idx]
        val p15Y = sortedYs[p15Idx]
        val p85Y = sortedYs[p85Idx]

        // Dark ink (#0F172A, Y ≈ 0.0086) only looks clean without a white halo when the region is truly light
        // and not dominated by dark patches (tree shadows, dark roofs, etc.).
        val useDarkInk = (meanL >= 56f && medianL >= 54f && p15L >= 38f) ||
            (meanL >= 66f && medianL >= 64f && p15L >= 28f)
        val preferLight = !useDarkInk

        val darkInkLuminance = 0.0086f
        val worstContrast = if (preferLight) {
            (1.0f + 0.05f) / (p85Y + 0.05f)
        } else {
            (p15Y + 0.05f) / (darkInkLuminance + 0.05f)
        }

        // Only add a gentle, wide radial scrim when the chosen ink hits busy/borderline spots (< 4.5 contrast).
        val scrimAlpha = when {
            worstContrast >= 4.6f -> 0f
            worstContrast >= 3.2f -> ((4.6f - worstContrast) / 1.4f) * (if (preferLight) 0.18f else 0.24f)
            else -> {
                val extra = ((3.2f - worstContrast).coerceAtMost(1.8f) / 1.8f) * 0.14f
                (if (preferLight) 0.18f else 0.24f) + extra
            }
        }.coerceIn(0f, 0.38f)

        return RegionMetrics(
            preferLightInk = preferLight,
            meanLStar = meanL,
            p15LStar = p15L,
            p85LStar = p85L,
            worstContrast = worstContrast,
            scrimAlpha = scrimAlpha
        )
    }

    private fun mapCropUv(sx: Float, sy: Float, imgRatio: Float, screenRatio: Float): Pair<Float, Float> {
        return if (imgRatio > screenRatio) {
            val visibleWidthFrac = (screenRatio / imgRatio).coerceIn(0.05f, 1f)
            val u = (0.5f + (sx - 0.5f) * visibleWidthFrac).coerceIn(0f, 1f)
            u to sy.coerceIn(0f, 1f)
        } else {
            val visibleHeightFrac = (imgRatio / screenRatio).coerceIn(0.05f, 1f)
            val v = (0.5f + (sy - 0.5f) * visibleHeightFrac).coerceIn(0f, 1f)
            sx.coerceIn(0f, 1f) to v
        }
    }

    private fun computePortraitFeatherAlpha(fx: Float): Float = when {
        fx <= 0f || fx >= 1f -> 0f
        fx < 0.11f -> (fx / 0.11f) * 0.45f
        fx < 0.24f -> 0.45f + ((fx - 0.11f) / 0.13f) * 0.55f
        fx <= 0.76f -> 1f
        fx <= 0.89f -> 1f - ((fx - 0.76f) / 0.13f) * 0.55f
        else -> 0.45f * (1f - (fx - 0.89f) / 0.11f)
    }

    private fun sampleBilinearRgb(
        pixels: IntArray,
        width: Int,
        height: Int,
        u: Float,
        v: Float
    ): FloatArray {
        val x = (u.coerceIn(0f, 1f) * (width - 1))
        val y = (v.coerceIn(0f, 1f) * (height - 1))
        val x0 = x.toInt().coerceIn(0, width - 1)
        val y0 = y.toInt().coerceIn(0, height - 1)
        val x1 = (x0 + 1).coerceAtMost(width - 1)
        val y1 = (y0 + 1).coerceAtMost(height - 1)
        val tx = x - x0
        val ty = y - y0

        val c00 = pixels[y0 * width + x0]
        val c10 = pixels[y0 * width + x1]
        val c01 = pixels[y1 * width + x0]
        val c11 = pixels[y1 * width + x1]

        fun lerpChan(shift: Int): Float {
            val v00 = ((c00 ushr shift) and 0xFF) / 255f
            val v10 = ((c10 ushr shift) and 0xFF) / 255f
            val v01 = ((c01 ushr shift) and 0xFF) / 255f
            val v11 = ((c11 ushr shift) and 0xFF) / 255f
            val top = v00 + (v10 - v00) * tx
            val bot = v01 + (v11 - v01) * tx
            return top + (bot - top) * ty
        }

        return floatArrayOf(lerpChan(16), lerpChan(8), lerpChan(0))
    }

    private fun sampleBlurredRgb(
        pixels: IntArray,
        width: Int,
        height: Int,
        u: Float,
        v: Float
    ): FloatArray {
        val cx = (u.coerceIn(0f, 1f) * (width - 1)).toInt()
        val cy = (v.coerceIn(0f, 1f) * (height - 1)).toInt()
        var rSum = 0f
        var gSum = 0f
        var bSum = 0f
        var n = 0
        for (dy in -2..2 step 2) {
            val py = (cy + dy).coerceIn(0, height - 1)
            for (dx in -2..2 step 2) {
                val px = (cx + dx).coerceIn(0, width - 1)
                val c = pixels[py * width + px]
                rSum += ((c ushr 16) and 0xFF) / 255f
                gSum += ((c ushr 8) and 0xFF) / 255f
                bSum += (c and 0xFF) / 255f
                n++
            }
        }
        return floatArrayOf(rSum / n, gSum / n, bSum / n)
    }

    fun relativeLuminance(rSrgb: Float, gSrgb: Float, bSrgb: Float): Float {
        val r = srgbToLinear(rSrgb)
        val g = srgbToLinear(gSrgb)
        val b = srgbToLinear(bSrgb)
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    private fun srgbToLinear(c: Float): Float {
        val v = c.coerceIn(0f, 1f)
        return if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    fun luminanceToLStar(y: Float): Float {
        val safeY = y.coerceIn(0f, 1f)
        return if (safeY > 0.008856f) {
            116f * safeY.pow(1f / 3f) - 16f
        } else {
            903.3f * safeY
        }
    }
}

data class AdaptiveInkStyle(
    val isLightInk: Boolean,
    val primaryColor: Color,
    val secondaryColor: Color,
    val shadow: Shadow? = null,
    val scrimColor: Color = Color.Transparent,
    val scrimAlpha: Float = 0f
) {
    companion object {
        fun forWallpaper(metrics: WallpaperColorSampler.RegionMetrics): AdaptiveInkStyle {
            return if (metrics.preferLightInk) {
                AdaptiveInkStyle(
                    isLightInk = true,
                    primaryColor = Color.White,
                    secondaryColor = Color.White.copy(alpha = 0.86f),
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.34f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 7f
                    ),
                    scrimColor = Color.Black,
                    scrimAlpha = metrics.scrimAlpha
                )
            } else {
                // Dark ink NEVER uses a white character halo; a wide soft light wash handles busy backgrounds cleanly.
                AdaptiveInkStyle(
                    isLightInk = false,
                    primaryColor = Color(0xFF0F172A),
                    secondaryColor = Color(0xFF1E293B),
                    shadow = null,
                    scrimColor = Color.White,
                    scrimAlpha = metrics.scrimAlpha
                )
            }
        }

        fun defaultForTheme(isDark: Boolean): AdaptiveInkStyle {
            return if (isDark) {
                AdaptiveInkStyle(
                    isLightInk = true,
                    primaryColor = AhmuColors.DarkInk,
                    secondaryColor = AhmuColors.DarkInkSecondary,
                    shadow = null
                )
            } else {
                AdaptiveInkStyle(
                    isLightInk = false,
                    primaryColor = AhmuColors.LightInk,
                    secondaryColor = AhmuColors.LightInkSecondary,
                    shadow = null
                )
            }
        }
    }
}

data class WallpaperInkProfile(
    val topLeft: AdaptiveInkStyle,
    val topRight: AdaptiveInkStyle,
    val scheduleWeekRow: AdaptiveInkStyle,
    val scheduleLeftAxis: AdaptiveInkStyle,
    val lightStatusBarIcons: Boolean
) {
    companion object {
        fun defaultForTheme(isDark: Boolean): WallpaperInkProfile {
            val base = AdaptiveInkStyle.defaultForTheme(isDark)
            return WallpaperInkProfile(
                topLeft = base,
                topRight = base,
                scheduleWeekRow = base,
                scheduleLeftAxis = base,
                lightStatusBarIcons = isDark
            )
        }
    }
}

/**
 * Draws an unclipped, soft elliptical radial atmospheric wash behind text directly on a busy wallpaper.
 * Produces zero visible box edge and avoids ugly per-glyph white glows around dark text.
 */
fun Modifier.adaptiveTextScrim(style: AdaptiveInkStyle): Modifier {
    if (style.scrimAlpha <= 0.01f || style.scrimColor == Color.Transparent) return this
    return this.drawBehind {
        if (size.width <= 1f || size.height <= 1f) return@drawBehind
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rx = (size.width * 0.72f).coerceAtLeast(size.height * 1.45f).coerceAtLeast(48f)
        val ry = (size.height * 1.65f).coerceAtLeast(28.dp.toPx()).coerceAtLeast(32f)
        val base = style.scrimColor
        val a = style.scrimAlpha
        withTransform({
            scale(scaleX = 1f, scaleY = ry / rx, pivot = Offset(cx, cy))
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to base.copy(alpha = a),
                    0.42f to base.copy(alpha = a * 0.65f),
                    0.76f to base.copy(alpha = a * 0.22f),
                    1.00f to Color.Transparent,
                    center = Offset(cx, cy),
                    radius = rx
                ),
                radius = rx,
                center = Offset(cx, cy)
            )
        }
    }
}
