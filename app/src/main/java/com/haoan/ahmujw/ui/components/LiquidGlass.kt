package com.haoan.ahmujw.ui.components

import android.content.Context
import android.graphics.BlurMaskFilter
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.ui.components.kyant.InteractiveHighlight
import com.kyant.backdrop.Backdrop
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

/**
 * Global categorized liquid glass blur settings:
 * - Type 1 (GlassCircleButton): always 0 blur (clear optical lens), not configurable.
 * - Type 5 (Main content cards): `cardBlur`, readability-first.
 * - Type 4 (Menus, bottom tabs, filter pills & popups): `menuBlur`.
 */
object GlassStyle {
    var cardBlur by androidx.compose.runtime.mutableStateOf(0.68f)
    var menuBlur by androidx.compose.runtime.mutableStateOf(0.55f)
    var blur: Float
        get() = cardBlur
        set(value) { cardBlur = value }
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
 * Draws a CSS `box-shadow`-equivalent symmetric Gaussian shadow behind any shape,
 * replacing Android's harsh 3D elevation `.shadow(...)` which distorts with screen position.
 */
fun Modifier.softBoxShadow(
    shape: Shape,
    blurRadius: Dp,
    offsetY: Dp = 0.dp,
    offsetX: Dp = 0.dp,
    color: Color,
    alphaProvider: (() -> Float)? = null
): Modifier = this.drawWithCache {
    if (color.alpha <= 0f || size.width <= 0f || size.height <= 0f) {
        return@drawWithCache onDrawBehind {}
    }
    val blurPx = blurRadius.toPx()
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()
    val baseAlpha = color.alpha
    val outline = shape.createOutline(size, layoutDirection, this)
    val uniformRoundRect = (outline as? Outline.Rounded)?.roundRect?.takeIf { rr ->
        rr.topLeftCornerRadius == rr.topRightCornerRadius &&
            rr.topLeftCornerRadius == rr.bottomLeftCornerRadius &&
            rr.topLeftCornerRadius == rr.bottomRightCornerRadius
    }
    val androidPath = if (uniformRoundRect == null && outline !is Outline.Rectangle) {
        Path().apply { addOutline(outline) }.asAndroidPath()
    } else null
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        this.color = color.toArgb()
        if (blurPx > 0.5f) {
            maskFilter = BlurMaskFilter(blurPx * 0.85f, BlurMaskFilter.Blur.NORMAL)
        }
    }
    onDrawBehind {
        val factor = (alphaProvider?.invoke() ?: 1f).coerceIn(0f, 1f)
        if (factor <= 0.001f) return@onDrawBehind
        paint.alpha = (baseAlpha * factor * 255f).toInt().coerceIn(0, 255)
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            when {
                uniformRoundRect != null -> {
                    nc.drawRoundRect(
                        uniformRoundRect.left + dx,
                        uniformRoundRect.top + dy,
                        uniformRoundRect.right + dx,
                        uniformRoundRect.bottom + dy,
                        uniformRoundRect.topLeftCornerRadius.x,
                        uniformRoundRect.topLeftCornerRadius.y,
                        paint
                    )
                }
                outline is Outline.Rectangle -> {
                    nc.drawRect(dx, dy, size.width + dx, size.height + dy, paint)
                }
                androidPath != null -> {
                    nc.save()
                    nc.translate(dx, dy)
                    nc.drawPath(androidPath, paint)
                    nc.restore()
                }
            }
        }
    }
}

/**
 * Standard card container matching `prototypes/index.html` `--card-shadow` and `1px solid var(--line)`.
 */
