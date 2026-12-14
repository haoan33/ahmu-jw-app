package com.haoan.ahmujw.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class LandscapeBgFit(val storageKey: String, val label: String) {
    AMBIENT_BLUR("ambient", "智能模糊衬底"),
    COVER("cover", "放大铺满"),
    SEPARATE_IMAGE("separate", "横屏单独选图");

    companion object {
        fun fromKey(raw: String?): LandscapeBgFit =
            entries.firstOrNull { it.storageKey == raw } ?: AMBIENT_BLUR
    }
}

@Stable
data class AhmuWindowMetrics(
    val widthDp: Dp = 390.dp,
    val heightDp: Dp = 844.dp,
    val widthPx: Float = 1080f,
    val heightPx: Float = 2340f
) {
    /**
     * Landscape layout applies whenever width exceeds height on phones and tablets.
     * Portrait (both phone portrait and tablet portrait) strictly preserves the phone vertical layout.
     */
    val isLandscape: Boolean
        get() = widthDp > heightDp && widthDp >= 520.dp

    val isTabletLandscape: Boolean
        get() = isLandscape && heightDp >= 520.dp

    val isPhoneLandscape: Boolean
        get() = isLandscape && heightDp < 520.dp

    val navRailWidthDp: Dp
        get() = if (isPhoneLandscape) 56.dp else 62.dp

    val navRailMarginEndDp: Dp
        get() = if (isPhoneLandscape) 10.dp else 14.dp

    /** Safe end padding for primary screens so content never slides beneath the right vertical glass rail. */
    val navRailReservedEndDp: Dp
        get() = if (!isLandscape) 0.dp else if (isPhoneLandscape) 76.dp else 88.dp

    val primaryBottomPaddingDp: Dp
        get() = if (isLandscape) 18.dp else 108.dp
}

val LocalAhmuWindowMetrics = compositionLocalOf { AhmuWindowMetrics() }

/**
 * Tracks normalized root positions of key UI cards & navigation rail across portrait <-> landscape
 * switches so elements glide smoothly into their new positions on GPU with zero per-frame recomposition.
 */
@Stable
class OrientationTransitionRegistry {
    private val normalizedCenters = HashMap<String, Offset>()
    var transitionGen by mutableIntStateOf(0)
        private set
    private var transitionTimestampMs: Long = 0L
    private var lastKnownLandscape: Boolean? = null

    fun onOrientationObserved(isLandscape: Boolean) {
        val prev = lastKnownLandscape
        if (prev != null && prev != isLandscape) {
            transitionGen += 1
            transitionTimestampMs = SystemClock.uptimeMillis()
        }
        lastKnownLandscape = isLandscape
    }

    fun isTransitionActive(): Boolean {
        return transitionGen > 0 && (SystemClock.uptimeMillis() - transitionTimestampMs) <= 850L
    }

    fun recordNormalizedCenter(id: String, centerPx: Offset, rootW: Float, rootH: Float) {
        if (rootW > 1f && rootH > 1f) {
            normalizedCenters[id] = Offset(
                x = (centerPx.x / rootW).coerceIn(0f, 1f),
                y = (centerPx.y / rootH).coerceIn(0f, 1f)
            )
        }
    }

    fun getNormalizedCenter(id: String): Offset? = normalizedCenters[id]
}

val LocalOrientationTransitionRegistry = compositionLocalOf<OrientationTransitionRegistry?> { null }

/**
 * Smoothly glides a composable from its previous normalized screen position into its new layout
 * slot whenever portrait <-> landscape switches occur.
 */
fun Modifier.ahmuOrientationGlide(
    id: String,
    stiffness: Float = Spring.StiffnessMediumLow,
    dampingRatio: Float = 0.82f
): Modifier = composed {
    val registry = LocalOrientationTransitionRegistry.current ?: return@composed this
    val metrics = LocalAhmuWindowMetrics.current
    val scope = rememberCoroutineScope()
    val offsetAnim = remember(id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var animatedGen by remember(id) { mutableIntStateOf(0) }
    var initialized by remember(id) { mutableStateOf(false) }

    this
        .onGloballyPositioned { coords ->
            val rootW = metrics.widthPx
            val rootH = metrics.heightPx
            if (rootW <= 1f || rootH <= 1f) return@onGloballyPositioned

            val pos = coords.positionInRoot()
            val curOffset = offsetAnim.value
            val untranslatedCenter = Offset(
                x = pos.x + coords.size.width / 2f - curOffset.x,
                y = pos.y + coords.size.height / 2f - curOffset.y
            )

            val gen = registry.transitionGen
            if (gen > animatedGen && registry.isTransitionActive()) {
                val prevNorm = registry.getNormalizedCenter(id)
                animatedGen = gen
                initialized = true
                if (prevNorm != null) {
                    val mappedPrev = Offset(prevNorm.x * rootW, prevNorm.y * rootH)
                    val maxDx = rootW * 0.65f
                    val maxDy = rootH * 0.65f
                    val dx = (mappedPrev.x - untranslatedCenter.x).coerceIn(-maxDx, maxDx)
                    val dy = (mappedPrev.y - untranslatedCenter.y).coerceIn(-maxDy, maxDy)
                    if (kotlin.math.abs(dx) > 4f || kotlin.math.abs(dy) > 4f) {
                        scope.launch {
                            offsetAnim.snapTo(Offset(dx, dy))
                            offsetAnim.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = spring(
                                    dampingRatio = dampingRatio,
                                    stiffness = stiffness
                                )
                            )
                        }
                    }
                }
                registry.recordNormalizedCenter(id, untranslatedCenter, rootW, rootH)
            } else {
                if (!initialized) {
                    animatedGen = gen
                    initialized = true
                }
                if (!offsetAnim.isRunning) {
                    registry.recordNormalizedCenter(id, untranslatedCenter, rootW, rootH)
                }
            }
        }
        .graphicsLayer {
            val delta = offsetAnim.value
            if (delta.x != 0f || delta.y != 0f) {
                translationX = delta.x
                translationY = delta.y
            }
        }
}
