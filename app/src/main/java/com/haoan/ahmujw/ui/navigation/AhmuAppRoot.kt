package com.haoan.ahmujw.ui.navigation

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.auth.UnifiedLoginWebView
import com.haoan.ahmujw.ui.components.ahmuLiquidGlass
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTab
import com.haoan.ahmujw.ui.components.kyant.LiquidBottomTabs
import com.haoan.ahmujw.ui.components.rememberEffectiveGlassLevel
import com.haoan.ahmujw.ui.screens.CountdownsScreen
import com.haoan.ahmujw.ui.screens.ElectiveStatusScreen
import com.haoan.ahmujw.ui.screens.EmptyRoomsScreen
import com.haoan.ahmujw.ui.screens.ExamsAndCalendarScreen
import com.haoan.ahmujw.ui.screens.GradesScreen
import com.haoan.ahmujw.ui.screens.MineScreen
import com.haoan.ahmujw.ui.screens.ScheduleScreen
import com.haoan.ahmujw.ui.screens.SettingsBackgroundScreen
import com.haoan.ahmujw.ui.screens.SettingsBellsScreen
import com.haoan.ahmujw.ui.screens.SettingsHomeScreen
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
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

private data class WallpaperDecoded(
    val bitmap: Bitmap,
    val averageLuminance: Float
)

private data class SubNavEntry(
    val route: SubRoute,
    val sourceBounds: Rect?,
    val cornerRadiusDp: Float = 22f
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
}

