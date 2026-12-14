package com.haoan.ahmujw.ui.components.kyant

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.haoan.ahmujw.ui.components.GlassStyle
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private val CapsuleShape = RoundedCornerShape(percent = 50)
@Suppress("FunctionName")
private fun Capsule() = CapsuleShape

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(Capsule())
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val accentColor = if (isLightTheme) Color(0xFF2563EB) else Color(0xFF60A5FA)
    val blurLevel = GlassStyle.menuBlur
    val containerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(lerp(0.14f, 0.45f, blurLevel))
    } else {
        Color(0xFF14171D).copy(lerp(0.18f, 0.48f, blurLevel))
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth.coerceAtLeast(1)).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 76f / 56f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> }
            )
        }

        // Single source of truth: whenever parent selectedTabIndex changes, animate droplet smoothly
        LaunchedEffect(selectedTabIndex) {
            dampedDragAnimation.animateToValue(selectedTabIndex.toFloat())
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        // Horizontal-only drag gesture on container so taps & long-presses ALWAYS pass straight to tabs
        val barDragModifier = Modifier.pointerInput(tabsCount, tabWidth, isLtr) {
            detectHorizontalDragGestures(
                onDragStart = { dampedDragAnimation.press() },
                onDragEnd = {
                    val target = dampedDragAnimation.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    dampedDragAnimation.animateToValue(target.toFloat())
                    dampedDragAnimation.release()
                    currentOnTabSelected(target)
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDragCancel = {
                    val target = dampedDragAnimation.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    dampedDragAnimation.animateToValue(target.toFloat())
                    dampedDragAnimation.release()
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onHorizontalDrag = { _, dragAmount ->
                    dampedDragAnimation.updateValue(
                        (dampedDragAnimation.targetValue + dragAmount / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount)
                    }
                }
            )
        }

        Box(Modifier.fillMaxWidth().then(barDragModifier), contentAlignment = Alignment.CenterStart) {
        // 1. Base Frosted Glass Pill Bar
        Row(
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        colorControls(brightness = if (isLightTheme) 0.10f else -0.04f, saturation = 1.45f)
                        if (blurLevel > 0.02f) blur(26f.dp.toPx() * blurLevel)
                        lens(20f.dp.toPx(), 24f.dp.toPx(), depthEffect = true)
                    },
                    highlight = null,
                    shadow = {
                        Shadow(
                            radius = 24.dp,
                            offset = DpOffset(0.dp, 8.dp),
                            color = if (isLightTheme) Color(0xFF0F172A).copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.40f)
                        )
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 10f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .height(46f.dp)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )

        // 2. Hidden magnified accented layer recorded into tabsBackdrop for refractive lens droplet
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.22f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            if (blurLevel > 0.02f) blur(16f.dp.toPx() * blurLevel)
                            lens(24f.dp.toPx() * progress, 24f.dp.toPx() * progress)
                        },
                        highlight = null,
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .height(38f.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // 3. Sliding Liquid Lens Droplet Indicator (visually refracts & magnifies underlying tabs)
        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX = if (isLtr) {
                        dampedDragAnimation.value * tabWidth + panelOffset
                    } else {
                        size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                    }
                }
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * (0.35f + 0.65f * progress),
                            16f.dp.toPx() * (0.35f + 0.65f * progress),
                            depthEffect = true,
                            chromaticAberration = progress > 0.05f
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(alpha = 0.35f * progress)
                    },
                    shadow = {
                        Shadow(
                            radius = 10.dp,
                            offset = DpOffset(0.dp, 2.dp),
                            color = if (isLightTheme) Color(0xFF0F172A).copy(alpha = 0.075f) else Color.Black.copy(alpha = 0.28f)
                        )
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 8f.dp * progress, alpha = 0.6f * progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) Color.White.copy(0.68f) else Color.White.copy(0.18f),
                            alpha = 1f - 0.75f * progress
                        )
                    }
                )
                .height(38f.dp)
                .fillMaxWidth(1f / tabsCount)
        )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColumnScope.LiquidSideTab(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(Capsule())
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .fillMaxWidth()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/**
 * Vertical pure-text counterpart of LiquidBottomTabs for landscape right-edge navigation.
 * Keeps the exact same optical liquid-glass refraction, vertical sliding droplet, and tap/long-press behavior.
 */
@Composable
fun LiquidSideTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val accentColor = if (isLightTheme) Color(0xFF2563EB) else Color(0xFF60A5FA)
    val blurLevel = GlassStyle.menuBlur
    val containerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(lerp(0.14f, 0.45f, blurLevel))
    } else {
        Color(0xFF14171D).copy(lerp(0.18f, 0.48f, blurLevel))
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        val tabHeight = with(density) {
            (constraints.maxHeight.toFloat() - 8f.dp.toPx()).coerceAtLeast(1f) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxHeight.coerceAtLeast(1)).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val animationScope = rememberCoroutineScope()
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.24f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> }
            )
        }

        LaunchedEffect(selectedTabIndex) {
            dampedDragAnimation.animateToValue(selectedTabIndex.toFloat())
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        size.width / 2f,
                        (dampedDragAnimation.value + 0.5f) * tabHeight + panelOffset
                    )
                }
            )
        }

        val barDragModifier = Modifier.pointerInput(tabsCount, tabHeight) {
            detectVerticalDragGestures(
                onDragStart = { dampedDragAnimation.press() },
                onDragEnd = {
                    val target = dampedDragAnimation.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    dampedDragAnimation.animateToValue(target.toFloat())
                    dampedDragAnimation.release()
                    currentOnTabSelected(target)
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDragCancel = {
                    val target = dampedDragAnimation.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    dampedDragAnimation.animateToValue(target.toFloat())
                    dampedDragAnimation.release()
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onVerticalDrag = { _, dragAmount ->
                    dampedDragAnimation.updateValue(
                        (dampedDragAnimation.targetValue + dragAmount / tabHeight)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount)
                    }
                }
            )
        }

        Box(Modifier.fillMaxSize().then(barDragModifier), contentAlignment = Alignment.TopCenter) {
            // 1. Base Frosted Glass Vertical Pill Bar
            Column(
                Modifier
                    .graphicsLayer { translationY = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            colorControls(brightness = if (isLightTheme) 0.10f else -0.04f, saturation = 1.45f)
                            if (blurLevel > 0.02f) blur(26f.dp.toPx() * blurLevel)
                            lens(20f.dp.toPx(), 24f.dp.toPx(), depthEffect = true)
                        },
                        highlight = null,
                        shadow = {
                            Shadow(
                                radius = 24.dp,
                                offset = DpOffset((-4).dp, 8.dp),
                                color = if (isLightTheme) Color(0xFF0F172A).copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.40f)
                            )
                        },
                        layerBlock = {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 8f.dp.toPx() / size.height.coerceAtLeast(1f), progress)
                            scaleX = scale
                            scaleY = scale
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .fillMaxSize()
                    .padding(4f.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            // 2. Hidden magnified accented layer recorded into tabsBackdrop for refractive lens droplet
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.18f, dampedDragAnimation.pressProgress)
                }
            ) {
                Column(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer { translationY = panelOffset }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { Capsule() },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                vibrancy()
                                if (blurLevel > 0.02f) blur(16f.dp.toPx() * blurLevel)
                                lens(24f.dp.toPx() * progress, 24f.dp.toPx() * progress)
                            },
                            highlight = null,
                            onDrawSurface = { drawRect(containerColor) }
                        )
                        .fillMaxSize()
                        .padding(4f.dp)
                        .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )
            }

            // 3. Sliding Vertical Liquid Lens Droplet Indicator
            Box(
                Modifier
                    .padding(vertical = 4f.dp, horizontal = 4f.dp)
                    .graphicsLayer {
                        translationY = dampedDragAnimation.value * tabHeight + panelOffset
                    }
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            lens(
                                10f.dp.toPx() * (0.35f + 0.65f * progress),
                                16f.dp.toPx() * (0.35f + 0.65f * progress),
                                depthEffect = true,
                                chromaticAberration = progress > 0.05f
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(alpha = 0.35f * progress)
                        },
                        shadow = {
                            Shadow(
                                radius = 10.dp,
                                offset = DpOffset(0.dp, 2.dp),
                                color = if (isLightTheme) Color(0xFF0F172A).copy(alpha = 0.075f) else Color.Black.copy(alpha = 0.28f)
                            )
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(radius = 8f.dp * progress, alpha = 0.6f * progress)
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(
                                if (isLightTheme) Color.White.copy(0.42f) else Color.White.copy(0.18f),
                                alpha = 1f - 0.72f * progress
                            )
                        }
                    )
                    .fillMaxWidth()
                    .height(with(density) { tabHeight.toDp() })
            )
        }
    }
}
