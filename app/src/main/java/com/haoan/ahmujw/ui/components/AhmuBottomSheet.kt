package com.haoan.ahmujw.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlin.math.roundToInt

private val SheetOvershootSkirtDp = 72.dp
// Matches prototype `--spring: cubic-bezier(0.22, 1.24, 0.36, 1)` with a slightly richer ~7.5% elastic overshoot
private val SheetOpenBounceEasing = CubicBezierEasing(0.22f, 1.28f, 0.36f, 1.0f)

/**
 * Type 3 UI component: Frosted high-blur bottom sheet with silky elastic bounce physics (丝滑惯性回弹动效).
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
    val progress = remember { Animatable(initialValue = 0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var sheetWidthPx by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Wait 1 frame so sheetHeightPx is measured before the bounce starts
        withFrameNanos { }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 420,
                easing = SheetOpenBounceEasing
            )
        )
    }

    fun dismissWithAnimation() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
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
        LaunchedEffect(dialogWindow) {
            dialogWindow?.let { w ->
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply {
                        blurBehindRadius = 48
                    }
                }
            }
        }

        val config = LocalConfiguration.current
        val isLandscape = config.screenWidthDp > config.screenHeightDp && config.screenWidthDp >= 520
        val skirtPx = with(density) { SheetOvershootSkirtDp.toPx() }
        val fallbackTravelPx = with(density) { 420.dp.toPx() }
        val sheetBg = if (isDark) Color(0xDF131722) else Color(0xDFF4F6FA)
        val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f)
        val handleColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color(0xFF94A3B8).copy(alpha = 0.45f)
        val scrimMaxAlpha = if (isDark) 0.42f else 0.22f

        if (isLandscape) {
            // Landscape: Floating rounded frosted-glass card springing smoothly out from the LEFT edge
            val leftCardShape = RoundedCornerShape(26.dp)
            val maxCardWidth = if (config.screenHeightDp >= 520) 396.dp else 336.dp
            val edgeInsetPx = with(density) { 28.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = scrimMaxAlpha * progress.value.coerceIn(0f, 1f)
                        if (a > 0.001f) {
                            drawRect(Color.Black.copy(alpha = a))
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::dismissWithAnimation
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 296.dp, max = maxCardWidth)
                        .fillMaxWidth(0.46f)
                        .onSizeChanged { sheetWidthPx = it.width.toFloat() }
                        .graphicsLayer {
                            val p = progress.value
                            val travelPx = (if (sheetWidthPx > 1f) sheetWidthPx else fallbackTravelPx) + edgeInsetPx
                            translationX = -(1f - p) * travelPx
                            alpha = (p * 1.4f).coerceIn(0f, 1f)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .softBoxShadow(
                            shape = leftCardShape,
                            blurRadius = 32.dp,
                            offsetY = 8.dp,
                            color = if (isDark) Color.Black.copy(alpha = 0.46f) else Color(0xFF0F172A).copy(alpha = 0.14f)
                        )
                        .clip(leftCardShape)
                        .background(sheetBg)
                        .border(1.dp, borderColor, leftCardShape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 26.dp, top = 18.dp, bottom = 18.dp)
                    ) {
                        content(::dismissWithAnimation)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .width(4.dp)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(handleColor)
                    )
                }
            }
        } else {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = scrimMaxAlpha * progress.value.coerceIn(0f, 1f)
                        if (a > 0.001f) {
                            drawRect(Color.Black.copy(alpha = a))
                        }
                    }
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
                        .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                        .graphicsLayer {
                            val p = progress.value
                            val visibleHeightPx = if (sheetHeightPx > skirtPx + 1f) {
                                sheetHeightPx - skirtPx
                            } else {
                                fallbackTravelPx
                            }
                            // Resting position shifts down by skirtPx so the hidden bottom skirt extends
                            // below the screen edge and stays solid during upward spring overshoot (p > 1f).
                            translationY = (1f - p) * visibleHeightPx + skirtPx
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
                        .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 12.dp + SheetOvershootSkirtDp)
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

/**
 * Shared Type 3 notice bottom sheet explaining WebVPN temporary credential behavior
 * before launching WebVPN re-authentication for Study Plan / School Calendar.
 */
@Composable
fun WebVpnRefreshNoticeBottomSheet(
    pageTitle: String,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirmReloginAndRefresh: () -> Unit
) {
    AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismissAnimated ->
        SheetHighlightPill(text = "数据更新说明", isDark = isDark)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "刷新$pageTitle",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "由于学校 WebVPN 的登录凭证仅在当前会话有效、无法在本地长期保留，每次重新打开软件后都需重新验证一次身份，才能连接电脑版教务拉取最新数据。\n\n" +
                "不过请放心，本软件中仅「培养计划」与「学期校历」（及选课状态）受此影响；课表、成绩、考试安排、空教室等其他服务均无需重新登录，可长期自动同步最新数据。\n\n" +
                "此外，校历和培养计划等数据通常在学期内不会频繁变动，本机已为您妥善缓存，平时无需经常刷新，仅在确有需要时点击下方按钮更新即可。",
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        SheetPrimaryActionButton(
            text = "重新登录并刷新",
            isDark = isDark,
            onClick = {
                dismissAnimated()
                onConfirmReloginAndRefresh()
            }
        )
    }
}
