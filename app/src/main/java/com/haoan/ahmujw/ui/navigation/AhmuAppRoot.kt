package com.haoan.ahmujw.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.auth.LoginMode
import com.haoan.ahmujw.ui.auth.UnifiedLoginWebView
import com.haoan.ahmujw.ui.components.ahmuLiquidGlass
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTab
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTabs
import com.haoan.ahmujw.ui.components.rememberEffectiveGlassLevel
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.screens.CountdownsScreen
import com.haoan.ahmujw.ui.screens.ElectiveStatusScreen
import com.haoan.ahmujw.ui.screens.EmptyRoomsScreen
import com.haoan.ahmujw.ui.screens.ExamsAndCalendarScreen
import com.haoan.ahmujw.ui.screens.GradesScreen
import com.haoan.ahmujw.ui.screens.MineScreen
import com.haoan.ahmujw.ui.screens.ScheduleScreen
import com.haoan.ahmujw.ui.screens.SchoolCalendarScreen
import com.haoan.ahmujw.ui.screens.SettingsBackgroundScreen
import com.haoan.ahmujw.ui.screens.SettingsBellsScreen
import com.haoan.ahmujw.ui.screens.SettingsHomeScreen
import com.haoan.ahmujw.ui.screens.SettingsNotifWidgetScreen
import com.haoan.ahmujw.ui.screens.StudyPlanScreen
import com.haoan.ahmujw.ui.screens.TodayScreen
import com.haoan.ahmujw.ui.state.AhmuAppViewModel
import com.haoan.ahmujw.ui.state.MainTab
import com.haoan.ahmujw.ui.state.SubRoute
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SubNavEntry(
    val route: SubRoute,
    val sourceBounds: Rect?,
    val cornerRadiusDp: Float = 22f,
    val sourceContent: (@Composable () -> Unit)? = null
)

private sealed interface AnchoredPopupState {
    data class ListMenu(
        val anchorBounds: Rect?,
        val alignEnd: Boolean,
        val selectedKey: String,
        val options: List<Pair<String, String>>,
        val onSelect: (String) -> Unit
    ) : AnchoredPopupState

    data class WeekGrid(
        val anchorBounds: Rect?,
        val selectedWeek: Int
    ) : AnchoredPopupState

    data class CampusBuilding(
        val anchorBounds: Rect?,
        val campuses: List<CampusInfo>,
        val selectedCampusId: String,
        val selectedBuildingId: String,
        val onSelect: (campusId: String, buildingId: String) -> Unit
    ) : AnchoredPopupState
}

// Silky launcher-style fast-out, slow-in (先快后慢) curve, 1.25x slower with clear directional travel
private val ContainerMorphEasing = CubicBezierEasing(0.22f, 0.72f, 0.18f, 1.0f)
private const val ContainerOpenDurationMs = 460
private const val ContainerCloseDurationMs = 410
private const val ScreenCornerRadiusDp = 36f

private fun computeMorphProgress(t: Float, isClosing: Boolean): Float =
    if (isClosing) (1f - ContainerMorphEasing.transform(1f - t)).coerceIn(0f, 1f)
    else ContainerMorphEasing.transform(t).coerceIn(0f, 1f)

private class DynamicRoundedRectShape(
    private val cornerPxProvider: () -> Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = cornerPxProvider().coerceAtLeast(0f)
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                cornerRadius = CornerRadius(r, r)
            )
        )
    }
}

