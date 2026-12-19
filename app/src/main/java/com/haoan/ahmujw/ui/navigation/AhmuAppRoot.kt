package com.haoan.ahmujw.ui.navigation

import android.app.Activity
import android.view.RoundedCorner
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.auth.LoginMode
import com.haoan.ahmujw.ui.auth.UnifiedLoginWebView
import com.haoan.ahmujw.ui.components.AhmuWindowMetrics
import com.haoan.ahmujw.ui.components.LandscapeBgFit
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.LocalOrientationTransitionRegistry
import com.haoan.ahmujw.ui.components.OrientationTransitionRegistry
import com.haoan.ahmujw.ui.components.ahmuLiquidGlass
import com.haoan.ahmujw.ui.components.ahmuOrientationGlide
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTab
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTabs
import com.haoan.ahmujw.ui.components.kyant.LiquidSideTab
import com.haoan.ahmujw.ui.components.kyant.LiquidSideTabs
import com.haoan.ahmujw.ui.components.rememberEffectiveGlassLevel
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.screens.CountdownsScreen
import com.haoan.ahmujw.ui.screens.ElectiveStatusScreen
import com.haoan.ahmujw.ui.screens.EmptyRoomsScreen
import com.haoan.ahmujw.ui.screens.ExamsAndCalendarScreen
import com.haoan.ahmujw.ui.screens.GradesScreen
import com.haoan.ahmujw.ui.screens.MineScreen
import com.haoan.ahmujw.ui.screens.QrScannerScreen
import com.haoan.ahmujw.ui.screens.ScheduleScreen
import com.haoan.ahmujw.ui.screens.SchoolCalendarScreen
import com.haoan.ahmujw.ui.screens.SettingsAppearanceScreen
import com.haoan.ahmujw.ui.screens.SettingsBackgroundScreen
import com.haoan.ahmujw.ui.screens.SettingsHomeScreen
import com.haoan.ahmujw.ui.screens.SettingsNotifWidgetScreen
import com.haoan.ahmujw.ui.screens.SettingsScheduleScreen
import com.haoan.ahmujw.ui.screens.SpaceReservationScreen
import com.haoan.ahmujw.ui.screens.StudyPlanScreen
import com.haoan.ahmujw.ui.screens.TeachingPlatformScreen
import com.haoan.ahmujw.ui.screens.TodayScreen
import com.haoan.ahmujw.ui.state.AhmuAppViewModel
import com.haoan.ahmujw.ui.state.MainTab
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AdaptiveInkStyle
import com.haoan.ahmujw.ui.theme.WallpaperColorSampler
import com.haoan.ahmujw.ui.theme.WallpaperInkProfile
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.roundToInt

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

// Silky launcher-style fast-out, slow-in (先快后慢) curve with clear directional travel
private val ContainerMorphEasing = CubicBezierEasing(0.22f, 0.72f, 0.18f, 1.0f)
private const val ContainerOpenDurationMs = 550
private const val ContainerCloseDurationMs = 505

private fun computeMorphProgress(t: Float, isClosing: Boolean): Float =
    if (isClosing) (1f - ContainerMorphEasing.transform(1f - t)).coerceIn(0f, 1f)
    else ContainerMorphEasing.transform(t).coerceIn(0f, 1f)

private fun computeSubBgProgress(t: Float, isClosing: Boolean, hasSourceProxy: Boolean): Float {
    if (!hasSourceProxy) return 1f
    val elapsed = if (isClosing) (1f - t) else t
    return if (isClosing) {
        // Keep full-screen morph lightweight; dissolve into genuine Liquid Glass once card is compact
        FastOutSlowInEasing.transform((1f - (elapsed - 0.22f) / 0.26f).coerceIn(0f, 1f))
    } else {
        FastOutSlowInEasing.transform(((elapsed - 0.03f) / 0.22f).coerceIn(0f, 1f))
    }
}

private data class MorphWindowShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = Outline.Rounded(
        RoundRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )
    )
}

enum class LaunchAction {
    TAB_SCHEDULE,
    OPEN_QR_SCANNER,
    OPEN_CALENDAR
}

