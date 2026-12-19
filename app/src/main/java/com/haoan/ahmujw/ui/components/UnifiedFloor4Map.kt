package com.haoan.ahmujw.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.domain.space.SeatItem
import com.haoan.ahmujw.domain.space.SeatStatus
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Geometric definition of one reading area on the unified 4th-floor vector floorplan.
 * `src*` defines the white floorplan bounds (0..100%) inside the official static map image
 * so every real seat coordinate (`pointX/Y`) maps cleanly with zero wooden border waste.
 */
data class FloorZoneSpec(
    val areaId: String,
    val title: String,
    val shortTitle: String,
    // Placement inside unified 4F world (aspect ratio 16:10)
    val dstLeft: Float,
    val dstTop: Float,
    val dstWidth: Float,
    val dstHeight: Float,
    // Official image inner-white rect (percent 0..100)
    val srcLeft: Float,
    val srcTop: Float,
    val srcRight: Float,
    val srcBottom: Float,
    val boxes: List<ZoneLandmarkBox> = emptyList(),
    val windows: List<ZoneWindowBar> = emptyList(),
    val labels: List<ZoneTextLabel> = emptyList()
)

data class ZoneLandmarkBox(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val label: String,
    val isVoid: Boolean = false
)

data class ZoneWindowBar(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

data class ZoneTextLabel(
    val x: Float,
    val y: Float,
    val text: String
)

object LibraryFloor4Layout {
    const val WORLD_ASPECT = 1.62f

    val zones: List<FloorZoneSpec> = listOf(
        // North horizontal wing (641-752, 112 seats)
        FloorZoneSpec(
            areaId = "7",
            title = "四楼阅览区北",
            shortTitle = "阅览区北",
            dstLeft = 0.02f,
            dstTop = 0.025f,
            dstWidth = 0.96f,
            dstHeight = 0.34f,
            srcLeft = 6.6f,
            srcTop = 4.5f,
            srcRight = 89.2f,
            srcBottom = 96.5f,
            boxes = listOf(
                ZoneLandmarkBox(0.06f, 0.08f, 0.21f, 0.22f, "休闲区"),
                ZoneLandmarkBox(0.37f, 0.08f, 0.21f, 0.22f, "休闲区"),
                ZoneLandmarkBox(0.175f, 0.43f, 0.22f, 0.32f, "安全门", isVoid = true),
                ZoneLandmarkBox(0.675f, 0.43f, 0.22f, 0.32f, "安全出口", isVoid = true),
                ZoneLandmarkBox(0.825f, 0.515f, 0.07f, 0.095f, "茶水"),
                ZoneLandmarkBox(0.825f, 0.615f, 0.07f, 0.125f, "卫生间")
            ),
            windows = listOf(
                ZoneWindowBar(0.71f, 0.00f, 0.08f, 0.026f),
                ZoneWindowBar(0.90f, 0.00f, 0.08f, 0.026f),
                ZoneWindowBar(0.975f, 0.11f, 0.022f, 0.12f),
                ZoneWindowBar(0.975f, 0.50f, 0.022f, 0.14f),
                ZoneWindowBar(0.58f, 0.825f, 0.08f, 0.026f)
            ),
            labels = listOf(
                ZoneTextLabel(0.285f, 0.375f, "走廊"),
                ZoneTextLabel(0.50f, 0.375f, "走廊"),
                ZoneTextLabel(0.73f, 0.375f, "走廊"),
                ZoneTextLabel(0.125f, 0.89f, "安全门"),
                ZoneTextLabel(0.43f, 0.89f, "安全门")
            )
        ),
        // West / South-Left wing (中3: 369-640, 272 seats)
        FloorZoneSpec(
            areaId = "10",
            title = "四楼阅览区中3",
            shortTitle = "阅览区中3",
            dstLeft = 0.02f,
            dstTop = 0.39f,
            dstWidth = 0.355f,
            dstHeight = 0.585f,
            srcLeft = 11.4f,
            srcTop = 3.5f,
            srcRight = 87.2f,
            srcBottom = 99.5f,
            boxes = listOf(
                ZoneLandmarkBox(0.56f, 0.43f, 0.15f, 0.105f, "卫生间"),
                ZoneLandmarkBox(0.56f, 0.535f, 0.15f, 0.105f, "茶水间"),
                ZoneLandmarkBox(0.755f, 0.07f, 0.065f, 0.13f, "楼梯"),
                ZoneLandmarkBox(0.055f, 0.77f, 0.05f, 0.15f, "楼梯"),
                ZoneLandmarkBox(0.76f, 0.21f, 0.22f, 0.44f, "中庭", isVoid = true)
            ),
            windows = listOf(
                ZoneWindowBar(0.325f, 0.03f, 0.022f, 0.60f),
                ZoneWindowBar(0.20f, 0.968f, 0.08f, 0.024f),
                ZoneWindowBar(0.57f, 0.968f, 0.12f, 0.024f)
            ),
            labels = listOf(
                ZoneTextLabel(0.415f, 0.27f, "走廊"),
                ZoneTextLabel(0.555f, 0.27f, "走廊"),
                ZoneTextLabel(0.22f, 0.72f, "走廊"),
                ZoneTextLabel(0.54f, 0.72f, "走廊"),
                ZoneTextLabel(0.50f, 0.02f, "安全门")
            )
        ),
        // Center wing (中2: 129-368, 240 seats)
        FloorZoneSpec(
            areaId = "9",
            title = "四楼阅览区中2",
            shortTitle = "阅览区中2",
            dstLeft = 0.39f,
            dstTop = 0.39f,
            dstWidth = 0.355f,
            dstHeight = 0.585f,
            srcLeft = 11.4f,
            srcTop = 3.5f,
            srcRight = 87.2f,
            srcBottom = 99.0f,
            boxes = listOf(
                ZoneLandmarkBox(0.115f, 0.47f, 0.21f, 0.24f, "茶水间"),
                ZoneLandmarkBox(0.64f, 0.15f, 0.06f, 0.15f, "楼梯"),
                ZoneLandmarkBox(0.935f, 0.77f, 0.055f, 0.21f, "楼梯"),
                ZoneLandmarkBox(0.68f, 0.05f, 0.30f, 0.59f, "中庭", isVoid = true)
            ),
            windows = listOf(
                ZoneWindowBar(0.635f, 0.03f, 0.022f, 0.60f)
            ),
            labels = listOf(
                ZoneTextLabel(0.36f, 0.40f, "走廊"),
                ZoneTextLabel(0.525f, 0.40f, "走廊"),
                ZoneTextLabel(0.255f, 0.735f, "走廊"),
                ZoneTextLabel(0.76f, 0.735f, "走廊"),
                ZoneTextLabel(0.58f, 0.02f, "安全门")
            )
        ),
        // East / South-Right wing (中1: 001-128, 128 seats)
        FloorZoneSpec(
            areaId = "8",
            title = "四楼阅览区中1",
            shortTitle = "阅览区中1",
            dstLeft = 0.76f,
            dstTop = 0.39f,
            dstWidth = 0.22f,
            dstHeight = 0.585f,
            srcLeft = 11.4f,
            srcTop = 3.5f,
            srcRight = 87.2f,
            srcBottom = 98.8f,
            boxes = listOf(
                ZoneLandmarkBox(0.235f, 0.13f, 0.24f, 0.63f, "中庭", isVoid = true),
                ZoneLandmarkBox(0.41f, 0.13f, 0.065f, 0.15f, "楼梯"),
                ZoneLandmarkBox(0.535f, 0.80f, 0.11f, 0.095f, "卫生间"),
                ZoneLandmarkBox(0.385f, 0.845f, 0.11f, 0.075f, "茶水间")
            ),
            windows = emptyList(),
            labels = listOf(
                ZoneTextLabel(0.715f, 0.47f, "走廊"),
                ZoneTextLabel(0.885f, 0.14f, "休闲"),
                ZoneTextLabel(0.885f, 0.47f, "休闲"),
                ZoneTextLabel(0.885f, 0.80f, "休闲"),
                ZoneTextLabel(0.70f, 0.02f, "安全门")
            )
        )
    )

    fun mapSeatRect(seat: SeatItem, zone: FloorZoneSpec, worldW: Float, worldH: Float): Rect {
        val srcW = (zone.srcRight - zone.srcLeft).coerceAtLeast(1f)
        val srcH = (zone.srcBottom - zone.srcTop).coerceAtLeast(1f)
        val nx1 = ((seat.pointX - zone.srcLeft) / srcW).coerceIn(0f, 1f)
        val ny1 = ((seat.pointY - zone.srcTop) / srcH).coerceIn(0f, 1f)
        val nw = (seat.width / srcW).coerceIn(0.012f, 0.08f)
        val nh = (seat.height / srcH).coerceIn(0.018f, 0.14f)

        val zx = zone.dstLeft * worldW
        val zy = zone.dstTop * worldH
        val zw = zone.dstWidth * worldW
        val zh = zone.dstHeight * worldH

        return Rect(
            left = zx + nx1 * zw,
            top = zy + ny1 * zh,
            right = zx + (nx1 + nw) * zw,
            bottom = zy + (ny1 + nh) * zh
        )
    }
}

private data class MappedSeat(
    val seat: SeatItem,
    val zone: FloorZoneSpec,
    val rect: Rect
)

/**
 * Redrawn minimalist vector floorplan combining all 4 fourth-floor reading areas into ONE seamless
 * interactive canvas. Zero scrollbars, zero wooden borders, pure touch drag + two-finger pinch zoom,
 * automatic desk-strip clustering, and live active-zone detection based on viewport center.
 */
@Composable
fun UnifiedFloor4Map(
    seatsByArea: Map<String, List<SeatItem>>,
    selectedSeatId: String?,
    activeZoneId: String,
    focusRequest: Pair<String, Int>?,
    isDark: Boolean,
    scale: Float,
    offset: Offset,
    onTransformChange: (newScale: Float, newOffset: Offset) -> Unit,
    onActiveZoneDetected: (areaId: String) -> Unit,
    onSeatTap: (SeatItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val curScale by rememberUpdatedState(scale)
    val curOffset by rememberUpdatedState(offset)
    val curActiveZone by rememberUpdatedState(activeZoneId)
    val curOnTransform by rememberUpdatedState(onTransformChange)
    val curOnZone by rememberUpdatedState(onActiveZoneDetected)

    val minScale = 1f
    val maxScale = 6.5f

    val bgColor = if (isDark) Color(0xFF0C1018) else Color(0xFFF3F6FB)
    val zoneFill = if (isDark) Color(0xFF141923) else Color.White
    val zoneBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.07f)
    val zoneActiveBorder = Color(0xFF2563EB).copy(alpha = if (isDark) 0.55f else 0.42f)
    val landmarkFill = if (isDark) Color(0xFF1E2534) else Color(0xFFF1F5F9)
    val landmarkBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFCBD5E1).copy(alpha = 0.65f)
    val voidFill = if (isDark) Color(0xFF0F131C) else Color(0xFFF8FAFC)
    val windowColor = if (isDark) Color(0xFF38BDF8).copy(alpha = 0.42f) else Color(0xFF60A5FA).copy(alpha = 0.55f)
    val labelColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val deskColor = if (isDark) Color(0xFF263042) else Color(0xFFE7ECF3)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
    ) {
        val density = LocalDensity.current
        val vpW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val vpH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val worldW: Float
        val worldH: Float
        if (vpW / vpH > LibraryFloor4Layout.WORLD_ASPECT) {
            worldH = vpH
            worldW = worldH * LibraryFloor4Layout.WORLD_ASPECT
        } else {
            worldW = vpW
            worldH = worldW / LibraryFloor4Layout.WORLD_ASPECT
        }
        val baseLeft = (vpW - worldW) * 0.5f
        val baseTop = (vpH - worldH) * 0.5f

        fun clampOffset(raw: Offset, s: Float): Offset {
            val maxPanX = ((worldW * s) - vpW).coerceAtLeast(0f) * 0.5f + vpW * 0.18f
            val maxPanY = ((worldH * s) - vpH).coerceAtLeast(0f) * 0.5f + vpH * 0.18f
            return Offset(
                x = raw.x.coerceIn(-maxPanX, maxPanX),
                y = raw.y.coerceIn(-maxPanY, maxPanY)
            )
        }

        fun detectZoneAtCenter(s: Float, o: Offset): String? {
            val center = Offset(vpW * 0.5f, vpH * 0.5f)
            val worldPt = (center - center - o) / s + center
            val wx = (worldPt.x - baseLeft) / worldW
            val wy = (worldPt.y - baseTop) / worldH
            return LibraryFloor4Layout.zones.firstOrNull { z ->
                wx in z.dstLeft..(z.dstLeft + z.dstWidth) &&
                    wy in z.dstTop..(z.dstTop + z.dstHeight)
            }?.areaId
        }

        // Smooth camera flight when user taps a quick zone anchor pill (`北` / `中3` / `中2` / `中1`)
        LaunchedEffect(focusRequest) {
            val req = focusRequest ?: return@LaunchedEffect
            val targetId = req.first
            if (targetId == "ALL") {
                val startS = curScale
                val startO = curOffset
                val anim = Animatable(0f)
                anim.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) {
                    val t = value
                    curOnTransform(
                        startS + (1f - startS) * t,
                        Offset(startO.x * (1f - t), startO.y * (1f - t))
                    )
                }
                return@LaunchedEffect
            }
            val zone = LibraryFloor4Layout.zones.firstOrNull { it.areaId == targetId } ?: return@LaunchedEffect
            val targetScale = if (zone.areaId == "7") {
                (vpW / (zone.dstWidth * worldW) * 0.92f).coerceIn(1.2f, 3.0f)
            } else {
                minOf(
                    vpW / (zone.dstWidth * worldW) * 0.88f,
                    vpH / (zone.dstHeight * worldH) * 0.88f
                ).coerceIn(1.4f, 3.4f)
            }
            val zCx = baseLeft + (zone.dstLeft + zone.dstWidth * 0.5f) * worldW
            val zCy = baseTop + (zone.dstTop + zone.dstHeight * 0.5f) * worldH
            val center = Offset(vpW * 0.5f, vpH * 0.5f)
            val targetOffset = clampOffset((center - Offset(zCx, zCy)) * targetScale, targetScale)

            val startS = curScale
            val startO = curOffset
            val anim = Animatable(0f)
            anim.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) {
                val t = value
                curOnTransform(
                    startS + (targetScale - startS) * t,
                    Offset(
                        startO.x + (targetOffset.x - startO.x) * t,
                        startO.y + (targetOffset.y - startO.y) * t
                    )
                )
            }
            curOnZone(zone.areaId)
        }

        // Map all 752 seats into unified world space
        val mappedSeats = remember(seatsByArea, worldW, worldH, baseLeft, baseTop) {
            LibraryFloor4Layout.zones.flatMap { zone ->
                seatsByArea[zone.areaId].orEmpty().map { seat ->
                    val r = LibraryFloor4Layout.mapSeatRect(seat, zone, worldW, worldH)
                    MappedSeat(
                        seat = seat,
                        zone = zone,
                        rect = Rect(r.left + baseLeft, r.top + baseTop, r.right + baseLeft, r.bottom + baseTop)
                    )
                }
            }
        }

        // Automatically cluster adjacent seats into clean desk islands per zone
        val deskIslands = remember(mappedSeats) {
            val out = mutableListOf<Rect>()
            val byZone = mappedSeats.groupBy { it.zone.areaId }
            byZone.values.forEach { list ->
                val n = list.size
                if (n == 0) return@forEach
                val parent = IntArray(n) { it }
                fun find(a: Int): Int {
                    var x = a
                    while (parent[x] != x) {
                        parent[x] = parent[parent[x]]
                        x = parent[x]
                    }
                    return x
                }
                fun union(a: Int, b: Int) {
                    val ra = find(a)
                    val rb = find(b)
                    if (ra != rb) parent[ra] = rb
                }
                for (i in 0 until n) {
                    val ri = list[i].rect
                    val padX = ri.width * 0.45f
                    val padY = ri.height * 0.55f
                    val ex = Rect(ri.left - padX, ri.top - padY, ri.right + padX, ri.bottom + padY)
                    for (j in i + 1 until n) {
                        if (ex.overlaps(list[j].rect)) {
                            union(i, j)
                        }
                    }
                }
                val groups = HashMap<Int, Rect>()
                for (i in 0 until n) {
                    val r = list[i].rect
                    val root = find(i)
                    val prev = groups[root]
                    groups[root] = if (prev == null) r else Rect(
                        minOf(prev.left, r.left),
                        minOf(prev.top, r.top),
                        maxOf(prev.right, r.right),
                        maxOf(prev.bottom, r.bottom)
                    )
                }
                groups.values.forEach { g ->
                    if (g.width > 0f && g.height > 0f) {
                        out.add(Rect(g.left - 1.8f, g.top - 1.8f, g.right + 1.8f, g.bottom + 1.8f))
                    }
                }
            }
            out
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Pure touch pan & pinch zoom (zero scrollbars!)
                .pointerInput(vpW, vpH, worldW, worldH) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val ptrCount = event.changes.count { it.pressed }
                            if (ptrCount >= 2 || curScale > 1.02f) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.002f || panChange != Offset.Zero) {
                                    val oldS = curScale
                                    val newS = (oldS * zoomChange).coerceIn(minScale, maxScale)
                                    val ratio = newS / oldS
                                    val nextOffset = clampOffset(curOffset * ratio + panChange, newS)
                                    curOnTransform(newS, nextOffset)
                                    if (newS > 1.15f) {
                                        detectZoneAtCenter(newS, nextOffset)?.let { hitZone ->
                                            if (hitZone != curActiveZone) curOnZone(hitZone)
                                        }
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                // Tap seat or zone / double-tap zoom
                .pointerInput(mappedSeats, vpW, vpH, worldW, worldH) {
                    detectTapGestures(
                        onDoubleTap = { tapPos ->
                            val startS = curScale
                            val startO = curOffset
                            val targetS: Float
                            val targetO: Offset
                            if (startS > 1.6f) {
                                targetS = 1f
                                targetO = Offset.Zero
                            } else {
                                targetS = 2.8f
                                val center = Offset(vpW * 0.5f, vpH * 0.5f)
                                targetO = clampOffset((center - tapPos) * (targetS - 1f), targetS)
                            }
                            scope.launch {
                                val anim = Animatable(0f)
                                anim.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) {
                                    val t = value
                                    curOnTransform(
                                        startS + (targetS - startS) * t,
                                        Offset(
                                            startO.x + (targetO.x - startO.x) * t,
                                            startO.y + (targetO.y - startO.y) * t
                                        )
                                    )
                                }
                                detectZoneAtCenter(targetS, targetO)?.let(curOnZone)
                            }
                        },
                        onTap = { tapPos ->
                            val center = Offset(vpW * 0.5f, vpH * 0.5f)
                            val worldTap = (tapPos - center - curOffset) / curScale + center

                            // Hit test nearest seat across ALL 4 zones
                            val hitSeat = mappedSeats.minByOrNull { ms ->
                                val dx = worldTap.x - ms.rect.center.x
                                val dy = worldTap.y - ms.rect.center.y
                                dx * dx + dy * dy
                            }
                            if (hitSeat != null) {
                                val padX = maxOf(hitSeat.rect.width * 0.7f, 6.dp.toPx() / curScale)
                                val padY = maxOf(hitSeat.rect.height * 0.7f, 6.dp.toPx() / curScale)
                                if (abs(worldTap.x - hitSeat.rect.center.x) <= hitSeat.rect.width * 0.5f + padX &&
                                    abs(worldTap.y - hitSeat.rect.center.y) <= hitSeat.rect.height * 0.5f + padY
                                ) {
                                    curOnZone(hitSeat.zone.areaId)
                                    onSeatTap(hitSeat.seat)
                                    return@detectTapGestures
                                }
                            }

                            // Fallback: tapping empty floor inside a zone switches active highlight
                            val wx = (worldTap.x - baseLeft) / worldW
                            val wy = (worldTap.y - baseTop) / worldH
                            LibraryFloor4Layout.zones.firstOrNull { z ->
                                wx in z.dstLeft..(z.dstLeft + z.dstWidth) &&
                                    wy in z.dstTop..(z.dstTop + z.dstHeight)
                            }?.let { curOnZone(it.areaId) }
                        }
                    )
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                val rZone = 8.dp.toPx()
                val strokeBase = (0.9.dp.toPx() / scale).coerceAtLeast(0.35.dp.toPx())

                // 1. Draw the 4 sleek architectural zone rooms
                LibraryFloor4Layout.zones.forEach { zone ->
                    val zx = baseLeft + zone.dstLeft * worldW
                    val zy = baseTop + zone.dstTop * worldH
                    val zw = zone.dstWidth * worldW
                    val zh = zone.dstHeight * worldH
                    val isZoneActive = zone.areaId == activeZoneId

                    drawRoundRect(
                        color = zoneFill,
                        topLeft = Offset(zx, zy),
                        size = Size(zw, zh),
                        cornerRadius = CornerRadius(rZone)
                    )
                    drawRoundRect(
                        color = if (isZoneActive && scale > 1.05f) zoneActiveBorder else zoneBorder,
                        topLeft = Offset(zx, zy),
                        size = Size(zw, zh),
                        cornerRadius = CornerRadius(rZone),
                        style = Stroke(width = if (isZoneActive && scale > 1.05f) strokeBase * 1.6f else strokeBase)
                    )

                    // Windows
                    zone.windows.forEach { win ->
                        drawRoundRect(
                            color = windowColor,
                            topLeft = Offset(zx + win.x * zw, zy + win.y * zh),
                            size = Size(win.w * zw, win.h * zh),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }

                    // Architectural landmarks (voids, leisure, restroom, tea room, stairs)
                    zone.boxes.forEach { box ->
                        val bx = zx + box.x * zw
                        val by = zy + box.y * zh
                        val bw = box.w * zw
                        val bh = box.h * zh
                        drawRoundRect(
                            color = if (box.isVoid) voidFill else landmarkFill,
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(3.dp.toPx())
                        )
                        drawRoundRect(
                            color = landmarkBorder,
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(3.dp.toPx()),
                            style = Stroke(width = strokeBase * 0.7f)
                        )
                        if (bw * scale >= 24.dp.toPx() && bh * scale >= 12.dp.toPx()) {
                            val fontSp = (minOf(bw, bh) * 0.24f / density.density).coerceIn(3.6f, 8.5f)
                            val measured = textMeasurer.measure(
                                text = box.label,
                                style = TextStyle(
                                    color = labelColor.copy(alpha = if (box.isVoid) 0.55f else 0.9f),
                                    fontSize = fontSp.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    bx + (bw - measured.size.width) * 0.5f,
                                    by + (bh - measured.size.height) * 0.5f
                                )
                            )
                        }
                    }

                    // Subtle corridor / door labels when zoomed in slightly
                    if (scale >= 1.15f) {
                        zone.labels.forEach { lbl ->
                            val measured = textMeasurer.measure(
                                text = lbl.text,
                                style = TextStyle(
                                    color = labelColor.copy(alpha = 0.65f),
                                    fontSize = (5.2f / scale.coerceAtMost(2.5f) * 1.35f).coerceIn(2.8f, 6.0f).sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    zx + lbl.x * zw - measured.size.width * 0.5f,
                                    zy + lbl.y * zh - measured.size.height * 0.5f
                                )
                            )
                        }
                    }

                    // Clean subtle zone title badge at top-left of each wing
                    val titleMeasured = textMeasurer.measure(
                        text = zone.shortTitle,
                        style = TextStyle(
                            color = if (isZoneActive) Color(0xFF2563EB) else labelColor,
                            fontSize = (7.2f / scale.coerceAtMost(2.2f) * 1.1f).coerceIn(4.2f, 7.6f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    drawText(
                        textLayoutResult = titleMeasured,
                        topLeft = Offset(zx + 6.dp.toPx() / scale.coerceAtMost(2f), zy + 4.dp.toPx() / scale.coerceAtMost(2f))
                    )
                }

                // 2. Draw auto-clustered clean desk backing strips
                deskIslands.forEach { d ->
                    drawRoundRect(
                        color = deskColor,
                        topLeft = Offset(d.left, d.top),
                        size = Size(d.width, d.height),
                        cornerRadius = CornerRadius(minOf(d.width, d.height) * 0.16f)
                    )
                }

                // 3. Draw all 752 crisp vector seats
                mappedSeats.forEach { ms ->
                    val s = ms.seat
                    val r = ms.rect
                    val isSel = s.id == selectedSeatId
                    val cr = minOf(r.width, r.height) * 0.28f
                    val fillColor = when {
                        isSel -> Color(0xFF0F172A)
                        s.status == SeatStatus.FREE -> if (isDark) Color(0xFF10B981).copy(alpha = 0.85f) else Color(0xFF10B981)
                        s.status == SeatStatus.BOOKED -> Color(0xFF2563EB)
                        s.status == SeatStatus.IN_USE -> Color(0xFF64748B)
                        s.status == SeatStatus.TEMP_LEAVE -> Color(0xFFF59E0B)
                        s.status == SeatStatus.CLOSED -> Color(0xFFEF4444)
                        else -> Color(0xFF94A3B8)
                    }

                    if (isSel) {
                        val ringPad = (1.6.dp.toPx() / scale).coerceAtLeast(0.7.dp.toPx())
                        drawRoundRect(
                            color = Color(0xFF2563EB),
                            topLeft = Offset(r.left - ringPad, r.top - ringPad),
                            size = Size(r.width + ringPad * 2f, r.height + ringPad * 2f),
                            cornerRadius = CornerRadius(cr + ringPad * 0.5f),
                            style = Stroke(width = ringPad)
                        )
                    }

                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(r.left, r.top),
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(cr)
                    )

                    // Render crisp full seat number when zoomed in enough
                    if (r.width * scale >= 14.dp.toPx()) {
                        val lbl = if (r.width * scale >= 24.dp.toPx()) s.no else s.no.takeLast(2)
                        val fontSp = (minOf(r.width, r.height) * 0.34f / density.density).coerceIn(2.6f, 8.5f)
                        val measured = textMeasurer.measure(
                            text = lbl,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = fontSp.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                r.left + (r.width - measured.size.width) * 0.5f,
                                r.top + (r.height - measured.size.height) * 0.5f
                            )
                        )
                    }
                }
            }
        }
    }
}
