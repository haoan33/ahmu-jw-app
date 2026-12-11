package com.haoan.ahmujw.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.haoan.ahmujw.domain.model.ThemeMode

object AhmuColors {
    val AccentBlue = Color(0xFF2563EB)
    val AccentIndigo = Color(0xFF4F46E5)
    val AccentBlueDark = Color(0xFF60A5FA)
    val DangerRed = Color(0xFFDC2626)
    val WarnAmberText = Color(0xFFB45309)
    val WarnAmberBg = Color(0x1FF59E0B)
    val WarnAmberTextDark = Color(0xFFFCD34D)

    val LightCanvas = Color(0xFFF3F5F9)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceMuted = Color(0xFFECEFF4)
    val LightInk = Color(0xFF0F172A)
    val LightInkSecondary = Color(0xFF475569)
    val LightOutline = Color(0x120F172A)

    val DarkCanvas = Color(0xFF0B0D12)
    val DarkSurface = Color(0xFF14171D)
    val DarkSurfaceMuted = Color(0xFF1C2029)
    val DarkInk = Color(0xFFF8FAFC)
    val DarkInkSecondary = Color(0xFFCBD5E1)
    val DarkOutline = Color(0x16FFFFFF)
}

@Composable
fun AhmuTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    hasWallpaper: Boolean = false,
    wallpaperBrightness: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = AhmuColors.AccentBlueDark,
            secondary = Color(0xFF818CF8),
            background = AhmuColors.DarkCanvas,
            surface = AhmuColors.DarkSurface,
            surfaceVariant = AhmuColors.DarkSurfaceMuted,
            onBackground = AhmuColors.DarkInk,
            onSurface = AhmuColors.DarkInk,
            onSurfaceVariant = AhmuColors.DarkInkSecondary,
            outline = AhmuColors.DarkOutline,
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = AhmuColors.AccentBlue,
            secondary = AhmuColors.AccentIndigo,
            background = AhmuColors.LightCanvas,
            surface = AhmuColors.LightSurface,
            surfaceVariant = AhmuColors.LightSurfaceMuted,
            onBackground = AhmuColors.LightInk,
            onSurface = AhmuColors.LightInk,
            onSurfaceVariant = AhmuColors.LightInkSecondary,
            outline = AhmuColors.LightOutline,
            error = AhmuColors.DangerRed
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            // Keep status bar icons crisp against dark mode or dimmed wallpapers
            val useDarkStatusIcons = !isDark && (!hasWallpaper || wallpaperBrightness >= 0.7f)
            controller.isAppearanceLightStatusBars = useDarkStatusIcons
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
