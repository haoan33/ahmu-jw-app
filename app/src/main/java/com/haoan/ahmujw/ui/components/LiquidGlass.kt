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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.ui.components.kyant.InteractiveHighlight
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/** Global glass look: blur 0f = fully clear glass (no blur, almost no tint), 1f = strongly frosted. */
object GlassStyle {
    var blur by androidx.compose.runtime.mutableStateOf(0.6f)
}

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
 * Renders either genuine `Kyant0/AndroidLiquidGlass` frosted refractive cards (with color saturation,
 * blur, optical lens depth, `highlight = null`, and soft drop shadows) or elevated solid cards.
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
        val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.055f)
        return this
            .shadow(
                elevation = 8.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.42f else 0.11f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.42f else 0.11f)
            )
            .clip(shape)
            .background(fallbackSurfaceColor)
            .border(0.75.dp, borderColor, shape)
    }

    val blurLevel = GlassStyle.blur
    val blurDp = blurLevel * (if (glassLevel == GlassLevel.FULL) 36f else 18f)
    val refractionH = if (glassLevel == GlassLevel.FULL) 14f else 7f
    val refractionAmt = if (glassLevel == GlassLevel.FULL) 28f else 12f
    val baseAlpha = tintAlphaOverride ?: when (glassLevel) {
        GlassLevel.FULL -> if (isDark) 0.48f else 0.56f
        GlassLevel.MEDIUM -> if (isDark) 0.70f else 0.76f
        GlassLevel.OFF -> 1f
    }
    val surfaceAlpha = lerp(if (isDark) 0.14f else 0.16f, baseAlpha, blurLevel)
    val surfaceTint = if (isDark) {
        Color(0xFF14171D).copy(alpha = surfaceAlpha)
    } else {
        Color.White.copy(alpha = surfaceAlpha)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(
                brightness = if (isDark) -0.04f else 0.12f,
                saturation = 1.48f
            )
            if (blurDp > 0f) blur(blurDp.dp.toPx())
            lens(refractionH.dp.toPx(), refractionAmt.dp.toPx(), depthEffect = true)
        },
        highlight = null,
        shadow = {
            Shadow(
                radius = 16.dp,
                offset = DpOffset(0.dp, 6.dp),
                color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f)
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
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }

    val baseMod = modifier.size(size)
    val styledMod = if (backdrop != null && glassLevel != GlassLevel.OFF) {
        val blurDp = GlassStyle.blur * (if (glassLevel == GlassLevel.FULL) 28f else 14f)
        val tintA = lerp(0.12f, if (isDark) 0.44f else 0.48f, GlassStyle.blur)
        val surfaceTint = if (isDark) Color(0xFF14171D).copy(alpha = tintA) else Color.White.copy(alpha = tintA)
        baseMod
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    colorControls(brightness = if (isDark) -0.02f else 0.12f, saturation = 1.45f)
                    if (blurDp > 0.5f) blur(blurDp.dp.toPx())
                    lens(
                        14f.dp.toPx(),
                        28f.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = interactiveHighlight.pressProgress > 0.05f
                    )
                },
                highlight = { Highlight.Ambient },
                shadow = {
                    Shadow(
                        radius = 12.dp,
                        offset = DpOffset(0.dp, 4.dp),
                        color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f)
                    )
                },
                innerShadow = { InnerShadow(radius = 4f.dp, alpha = 0.4f) },
                layerBlock = {
                    val width = this.size.width
                    val heightPx = this.size.height
                    val progress = interactiveHighlight.pressProgress
                    val scale = lerp(1f, 1f + 4f.dp.toPx() / heightPx, progress)
                    val maxOffset = this.size.minDimension
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                    translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)
                    val maxDragScale = 4f.dp.toPx() / heightPx
                    val offsetAngle = atan2(offset.y, offset.x)
                    scaleX = scale + maxDragScale * abs(cos(offsetAngle) * offset.x / this.size.maxDimension) * (width / heightPx).fastCoerceAtMost(1f)
                    scaleY = scale + maxDragScale * abs(sin(offsetAngle) * offset.y / this.size.maxDimension) * (heightPx / width).fastCoerceAtMost(1f)
                },
                onDrawSurface = { drawRect(surfaceTint) }
            )
            .then(interactiveHighlight.modifier)
            .then(interactiveHighlight.gestureModifier)
            .clickable(interactionSource = null, indication = null, onClick = onClick)
    } else {
        baseMod
            .ahmuLiquidGlass(
                backdrop = null,
                glassLevel = GlassLevel.OFF,
                shape = CircleShape,
                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                isDark = isDark
            )
            .clickable(onClick = onClick)
    }

    Box(
        modifier = styledMod,
        contentAlignment = Alignment.Center,
        content = content
    )
}
