package com.haoan.ahmujw.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.domain.space.SeatItem
import com.haoan.ahmujw.domain.space.SeatStatus
import kotlin.math.abs

/**
 * Interactive library floorplan seat map with ZERO scrollbars.
 * Supports smooth single-finger pan (drag), two-finger pinch-to-zoom anchored at the pinch centroid,
 * double-tap zoom toggle, and direct tap selection on any free seat.
 */
@Composable
fun SpaceFloorplanMap(
    seats: List<SeatItem>,
    selectedSeatId: String?,
    floorplanBitmap: Bitmap?,
    isDark: Boolean,
    scale: Float,
    offset: Offset,
    onTransformChange: (newScale: Float, newOffset: Offset) -> Unit,
    onSeatTap: (SeatItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val imageBitmap = remember(floorplanBitmap) { floorplanBitmap?.asImageBitmap() }
    val aspectRatio = remember(floorplanBitmap) {
        if (floorplanBitmap != null && floorplanBitmap.height > 0) {
            floorplanBitmap.width.toFloat() / floorplanBitmap.height.toFloat()
        } else {
            16f / 9f
        }
    }

    val minScale = 1f
    val maxScale = 4.2f

    fun clampOffset(raw: Offset, s: Float, vp: IntSize, contentW: Float, contentH: Float): Offset {
        if (vp.width <= 0 || vp.height <= 0) return Offset.Zero
        val maxPanX = ((contentW * s) - vp.width).coerceAtLeast(0f) * 0.5f + vp.width * 0.12f
        val maxPanY = ((contentH * s) - vp.height).coerceAtLeast(0f) * 0.5f + vp.height * 0.12f
        return Offset(
            x = raw.x.coerceIn(-maxPanX, maxPanX),
            y = raw.y.coerceIn(-maxPanY, maxPanY)
        )
    }

    val bgColor = if (isDark) Color(0xFF10141C) else Color(0xFFF3F6FA)
    val boardColor = if (isDark) Color(0xFF171C26) else Color.White

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .onSizeChanged { viewportSize = it }
    ) {
        val vpW = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val vpH = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

        val contentW: Float
        val contentH: Float
        if (vpW / vpH > aspectRatio) {
            contentH = vpH
            contentW = contentH * aspectRatio
        } else {
            contentW = vpW
            contentH = contentW / aspectRatio
        }
        val baseLeft = (vpW - contentW) * 0.5f
        val baseTop = (vpH - contentH) * 0.5f

        val currentScaleState = remember { mutableFloatStateOf(scale) }
        currentScaleState.floatValue = scale
        var currentOffset by remember { mutableStateOf(offset) }
        currentOffset = offset

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Pinch-to-zoom & drag pan (no scrollbars!)
                .pointerInput(vpW, vpH, contentW, contentH) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            if (pointerCount >= 2 || currentScaleState.floatValue > 1.01f) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.002f || panChange != Offset.Zero) {
                                    val oldS = currentScaleState.floatValue
                                    val newS = (oldS * zoomChange).coerceIn(minScale, maxScale)
                                    val ratio = newS / oldS
                                    val nextOffset = clampOffset(
                                        raw = currentOffset * ratio + panChange,
                                        s = newS,
                                        vp = IntSize(vpW.toInt(), vpH.toInt()),
                                        contentW = contentW,
                                        contentH = contentH
                                    )
                                    onTransformChange(newS, nextOffset)
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                // Tap seat selection & double-tap zoom toggle
                .pointerInput(seats, selectedSeatId, vpW, vpH, contentW, contentH, scale, offset) {
                    detectTapGestures(
                        onDoubleTap = { tapPos ->
                            if (scale > 1.4f) {
                                onTransformChange(1f, Offset.Zero)
                            } else {
                                val targetScale = 2.3f
                                val center = Offset(vpW * 0.5f, vpH * 0.5f)
                                val delta = (center - tapPos) * (targetScale - 1f)
                                val clamped = clampOffset(
                                    raw = delta,
                                    s = targetScale,
                                    vp = IntSize(vpW.toInt(), vpH.toInt()),
                                    contentW = contentW,
                                    contentH = contentH
                                )
                                onTransformChange(targetScale, clamped)
                            }
                        },
                        onTap = { tapPos ->
                            val center = Offset(vpW * 0.5f, vpH * 0.5f)
                            val world = (tapPos - center - offset) / scale + center
                            val relX = (world.x - baseLeft) / contentW * 100f
                            val relY = (world.y - baseTop) / contentH * 100f

                            val hit = seats.minByOrNull { s ->
                                val cx = s.pointX + s.width * 0.5f
                                val cy = s.pointY + s.height * 0.5f
                                val dx = relX - cx
                                val dy = relY - cy
                                dx * dx + dy * dy
                            }
                            if (hit != null) {
                                val cx = hit.pointX + hit.width * 0.5f
                                val cy = hit.pointY + hit.height * 0.5f
                                val hitTolX = (hit.width * 0.95f).coerceAtLeast(2.8f)
                                val hitTolY = (hit.height * 0.95f).coerceAtLeast(3.8f)
                                if (abs(relX - cx) <= hitTolX && abs(relY - cy) <= hitTolY) {
                                    onSeatTap(hit)
                                }
                            }
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                // Background floorplan image (if downloaded)
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "阅览区平面图",
                        contentScale = ContentScale.Fit,
                        alpha = if (isDark) 0.58f else 0.92f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Seats & subtle architectural fallback
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (imageBitmap == null) {
                        drawRoundRect(
                            color = boardColor,
                            topLeft = Offset(baseLeft, baseTop),
                            size = Size(contentW, contentH),
                            cornerRadius = CornerRadius(10.dp.toPx())
                        )
                        drawRoundRect(
                            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.08f),
                            topLeft = Offset(baseLeft, baseTop),
                            size = Size(contentW, contentH),
                            cornerRadius = CornerRadius(10.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    seats.forEach { seat ->
                        val sx = baseLeft + seat.pointX / 100f * contentW
                        val sy = baseTop + seat.pointY / 100f * contentH
                        val sw = (seat.width / 100f * contentW).coerceAtLeast(6.dp.toPx())
                        val sh = (seat.height / 100f * contentH).coerceAtLeast(6.dp.toPx())
                        val isSel = seat.id == selectedSeatId
                        val isFree = seat.status == SeatStatus.FREE

                        // When official `seat-free.jpg` is loaded, FREE seats are already rendered crisply
                        // inside the background artwork — only overlay non-free or selected seats!
                        if (isFree && !isSel && imageBitmap != null) {
                            return@forEach
                        }

                        val seatColor = when {
                            isSel -> Color(0xFF0F172A)
                            isFree -> Color(0xFF10B981)
                            seat.status == SeatStatus.BOOKED -> Color(0xFF2563EB)
                            seat.status == SeatStatus.IN_USE -> Color(0xFF64748B)
                            seat.status == SeatStatus.TEMP_LEAVE -> Color(0xFFF59E0B)
                            seat.status == SeatStatus.CLOSED -> Color(0xFFEF4444)
                            else -> Color(0xFF94A3B8)
                        }

                        if (isSel) {
                            drawRoundRect(
                                color = Color(0xFF2563EB),
                                topLeft = Offset(sx - 2.dp.toPx(), sy - 2.dp.toPx()),
                                size = Size(sw + 4.dp.toPx(), sh + 4.dp.toPx()),
                                cornerRadius = CornerRadius(5.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        drawRoundRect(
                            color = seatColor.copy(alpha = if (isSel) 0.94f else 0.88f),
                            topLeft = Offset(sx, sy),
                            size = Size(sw, sh),
                            cornerRadius = CornerRadius(minOf(sw, sh) * 0.24f)
                        )

                        // Draw crisp seat tail number on selected/occupied overlays when zoomed in enough
                        if (sw * scale >= 14.dp.toPx()) {
                            val label = seat.no.takeLast(2)
                            val measured = textMeasurer.measure(
                                text = label,
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = (minOf(sw, sh) * 0.34f / density).coerceIn(5.5f, 11f).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    sx + (sw - measured.size.width) * 0.5f,
                                    sy + (sh - measured.size.height) * 0.5f
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