// Smooth iOS / OriginOS cubic-bezier opening & closing curves
private val ContainerOpenEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private val ContainerCloseEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun AhmuAppRoot(viewModel: AhmuAppViewModel) {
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
    val campuses by viewModel.campuses.collectAsState()
    val selectedBuildingId by viewModel.selectedBuildingId.collectAsState()
    val selectedRoomDate by viewModel.selectedRoomDate.collectAsState()
    val emptyRooms by viewModel.emptyRooms.collectAsState()
    val electiveStatus by viewModel.electiveStatus.collectAsState()
    val isStaleOver24h by viewModel.isStaleOver24h.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val activeLoginChannel by viewModel.activeLoginChannel.collectAsState()

    var activeTab by remember { mutableStateOf(MainTab.TODAY) }
    val subStack = remember { mutableStateListOf<SubNavEntry>() }
    var isSubClosing by remember { mutableStateOf(false) }
    val morphProgress = remember { Animatable(0f) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var activePopup by remember { mutableStateOf<AnchoredPopupState?>(null) }

    val openSub: (SubRoute, Rect?, Float) -> Unit = { route, bounds, cornerDp ->
        isSubClosing = false
        subStack.add(SubNavEntry(route = route, sourceBounds = bounds, cornerRadiusDp = cornerDp))
    }

    val closeTopSub: () -> Unit = {
        if (subStack.size > 1) {
            subStack.removeAt(subStack.lastIndex)
        } else if (subStack.size == 1 && !isSubClosing) {
            isSubClosing = true
        }
    }

    LaunchedEffect(subStack.isNotEmpty(), isSubClosing) {
        if (subStack.isNotEmpty() && !isSubClosing) {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = ContainerOpenEasing)
            )
        } else if (isSubClosing) {
            morphProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 400, easing = ContainerCloseEasing)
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
    SideEffect { com.haoan.ahmujw.ui.components.GlassStyle.clear = preferences.glassClear }
    val isDark = isDarkPalette(preferences.themeMode)
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    val wallpaperDecoded by produceState<WallpaperDecoded?>(initialValue = null, preferences.customBgUri) {
        val rawUri = preferences.customBgUri
        if (rawUri.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(rawUri)
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = 1920
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxOf(w, h) / maxDim.toFloat()
                        decoder.setTargetSize((w / scale).toInt(), (h / scale).toInt())
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val thumb = Bitmap.createScaledBitmap(bmp, 32, 32, true)
                var lumSum = 0.0
                val pixels = IntArray(32 * 32)
                thumb.getPixels(pixels, 0, 32, 0, 0, 32, 32)
                thumb.recycle()
                for (px in pixels) {
                    val r = ((px shr 16) and 0xFF) / 255.0
                    val g = ((px shr 8) and 0xFF) / 255.0
                    val b = (px and 0xFF) / 255.0
                    lumSum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                }
                WallpaperDecoded(bmp, (lumSum / pixels.size).toFloat())
            }.getOrNull()
        }
    }

    val activePageKey = when (activeTab) {
        MainTab.TODAY -> "today"
        MainTab.SCHEDULE -> "schedule"
        MainTab.GRADES -> "grades"
        MainTab.MINE -> "mine"
    }
    val hasWallpaperOnPage = wallpaperDecoded != null && activePageKey in preferences.bgEnabledPages

    val baseLum = if (isDark) 0.05f else 0.96f
    val wallLum = (wallpaperDecoded?.averageLuminance ?: 1f) * preferences.bgBrightness
    val perceivedBgLum = lerp(baseLum, wallLum, preferences.bgOpacity)
    val preferLightHeaderInk = isDark || (hasWallpaperOnPage && perceivedBgLum < 0.64f)

    if (!view.isInEditMode) {
        val statusIconLight = subStack.isEmpty() && preferLightHeaderInk
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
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

    val p = morphProgress.value.coerceIn(0f, 1f)
    val subVisible = subStack.isNotEmpty() || p > 0.005f
    val hiddenSourceRoute = if (p > 0.01f && subStack.firstOrNull()?.sourceBounds != null) {
        subStack.firstOrNull()?.route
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
            // 1. Primary Layer (Wallpaper + Main Tabs) — 120Hz smooth scale-down during container expand
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = lerp(1f, 0.92f, p)
                        scaleX = s
                        scaleY = s
                        shape = RoundedCornerShape((28f * p).dp)
                        clip = p > 0.005f
                    }
                    .layerBackdrop(navBackdrop)
            ) {
                // Canvas + Wallpaper recorded inside bgBackdrop
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(bgBackdrop)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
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
                            bitmap = wallpaperDecoded!!.bitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = preferences.bgOpacity,
                            colorFilter = brightnessFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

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
                            isStaleOver24h = isStaleOver24h,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = hasWallpaperOnPage,
                            hasWallpaperOnPage = hasWallpaperOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            hiddenSourceRoute = hiddenSourceRoute,
                            onNavigateTab = { activeTab = it },
                            onNavigateSubWithBounds = { route, bounds -> openSub(route, bounds, 20f) },
                            onReloginClick = { viewModel.openLogin(LoginChannel.JWWX_MOBILE) }
                        )
                        MainTab.SCHEDULE -> ScheduleScreen(
                            preferences = preferences,
                            currentSemester = currentSemester,
                            selectedWeek = selectedWeek,
                            observeWeekCourses = viewModel::observeWeekCourses,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            useGlassOnPage = hasWallpaperOnPage,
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
                            useGlassOnPage = hasWallpaperOnPage,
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
                            useGlassOnPage = hasWallpaperOnPage,
                            preferLightHeaderInk = preferLightHeaderInk,
                            hiddenSourceRoute = hiddenSourceRoute,
                            onNavigateSubWithBounds = { route, bounds, cornerDp -> openSub(route, bounds, cornerDp) },
                            onOpenLogin = viewModel::openLogin,
                            onLogout = viewModel::logout
                        )
                    }
                }
            }

            // 2. 1:1 Kyant0 LiquidBottomTabs (Tap + Drag synced cleanly)
            if (activeLoginChannel == null && p < 0.85f) {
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
                        alpha = (1f - p * 3f).coerceIn(0f, 1f)
                        translationY = 44f * p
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

            // 3. Constant-radius 120Hz Gaussian Blur Backdrop behind opening subpage (never stalls!)
            if (p > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = p }
                        .drawBackdrop(
                            backdrop = navBackdrop,
                            shape = { RectangleShape },
                            effects = { blur(26f.dp.toPx()) },
                            highlight = null,
                            shadow = null,
                            onDrawSurface = {
                                drawRect(Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f))
                            }
                        )
                )
            }

            // 4. Container-Transform Subpage (expands/shrinks directly from source card bounds with frosted blur!)
            if (subVisible && subStack.isNotEmpty() && rootSize.width > 0 && rootSize.height > 0) {
                val rootEntry = subStack.first()
                val activeEntry = subStack.last()
                val startRect = rootEntry.sourceBounds
                val rootW = rootSize.width.toFloat()
                val rootH = rootSize.height.toFloat()

                val startCenterX = startRect?.let { (it.left + it.right) / 2f } ?: (rootW / 2f)
                val startCenterY = startRect?.let { (it.top + it.bottom) / 2f } ?: (rootH / 2f)
                val originX = (startCenterX / rootW).coerceIn(0f, 1f)
                val originY = (startCenterY / rootH).coerceIn(0f, 1f)

                val minScaleX = startRect?.let { (it.width / rootW).coerceIn(0.18f, 1f) } ?: 0.92f
                val minScaleY = startRect?.let { (it.height / rootH).coerceIn(0.12f, 1f) } ?: 0.92f
                val contentAlpha = if (startRect != null) (p / 0.28f).coerceIn(0f, 1f) else p

                val clipModifier = if (startRect != null && p < 0.998f) {
                    Modifier.drawWithContent {
                        val l = lerp(startRect.left, 0f, p)
                        val t = lerp(startRect.top, 0f, p)
                        val r = lerp(startRect.right, rootW, p)
                        val b = lerp(startRect.bottom, rootH, p)
                        val cornerPx = with(density) { lerp(rootEntry.cornerRadiusDp, 0f, p).dp.toPx() }
                        val path = Path().apply {
                            addRoundRect(RoundRect(l, t, r, b, CornerRadius(cornerPx, cornerPx)))
                        }
                        clipPath(path) {
                            this@drawWithContent.drawContent()
                        }
                    }
                } else {
                    Modifier
                }

                // Translucent frosted glass background inside subpage so Gaussian blur shows behind!
                val subpageBgMod = if (effectiveGlass != GlassLevel.OFF) {
                    val subTint = MaterialTheme.colorScheme.background.copy(
                        alpha = if (wallpaperDecoded != null) 0.76f else 0.88f
                    )
                    Modifier.drawBackdrop(
                        backdrop = navBackdrop,
                        shape = { RectangleShape },
                        effects = {
                            colorControls(brightness = if (isDark) -0.02f else 0.08f, saturation = 1.35f)
                            blur(28f.dp.toPx())
                        },
                        highlight = null,
                        shadow = null,
                        onDrawSurface = { drawRect(subTint) }
                    )
                } else {
                    Modifier.background(MaterialTheme.colorScheme.background)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(clipModifier)
                        .graphicsLayer {
                            alpha = contentAlpha
                            if (startRect != null) {
                                scaleX = lerp(minScaleX * 0.98f + 0.50f * (1f - minScaleX), 1f, p)
                                scaleY = lerp(minScaleY * 0.98f + 0.50f * (1f - minScaleY), 1f, p)
                                transformOrigin = TransformOrigin(originX, originY)
                            } else {
                                translationY = (1f - p) * rootH * 0.05f
                            }
                        }
                        .then(subpageBgMod)
                ) {
                    AnimatedContent(
                        targetState = activeEntry.route,
                        transitionSpec = {
                            if (subStack.size > 1) {
                                (slideInHorizontally(tween(280, easing = ContainerOpenEasing)) { it / 4 } + fadeIn(tween(200))) togetherWith
                                    fadeOut(tween(140))
                            } else {
                                fadeIn(tween(160)) togetherWith
                                    (slideOutHorizontally(tween(240, easing = ContainerCloseEasing)) { it / 4 } + fadeOut(tween(160)))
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
                                onOpenCampusPopup = { bounds, selId, opts, onPick ->
                                    activePopup = AnchoredPopupState.ListMenu(bounds, alignEnd = true, selId, opts, onPick)
                                },
                                onBack = closeTopSub
                            )
                            SubRoute.STUDY_PLAN -> StudyPlanScreen(
                                preferences = preferences,
                                bundle = studyPlanBundle,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterStudyPlan,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.EXAMS_CALENDAR -> ExamsAndCalendarScreen(
                                preferences = preferences,
                                examTasks = examTasks,
                                otherExams = otherExams,
                                schoolCalendar = schoolCalendar,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterExamsAndCalendar,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.COUNTDOWNS -> CountdownsScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onSaveCountdowns = viewModel::saveCountdowns,
                                onBack = closeTopSub
                            )
                            SubRoute.ELECTIVE -> ElectiveStatusScreen(
                                preferences = preferences,
                                status = electiveStatus,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onEnterScreen = viewModel::onEnterElective,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS -> SettingsHomeScreen(
                                preferences = preferences,
                                backdrop = bgBackdrop,
                                effectiveGlass = effectiveGlass,
                                onToggleWeekend = viewModel::setShowWeekend,
                                onSetGlassLevel = viewModel::setGlassLevel,
                                onSetGlassClear = viewModel::setGlassClear,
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
                                onSaveBackground = viewModel::setBackgroundSettings,
                                onBack = closeTopSub
                            )
                        }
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
        activeLoginChannel?.let { channel ->
            UnifiedLoginWebView(
                channel = channel,
                onJwwxSecretKeyCaptured = viewModel::handleJwwxSecretKey,
                onJwglCookiesCaptured = viewModel::handleJwglCookies,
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
        anim.animateTo(1f, tween(durationMillis = 280, easing = ContainerOpenEasing))
    }

    val anchor = when (popup) {
        is AnchoredPopupState.ListMenu -> popup.anchorBounds
        is AnchoredPopupState.WeekGrid -> popup.anchorBounds
    }
    val alignEnd = popup is AnchoredPopupState.ListMenu && popup.alignEnd
    val popupWidthDp = if (popup is AnchoredPopupState.WeekGrid) 288.dp else 236.dp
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

    val p = anim.value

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
                shape = { RoundedCornerShape(24.dp) },
                effects = {
                    colorControls(brightness = if (isDark) -0.02f else 0.14f, saturation = 1.5f)
                    blur(22f.dp.toPx())
                    lens(16f.dp.toPx(), 32f.dp.toPx(), depthEffect = true)
                },
                highlight = null,
                shadow = {
                    Shadow(
                        radius = 22.dp,
                        offset = DpOffset(0.dp, 8.dp),
                        color = Color.Black.copy(alpha = if (isDark) 0.42f else 0.16f)
                    )
                },
                onDrawSurface = {
                    drawRect(if (isDark) Color(0xFF161922).copy(0.68f) else Color.White.copy(0.76f))
                }
            )
        } else {
            Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                .width(popupWidthDp)
                .graphicsLayer {
                    val s = lerp(0.84f, 1f, p)
                    scaleX = s
                    scaleY = s
                    alpha = p
                    transformOrigin = TransformOrigin(if (alignEnd) 0.92f else 0.12f, 0f)
                }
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
                    popup.options.forEach { (key, label) ->
                        val selected = key == popup.selectedKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    popup.onSelect(key)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Text(
                                    text = "✓",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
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
            }
        }
    }
}
