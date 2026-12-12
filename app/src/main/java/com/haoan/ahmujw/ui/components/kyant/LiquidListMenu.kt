package com.haoan.ahmujw.ui.components.kyant

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Liquid-glass selection list (Kyant backdrop style): a glass "droplet" marks the selected row,
 * press & drag anywhere to slide it between rows (it stretches with velocity and magnifies the text
 * beneath it), release to choose the row under the droplet.
 */
@Composable
fun LiquidListMenu(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 44.dp
    val count = options.size
    if (count == 0) return
    val selectedIndex = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)
    val listBackdrop = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val itemPx = with(density) { itemHeight.toPx() }
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val maxIndex = (count - 1).toFloat()

    val drag = remember(scope, count) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..maxIndex,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.05f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> }
        )
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(itemHeight * count)
            .pointerInput(count, itemPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun indexAt(y: Float) = (y / itemPx - 0.5f).fastCoerceIn(0f, maxIndex)
                    drag.press()
                    drag.updateValue(indexAt(down.position.y))
                    var lastY = down.position.y
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUp()) {
                            lastY = change.position.y
                            break
                        }
                        if (!change.pressed) break
                        if (change.positionChanged()) {
                            change.consume()
                            lastY = change.position.y
                            drag.updateValue(indexAt(lastY))
                        }
                    }
                    val target = indexAt(lastY).roundToInt()
                    drag.animateToValue(target.toFloat())
                    drag.release()
                    val key = options[target].first
                    scope.launch {
                        delay(190)
                        onSelect(key)
                    }
                }
            }
    ) {
        // Text layer (recorded so the droplet lens can magnify it)
        Column(Modifier.matchParentSize().layerBackdrop(listBackdrop)) {
            options.forEachIndexed { index, (_, label) ->
                val near = (1f - abs(index - drag.value)).fastCoerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = if (near > 0.5f) FontWeight.Bold else FontWeight.Medium,
                        color = androidx.compose.ui.graphics.lerp(ink, primary, near),
                        modifier = Modifier.weight(1f)
                    )
                    if (index == selectedIndex) {
                        Text(text = "✓", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = primary)
                    }
                }
            }
        }

        // Liquid glass droplet
        Box(
            Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .graphicsLayer { translationY = drag.value * itemPx }
                .drawBackdrop(
                    backdrop = listBackdrop,
                    shape = { RoundedCornerShape(16.dp) },
                    effects = {
                        val p = drag.pressProgress
                        lens(
                            8f.dp.toPx() * (0.4f + 0.6f * p),
                            14f.dp.toPx() * (0.4f + 0.6f * p),
                            depthEffect = true,
                            chromaticAberration = p > 0.05f
                        )
                    },
                    highlight = {
                        val p = drag.pressProgress
                        Highlight.Ambient.copy(alpha = 0.3f + 0.6f * p)
                    },
                    shadow = {
                        Shadow(radius = 8.dp, offset = DpOffset(0.dp, 2.dp), color = Color.Black.copy(alpha = 0.10f))
                    },
                    innerShadow = {
                        val p = drag.pressProgress
                        InnerShadow(radius = 6f.dp * p, alpha = 0.5f * p)
                    },
                    layerBlock = {
                        scaleX = drag.scaleX
                        scaleY = drag.scaleY
                        val velocity = drag.velocity / 10f
                        scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val p = drag.pressProgress
                        drawRect(primary.copy(alpha = lerp(0.14f, 0.06f, p)))
                    }
                )
        )
    }
}
