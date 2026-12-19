package com.haoan.ahmujw.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.domain.space.SpaceTimeUtils
import com.haoan.ahmujw.domain.space.TimeRangeMinutes
import kotlin.math.abs

/**
 * Flexible dual-thumb time range slider for AHMU Space Reservation.
 * Supports dynamic `stepMinutes` (30 min for seats, 15 min for study/seminar rooms),
 * renders occupied ranges directly inside the track, and highlights conflicts in amber.
 */
@Composable
fun DualTimeRangeSlider(
    minMinutes: Int,
    maxMinutes: Int,
    startMinutes: Int,
    endMinutes: Int,
    stepMinutes: Int,
    minGapMinutes: Int = 60,
    occupiedRanges: List<TimeRangeMinutes> = emptyList(),
    isDark: Boolean,
    label: String = "预约时段",
    onRangeChange: (start: Int, end: Int) -> Unit,
    onRangeCommit: ((start: Int, end: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val curStart by rememberUpdatedState(startMinutes)
    val curEnd by rememberUpdatedState(endMinutes)
    val curOnChange by rememberUpdatedState(onRangeChange)
    val curOnCommit by rememberUpdatedState(onRangeCommit)

    val hasConflict = SpaceTimeUtils.hasOverlap(startMinutes, endMinutes, occupiedRanges)
    val activeColor = if (hasConflict) Color(0xFFF59E0B) else Color(0xFF2563EB)
    val trackColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    val occupiedColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color(0xFF94A3B8).copy(alpha = 0.45f)
    val totalSpan = (maxMinutes - minMinutes).coerceAtLeast(stepMinutes).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = "${SpaceTimeUtils.minsToHhmm(startMinutes)} – ${SpaceTimeUtils.minsToHhmm(endMinutes)}  ·  ${SpaceTimeUtils.formatDuration(endMinutes - startMinutes)}",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (hasConflict) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 2.dp)
                .pointerInput(minMinutes, maxMinutes, stepMinutes, minGapMinutes) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val thumbR = 11.dp.toPx()
                        val trackLeft = thumbR
                        val trackW = (size.width - thumbR * 2f).coerceAtLeast(1f)

                        fun xToMins(x: Float): Int {
                            val ratio = ((x - trackLeft) / trackW).coerceIn(0f, 1f)
                            return SpaceTimeUtils.snapToStep(
                                rawMinutes = minMinutes + ratio * totalSpan,
                                stepMinutes = stepMinutes,
                                minBound = minMinutes,
                                maxBound = maxMinutes
                            )
                        }

                        val startX = trackLeft + ((curStart - minMinutes) / totalSpan) * trackW
                        val endX = trackLeft + ((curEnd - minMinutes) / totalSpan) * trackW
                        val draggingStart = abs(down.position.x - startX) <= abs(down.position.x - endX)

                        var lastStart = curStart
                        var lastEnd = curEnd

                        fun applyAt(x: Float) {
                            val snapped = xToMins(x)
                            val nextStart: Int
                            val nextEnd: Int
                            if (draggingStart) {
                                nextStart = snapped.coerceAtMost(lastEnd - minGapMinutes).coerceAtLeast(minMinutes)
                                nextEnd = lastEnd
                            } else {
                                nextStart = lastStart
                                nextEnd = snapped.coerceAtLeast(lastStart + minGapMinutes).coerceAtMost(maxMinutes)
                            }
                            if (nextStart != lastStart || nextEnd != lastEnd) {
                                lastStart = nextStart
                                lastEnd = nextEnd
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                curOnChange(nextStart, nextEnd)
                            }
                        }

                        applyAt(down.position.x)
                        down.consume()

                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null && change.pressed) {
                                applyAt(change.position.x)
                                change.consume()
                            } else {
                                break
                            }
                        } while (true)

                        curOnCommit?.invoke(lastStart, lastEnd)
                    }
                }
        ) {
            val thumbR = 10.dp.toPx()
            val trackH = 7.dp.toPx()
            val trackLeft = thumbR
            val trackW = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val cy = size.height * 0.5f

            // Base track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(trackLeft, cy - trackH * 0.5f),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH * 0.5f)
            )

            // Occupied segments (for study/seminar rooms)
            occupiedRanges.forEach { seg ->
                val s = seg.startMin.coerceIn(minMinutes, maxMinutes)
                val e = seg.endMin.coerceIn(minMinutes, maxMinutes)
                if (e > s) {
                    val x1 = trackLeft + ((s - minMinutes) / totalSpan) * trackW
                    val x2 = trackLeft + ((e - minMinutes) / totalSpan) * trackW
                    drawRoundRect(
                        color = occupiedColor,
                        topLeft = Offset(x1, cy - trackH * 0.5f),
                        size = Size((x2 - x1).coerceAtLeast(2.dp.toPx()), trackH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }

            // Active selected range
            val selX1 = trackLeft + ((startMinutes - minMinutes) / totalSpan) * trackW
            val selX2 = trackLeft + ((endMinutes - minMinutes) / totalSpan) * trackW
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(selX1, cy - trackH * 0.5f),
                size = Size((selX2 - selX1).coerceAtLeast(trackH), trackH),
                cornerRadius = CornerRadius(trackH * 0.5f)
            )

            // Start & end thumbs
            listOf(selX1, selX2).forEach { tx ->
                drawCircle(color = Color.White, radius = thumbR, center = Offset(tx, cy))
                drawCircle(
                    color = activeColor,
                    radius = thumbR,
                    center = Offset(tx, cy),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(SpaceTimeUtils.minsToHhmm(minMinutes), fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (hasConflict) "所选时段与已预约冲突，请调整滑块" else "步长 ${stepMinutes} 分钟 · 最短 ${SpaceTimeUtils.formatDuration(minGapMinutes)}",
                fontSize = 10.5.sp,
                color = if (hasConflict) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(SpaceTimeUtils.minsToHhmm(maxMinutes), fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
