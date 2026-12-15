package com.haoan.ahmujw.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperContrastTest {

    private fun solidGrid(width: Int, height: Int, argb: Int): IntArray =
        IntArray(width * height) { argb }

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    @Test
    fun `uniform light background picks dark ink with zero scrim`() {
        val grid = solidGrid(32, 32, argb(240, 246, 255))
        val metrics = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = 32,
            sampleHeight = 32,
            imageWidth = 1920,
            imageHeight = 1080,
            screenWidthPx = 2800f,
            screenHeightPx = 1800f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.9f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.02f, 0.02f, 0.44f, 0.14f)
        )
        assertFalse(metrics.preferLightInk)
        assertEquals(0f, metrics.scrimAlpha, 0.001f)
    }

    @Test
    fun `uniform dark background picks light ink with zero scrim`() {
        val grid = solidGrid(32, 32, argb(24, 34, 52))
        val metrics = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = 32,
            sampleHeight = 32,
            imageWidth = 1920,
            imageHeight = 1080,
            screenWidthPx = 2800f,
            screenHeightPx = 1800f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.9f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.02f, 0.02f, 0.44f, 0.14f)
        )
        assertTrue(metrics.preferLightInk)
        assertEquals(0f, metrics.scrimAlpha, 0.001f)
    }

    @Test
    fun `split dark-left and bright-right wallpaper selects white left ink and dark right ink`() {
        val w = 32
        val h = 32
        val grid = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) argb(46, 58, 84) else argb(215, 232, 248)
        }
        val left = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = w,
            sampleHeight = h,
            imageWidth = 1920,
            imageHeight = 1080,
            screenWidthPx = 2800f,
            screenHeightPx = 1800f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.9f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.02f, 0.02f, 0.44f, 0.14f)
        )
        val right = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = w,
            sampleHeight = h,
            imageWidth = 1920,
            imageHeight = 1080,
            screenWidthPx = 2800f,
            screenHeightPx = 1800f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.9f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.54f, 0.02f, 0.94f, 0.14f)
        )

        assertTrue(left.preferLightInk)
        assertFalse(right.preferLightInk)
    }

    @Test
    fun `bright wallpaper in dark theme adapts to opacity`() {
        val grid = solidGrid(32, 32, argb(245, 245, 245))
        val highOpacity = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = 32,
            sampleHeight = 32,
            imageWidth = 1080,
            imageHeight = 1920,
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.90f,
            isDarkTheme = true,
            region = WallpaperColorSampler.NormalizedRect(0.03f, 0.03f, 0.72f, 0.16f)
        )
        val lowOpacity = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = 32,
            sampleHeight = 32,
            imageWidth = 1080,
            imageHeight = 1920,
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.20f,
            isDarkTheme = true,
            region = WallpaperColorSampler.NormalizedRect(0.03f, 0.03f, 0.72f, 0.16f)
        )

        assertFalse(highOpacity.preferLightInk)
        assertTrue(lowOpacity.preferLightInk)
    }

    @Test
    fun `crop mapping ignores clipped top band of portrait image on landscape screen`() {
        val w = 32
        val h = 32
        // Top & bottom 25% are pitch black, middle 50% (which stays visible under landscape crop) is bright white
        val grid = IntArray(w * h) { idx ->
            val y = idx / w
            if (y in 8..23) argb(242, 245, 250) else argb(12, 14, 18)
        }
        val metrics = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = w,
            sampleHeight = h,
            imageWidth = 1000,
            imageHeight = 2000,
            screenWidthPx = 2400f,
            screenHeightPx = 1200f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.95f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.02f, 0.02f, 0.44f, 0.14f)
        )
        // Visible height fraction is (0.5 / 2.0) = 0.25 -> v in [0.375..0.625], all inside bright middle!
        assertFalse(metrics.preferLightInk)
    }

    @Test
    fun `mixed light sky and dark leaves falls back to crisp white ink`() {
        val w = 32
        val h = 32
        // 67% bright sky, 33% dark leaf clusters (2-column bands) -> too busy for shadowless dark ink
        val grid = IntArray(w * h) { idx ->
            val x = idx % w
            if (x % 6 < 2) argb(24, 38, 22) else argb(215, 232, 246)
        }
        val metrics = WallpaperColorSampler.evaluateRegion(
            sampleGrid = grid,
            sampleWidth = w,
            sampleHeight = h,
            imageWidth = 1920,
            imageHeight = 1080,
            screenWidthPx = 2800f,
            screenHeightPx = 1800f,
            useAmbientBlurForPortrait = false,
            bgBrightness = 1.0f,
            bgOpacity = 0.90f,
            isDarkTheme = false,
            region = WallpaperColorSampler.NormalizedRect(0.54f, 0.02f, 0.94f, 0.14f)
        )
        assertTrue(metrics.preferLightInk)
    }
}
