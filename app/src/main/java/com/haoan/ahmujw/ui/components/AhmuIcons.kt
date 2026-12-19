package com.haoan.ahmujw.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AhmuIcons {
    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder("ArrowBack", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 18f)
                lineTo(9f, 12f)
                lineTo(15f, 6f)
            }
        }.build()
    }

    /** Classic 8-tooth cog (filled) with a round centre hole - the familiar "settings" gear. */
    val Gear: ImageVector by lazy {
        ImageVector.Builder("Gear", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
                pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            ) {
                val cx = 12f
                val cy = 12f
                val rTip = 10.2f
                val rRoot = 7.7f
                val teeth = 8
                fun px(r: Float, deg: Float): Float = cx + (r * kotlin.math.cos(Math.toRadians(deg.toDouble()))).toFloat()
                fun py(r: Float, deg: Float): Float = cy + (r * kotlin.math.sin(Math.toRadians(deg.toDouble()))).toFloat()
                for (i in 0 until teeth) {
                    val a = i * (360f / teeth) - 90f
                    if (i == 0) moveTo(px(rRoot, a - 15f), py(rRoot, a - 15f)) else lineTo(px(rRoot, a - 15f), py(rRoot, a - 15f))
                    lineTo(px(rTip, a - 9f), py(rTip, a - 9f))
                    lineTo(px(rTip, a + 9f), py(rTip, a + 9f))
                    lineTo(px(rRoot, a + 15f), py(rRoot, a + 15f))
                }
                close()
                moveTo(cx + 3.4f, cy)
                arcTo(3.4f, 3.4f, 0f, true, false, cx - 3.4f, cy)
                arcTo(3.4f, 3.4f, 0f, true, false, cx + 3.4f, cy)
                close()
            }
        }.build()
    }

    val Logout: ImageVector by lazy {
        ImageVector.Builder("Logout", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                horizontalLineTo(9f)
                moveTo(16f, 17f)
                lineTo(21f, 12f)
                lineTo(16f, 7f)
                moveTo(21f, 12f)
                horizontalLineTo(9f)
            }
        }.build()
    }

    val Plus: ImageVector by lazy {
        ImageVector.Builder("Plus", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }.build()
    }

    val Trash: ImageVector by lazy {
        ImageVector.Builder("Trash", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(10f, 11f); lineTo(10f, 17f)
                moveTo(14f, 11f); lineTo(14f, 17f)
                moveTo(6f, 7f); lineTo(7f, 19f); lineTo(17f, 19f); lineTo(18f, 7f)
                moveTo(9f, 7f); lineTo(10f, 4f); lineTo(14f, 4f); lineTo(15f, 7f)
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder("ChevronRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }.build()
    }

    /** Classic continuous single-loop clockwise refresh stroke icon (for Type 1 GlassCircleButton). */
    val Refresh: ImageVector by lazy {
        ImageVector.Builder("Refresh", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.2f, 14.3f)
                arcTo(7.5f, 7.5f, 0f, true, true, 18.2f, 7.6f)
                moveTo(18.5f, 3.8f)
                lineTo(18.5f, 7.8f)
                lineTo(14.5f, 7.8f)
            }
        }.build()
    }

    val QrScan: ImageVector by lazy {
        ImageVector.Builder("QrScan", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9f); lineTo(4f, 6f); arcTo(2f, 2f, 0f, false, true, 6f, 4f); lineTo(9f, 4f)
                moveTo(15f, 4f); lineTo(18f, 4f); arcTo(2f, 2f, 0f, false, true, 20f, 6f); lineTo(20f, 9f)
                moveTo(4f, 15f); lineTo(4f, 18f); arcTo(2f, 2f, 0f, false, false, 6f, 20f); lineTo(9f, 20f)
                moveTo(15f, 20f); lineTo(18f, 20f); arcTo(2f, 2f, 0f, false, false, 20f, 18f); lineTo(20f, 15f)
                moveTo(6.5f, 12f); lineTo(17.5f, 12f)
            }
        }.build()
    }
}