@Composable
fun AhmuAppRoot(
    viewModel: AhmuAppViewModel,
    externalLaunchAction: LaunchAction? = null,
    externalLaunchSeq: Int = 0
) {
    val preferences by viewModel.preferences.collectAsState()
    val currentSemester by viewModel.currentSemester.collectAsState()
    val selectedWeek by viewModel.selectedWeek.collectAsState()
    val todayCourses by viewModel.todayCourses.collectAsState()
    val grades by viewModel.grades.collectAsState()
    val studyPlanBundle by viewModel.studyPlanBundle.collectAsState()
    val studyPlanTerms by viewModel.studyPlanTerms.collectAsState()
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

    var activeTab by remember {
        mutableStateOf(
            if (externalLaunchAction == LaunchAction.TAB_SCHEDULE) MainTab.SCHEDULE else MainTab.TODAY
        )
    }
    val subStack = remember { mutableStateListOf<SubNavEntry>() }
    var isSubClosing by remember { mutableStateOf(false) }
    // Linear time progress (0..1) so spatial easing and opacity crossfade timing are decoupled
    val morphTime = remember { Animatable(0f) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var activePopup by remember { mutableStateOf<AnchoredPopupState?>(null) }
    var teachingPlatformUrl by remember { mutableStateOf(AuthFlowRules.TEACHING_PLATFORM_URL) }
    var teachingPlatformUrlSeq by remember { mutableStateOf(0) }

    fun openSub(
        route: SubRoute,
        bounds: Rect? = null,
        cornerDp: Float = 22f,
        sourceContent: (@Composable () -> Unit)? = null
    ) {
        if (route == SubRoute.TEACHING_PLATFORM && bounds != null) {
            teachingPlatformUrl = AuthFlowRules.TEACHING_PLATFORM_URL
            teachingPlatformUrlSeq += 1
        }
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

    LaunchedEffect(externalLaunchSeq) {
        if (externalLaunchSeq > 0 && externalLaunchAction != null) {
            activePopup = null
            when (externalLaunchAction) {
                LaunchAction.TAB_SCHEDULE -> {
                    activeTab = MainTab.SCHEDULE
                    if (subStack.isNotEmpty()) {
                        subStack.clear()
                        isSubClosing = false
                        morphTime.snapTo(0f)
                    }
                }
                LaunchAction.OPEN_QR_SCANNER -> {
                    subStack.clear()
                    isSubClosing = false
                    morphTime.snapTo(0f)
                    openSub(SubRoute.QR_SCANNER, null, 20f)
                }
                LaunchAction.OPEN_CALENDAR -> {
                    subStack.clear()
                    isSubClosing = false
                    morphTime.snapTo(0f)
                    openSub(SubRoute.CALENDAR, null, 20f)
                }
            }
        }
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
            // Wait 3 frames so cold-start subpage composition, layout, glyph rasterization and
            // first GPU draw complete BEFORE the animation clock starts.
            withFrameNanos { }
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
    val screenCornerDp = remember(view, density, rootSize) {
        val px = view.rootWindowInsets
            ?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
            ?.radius
            ?.toFloat()
            ?: 0f
        if (px > 0f) {
            with(density) { px.toDp().value }.coerceIn(18f, 48f)
        } else {
            32f
        }
    }

    val wallpaperDecoded by viewModel.wallpaperDecoded.collectAsState()
    val landscapeWallpaperDecoded by viewModel.landscapeWallpaperDecoded.collectAsState()
    val configuration = LocalConfiguration.current
    val windowMetrics = remember(rootSize, configuration.screenWidthDp, configuration.screenHeightDp, density) {
        if (rootSize.width > 0 && rootSize.height > 0) {
            AhmuWindowMetrics(
                widthDp = with(density) { rootSize.width.toDp() },
                heightDp = with(density) { rootSize.height.toDp() },
                widthPx = rootSize.width.toFloat(),
                heightPx = rootSize.height.toFloat()
            )
        } else {
            val wDp = configuration.screenWidthDp.dp
            val hDp = configuration.screenHeightDp.dp
            AhmuWindowMetrics(
                widthDp = wDp,
                heightDp = hDp,
                widthPx = with(density) { wDp.toPx() },
                heightPx = with(density) { hDp.toPx() }
            )
        }
    }
    val orientationRegistry = remember { OrientationTransitionRegistry() }
    orientationRegistry.onOrientationObserved(windowMetrics.isLandscape)

    val activePageKey = when (activeTab) {
        MainTab.TODAY -> "today"
        MainTab.SCHEDULE -> "schedule"
        MainTab.GRADES -> "grades"
        MainTab.MINE -> "mine"
    }
    val bgFitMode = remember(preferences.landscapeBgFit) {
        LandscapeBgFit.fromKey(preferences.landscapeBgFit)
    }
    val activeLandscapeWallpaper = if (
        windowMetrics.isLandscape &&
        bgFitMode == LandscapeBgFit.SEPARATE_IMAGE &&
        landscapeWallpaperDecoded != null
    ) {
        landscapeWallpaperDecoded
    } else {
        wallpaperDecoded
    }
    val hasWallpaperOnPage = preferences.useCustomBg &&
        activeLandscapeWallpaper != null &&
        activePageKey in preferences.bgEnabledPages
    // Default background is a rich sky-blue gradient, so Type 5 main cards use Liquid Glass on both default and custom backgrounds
    val useGlassOnPage = effectiveGlass != GlassLevel.OFF

    val useAmbientBlurForPortrait = hasWallpaperOnPage &&
        activeLandscapeWallpaper != null &&
        windowMetrics.isLandscape &&
        activeLandscapeWallpaper.isPortrait &&
        (bgFitMode == LandscapeBgFit.AMBIENT_BLUR ||
            (bgFitMode == LandscapeBgFit.SEPARATE_IMAGE && landscapeWallpaperDecoded == null))

    val inkProfile = remember(
        hasWallpaperOnPage,
        activeLandscapeWallpaper,
        windowMetrics.widthPx,
        windowMetrics.heightPx,
        windowMetrics.isLandscape,
        useAmbientBlurForPortrait,
        preferences.bgBrightness,
        preferences.bgOpacity,
        isDark
    ) {
        if (!hasWallpaperOnPage || activeLandscapeWallpaper == null) {
            WallpaperInkProfile.defaultForTheme(isDark)
        } else {
            val imgW = activeLandscapeWallpaper.imageBitmap.width
            val imgH = activeLandscapeWallpaper.imageBitmap.height
            fun evalRect(left: Float, top: Float, right: Float, bottom: Float) =
                WallpaperColorSampler.evaluateRegion(
                    sampleGrid = activeLandscapeWallpaper.sampleGrid,
                    sampleWidth = activeLandscapeWallpaper.sampleWidth,
                    sampleHeight = activeLandscapeWallpaper.sampleHeight,
                    imageWidth = imgW,
                    imageHeight = imgH,
                    screenWidthPx = windowMetrics.widthPx,
                    screenHeightPx = windowMetrics.heightPx,
                    useAmbientBlurForPortrait = useAmbientBlurForPortrait,
                    bgBrightness = preferences.bgBrightness,
                    bgOpacity = preferences.bgOpacity,
                    isDarkTheme = isDark,
                    region = WallpaperColorSampler.NormalizedRect(left, top, right, bottom)
                )

            val topLeftMetrics = if (windowMetrics.isLandscape) {
                evalRect(0.02f, 0.02f, 0.44f, 0.14f)
            } else {
                evalRect(0.03f, 0.03f, 0.72f, 0.16f)
            }
            val topRightMetrics = if (windowMetrics.isLandscape) {
                evalRect(0.54f, 0.02f, 0.94f, 0.14f)
            } else {
                topLeftMetrics
            }
            val weekRowMetrics = if (windowMetrics.isLandscape) {
                evalRect(0.08f, 0.11f, 0.94f, 0.19f)
            } else {
                evalRect(0.09f, 0.14f, 0.98f, 0.22f)
            }
            val leftAxisMetrics = if (windowMetrics.isLandscape) {
                evalRect(0.01f, 0.19f, 0.07f, 0.96f)
            } else {
                evalRect(0.01f, 0.22f, 0.10f, 0.88f)
            }
            val statusMetrics = evalRect(0.02f, 0.00f, 0.98f, 0.045f)

            WallpaperInkProfile(
                topLeft = AdaptiveInkStyle.forWallpaper(topLeftMetrics),
                topRight = AdaptiveInkStyle.forWallpaper(topRightMetrics),
                scheduleWeekRow = AdaptiveInkStyle.forWallpaper(weekRowMetrics),
                scheduleLeftAxis = AdaptiveInkStyle.forWallpaper(leftAxisMetrics),
                lightStatusBarIcons = statusMetrics.preferLightInk
            )
        }
    }

    if (!view.isInEditMode) {
        val statusIconLight = if (subStack.isEmpty()) inkProfile.lightStatusBarIcons else isDark
        LaunchedEffect(statusIconLight, isDark) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !statusIconLight
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val bgBackdrop = rememberLayerBackdrop()
    val navBackdrop = rememberLayerBackdrop()
    val popupBackdrop = rememberLayerBackdrop()
    var prewarmGpuShaders by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // After the home screen settles, briefly warm BlurEffect & MorphWindowShape pipelines
        // on a 1dp invisible speck so high-res tablets never stall on the first subpage open.
        delay(800L)
        if (subStack.isEmpty()) {
            prewarmGpuShaders = true
            withFrameNanos { }
            withFrameNanos { }
            prewarmGpuShaders = false
        }
    }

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
            val first = subStack.firstOrNull() ?: return@derivedStateOf null
            if (first.sourceBounds == null) return@derivedStateOf null
            val pNow = computeMorphProgress(morphTime.value.coerceIn(0f, 1f), isSubClosing)
            if (first.sourceContent != null || pNow > 0.06f) first.route else null
        }
    }
    val showNavTabs by remember {
        derivedStateOf {
            !showUnifiedLogin && (
                subStack.isEmpty() ||
                    morphTime.value.coerceIn(0f, 1f) < (if (isSubClosing) 0.58f else 0.42f)
                )
        }
    }
    val showScrim by remember {
        derivedStateOf {
            subStack.isNotEmpty() && morphTime.value > 0.002f
        }
    }
    val showMorphGlassLayer by remember {
        derivedStateOf {
            val first = subStack.firstOrNull()
            if (first?.sourceContent == null || first.sourceBounds == null) return@derivedStateOf false
            val tNow = morphTime.value.coerceIn(0f, 1f)
            if (isSubClosing) (1f - tNow) >= 0.20f else tNow < 0.28f
        }
    }
    val showSourceProxyLayer by remember {
        derivedStateOf {
            val first = subStack.firstOrNull()
            if (first?.sourceContent == null) return@derivedStateOf false
            val tNow = morphTime.value.coerceIn(0f, 1f)
            if (isSubClosing) (1f - tNow) >= 0.24f else tNow < 0.15f
        }
    }
    val showSubpageContentLayer by remember {
        derivedStateOf {
            if (subStack.isEmpty()) return@derivedStateOf false
            if (!isSubClosing) return@derivedStateOf true
            (1f - morphTime.value.coerceIn(0f, 1f)) < 0.24f
        }
    }
    val isHighResTablet = rootSize.width.toLong() * rootSize.height.toLong() > 4_500_000L
    val maxBgBlurDp = when (effectiveGlass) {
        GlassLevel.FULL -> if (isHighResTablet) 8f else 14f
        GlassLevel.MEDIUM -> if (isHighResTablet) 5f else 9f
        GlassLevel.OFF -> 0f
    }

    CompositionLocalProvider(
        LocalAhmuWindowMetrics provides windowMetrics,
        LocalOrientationTransitionRegistry provides orientationRegistry
    ) {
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
            // 1. Primary Layer: full-bleed stationary wallpaper + foreground UI.
            // Keep BlurEffect OFF the parent of the scaling foreground box so scaling `1b` never
            // invalidates a full-screen 3K blur RenderNode on every 144Hz frame!
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                    if (hasWallpaperOnPage && activeLandscapeWallpaper != null) {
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
                        if (useAmbientBlurForPortrait) {
                            // 1. Blurred ambient backdrop filling left/right wings in matching color temperature
                            val ambientBlurPx = with(density) { 28.dp.toPx() }
                            Image(
                                bitmap = activeLandscapeWallpaper.imageBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = preferences.bgOpacity,
                                colorFilter = brightnessFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.14f
                                        scaleY = 1.14f
                                        renderEffect = BlurEffect(
                                            renderEffect = null,
                                            radiusX = ambientBlurPx,
                                            radiusY = ambientBlurPx,
                                            edgeTreatment = TileMode.Clamp
                                        )
                                    }
                            )
                            // 2. Centered complete portrait image with softly feathered left & right edges
                            val imgRatio = (activeLandscapeWallpaper.imageBitmap.width.toFloat() /
                                activeLandscapeWallpaper.imageBitmap.height.coerceAtLeast(1).toFloat())
                                .coerceIn(0.35f, 1.0f)
                            val featherBrush = remember {
                                Brush.horizontalGradient(
                                    0.00f to Color.Transparent,
                                    0.11f to Color.Black.copy(alpha = 0.45f),
                                    0.24f to Color.Black,
                                    0.76f to Color.Black,
                                    0.89f to Color.Black.copy(alpha = 0.45f),
                                    1.00f to Color.Transparent
                                )
                            }
                            Image(
                                bitmap = activeLandscapeWallpaper.imageBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                alpha = preferences.bgOpacity,
                                colorFilter = brightnessFilter,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxHeight()
                                    .aspectRatio(imgRatio)
                                    .graphicsLayer {
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(brush = featherBrush, blendMode = BlendMode.DstIn)
                                    }
                            )
                        } else {
                            Image(
                                bitmap = activeLandscapeWallpaper.imageBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = preferences.bgOpacity,
                                colorFilter = brightnessFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // 1b. Main Tabs Foreground UI: apply receding scale AND BlurEffect on the SAME RenderNode
                // so once blur settles (by 55% progress), scaling reuses the cached blurred RenderNode with
                // ZERO per-frame GPU blur recomputation across the entire deceleration tail!
                val isNativeSlide = firstSub != null && firstSub.sourceBounds == null
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pNow = currentP()
                            if (isNativeSlide) {
                                translationX = -rootSize.width * 0.08f * pNow
                            } else {
                                val fgScale = lerp(1f, 0.93f, pNow)
                                scaleX = fgScale
                                scaleY = fgScale
                            }
                            if (maxBgBlurDp > 0f && pNow > 0.01f) {
                                val blurFactor = (pNow / 0.55f).coerceIn(0f, 1f)
                                val stepPx = if (isHighResTablet) 3f else 2f
                                val rawPx = (maxBgBlurDp * blurFactor).dp.toPx()
                                val blurPx = ((rawPx / stepPx).roundToInt() * stepPx)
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
                            inkProfile = inkProfile,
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
                            inkProfile = inkProfile,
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
                            inkProfile = inkProfile,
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
                            inkProfile = inkProfile,
                            hiddenSourceRoute = hiddenSourceRoute,
                            onNavigateSubWithBounds = { route, bounds, cornerDp, content -> openSub(route, bounds, cornerDp, content) },
                            onOpenLogin = { viewModel.openLogin(LoginMode.PRIMARY_MOBILE) },
                            onLogout = viewModel::logout
                        )
                    }
                }
                }
            }

            // 2. Adaptive Liquid Glass Navigation:
            //    Portrait  -> Bottom horizontal pill (LiquidBottomTabs)
            //    Landscape -> Right-edge pure-text vertical rail (LiquidSideTabs)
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

                if (windowMetrics.isLandscape) {
                    val railHeight = if (windowMetrics.isPhoneLandscape) 236.dp else 272.dp
                    val railFontSize = if (windowMetrics.isPhoneLandscape) 12.sp else 13.sp
                    val railLineHeight = if (windowMetrics.isPhoneLandscape) 14.5.sp else 15.5.sp
                    val railMod = Modifier
                        .align(Alignment.CenterEnd)
                        .displayCutoutPadding()
                        .navigationBarsPadding()
                        .padding(end = windowMetrics.navRailMarginEndDp)
                        .width(windowMetrics.navRailWidthDp)
                        .height(railHeight)
                        .ahmuOrientationGlide("nav_bar")
                        .graphicsLayer {
                            val pNow = currentP()
                            val navScale = lerp(1f, 0.86f, pNow)
                            scaleX = navScale
                            scaleY = navScale
                            transformOrigin = TransformOrigin(0.75f, 0.5f)
                            translationX = (72f * pNow).dp.toPx()
                            alpha = (1f - pNow * 1.45f).coerceIn(0f, 1f)
                        }

                    if (effectiveGlass != GlassLevel.OFF) {
                        LiquidSideTabs(
                            selectedTabIndex = selectedIndex,
                            onTabSelected = { idx -> activeTab = tabItems[idx].first },
                            backdrop = navBackdrop,
                            tabsCount = tabItems.size,
                            isLightTheme = !isDark,
                            modifier = railMod
                        ) {
                            tabItems.forEachIndexed { idx, (tab, label) ->
                                val selected = idx == selectedIndex
                                val verticalLabel = label.toCharArray().joinToString("\n")
                                LiquidSideTab(
                                    onClick = { activeTab = tab },
                                    onLongClick = if (tab == MainTab.TODAY) {
                                        {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.syncAllNow(silent = false)
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = verticalLabel,
                                        fontSize = railFontSize,
                                        lineHeight = railLineHeight,
                                        textAlign = TextAlign.Center,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            if (isDark) Color.White else Color.Black
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = railMod.ahmuLiquidGlass(
                                backdrop = null,
                                glassLevel = GlassLevel.OFF,
                                shape = CircleShape,
                                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                                isDark = isDark
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                tabItems.forEach { (tab, label) ->
                                    val selected = tab == activeTab
                                    val verticalLabel = label.toCharArray().joinToString("\n")
                                    val selectedPillBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.08f)
                                    LiquidSideTab(
                                        modifier = if (selected) Modifier.clip(CircleShape).background(selectedPillBg) else Modifier,
                                        onClick = { activeTab = tab },
                                        onLongClick = if (tab == MainTab.TODAY) {
                                            {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.syncAllNow(silent = false)
                                            }
                                        } else null
                                    ) {
                                        Text(
                                            text = verticalLabel,
                                            fontSize = railFontSize,
                                            lineHeight = railLineHeight,
                                            textAlign = TextAlign.Center,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                if (isDark) Color.White else Color.Black
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val navMod = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(vertical = 14.dp)
                        .width(264.dp)
                        .ahmuOrientationGlide("nav_bar")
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
                                            if (isDark) Color.White else Color.Black
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        val selectedPillBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.08f)
                        Box(
                            modifier = navMod
                                .height(46.dp)
                                .ahmuLiquidGlass(
                                    backdrop = null,
                                    glassLevel = GlassLevel.OFF,
                                    shape = CircleShape,
                                    fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                                    isDark = isDark
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabItems.forEach { (tab, label) ->
                                    val selected = tab == activeTab
                                    LiquidBottomTab(
                                        modifier = if (selected) Modifier.clip(CircleShape).background(selectedPillBg) else Modifier,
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
                                                if (isDark) Color.White else Color.Black
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                            }
                                        )
                                    }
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

                // Type 2: High-radius milky translucent frosted backdrop over the GPU-blurred primary layer
                val subBgColor = if (isDark) Color(0xCC0E1118) else Color(0xCCF6F8FC)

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
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = { viewModel.onEnterEmptyRoomsScreen() },
                                onSelectBuilding = viewModel::selectBuilding,
                                onSelectDate = viewModel::selectRoomDate,
                                onBack = closeTopSub
                            )
                            SubRoute.STUDY_PLAN -> StudyPlanScreen(
                                preferences = preferences,
                                bundle = studyPlanBundle,
                                precomputedTerms = studyPlanTerms,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterStudyPlan,
                                onManualRefresh = viewModel::refreshStudyPlanManually,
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
                                onManualRefresh = viewModel::refreshSchoolCalendarManually,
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
                            SubRoute.TEACHING_PLATFORM -> TeachingPlatformScreen(
                                initialUrl = teachingPlatformUrl,
                                urlSeq = teachingPlatformUrlSeq,
                                preferences = preferences,
                                effectiveGlass = effectiveGlass,
                                onMarkBackHintShown = viewModel::markTeachingBackHintShown,
                                onShowHintToast = viewModel::showToast,
                                onBack = {
                                    activeTab = MainTab.TODAY
                                    if (subStack.size > 1) {
                                        val top = subStack.last()
                                        subStack.clear()
                                        subStack.add(top)
                                    }
                                    if (subStack.isNotEmpty() && !isSubClosing) {
                                        isSubClosing = true
                                    }
                                }
                            )
                            SubRoute.QR_SCANNER -> QrScannerScreen(
                                onQrScanned = { raw ->
                                    val trimmed = raw.trim()
                                    val isWebUrl = trimmed.startsWith("http://", ignoreCase = true) ||
                                        trimmed.startsWith("https://", ignoreCase = true)
                                    if (isWebUrl) {
                                        teachingPlatformUrl = trimmed
                                        teachingPlatformUrlSeq += 1
                                        if (subStack.size > 1 && subStack[subStack.lastIndex - 1].route == SubRoute.TEACHING_PLATFORM) {
                                            subStack.removeAt(subStack.lastIndex)
                                        } else {
                                            val replaceIdx = subStack.lastIndex
                                            if (replaceIdx >= 0) {
                                                subStack[replaceIdx] = SubNavEntry(
                                                    route = SubRoute.TEACHING_PLATFORM,
                                                    sourceBounds = null,
                                                    cornerRadiusDp = 20f
                                                )
                                            } else {
                                                openSub(SubRoute.TEACHING_PLATFORM, null, 20f)
                                            }
                                        }
                                    } else {
                                        runCatching {
                                            val cm = view.context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                                as? android.content.ClipboardManager
                                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("扫码结果", trimmed))
                                        }
                                        viewModel.showToast("已识别并复制：$trimmed")
                                        closeTopSub()
                                    }
                                },
                                onBack = closeTopSub
                            )
                            SubRoute.SPACE_RESERVATION -> SpaceReservationScreen(
                                preferences = preferences,
                                kjyyApi = viewModel.kjyyApi,
                                effectiveGlass = effectiveGlass,
                                onSilentAutoLogin = viewModel::refreshKjyySilently,
                                onSaveKjyyToken = viewModel::saveKjyyToken,
                                onClearKjyySession = viewModel::clearKjyySession,
                                onShowToast = viewModel::showToast,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS -> SettingsHomeScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onNavigateSub = { nested -> openSub(nested, null, 20f) },
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_SCHEDULE -> SettingsScheduleScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onToggleWeekend = viewModel::setShowWeekend,
                                onSetDailyUnits = viewModel::setDailyUnits,
                                onSetCustomBells = viewModel::setCustomBells,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_APPEARANCE -> SettingsAppearanceScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSetGlassLevel = viewModel::setGlassLevel,
                                onSetCardGlassBlur = viewModel::setCardGlassBlur,
                                onSetMenuGlassBlur = viewModel::setMenuGlassBlur,
                                onSetThemeMode = viewModel::setThemeMode,
                                onNavigateBackground = { openSub(SubRoute.SETTINGS_BG, null, 20f) },
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_BG -> SettingsBackgroundScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSetUseCustomBg = viewModel::setUseCustomBg,
                                onSaveBackground = viewModel::setBackgroundSettings,
                                onSaveLandscapeBackground = viewModel::setLandscapeBackgroundSettings,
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
                    val isCircleSource = rootEntry.route == SubRoute.SETTINGS

                    val subBgBaseAlpha = subBgColor.alpha
                    val useMorphGlass = effectiveGlass != GlassLevel.OFF
                    val blurLevel = if (isCircleSource) 0f else com.haoan.ahmujw.ui.components.GlassStyle.cardBlur
                    val blurDp = blurLevel * (if (effectiveGlass == GlassLevel.FULL) 36f else 18f)
                    val refractionH = if (isCircleSource) 16f else if (effectiveGlass == GlassLevel.FULL) 14f else 7f
                    val refractionAmt = if (isCircleSource) 32f else if (effectiveGlass == GlassLevel.FULL) 28f else 12f
                    val glassBaseAlpha = when {
                        isCircleSource -> if (isDark) 0.14f else 0.08f
                        effectiveGlass == GlassLevel.FULL -> if (isDark) 0.48f else 0.56f
                        effectiveGlass == GlassLevel.MEDIUM -> if (isDark) 0.70f else 0.76f
                        else -> 1f
                    }
                    val glassSurfaceAlpha = if (isCircleSource) {
                        glassBaseAlpha
                    } else {
                        lerp(if (isDark) 0.14f else 0.16f, glassBaseAlpha, blurLevel)
                    }
                    val glassSurfaceTint = if (isDark) {
                        Color(0xFF14171D).copy(alpha = glassSurfaceAlpha)
                    } else {
                        Color.White.copy(alpha = glassSurfaceAlpha)
                    }
                    val fallbackCardColor = MaterialTheme.colorScheme.surface

                    // Layer 1: Genuine live Liquid Glass leaf shell (only mounted while compact & visible).
                    // Kept as a sibling leaf so its size layout NEVER re-measures or re-layouts the subpage tree!
                    if (showMorphGlassLayer) {
                        val morphGlassMod = if (useMorphGlass) {
                            Modifier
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
                                .drawBackdrop(
                                    backdrop = bgBackdrop,
                                    shape = {
                                        val pNow = currentP()
                                        val cornerDp = (lerp(startCornerDp, screenCornerDp, pNow) * 2f).roundToInt() / 2f
                                        RoundedCornerShape(cornerDp.dp)
                                    },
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
                                    highlight = if (isCircleSource) ({ Highlight.Ambient }) else null,
                                    shadow = null,
                                    innerShadow = if (isCircleSource) ({ InnerShadow(radius = 3f.dp, alpha = 0.16f) }) else null,
                                    layerBlock = {
                                        val bgProgress = computeSubBgProgress(currentT(), isSubClosing, true)
                                        alpha = ((1f - bgProgress) / (1f - subBgBaseAlpha * bgProgress)).coerceIn(0f, 1f)
                                    },
                                    onDrawSurface = { drawRect(glassSurfaceTint) }
                                )
                        } else {
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val pNow = currentP()
                                    val pPosY = (pNow * pNow * 0.35f + pNow * 0.65f).coerceIn(0f, 1f)
                                    val curL = lerp(startRect.left, 0f, pNow)
                                    val curR = lerp(startRect.right, rootW, pNow)
                                    val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                    val curCy = lerp(startCy, rootH / 2f, pPosY)
                                    val curT = (curCy - curH / 2f).coerceIn(0f, (rootH - curH).coerceAtLeast(0f))
                                    val cornerPx = lerp(startCornerDp, screenCornerDp, pNow).dp.toPx()
                                    if (pNow < 0.998f) {
                                        shape = MorphWindowShape(curL, curT, curR, curT + curH, cornerPx)
                                        clip = true
                                    } else {
                                        clip = false
                                    }
                                    val bgProgress = computeSubBgProgress(currentT(), isSubClosing, true)
                                    alpha = ((1f - bgProgress) / (1f - subBgBaseAlpha * bgProgress)).coerceIn(0f, 1f)
                                }
                                .background(fallbackCardColor)
                        }
                        Box(modifier = morphGlassMod)
                    }

                    // Layer 2-4: Fixed full-screen container — 0 re-measures and 0 re-layouts per frame!
                    // Dynamic rounded cutout window is applied purely on the GPU via MorphWindowShape clip.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pNow = currentP()
                                val pPosY = (pNow * pNow * 0.35f + pNow * 0.65f).coerceIn(0f, 1f)
                                val curL = lerp(startRect.left, 0f, pNow)
                                val curR = lerp(startRect.right, rootW, pNow)
                                val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                val curCy = lerp(startCy, rootH / 2f, pPosY)
                                val curT = (curCy - curH / 2f).coerceIn(0f, (rootH - curH).coerceAtLeast(0f))
                                alpha = if (hasSourceProxy) 1f else (pNow / 0.08f).coerceIn(0f, 1f)
                                if (pNow < 0.998f) {
                                    val cornerPx = lerp(startCornerDp, screenCornerDp, pNow).dp.toPx()
                                    shape = MorphWindowShape(curL, curT, curR, curT + curH, cornerPx)
                                    clip = true
                                } else {
                                    clip = false
                                }
                            }
                            .drawBehind {
                                val bgProgress = computeSubBgProgress(currentT(), isSubClosing, hasSourceProxy)
                                if (bgProgress > 0.001f) {
                                    drawRect(subBgColor.copy(alpha = subBgBaseAlpha * bgProgress))
                                }
                            }
                    ) {
                        // Layer 3: Source card/button content centered in morph window via GPU translation+scale
                        if (showSourceProxyLayer) {
                            Box(
                                modifier = Modifier
                                    .requiredSize(startWDp, startHDp)
                                    .graphicsLayer {
                                        val tNow = currentT()
                                        val pNow = currentP()
                                        val pPosY = (pNow * pNow * 0.35f + pNow * 0.65f).coerceIn(0f, 1f)
                                        val curL = lerp(startRect.left, 0f, pNow)
                                        val curR = lerp(startRect.right, rootW, pNow)
                                        val curW = (curR - curL).coerceAtLeast(1f)
                                        val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                        val curCx = (curL + curR) * 0.5f
                                        val curCy = lerp(startCy, rootH / 2f, pPosY)
                                            .coerceIn(curH * 0.5f, (rootH - curH * 0.5f).coerceAtLeast(curH * 0.5f))
                                        val sourceScale = minOf(curW / startW, curH / startH).coerceIn(1f, 2.2f)
                                        val elapsed = if (isSubClosing) (1f - tNow) else tNow
                                        val sourceAlpha = if (isSubClosing) {
                                            FastOutSlowInEasing.transform(((elapsed - 0.24f) / 0.22f).coerceIn(0f, 1f))
                                        } else {
                                            1f - FastOutSlowInEasing.transform((elapsed / 0.14f).coerceIn(0f, 1f))
                                        }
                                        translationX = curCx - startW * 0.5f
                                        translationY = curCy - startH * 0.5f
                                        scaleX = sourceScale
                                        scaleY = sourceScale
                                        alpha = sourceAlpha
                                    }
                            ) {
                                rootEntry.sourceContent?.invoke()
                            }
                        }

                        // Layer 4: Subpage foreground content, fixed at full root size — 0 re-measure/re-layout!
                        // Unmounted during the final 76% of close once faded out so GPU skips drawing the whole subpage.
                        if (showSubpageContentLayer) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val tNow = currentT()
                                        val pNow = currentP()
                                        val pPosY = (pNow * pNow * 0.35f + pNow * 0.65f).coerceIn(0f, 1f)
                                        val curL = lerp(startRect.left, 0f, pNow)
                                        val curR = lerp(startRect.right, rootW, pNow)
                                        val curW = (curR - curL).coerceAtLeast(1f)
                                        val curH = lerp(startH, rootH, pNow).coerceAtLeast(1f)
                                        val curCy = lerp(startCy, rootH / 2f, pPosY)
                                        val curT = (curCy - curH / 2f).coerceIn(0f, (rootH - curH).coerceAtLeast(0f))
                                        val contentScale = (curW / rootW).coerceIn(0.2f, 1f)
                                        val elapsed = if (isSubClosing) (1f - tNow) else tNow
                                        val subpageAlpha = if (!hasSourceProxy) {
                                            if (isSubClosing) (1f - elapsed / 0.22f).coerceIn(0f, 1f)
                                            else ((elapsed - 0.03f) / 0.20f).coerceIn(0f, 1f)
                                        } else if (isSubClosing) {
                                            1f - FastOutSlowInEasing.transform((elapsed / 0.20f).coerceIn(0f, 1f))
                                        } else {
                                            FastOutSlowInEasing.transform(((elapsed - 0.08f) / 0.22f).coerceIn(0f, 1f))
                                        }
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        translationX = curL
                                        translationY = curT
                                        scaleX = contentScale
                                        scaleY = contentScale
                                        alpha = if (isSubClosing) subpageAlpha else subpageAlpha.coerceAtLeast(0.001f)
                                    }
                            ) {
                                subpageContent()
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

        // 0. Invisible 1dp 2-frame shader prewarm speck (unmounts immediately after 2 frames)
        if (prewarmGpuShaders && maxBgBlurDp > 0f) {
            Box(
                modifier = Modifier
                    .size(1.dp)
                    .graphicsLayer {
                        alpha = 0.01f
                        val blurPx = maxBgBlurDp.dp.toPx()
                        renderEffect = BlurEffect(
                            renderEffect = null,
                            radiusX = blurPx,
                            radiusY = blurPx,
                            edgeTreatment = TileMode.Clamp
                        )
                        shape = MorphWindowShape(0f, 0f, 1f, 1f, 1f)
                        clip = true
                    }
                    .background(Color.White)
            )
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
                probeCampusReachable = viewModel::probeCampusJwglReachable,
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
