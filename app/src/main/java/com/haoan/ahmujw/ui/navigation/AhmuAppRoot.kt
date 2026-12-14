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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
private const val ContainerOpenDurationMs = 550
private const val ContainerCloseDurationMs = 505
private const val ScreenCornerRadiusDp = 36f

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

    val t = morphTime.value.coerceIn(0f, 1f)
    // Both open and close use fast-out, slow-in spatial easing (never inverted slow-out on close!)
    val p = if (isSubClosing) {
        (1f - ContainerMorphEasing.transform(1f - t)).coerceIn(0f, 1f)
    } else {
        ContainerMorphEasing.transform(t).coerceIn(0f, 1f)
    }
    val subVisible = subStack.isNotEmpty() || t > 0.005f
    val firstSub = subStack.firstOrNull()
    val hiddenSourceRoute = if (
        firstSub?.sourceBounds != null &&
        (firstSub.sourceContent != null || p > 0.06f)
    ) {
        firstSub.route
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { rootSize = it }
    ) {
        // Wrap both Main Layer & Subpage in popupBackdrop so anchored liquid-glass popups refract the active screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(popupBackdrop)
        ) {
            // 1. Primary Layer: full-bleed wallpaper + receding foreground UI, with edge-clamped GPU Gaussian blur
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val blurPx = with(density) { (30f * p).dp.toPx() }
                        renderEffect = if (blurPx > 0.5f) {
                            BlurEffect(
                                renderEffect = null,
                                radiusX = blurPx,
                                radiusY = blurPx,
                                edgeTreatment = TileMode.Clamp
                            )
                        } else null
                    }
                    .layerBackdrop(navBackdrop)
            ) {
                // 1a. Full-bleed Default Sky-Blue Gradient + Optional Custom Wallpaper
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
                        .graphicsLayer {
                            val bgScale = lerp(1f, 1.05f, p)
                            scaleX = bgScale
                            scaleY = bgScale
                        }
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
                            if (isNativeSlide) {
                                translationX = -rootSize.width * 0.08f * p
                            } else {
                                val fgScale = lerp(1f, 0.92f, p)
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
            if (!showUnifiedLogin && p < 0.99f) {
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
                        val navScale = lerp(1f, 0.86f, p)
                        scaleX = navScale
                        scaleY = navScale
                        transformOrigin = TransformOrigin(0.5f, 0.75f)
                        translationY = with(density) { (72f * p).dp.toPx() }
                        alpha = (1f - p * 1.45f).coerceIn(0f, 1f)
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
            if (p > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (if (isDark) 0.34f else 0.16f) * p))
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
                    // Smooth horizontal interpolation (zero edge-clamping kink) + slightly lagged vertical center
                    // so stacked cards (e.g. Empty Rooms vs. Study Plan) clearly separate along Y
                    val pPosY = (p * p * 0.35f + p * 0.65f).coerceIn(0f, 1f)
                    val curL = lerp(startRect.left, 0f, p)
                    val curR = lerp(startRect.right, rootW, p)
                    val curW = (curR - curL).coerceAtLeast(1f)
                    val curH = lerp(startH, rootH, p).coerceAtLeast(1f)
                    val curCy = lerp(startCy, rootH / 2f, pPosY)
                    val curT = (curCy - curH / 2f).coerceIn(0f, (rootH - curH).coerceAtLeast(0f))
                    val curCornerDp = lerp(rootEntry.cornerRadiusDp, ScreenCornerRadiusDp, p).dp
                    val curShape = RoundedCornerShape(curCornerDp)
                    val activeClipMod = if (p < 0.999f) Modifier.clip(curShape) else Modifier

                    val hasSourceProxy = rootEntry.sourceContent != null
                    val useMorphGlass = effectiveGlass != GlassLevel.OFF

                    val shellAlpha = if (hasSourceProxy) 1f else (p / 0.08f).coerceIn(0f, 1f)
                    // Opacity crossfade runs on linear elapsed time (0 -> 1 in BOTH open and close).
                    // Mainstream container-transform pattern (iOS / ColorOS / Material 3):
                    // 1) Old card text fades out swiftly before new content appears (zero double-exposure ghosting).
                    // 2) Container frosted surface transitions with exact alpha compensation so total coverage
                    //    never dips darker mid-flight and never flashes when the glass proxy unmounts.
                    // 3) Subpage content is top-pinned via unbounded TopCenter alignment so the header & controls
                    //    stay locked at the top of the expanding card instead of dropping in from above.
                    val elapsed = if (isSubClosing) (1f - t) else t
                    val sourceAlpha = if (isSubClosing) {
                        FastOutSlowInEasing.transform(((elapsed - 0.18f) / 0.18f).coerceIn(0f, 1f))
                    } else {
                        1f - FastOutSlowInEasing.transform((elapsed / 0.14f).coerceIn(0f, 1f))
                    }
                    val subpageAlpha = if (!hasSourceProxy) {
                        if (isSubClosing) (1f - elapsed / 0.24f).coerceIn(0f, 1f)
                        else ((elapsed - 0.04f) / 0.22f).coerceIn(0f, 1f)
                    } else if (isSubClosing) {
                        1f - FastOutSlowInEasing.transform((elapsed / 0.20f).coerceIn(0f, 1f))
                    } else {
                        FastOutSlowInEasing.transform(((elapsed - 0.10f) / 0.24f).coerceIn(0f, 1f))
                    }
                    val bgProgress = if (!hasSourceProxy) {
                        1f
                    } else if (isSubClosing) {
                        FastOutSlowInEasing.transform((1f - (elapsed - 0.04f) / 0.28f).coerceIn(0f, 1f))
                    } else {
                        FastOutSlowInEasing.transform(((elapsed - 0.04f) / 0.28f).coerceIn(0f, 1f))
                    }
                    val subBgBaseAlpha = subBgColor.alpha
                    // Exact SrcOver compensation: guarantees (1 - bgProgress) * Glass + bgProgress * (subBg over Backdrop)
                    // with strictly monotonic luminance (zero mid-flight dark dip and zero unmount pop).
                    val morphShellAlpha = if (hasSourceProxy) {
                        ((1f - bgProgress) / (1f - subBgBaseAlpha * bgProgress)).coerceIn(0f, 1f)
                    } else 0f
                    val sourceScale = minOf(curW / startW, curH / startH).coerceIn(1f, 2.2f)
                    val contentScale = (curW / rootW).coerceIn(0.2f, 1f)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(curL.roundToInt(), curT.roundToInt()) }
                            .size(with(density) { curW.toDp() }, with(density) { curH.toDp() })
                            .softBoxShadow(
                                shape = curShape,
                                blurRadius = 24.dp,
                                offsetY = 8.dp,
                                color = flightShadowColor,
                                alphaProvider = { sin(p * PI).toFloat().coerceIn(0f, 1f) }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (hasSourceProxy) Modifier else Modifier.graphicsLayer { alpha = shellAlpha })
                                .then(activeClipMod)
                        ) {
                            // Bottom layer: live liquid-glass shell only, faded smoothly via drawBackdrop's
                            // own layerBlock alpha so its bright/unscrimmed backdrop dissolves continuously
                            // into the blurred primary layer instead of snapping off at subpageAlpha == 0.995.
                            if (hasSourceProxy && morphShellAlpha > 0.005f) {
                                val morphGlassMod = if (useMorphGlass) {
                                    val isCircleSource = rootEntry.route == SubRoute.SETTINGS
                                    val blurLevel = if (isCircleSource) 0f else com.haoan.ahmujw.ui.components.GlassStyle.cardBlur
                                    val blurDp = blurLevel * (if (effectiveGlass == GlassLevel.FULL) 36f else 18f)
                                    val refractionH = if (isCircleSource) 16f else if (effectiveGlass == GlassLevel.FULL) 14f else 7f
                                    val refractionAmt = if (isCircleSource) 32f else if (effectiveGlass == GlassLevel.FULL) 28f else 12f
                                    val baseAlpha = when (effectiveGlass) {
                                        GlassLevel.FULL -> if (isDark) 0.48f else 0.56f
                                        GlassLevel.MEDIUM -> if (isDark) 0.70f else 0.76f
                                        GlassLevel.OFF -> 1f
                                    }
                                    val surfaceAlpha = if (isCircleSource) {
                                        if (isDark) 0.14f else 0.08f
                                    } else {
                                        lerp(if (isDark) 0.14f else 0.16f, baseAlpha, blurLevel)
                                    }
                                    val surfaceTint = if (isDark) {
                                        Color(0xFF14171D).copy(alpha = surfaceAlpha)
                                    } else {
                                        Color.White.copy(alpha = surfaceAlpha)
                                    }
                                    val morphBackdrop = if (isCircleSource) navBackdrop else bgBackdrop
                                    Modifier
                                        .fillMaxSize()
                                        .drawBackdrop(
                                            backdrop = morphBackdrop,
                                            shape = { curShape },
                                            effects = {
                                                colorControls(
                                                    brightness = if (isCircleSource) {
                                                        if (isDark) -0.02f else 0f
                                                    } else {
                                                        if (isDark) -0.04f else 0.12f
                                                    },
                                                    saturation = if (isCircleSource) 1.38f else 1.48f
                                                )
                                                if (blurDp > 0f) blur(blurDp.dp.toPx())
                                                lens(refractionH.dp.toPx(), refractionAmt.dp.toPx(), depthEffect = true)
                                            },
                                            highlight = null,
                                            shadow = null,
                                            innerShadow = null,
                                            layerBlock = { alpha = morphShellAlpha },
                                            onDrawSurface = { drawRect(surfaceTint) }
                                        )
                                } else {
                                    Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = morphShellAlpha))
                                }

                                Box(modifier = morphGlassMod)
                            }

                            // Layer 2: Subpage frosted surface backing (independent of content fade, compensated with morphShellAlpha)
                            if (bgProgress > 0.001f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(subBgColor.copy(alpha = subBgBaseAlpha * bgProgress))
                                )
                            }

                            // Layer 3: Source card content fading swiftly before subpage content enters
                            if (hasSourceProxy && sourceAlpha > 0.005f) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .requiredSize(startWDp, startHDp)
                                            .graphicsLayer {
                                                scaleX = sourceScale
                                                scaleY = sourceScale
                                                alpha = sourceAlpha
                                            }
                                    ) {
                                        rootEntry.sourceContent?.invoke()
                                    }
                                }
                            }

                            // Layer 4: Subpage foreground content, TOP-PINNED via unbounded TopCenter alignment
                            // so header & controls stay locked at y = 0 of the morphing card (never chopped or dropping in).
                            // Pre-warms GPU RenderNode on frame 0 via 0.001f alpha floor.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = subpageAlpha.coerceAtLeast(0.001f) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                        .size(rootWDp, rootHDp)
                                        .graphicsLayer {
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
                    val slideProgress = FastOutSlowInEasing.transform(t)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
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