@Composable
fun HomeTileVectorIcon(kind: HomeTileKind, modifier: Modifier = Modifier) {
    val bg = when (kind) {
        HomeTileKind.EMPTY_ROOMS -> Color(0x1F2563EB)
        HomeTileKind.GRADES -> Color(0x1F4F46E5)
        HomeTileKind.TEACHING_PLATFORM -> Color(0x1F0D9488)
        HomeTileKind.COMING_SOON -> Color(0x1864748B)
        HomeTileKind.PLAN -> Color(0x1CE11D48)
        HomeTileKind.EXAMS -> Color(0x1F0891B2)
        HomeTileKind.SPACE_RESERVATION -> Color(0x1F10B981)
    }
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            when (kind) {
                HomeTileKind.EMPTY_ROOMS -> {
                    val blue = Color(0xFF2563EB)
                    drawRoundRect(
                        color = blue,
                        topLeft = Offset(w * 0.1f, h * 0.18f),
                        size = Size(w * 0.8f, h * 0.68f),
                        cornerRadius = CornerRadius(w * 0.14f),
                        style = Stroke(width = w * 0.10f)
                    )
                    drawLine(blue, Offset(w * 0.36f, h * 0.86f), Offset(w * 0.36f, h * 0.48f), w * 0.09f)
                    drawLine(blue, Offset(w * 0.64f, h * 0.86f), Offset(w * 0.64f, h * 0.48f), w * 0.09f)
                    drawLine(blue, Offset(w * 0.36f, h * 0.48f), Offset(w * 0.64f, h * 0.48f), w * 0.09f)
                    drawCircle(blue, radius = w * 0.07f, center = Offset(w * 0.72f, h * 0.34f))
                }
                HomeTileKind.GRADES -> {
                    drawRoundRect(Color(0xFF818CF8), Offset(w * 0.12f, h * 0.56f), Size(w * 0.2f, h * 0.32f), CornerRadius(w * 0.06f))
                    drawRoundRect(Color(0xFF4F46E5), Offset(w * 0.40f, h * 0.34f), Size(w * 0.2f, h * 0.54f), CornerRadius(w * 0.06f))
                    drawRoundRect(Color(0xFF2563EB), Offset(w * 0.68f, h * 0.14f), Size(w * 0.2f, h * 0.74f), CornerRadius(w * 0.06f))
                }
                HomeTileKind.TEACHING_PLATFORM -> {
                    val teal = Color(0xFF0D9488)
                    drawRoundRect(
                        color = teal,
                        topLeft = Offset(w * 0.12f, h * 0.16f),
                        size = Size(w * 0.76f, h * 0.54f),
                        cornerRadius = CornerRadius(w * 0.14f),
                        style = Stroke(width = w * 0.10f)
                    )
                    drawLine(teal, Offset(w * 0.32f, h * 0.84f), Offset(w * 0.68f, h * 0.84f), w * 0.10f, StrokeCap.Round)
                    drawLine(teal, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.84f), w * 0.09f)
                    drawCircle(teal, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.43f))
                }
                HomeTileKind.COMING_SOON -> {
                    val slate = Color(0xFF64748B)
                    drawRoundRect(
                        color = slate,
                        topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = Size(w * 0.30f, h * 0.30f),
                        cornerRadius = CornerRadius(w * 0.08f)
                    )
                    drawRoundRect(
                        color = slate.copy(alpha = 0.45f),
                        topLeft = Offset(w * 0.56f, h * 0.14f),
                        size = Size(w * 0.30f, h * 0.30f),
                        cornerRadius = CornerRadius(w * 0.08f)
                    )
                    drawRoundRect(
                        color = slate.copy(alpha = 0.45f),
                        topLeft = Offset(w * 0.14f, h * 0.56f),
                        size = Size(w * 0.30f, h * 0.30f),
                        cornerRadius = CornerRadius(w * 0.08f)
                    )
                    drawCircle(
                        color = slate,
                        radius = w * 0.14f,
                        center = Offset(w * 0.71f, h * 0.71f),
                        style = Stroke(width = w * 0.09f)
                    )
                }
                HomeTileKind.PLAN -> {
                    val leftPage = Path().apply {
                        moveTo(w * 0.12f, h * 0.2f)
                        lineTo(w * 0.48f, h * 0.2f)
                        lineTo(w * 0.48f, h * 0.84f)
                        lineTo(w * 0.12f, h * 0.84f)
                        close()
                    }
                    val rightPage = Path().apply {
                        moveTo(w * 0.52f, h * 0.2f)
                        lineTo(w * 0.88f, h * 0.2f)
                        lineTo(w * 0.88f, h * 0.84f)
                        lineTo(w * 0.52f, h * 0.84f)
                        close()
                    }
                    drawPath(leftPage, Color(0xFFFB7185))
                    drawPath(rightPage, Color(0xFFE11D48))
                }
                HomeTileKind.EXAMS -> {
                    val teal = Color(0xFF0891B2)
                    drawRoundRect(
                        color = teal,
                        topLeft = Offset(w * 0.12f, h * 0.22f),
                        size = Size(w * 0.76f, h * 0.66f),
                        cornerRadius = CornerRadius(w * 0.16f),
                        style = Stroke(width = w * 0.10f)
                    )
                    drawLine(teal, Offset(w * 0.12f, h * 0.42f), Offset(w * 0.88f, h * 0.42f), w * 0.09f)
                    drawLine(teal, Offset(w * 0.34f, h * 0.12f), Offset(w * 0.34f, h * 0.28f), w * 0.09f, StrokeCap.Round)
                    drawLine(teal, Offset(w * 0.66f, h * 0.12f), Offset(w * 0.66f, h * 0.28f), w * 0.09f, StrokeCap.Round)
                    drawCircle(teal, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.64f))
                }
                HomeTileKind.SPACE_RESERVATION -> {
                    val emerald = Color(0xFF10B981)
                    drawRoundRect(
                        color = emerald,
                        topLeft = Offset(w * 0.16f, h * 0.14f),
                        size = Size(w * 0.68f, h * 0.44f),
                        cornerRadius = CornerRadius(w * 0.14f),
                        style = Stroke(width = w * 0.10f)
                    )
                    drawLine(emerald, Offset(w * 0.14f, h * 0.68f), Offset(w * 0.86f, h * 0.68f), w * 0.11f, StrokeCap.Round)
                    drawLine(emerald, Offset(w * 0.26f, h * 0.68f), Offset(w * 0.26f, h * 0.88f), w * 0.10f, StrokeCap.Round)
                    drawLine(emerald, Offset(w * 0.74f, h * 0.68f), Offset(w * 0.74f, h * 0.88f), w * 0.10f, StrokeCap.Round)
                }
            }
        }
    }
}

enum class HomeTileKind {
    EMPTY_ROOMS, GRADES, TEACHING_PLATFORM, COMING_SOON, PLAN, EXAMS, SPACE_RESERVATION
}
