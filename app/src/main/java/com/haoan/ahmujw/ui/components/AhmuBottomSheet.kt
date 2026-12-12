package com.haoan.ahmujw.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.haoan.ahmujw.ui.theme.AhmuColors
import kotlinx.coroutines.launch

/**
 * Type 3 UI component: Frosted high-blur bottom sheet with spring bounce physics (惯性回弹动效).
 * Matches Type 2 secondary-page frosted glass aesthetic while ensuring high readability.
 */
@Composable
fun AhmuFrostedBottomSheet(
    isDark: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(dismissAnimated: () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.74f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    fun dismissWithAnimation() {
        scope.launch {
            progress.animateTo(0f, tween(durationMillis = 200))
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::dismissWithAnimation,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { w ->
                w.setDimAmount(0f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply {
                        blurBehindRadius = 64
                    }
                }
            }
        }

        val p = progress.value
        val scrimAlpha = p.coerceIn(0f, 1f)
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        val sheetBg = if (isDark) Color(0xDF131722) else Color(0xDFF4F6FA)
        val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f)
        val handleColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color(0xFF94A3B8).copy(alpha = 0.45f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (if (isDark) 0.42f else 0.22f) * scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismissWithAnimation
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val travelPx = with(density) { 420.dp.toPx() }
                        translationY = (1f - p) * travelPx
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .softBoxShadow(
                        shape = sheetShape,
                        blurRadius = 32.dp,
                        offsetY = (-6).dp,
                        color = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.12f)
                    )
                    .clip(sheetShape)
                    .background(sheetBg)
                    .border(1.dp, borderColor, sheetShape)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(handleColor)
                )
                Spacer(modifier = Modifier.height(14.dp))
                content(::dismissWithAnimation)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun SheetHighlightPill(
    text: String,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (isDark) AhmuColors.AccentBlue.copy(alpha = 0.22f)
                else AhmuColors.AccentBlue.copy(alpha = 0.12f)
            )
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
        )
    }
}

@Composable
fun SheetPrimaryActionButton(
    text: String,
    isDark: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
        isDark -> Color(0xFFF1F5F9)
        else -> Color(0xFF0F172A)
    }
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f)
        isDark -> Color(0xFF0F172A)
        else -> Color.White
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
