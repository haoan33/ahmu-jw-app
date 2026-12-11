package com.haoan.ahmujw.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow

@Composable
fun rememberEffectiveGlassLevel(requested: GlassLevel): GlassLevel {
    val context = LocalContext.current
    val isPowerSave = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }
    return if (isPowerSave) GlassLevel.OFF else requested
}

@Composable
fun isDarkPalette(themeMode: ThemeMode): Boolean {
    val sysDark = isSystemInDarkTheme()
    return when (themeMode) {
        ThemeMode.SYSTEM -> sysDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

/**
 * Applies hardware-accelerated `Kyant0/AndroidLiquidGlass` optical blur, vibrancy, and lens refraction
 * with `highlight = null` (eliminating harsh specular rim artifacts) and subtle surface tinting.
 */
fun Modifier.ahmuLiquidGlass(
    backdrop: LayerBackdrop?,
    glassLevel: GlassLevel,
    shape: Shape,
    fallbackSurfaceColor: Color,
    isDark: Boolean,
    tintAlphaOverride: Float? = null
): Modifier {
    if (backdrop == null || glassLevel == GlassLevel.OFF) {
        val borderColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
        return this
            .shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.06f)
            )
            .clip(shape)
            .background(fallbackSurfaceColor)
            .border(0.75.dp, borderColor, shape)
    }

    val blurDp = if (glassLevel == GlassLevel.FULL) 24f else 11f
    val refractionH = if (glassLevel == GlassLevel.FULL) 16f else 8f
    val refractionAmt = if (glassLevel == GlassLevel.FULL) 32f else 14f
    val surfaceAlpha = tintAlphaOverride ?: when (glassLevel) {
        GlassLevel.FULL -> if (isDark) 0.32f else 0.24f
        GlassLevel.MEDIUM -> if (isDark) 0.56f else 0.50f
        GlassLevel.OFF -> 1f
    }
    val surfaceTint = if (isDark) {
        Color(0xFF14171D).copy(alpha = surfaceAlpha)
    } else {
        Color.White.copy(alpha = surfaceAlpha)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurDp.dp.toPx())
            lens(refractionH.dp.toPx(), refractionAmt.dp.toPx())
        },
        highlight = null,
        shadow = {
            Shadow(
                radius = 14.dp,
                offset = DpOffset(0.dp, 5.dp),
                color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.08f)
            )
        },
        innerShadow = null,
        onDrawSurface = {
            drawRect(surfaceTint)
        }
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop?,
    glassLevel: GlassLevel,
    themeMode: ThemeMode,
    useGlassOnCard: Boolean,
    cornerRadius: Dp = 22.dp,
    tintAlphaOverride: Float? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isDark = isDarkPalette(themeMode)
    val effectiveLevel = if (useGlassOnCard) glassLevel else GlassLevel.OFF
    val cardModifier = modifier
        .ahmuLiquidGlass(
            backdrop = backdrop,
            glassLevel = effectiveLevel,
            shape = shape,
            fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
            isDark = isDark,
            tintAlphaOverride = tintAlphaOverride
        )
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Box(modifier = cardModifier, content = content)
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop?,
    glassLevel: GlassLevel,
    themeMode: ThemeMode,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isDarkPalette(themeMode)
    Box(
        modifier = modifier
            .size(size)
            .ahmuLiquidGlass(
                backdrop = backdrop,
                glassLevel = glassLevel,
                shape = CircleShape,
                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                isDark = isDark,
                tintAlphaOverride = if (glassLevel == GlassLevel.FULL) {
                    if (isDark) 0.36f else 0.28f
                } else null
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}