@Composable
fun Modifier.softCardSurface(
    cornerRadius: Dp = 22.dp,
    isDark: Boolean,
    surfaceColor: Color = MaterialTheme.colorScheme.surface
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
    return this
        .softBoxShadow(
            shape = shape,
            blurRadius = if (isDark) 20.dp else 16.dp,
            offsetY = if (isDark) 6.dp else 4.dp,
            color = shadowColor
        )
        .clip(shape)
        .background(surfaceColor)
        .border(1.dp, borderColor, shape)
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
        val borderColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
        val shadowColor = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
        return this
            .softBoxShadow(
                shape = shape,
                blurRadius = if (isDark) 20.dp else 16.dp,
                offsetY = if (isDark) 6.dp else 4.dp,
                color = shadowColor
            )
            .clip(shape)
            .background(fallbackSurfaceColor)
            .border(1.dp, borderColor, shape)
    }

    val blurLevel = GlassStyle.cardBlur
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
                radius = if (isDark) 24.dp else 22.dp,
                offset = DpOffset(0.dp, 8.dp),
                color = if (isDark) Color.Black.copy(alpha = 0.40f) else Color(0xFF0F172A).copy(alpha = 0.08f)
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
    backdrop: Backdrop?,
    glassLevel: GlassLevel,
    themeMode: ThemeMode,
    size: Dp = 44.dp,
    enableClick: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isDarkPalette(themeMode)
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }

    val baseMod = modifier.size(size)
    // Type 1: Circular functional buttons are ALWAYS 0 blur (fully clear refractive glass lens).
    // Keep brightness at 0f and tint ultra-sheer so light pastel backgrounds never clip to solid white.
    val styledMod = if (backdrop != null && glassLevel != GlassLevel.OFF) {
        val surfaceTint = if (isDark) Color(0xFF14171D).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f)
        baseMod
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    colorControls(brightness = if (isDark) -0.02f else 0f, saturation = 1.38f)
                    lens(
                        16f.dp.toPx(),
                        32f.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = interactiveHighlight.pressProgress > 0.05f
                    )
                },
                highlight = { Highlight.Ambient },
                shadow = {
                    Shadow(
                        radius = 16.dp,
                        offset = DpOffset(0.dp, 4.dp),
                        color = if (isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF0F172A).copy(alpha = 0.075f)
                    )
                },
                innerShadow = { InnerShadow(radius = 3f.dp, alpha = 0.16f) },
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
            .let { if (enableClick) it.clickable(interactionSource = null, indication = null, onClick = onClick) else it }
    } else {
        baseMod
            .ahmuLiquidGlass(
                backdrop = null,
                glassLevel = GlassLevel.OFF,
                shape = CircleShape,
                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                isDark = isDark
            )
            .let { if (enableClick) it.clickable(onClick = onClick) else it }
    }

    Box(
        modifier = styledMod,
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Type 4: Liquid Glass pill button for menu/filter triggers (e.g. "全部学期 ▾", Campus/Building selector).
 * Follows `GlassStyle.menuBlur`.
 */
@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    glassLevel: GlassLevel,
    themeMode: ThemeMode,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isDarkPalette(themeMode)
    val shape = CircleShape
    val styledMod = if (backdrop != null && glassLevel != GlassLevel.OFF) {
        val blurLevel = GlassStyle.menuBlur
        val blurDp = blurLevel * (if (glassLevel == GlassLevel.FULL) 26f else 14f)
        val tintAlpha = lerp(if (isDark) 0.20f else 0.24f, if (isDark) 0.56f else 0.64f, blurLevel)
        val surfaceTint = if (isDark) Color(0xFF14171D).copy(alpha = tintAlpha) else Color.White.copy(alpha = tintAlpha)
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    colorControls(brightness = if (isDark) -0.02f else 0.12f, saturation = 1.48f)
                    if (blurDp > 0.5f) blur(blurDp.dp.toPx())
                    lens(10f.dp.toPx(), 20f.dp.toPx(), depthEffect = true)
                },
                highlight = { Highlight.Ambient },
                shadow = {
                    Shadow(
                        radius = 14.dp,
                        offset = DpOffset(0.dp, 4.dp),
                        color = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.08f)
                    )
                },
                innerShadow = null,
                onDrawSurface = { drawRect(surfaceTint) }
            )
            .clickable(onClick = onClick)
    } else {
        modifier
            .softCardSurface(cornerRadius = 999.dp, isDark = isDark)
            .clickable(onClick = onClick)
    }

    Box(
        modifier = styledMod,
        contentAlignment = Alignment.Center,
        content = content
    )
}