@Composable
fun AhmuAppRoot(
    viewModel: AhmuAppViewModel,
    externalTabRequest: MainTab? = null,
    externalTabSeq: Int = 0
) {
    val preferences by viewModel.preferences.collectAsState()
    val currentSemester by viewModel.currentSemester.collectAsState()
    val selectedWeek by viewModel.selectedWeek.collectAsState()
    val todayCourses by viewModel.todayCourses.collectAsState()
    val grades by viewModel.grades.collectAsState()
    val studyPlanBundle by viewModel.studyPlanBundle.collectAsState()
    val gradeMetrics by viewModel.gradeMetrics.collectAsState()
    val examTasks by viewModel.examTasks.collectAsState()
    val otherExams by viewModel.otherExams.collectAsState()
    val schoolCalendar by viewModel.schoolCalendar.collectAsState()
    val semesterCourses by viewModel.semesterCourses.collectAsState()
    val syncedCalendarMonths by viewModel.syncedCalendarMonths.collectAsState()
    val campuses by viewModel.campuses.collectAsState()
    val selectedBuildingId by viewModel.selectedBuildingId.collectAsState()
    val selectedRoomDate by viewModel.selectedRoomDate.collectAsState()
    val emptyRooms by viewModel.emptyRooms.collectAsState()
    val electiveStatus by viewModel.electiveStatus.collectAsState()
    val isStaleOver24h by viewModel.isStaleOver24h.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val activeLoginMode by viewModel.activeLoginMode.collectAsState()
    val showUnifiedLogin = activeLoginMode != null

    var activeTab by remember { mutableStateOf(externalTabRequest ?: MainTab.TODAY) }
    val subStack = remember { mutableStateListOf<SubNavEntry>() }
    var isSubClosing by remember { mutableStateOf(false) }
    // Linear time progress (0..1) so spatial easing and opacity crossfade timing are decoupled
    val morphTime = remember { Animatable(0f) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var activePopup by remember { mutableStateOf<AnchoredPopupState?>(null) }

    LaunchedEffect(externalTabSeq) {
        if (externalTabSeq > 0 && externalTabRequest != null) {
            activeTab = externalTabRequest
            activePopup = null
            if (subStack.isNotEmpty()) {
                subStack.clear()
                isSubClosing = false
                morphTime.snapTo(0f)
            }
        }
    }

    fun openSub(
        route: SubRoute,
        bounds: Rect? = null,
        cornerDp: Float = 22f,
        sourceContent: (@Composable () -> Unit)? = null
    ) {
        isSubClosing = false
        subStack.add(
            SubNavEntry(
                route = route,
                sourceBounds = bounds,
                cornerRadiusDp = cornerDp,
                sourceContent = sourceContent
            )
        )
    }

    val closeTopSub: () -> Unit = {
        if (subStack.size > 1) {
            subStack.removeAt(subStack.lastIndex)
        } else if (subStack.size == 1 && !isSubClosing) {
            isSubClosing = true
        }
    }

    LaunchedEffect(subStack.isNotEmpty(), isSubClosing) {
        val isNativeSlide = subStack.firstOrNull()?.sourceBounds == null
        if (subStack.isNotEmpty() && !isSubClosing) {
            // Wait 2 frames so subpage composition, layout AND first GPU draw (at alpha 0.001f)
            // complete BEFORE the animation clock starts — prevents mid-crossfade frame drops.
            withFrameNanos { }
            withFrameNanos { }
            morphTime.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (isNativeSlide) 300 else ContainerOpenDurationMs,
                    easing = LinearEasing
                )
            )
        } else if (isSubClosing) {
            morphTime.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (isNativeSlide) 260 else ContainerCloseDurationMs,
                    easing = LinearEasing
                )
            )
            subStack.clear()
            isSubClosing = false
        }
    }

    BackHandler(enabled = activePopup != null || subStack.isNotEmpty()) {
        if (activePopup != null) {
            activePopup = null
        } else {
            closeTopSub()
        }
    }

    val effectiveGlass = rememberEffectiveGlassLevel(preferences.glassLevel)
    SideEffect {
        com.haoan.ahmujw.ui.components.GlassStyle.cardBlur = preferences.cardGlassBlur
        com.haoan.ahmujw.ui.components.GlassStyle.menuBlur = preferences.menuGlassBlur
        com.haoan.ahmujw.ui.components.GlassStyle.blur = preferences.cardGlassBlur
    }
    val isDark = isDarkPalette(preferences.themeMode)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    val wallpaperDecoded by viewModel.wallpaperDecoded.collectAsState()

    val activePageKey = when (activeTab) {
        MainTab.TODAY -> "today"
        MainTab.SCHEDULE -> "schedule"
        MainTab.GRADES -> "grades"
        MainTab.MINE -> "mine"
    }
    val hasWallpaperOnPage = preferences.useCustomBg &&
        wallpaperDecoded != null &&
        activePageKey in preferences.bgEnabledPages
    // Default background is a rich sky-blue gradient, so Type 5 main cards use Liquid Glass on both default and custom backgrounds
    val useGlassOnPage = effectiveGlass != GlassLevel.OFF

    val baseLum = if (isDark) 0.05f else 0.96f
    val wallLum = (wallpaperDecoded?.averageLuminance ?: 1f) * preferences.bgBrightness
    val perceivedBgLum = lerp(baseLum, wallLum, preferences.bgOpacity)
    val preferLightHeaderInk = isDark || (hasWallpaperOnPage && perceivedBgLum < 0.64f)

    if (!view.isInEditMode) {
        val statusIconLight = subStack.isEmpty() && preferLightHeaderInk
        LaunchedEffect(statusIconLight, isDark) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = if (isDark) false else !statusIconLight
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val bgBackdrop = rememberLayerBackdrop()
    val navBackdrop = rememberLayerBackdrop()
    val popupBackdrop = rememberLayerBackdrop()

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600)
            viewModel.clearToast()
        }
    }

    // Read morphTime.value ONLY inside layout/draw/graphicsLayer/derivedStateOf so animations run at
    // 0 recompositions per frame across both phones and high-res tablets.
    val currentT: () -> Float = { morphTime.value.coerceIn(0f, 1f) }
    val currentP: () -> Float = { computeMorphProgress(currentT(), isSubClosing) }

    val subVisible by remember {
        derivedStateOf { subStack.isNotEmpty() || morphTime.value > 0.005f }
    }
    val firstSub = subStack.firstOrNull()
    val hiddenSourceRoute by remember {
        derivedStateOf {
            val first = subStack.firstOrNull()
            if (first?.sourceBounds != null &&
                (first.sourceContent != null || computeMorphProgress(morphTime.value.coerceIn(0f, 1f), isSubClosing) > 0.06f)
            ) {
                first.route
            } else null
        }
    }
    val showNavTabs by remember {
        derivedStateOf {
            !showUnifiedLogin && (
                subStack.isEmpty() ||
                    computeMorphProgress(morphTime.value.coerceIn(0f, 1f), isSubClosing) < 0.99f
                )
        }
    }
    val showScrim by remember {
        derivedStateOf {
            subStack.isNotEmpty() &&
                computeMorphProgress(morphTime.value.coerceIn(0f, 1f), isSubClosing) > 0.005f
        }
    }
    val showSourceProxyLayer by remember {
        derivedStateOf {
            val first = subStack.firstOrNull()
            if (first?.sourceContent == null) return@derivedStateOf false
            val tNow = morphTime.value.coerceIn(0f, 1f)
            val elapsed = if (isSubClosing) (1f - tNow) else tNow
            val a = if (isSubClosing) {
                ((elapsed - 0.18f) / 0.18f)
            } else {
                (1f - elapsed / 0.14f)
            }
            a > 0.005f
        }
    }
    val maxBgBlurDp = when (effectiveGlass) {
        GlassLevel.FULL -> 16f
        GlassLevel.MEDIUM -> 10f
        GlassLevel.OFF -> 0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { rootSize = it }
    ) {
        // Only capture popupBackdrop while an anchored popup is actually visible (saves a full-screen GPU copy per frame).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (activePopup != null) Modifier.layerBackdrop(popupBackdrop) else Modifier)
        ) {
            // 1. Primary Layer: full-bleed wallpaper + receding foreground UI, with lightweight quantized GPU blur
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (maxBgBlurDp > 0f) {
                            val pNow = currentP()
                            val rawPx = (maxBgBlurDp * pNow).dp.toPx()
                            // Quantize to 2px steps so GPU blur RenderNode isn't invalidated by sub-pixel jitter
                            val blurPx = ((rawPx / 2f).roundToInt() * 2f)
                            renderEffect = if (blurPx > 1.5f) {
                                BlurEffect(
                                    renderEffect = null,
                                    radiusX = blurPx,
                                    radiusY = blurPx,
                                    edgeTreatment = TileMode.Clamp
                                )
                            } else null
                        } else {
                            renderEffect = null
                        }
                    }
                    .then(if (showNavTabs) Modifier.layerBackdrop(navBackdrop) else Modifier)
            ) {
                // 1a. Full-bleed Default Sky-Blue Gradient + Optional Custom Wallpaper (kept stationary so bgBackdrop stays cached)
                val defaultBgBrush = remember(isDark) {
                    if (isDark) {
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0B1220), Color(0xFF0F172A), Color(0xFF141B2D))
                        )
                    } else {
                        // Prototype "晴空浅蓝": linear-gradient(155deg, #DBEAFE 0%, #EFF6FF 45%, #E0E7FF 100%)
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFDBEAFE), Color(0xFFEFF6FF), Color(0xFFE0E7FF))
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(bgBackdrop)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(defaultBgBrush)
                    )
                    if (hasWallpaperOnPage && wallpaperDecoded != null) {
                        val b = preferences.bgBrightness
                        val brightnessFilter = remember(b) {
                            ColorFilter.colorMatrix(
                                ColorMatrix(
                                    floatArrayOf(
                                        b, 0f, 0f, 0f, 0f,
                                        0f, b, 0f, 0f, 0f,
                                        0f, 0f, b, 0f, 0f,
                                        0f, 0f, 0f, 1f, 0f
                                    )
                                )
                            )
                        }
                        Image(
                            bitmap = wallpaperDecoded!!.imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = preferences.bgOpacity,
                            colorFilter = brightnessFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // 1b. Main Tabs Foreground UI (recedes back on card-morph, or gently parallax-slides on native Android push)
                val isNativeSlide = firstSub != null && firstSub.sourceBounds == null
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pNow = currentP()
                            if (isNativeSlide) {
                                translationX = -rootSize.width * 0.08f * pNow
                            } else {
                                val fgScale = lerp(1f, 0.94f, pNow)
                                scaleX = fgScale
                                scaleY = fgScale
                            }
                        }
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(140, easing = FastOutSlowInEasing))
                        },
                        label = "main_tab_transition"
                    ) { tab ->
                    when (tab) {
                        MainTab.TODAY -> TodayScreen(
                            preferences = preferences,
                            currentSemester = currentSemester,
                            todayCourses = todayCourses,
                            schoolCalendar = schoolCalendar,
                            semesterCourses = semesterCourses,
                            examTasks = examTasks,
                            syncedCalendarMonths = syncedCalendarMonths,
                            isStaleOver24h = isStaleOver24h,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = useGlassOnPage,
                            hasWallpaperOnPage = hasWallpaperOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            hiddenSourceRoute = hiddenSourceRoute,
                            onEnsureCalendarLoaded = viewModel::onEnsureTodayCalendarLoaded,
                            onNavigateTab = { activeTab = it },
                            onNavigateSubWithBounds = { route, bounds, content -> openSub(route, bounds, 22f, content) },
                            onReloginClick = { viewModel.openLogin(LoginMode.PRIMARY_MOBILE) }
                        )
                        MainTab.SCHEDULE -> ScheduleScreen(
                            preferences = preferences,
                            currentSemester = currentSemester,
                            selectedWeek = selectedWeek,
                            observeWeekCourses = viewModel::observeWeekCourses,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = useGlassOnPage,
                            hasWallpaperOnPage = hasWallpaperOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            onSelectWeek = viewModel::selectWeek,
                            onOpenWeekPopup = { bounds, currWeek ->
                                activePopup = AnchoredPopupState.WeekGrid(bounds, currWeek)
                            }
                        )
                        MainTab.GRADES -> GradesScreen(
                            preferences = preferences,
                            grades = grades,
                            studyPlanBundle = studyPlanBundle,
                            gradeMetrics = gradeMetrics,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = useGlassOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            onEnterScreen = viewModel::onEnterGradesScreen,
                            onOpenSemesterPopup = { bounds, selCode, opts, onPick ->
                                activePopup = AnchoredPopupState.ListMenu(bounds, alignEnd = true, selCode, opts, onPick)
                            }
                        )
                        MainTab.MINE -> MineScreen(
                            preferences = preferences,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = useGlassOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            hiddenSourceRoute = hiddenSourceRoute,
                            onNavigateSubWithBounds = { route, bounds, cornerDp, content -> openSub(route, bounds, cornerDp, content) },
                            onOpenLogin = { viewModel.openLogin(LoginMode.PRIMARY_MOBILE) },
                            onLogout = viewModel::logout
                        )
                    }
                }
                }
            }

            // 2. 1:1 Kyant0 LiquidBottomTabs — naturally slides downward, shrinks slightly, and fades back on subpage open
            if (showNavTabs) {
                val tabItems = remember {
                    listOf(
                        MainTab.TODAY to "今日",
                        MainTab.SCHEDULE to "课表",
                        MainTab.GRADES to "成绩",
                        MainTab.MINE to "我的"
                    )
                }
                val selectedIndex = tabItems.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)
                val navMod = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(vertical = 14.dp)
                    .width(264.dp)
                    .graphicsLayer {
                        val pNow = currentP()
                        val navScale = lerp(1f, 0.86f, pNow)
                        scaleX = navScale
                        scaleY = navScale
                        transformOrigin = TransformOrigin(0.5f, 0.75f)
                        translationY = (72f * pNow).dp.toPx()
                        alpha = (1f - pNow * 1.45f).coerceIn(0f, 1f)
                    }

                if (effectiveGlass != GlassLevel.OFF) {
                    LiquidBottomTabs(
                        selectedTabIndex = selectedIndex,
                        onTabSelected = { idx -> activeTab = tabItems[idx].first },
                        backdrop = navBackdrop,
                        tabsCount = tabItems.size,
                        isLightTheme = !isDark,
                        modifier = navMod
                    ) {
                        tabItems.forEachIndexed { idx, (tab, label) ->
                            val selected = idx == selectedIndex
                            LiquidBottomTab(
                                onClick = { activeTab = tab },
                                onLongClick = if (tab == MainTab.TODAY) {
                                    {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.syncAllNow(silent = false)
                                    }
                                } else null
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        if (isDark) Color.White else Color(0xFF2563EB)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = navMod.ahmuLiquidGlass(
                            backdrop = null,
                            glassLevel = GlassLevel.OFF,
                            shape = CircleShape,
                            fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                            isDark = isDark
                        )
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                            tabItems.forEach { (tab, label) ->
                                val selected = tab == activeTab
                                LiquidBottomTab(
                                    onClick = { activeTab = tab },
                                    onLongClick = if (tab == MainTab.TODAY) {
                                        {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.syncAllNow(silent = false)
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Subtle depth scrim over the GPU-blurred primary layer
            if (showScrim) {
                val baseScrimAlpha = when {
                    effectiveGlass == GlassLevel.OFF && isDark -> 0.44f
                    effectiveGlass == GlassLevel.OFF -> 0.24f
                    isDark -> 0.34f
                    else -> 0.16f
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val a = baseScrimAlpha * currentP()
                            if (a > 0.001f) {
                                drawRect(Color.Black.copy(alpha = a))
                            }
                        }
                )
            }

            // 4. True Launcher Container-Transform Subpage (rounded card seamlessly morphs to/from source bounds)
            if (subVisible && subStack.isNotEmpty() && rootSize.width > 0 && rootSize.height > 0) {
                val rootEntry = subStack.first()
                val activeEntry = subStack.last()
                val startRect = rootEntry.sourceBounds
                val rootW = rootSize.width.toFloat()
                val rootH = rootSize.height.toFloat()
                val rootWDp = with(density) { rootW.toDp() }
                val rootHDp = with(density) { rootH.toDp() }

                // Type 2: High-radius milky translucent frosted backdrop over the 30dp GPU-blurred primary layer
                val subBgColor = if (isDark) Color(0xC40E1118) else Color(0xB8F6F8FC)
                val flightShadowColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F172A).copy(alpha = 0.18f)

                val subpageContent: @Composable () -> Unit = {
                    AnimatedContent(
                        targetState = activeEntry.route,
                        transitionSpec = {
                            if (subStack.size > 1) {
                                (slideInHorizontally(tween(280, easing = ContainerMorphEasing)) { it / 4 } + fadeIn(tween(200))) togetherWith
                                    fadeOut(tween(140))
                            } else {
                                fadeIn(tween(160)) togetherWith
                                    (slideOutHorizontally(tween(240, easing = ContainerMorphEasing)) { it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "nested_subroute"
                    ) { route ->
                        when (route) {
                            SubRoute.EMPTY_ROOMS -> EmptyRoomsScreen(
                                preferences = preferences,
                                campuses = campuses,
                                selectedBuildingId = selectedBuildingId,
                                selectedDate = selectedRoomDate,
                                rooms = emptyRooms,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = { viewModel.onEnterEmptyRoomsScreen() },
                                onSelectBuilding = viewModel::selectBuilding,
                                onSelectDate = viewModel::selectRoomDate,
                                onOpenLocationPopup = { bounds, selCampusId, selBuildingId, onPick ->
                                    activePopup = AnchoredPopupState.CampusBuilding(
                                        anchorBounds = bounds,
                                        campuses = campuses,
                                        selectedCampusId = selCampusId,
                                        selectedBuildingId = selBuildingId,
                                        onSelect = onPick
                                    )
                                },
                                onBack = closeTopSub
                            )
                            SubRoute.STUDY_PLAN -> StudyPlanScreen(
                                preferences = preferences,
                                bundle = studyPlanBundle,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterStudyPlan,
                                onOpenLogin = { viewModel.openLogin(LoginMode.WEBVPN_JWGL) },
                                onBack = closeTopSub
                            )
                            SubRoute.EXAMS_CALENDAR -> ExamsAndCalendarScreen(
                                preferences = preferences,
                                examTasks = examTasks,
                                otherExams = otherExams,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterExamsAndCalendar,
                                onOpenLogin = { viewModel.openLogin(LoginMode.PRIMARY_MOBILE) },
                                onBack = closeTopSub
                            )
                            SubRoute.CALENDAR -> SchoolCalendarScreen(
                                preferences = preferences,
                                currentSemester = currentSemester,
                                examTasks = examTasks,
                                schoolCalendar = schoolCalendar,
                                semesterCourses = semesterCourses,
                                syncedCalendarMonths = syncedCalendarMonths,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterSchoolCalendar,
                                onSelectCalendarMonth = viewModel::syncCalendarMonth,
                                onSaveCustomSchedules = viewModel::saveCustomSchedules,
                                onOpenLogin = { viewModel.openLogin(LoginMode.WEBVPN_JWGL) },
                                onBack = closeTopSub
                            )
                            SubRoute.COUNTDOWNS -> CountdownsScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSaveCountdowns = viewModel::saveCountdowns,
                                onSaveCustomSchedules = viewModel::saveCustomSchedules,
                                onBack = closeTopSub
                            )
                            SubRoute.ELECTIVE -> ElectiveStatusScreen(
                                preferences = preferences,
                                status = electiveStatus,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterElective,
                                onOpenLogin = { viewModel.openLogin(LoginMode.WEBVPN_JWGL) },
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS -> SettingsHomeScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onToggleWeekend = viewModel::setShowWeekend,
                                onSetGlassLevel = viewModel::setGlassLevel,
                                onSetCardGlassBlur = viewModel::setCardGlassBlur,
                                onSetMenuGlassBlur = viewModel::setMenuGlassBlur,
                                onSetThemeMode = viewModel::setThemeMode,
                                onNavigateSub = { nested -> openSub(nested, null, 20f) },
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_BELLS -> SettingsBellsScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSetDailyUnits = viewModel::setDailyUnits,
                                onSetCustomBells = viewModel::setCustomBells,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_BG -> SettingsBackgroundScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSetUseCustomBg = viewModel::setUseCustomBg,
                                onSaveBackground = viewModel::setBackgroundSettings,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_NOTIF_WIDGET -> SettingsNotifWidgetScreen(
                                preferences = preferences,
                                todayCourses = todayCourses,
                                semesterCourses = semesterCourses,
                                examTasks = examTasks,
                                effectiveGlass = effectiveGlass,
                                onInspectDiagnostic = viewModel::inspectLiveNotificationStatus,
                                onSetLiveClassEnabled = viewModel::setLiveClassReminderEnabled,
                                onSetPreClassMinutes = viewModel::setPreClassReminderMinutes,
                                onSetBackgroundWakeEnabled = viewModel::setBackgroundReminderWakeEnabled,
                                onSetExamReminderEnabled = viewModel::setExamReminderEnabled,
                                onSaveWidgetStyle = viewModel::saveWidgetStyle,
                                onOpenNotificationSettings = viewModel::openNotificationSystemSettings,
                                onOpenLiveNotificationSettings = viewModel::openLiveNotificationSystemSettings,
                                onOpenExactAlarmSettings = viewModel::openExactAlarmSystemSettings,
                                onOpenBatteryKeepAliveSettings = viewModel::openBatteryKeepAliveSystemSettings,
                                onBack = closeTopSub
                            )
                        }
                    }
                }

                if (startRect != null) {
                    val startW = startRect.width.coerceAtLeast(1f)
                    val startH = startRect.height.coerceAtLeast(1f)
                    val startWDp = with(density) { startW.toDp() }
                    val startHDp = with(density) { startH.toDp() }
                    val startCy = (startRect.top + startRect.bottom) / 2f
                    val hasSourceProxy = rootEntry.sourceContent != null
                    val startCornerDp = rootEntry.cornerRadiusDp

                    val dynamicCardShape = remember(rootEntry) {
                        DynamicRoundedRectShape {
                            val pNow = currentP()
                            with(density) { lerp(startCornerDp, ScreenCornerRadiusDp, pNow).dp.toPx() }
                        }
                    }

                    val subBgBaseAlpha = subBgColor.alpha
                    val sourceSurfaceColor = if (isDark) Color(0xFF14171D) else Color.White
                    val sourceBaseSurfaceAlpha = if (effectiveGlass == GlassLevel.OFF) 1f else if (isDark) 0.52f else 0.64f

                    Box(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val pNow = currentP()
                                val pPosY = (pNow * pNow * 0.35f + pNow * 0.65f).coerceIn(0f, 1f)
                                val curL = lerp(startRect.left, 0f, pNow)
                                val curR = lerp(startRect.right, rootW, pNow)
                                val curW = (curR - curL).coerceAtLeast(1f)
                                val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                val curCy = lerp(startCy, rootH / 2f, pPosY)
                                val curT = (curCy - curH / 2f).coerceIn(0f, (rootH - curH).coerceAtLeast(0f))
                                val placeable = measurable.measure(
                                    Constraints.fixed(
                                        curW.roundToInt().coerceAtLeast(1),
                                        curH.roundToInt().coerceAtLeast(1)
                                    )
                                )
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.place(curL.roundToInt(), curT.roundToInt())
                                }
                            }
                            .graphicsLayer {
                                val pNow = currentP()
                                val elev = (if (isDark) 10f else 8f) * sin(pNow * PI).toFloat().coerceIn(0f, 1f)
                                shadowElevation = elev.dp.toPx()
                                ambientShadowColor = flightShadowColor
                                spotShadowColor = flightShadowColor
                                shape = dynamicCardShape
                                clip = false
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val tNow = currentT()
                                    val pNow = currentP()
                                    alpha = if (hasSourceProxy) 1f else (pNow / 0.08f).coerceIn(0f, 1f)
                                    if (pNow < 0.999f) {
                                        shape = dynamicCardShape
                                        clip = true
                                    } else {
                                        clip = false
                                    }
                                }
                                .drawBehind {
                                    val tNow = currentT()
                                    val elapsed = if (isSubClosing) (1f - tNow) else tNow
                                    val bgProgress = if (!hasSourceProxy) {
                                        1f
                                    } else if (isSubClosing) {
                                        FastOutSlowInEasing.transform((1f - (elapsed - 0.04f) / 0.28f).coerceIn(0f, 1f))
                                    } else {
                                        FastOutSlowInEasing.transform(((elapsed - 0.04f) / 0.28f).coerceIn(0f, 1f))
                                    }
                                    if (hasSourceProxy) {
                                        val morphShellAlpha =
                                            ((1f - bgProgress) / (1f - subBgBaseAlpha * bgProgress)).coerceIn(0f, 1f)
                                        if (morphShellAlpha > 0.005f) {
                                            drawRect(sourceSurfaceColor.copy(alpha = sourceBaseSurfaceAlpha * morphShellAlpha))
                                        }
                                    }
                                    if (bgProgress > 0.001f) {
                                        drawRect(subBgColor.copy(alpha = subBgBaseAlpha * bgProgress))
                                    }
                                }
                        ) {
                            // Layer 3: Source card content fading swiftly before subpage content enters (unmounted once faded)
                            if (showSourceProxyLayer) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .requiredSize(startWDp, startHDp)
                                            .graphicsLayer {
                                                val tNow = currentT()
                                                val pNow = currentP()
                                                val curW = lerp(startW, rootW, pNow).coerceAtLeast(1f)
                                                val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                                val sourceScale = minOf(curW / startW, curH / startH).coerceIn(1f, 2.2f)
                                                val elapsed = if (isSubClosing) (1f - tNow) else tNow
                                                val sourceAlpha = if (isSubClosing) {
                                                    FastOutSlowInEasing.transform(((elapsed - 0.18f) / 0.18f).coerceIn(0f, 1f))
                                                } else {
                                                    1f - FastOutSlowInEasing.transform((elapsed / 0.14f).coerceIn(0f, 1f))
                                                }
                                                scaleX = sourceScale
                                                scaleY = sourceScale
                                                alpha = sourceAlpha
                                            }
                                    ) {
                                        rootEntry.sourceContent?.invoke()
                                    }
                                }
                            }

                            // Layer 4: Subpage foreground content, fixed at full root size & GPU-scaled without relayout!
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val tNow = currentT()
                                        val elapsed = if (isSubClosing) (1f - tNow) else tNow
                                        val subpageAlpha = if (!hasSourceProxy) {
                                            if (isSubClosing) (1f - elapsed / 0.24f).coerceIn(0f, 1f)
                                            else ((elapsed - 0.04f) / 0.22f).coerceIn(0f, 1f)
                                        } else if (isSubClosing) {
                                            1f - FastOutSlowInEasing.transform((elapsed / 0.20f).coerceIn(0f, 1f))
                                        } else {
                                            FastOutSlowInEasing.transform(((elapsed - 0.10f) / 0.24f).coerceIn(0f, 1f))
                                        }
                                        alpha = subpageAlpha.coerceAtLeast(0.001f)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                        .size(rootWDp, rootHDp)
                                        .graphicsLayer {
                                            val pNow = currentP()
                                            val curW = lerp(startW, rootW, pNow).coerceAtLeast(1f)
                                            val contentScale = (curW / rootW).coerceIn(0.2f, 1f)
                                            scaleX = contentScale
                                            scaleY = contentScale
                                            transformOrigin = TransformOrigin(0.5f, 0f)
                                        }
                                ) {
                                    subpageContent()
                                }
                            }
                        }
                    }
                } else {
                    // Android native Activity / Material Shared-Axis-X push-in slide + fade transition
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val slideProgress = FastOutSlowInEasing.transform(currentT())
                                translationX = (1f - slideProgress) * rootW * 0.28f
                                alpha = (slideProgress / 0.55f).coerceIn(0f, 1f)
                            }
                            .background(subBgColor)
                    ) {
                        subpageContent()
                    }
                }
            }
        }

        // 5. Anchored Liquid Glass Floating Popups (positioned beside trigger widget!)
        activePopup?.let { popup ->
            AnchoredLiquidGlassPopupOverlay(
                popup = popup,
                backdrop = popupBackdrop,
                effectiveGlass = effectiveGlass,
                isDark = isDark,
                rootSize = rootSize,
                currentTeachingWeek = ScheduleCalculator.computeTeachingWeek(currentSemester, LocalDate.now()),
                onSelectWeek = { w ->
                    viewModel.selectWeek(w)
                    activePopup = null
                },
                onDismiss = { activePopup = null }
            )
        }

        // 6. Unified Identity Authentication WebView Overlay
        activeLoginMode?.let { mode ->
            BackHandler { viewModel.closeLogin() }
            UnifiedLoginWebView(
                mode = mode,
                hasJwwxSession = preferences.userDisplayName.isNotBlank() && !preferences.sessionExpired,
                onJwwxSecretKeyCaptured = viewModel::handleJwwxSecretKey,
                onJwglCookiesCaptured = viewModel::handleJwglCookies,
                onAllCompleted = viewModel::handleUnifiedLoginCompleted,
                onDismiss = viewModel::closeLogin
            )
        }

        // 7. Top Floating Toast Feedback
        toastMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xEE1E293B) else Color(0xEE0F172A))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(text = msg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun AnchoredLiquidGlassPopupOverlay(
    popup: AnchoredPopupState,
    backdrop: LayerBackdrop,
    effectiveGlass: GlassLevel,
    isDark: Boolean,
    rootSize: IntSize,
    currentTeachingWeek: Int?,
    onSelectWeek: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(popup) {
        anim.animateTo(1f, tween(durationMillis = 280, easing = ContainerMorphEasing))
    }

    val anchor = when (popup) {
        is AnchoredPopupState.ListMenu -> popup.anchorBounds
        is AnchoredPopupState.WeekGrid -> popup.anchorBounds
        is AnchoredPopupState.CampusBuilding -> popup.anchorBounds
    }
    val alignEnd = (popup is AnchoredPopupState.ListMenu && popup.alignEnd) ||
        popup is AnchoredPopupState.CampusBuilding
    val popupWidthDp = when (popup) {
        is AnchoredPopupState.WeekGrid -> 288.dp
        is AnchoredPopupState.CampusBuilding -> 248.dp
        is AnchoredPopupState.ListMenu -> 236.dp
    }
    val popupWidthPx = with(density) { popupWidthDp.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val gapPx = with(density) { 8.dp.toPx() }

    val xPx = when {
        anchor == null -> ((rootSize.width - popupWidthPx) / 2f).coerceAtLeast(marginPx)
        alignEnd -> (anchor.right - popupWidthPx).coerceIn(marginPx, (rootSize.width - popupWidthPx - marginPx).coerceAtLeast(marginPx))
        else -> anchor.left.coerceIn(marginPx, (rootSize.width - popupWidthPx - marginPx).coerceAtLeast(marginPx))
    }
    val yPx = anchor?.bottom?.plus(gapPx)?.coerceIn(marginPx, (rootSize.height * 0.65f))
        ?: (rootSize.height * 0.16f)

    val popupShape = RoundedCornerShape(24.dp)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.14f)

    // Dismiss scrim
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        val glassModifier = if (effectiveGlass != GlassLevel.OFF) {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { popupShape },
                effects = {
                    colorControls(brightness = if (isDark) -0.02f else 0.14f, saturation = 1.5f)
                    val popupBlurPx = com.haoan.ahmujw.ui.components.GlassStyle.menuBlur * 34f.dp.toPx()
                    if (popupBlurPx > 0.5f) blur(popupBlurPx)
                    lens(16f.dp.toPx(), 32f.dp.toPx(), depthEffect = true)
                },
                highlight = { com.kyant.backdrop.highlight.Highlight.Ambient },
                shadow = null,
                onDrawSurface = {
                    val gb = com.haoan.ahmujw.ui.components.GlassStyle.menuBlur
                    drawRect(if (isDark) Color(0xFF161922).copy(0.30f + 0.38f * gb) else Color.White.copy(0.32f + 0.44f * gb))
                }
            )
        } else {
            Modifier
                .clip(popupShape)
                .background(MaterialTheme.colorScheme.surface)
        }

        // Keep alpha = 1f on the shadow host so graphicsLayer never allocates a bounds-clipped offscreen saveLayer
        // during the scale/fade-in animation; fade the shadow smoothly via alphaProvider instead.
        Box(
            modifier = Modifier
                .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                .width(popupWidthDp)
                .graphicsLayer {
                    val s = lerp(0.84f, 1f, anim.value)
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(if (alignEnd) 0.92f else 0.12f, 0f)
                }
                .softBoxShadow(
                    shape = popupShape,
                    blurRadius = 28.dp,
                    offsetY = 10.dp,
                    color = shadowColor,
                    alphaProvider = { anim.value }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = anim.value }
                    .then(glassModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
            when (popup) {
                is AnchoredPopupState.ListMenu -> {
                    com.haoan.ahmujw.ui.components.kyant.LiquidListMenu(
                        options = popup.options,
                        selectedKey = popup.selectedKey,
                        onSelect = { key ->
                            popup.onSelect(key)
                            onDismiss()
                        }
                    )
                }
                is AnchoredPopupState.WeekGrid -> {
                    Text(
                        text = "切换周次",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    (1..20).chunked(4).forEach { rowWeeks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowWeeks.forEach { w ->
                                val isSel = w == popup.selectedWeek
                                val isCurr = w == currentTeachingWeek
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isSel -> MaterialTheme.colorScheme.primary
                                                isCurr -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            }
                                        )
                                        .clickable { onSelectWeek(w) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${w}周",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel || isCurr) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isSel -> Color.White
                                            isCurr -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                is AnchoredPopupState.CampusBuilding -> {
                    var activeCampusId by remember(popup) {
                        mutableStateOf(
                            popup.selectedCampusId.ifBlank { popup.campuses.firstOrNull()?.id.orEmpty() }
                        )
                    }
                    val currentCampus = popup.campuses.firstOrNull { it.id == activeCampusId }
                        ?: popup.campuses.firstOrNull()
                    if (popup.campuses.size > 1) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(popup.campuses, key = { it.id }) { campus ->
                                val isSel = campus.id == currentCampus?.id
                                val shortName = com.haoan.ahmujw.ui.screens.shortCampusName(campus.name)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                        )
                                        .clickable { activeCampusId = campus.id }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = shortName,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    val buildingOpts = currentCampus?.buildings.orEmpty().map { it.id to it.name }
                    if (buildingOpts.isNotEmpty()) {
                        com.haoan.ahmujw.ui.components.kyant.LiquidListMenu(
                            options = buildingOpts,
                            selectedKey = popup.selectedBuildingId,
                            onSelect = { bId ->
                                popup.onSelect(currentCampus?.id.orEmpty(), bId)
                                onDismiss()
                            }
                        )
                    } else {
                        Text(
                            text = "暂无可选楼栋",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
}
