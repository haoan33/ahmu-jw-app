package com.haoan.ahmujw.ui.navigation

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.auth.UnifiedLoginWebView
import com.haoan.ahmujw.ui.components.ahmuLiquidGlass
import com.haoan.ahmujw.ui.components.isDarkPalette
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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

@Composable
fun AhmuAppRoot(viewModel: AhmuAppViewModel) {
    val preferences by viewModel.preferences.collectAsState()
    val currentSemester by viewModel.currentSemester.collectAsState()
    val selectedWeek by viewModel.selectedWeek.collectAsState()
    val weekCourses by viewModel.weekCourses.collectAsState()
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
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f)
            )
        } else if (isSubClosing) {
            morphProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f)
            )
            subStack.clear()
            isSubClosing = false
        }
    }

    BackHandler(enabled = subStack.isNotEmpty()) {
        closeTopSub()
    }

    val effectiveGlass = rememberEffectiveGlassLevel(preferences.glassLevel)
    val isDark = isDarkPalette(preferences.themeMode)
    val context = LocalContext.current
    val density = LocalDensity.current

    // Decode wallpaper + measure perceived luminance off the main thread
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
    val effectiveWallpaperLuminance = (wallpaperDecoded?.averageLuminance ?: 1f) * preferences.bgBrightness
    val preferLightHeaderInk = isDark || (hasWallpaperOnPage && effectiveWallpaperLuminance < 0.62f)

    // LayerBackdrops: bgBackdrop wraps canvas + wallpaper INSIDE its child box so background + photo are captured
    val bgBackdrop = rememberLayerBackdrop()
    val navBackdrop = rememberLayerBackdrop()

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600)
            viewModel.clearToast()
        }
    }

    val p = morphProgress.value.coerceIn(0f, 1f)
    val subVisible = subStack.isNotEmpty() || p > 0.005f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDark) Color.Black else Color(0xFF0F172A).copy(alpha = 0.08f))
            .onSizeChanged { rootSize = it }
    ) {
        // 1. Primary Layer (Wallpaper + Main Tabs) — recedes, shrinks & Gaussian-blurs when a subpage opens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.085f * p
                    scaleX = s
                    scaleY = s
                    shape = RoundedCornerShape((28f * p).dp)
                    clip = p > 0.01f
                }
                .let { mod -> if (p > 0.01f) mod.blur((18f * p).dp) else mod }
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

            // Primary Tabs (fast smooth fade without re-animating child controls)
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
                        onNavigateTab = { activeTab = it },
                        onNavigateSubWithBounds = { route, bounds -> openSub(route, bounds, 20f) },
                        onReloginClick = { viewModel.openLogin(LoginChannel.JWWX_MOBILE) }
                    )
                    MainTab.SCHEDULE -> ScheduleScreen(
                        preferences = preferences,
                        currentSemester = currentSemester,
                        selectedWeek = selectedWeek,
                        weekCourses = weekCourses,
                        backdrop = bgBackdrop,
                        effectiveGlass = effectiveGlass,
                        useGlassOnPage = hasWallpaperOnPage,
                        hasWallpaperOnPage = hasWallpaperOnPage,
                        preferLightHeaderInk = preferLightHeaderInk,
                        onSelectWeek = viewModel::selectWeek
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
                        onEnterScreen = viewModel::onEnterGradesScreen
                    )
                    MainTab.MINE -> MineScreen(
                        preferences = preferences,
                        backdrop = bgBackdrop,
                        overlayBackdrop = navBackdrop,
                        effectiveGlass = effectiveGlass,
                        useGlassOnPage = hasWallpaperOnPage,
                        preferLightHeaderInk = preferLightHeaderInk,
                        onNavigateSubWithBounds = { route, bounds, cornerDp -> openSub(route, bounds, cornerDp) },
                        onOpenLogin = viewModel::openLogin,
                        onLogout = viewModel::logout
                    )
                }
            }

            // Dim scrim on receding main layer
            if (p > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.16f * p))
                )
            }
        }

        // 2. Floating Snug Liquid-Glass Bottom Capsule
        if (activeLoginChannel == null && p < 0.85f) {
            FloatingBottomCapsule(
                activeTab = activeTab,
                navBackdrop = navBackdrop,
                effectiveGlass = effectiveGlass,
                isDark = isDark,
                onSelectTab = { activeTab = it },
                onLongPressToday = { viewModel.syncAllNow(silent = false) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
                    .graphicsLayer {
                        alpha = (1f - p * 3f).coerceIn(0f, 1f)
                        translationY = 44f * p
                    }
            )
        }

        // 3. Container-Transform Morphing Subpage Overlay
        if (subVisible && subStack.isNotEmpty() && rootSize.width > 0 && rootSize.height > 0) {
            val rootEntry = subStack.first()
            val activeEntry = subStack.last()
            val startRect = rootEntry.sourceBounds

            val rootW = rootSize.width.toFloat()
            val rootH = rootSize.height.toFloat()
            val rootWDp = with(density) { rootSize.width.toDp() }
            val rootHDp = with(density) { rootSize.height.toDp() }

            val curLeft = if (startRect != null) lerp(startRect.left, 0f, p) else 0f
            val curTop = if (startRect != null) lerp(startRect.top, 0f, p) else lerp(rootH * 0.08f, 0f, p)
            val curWidth = if (startRect != null) lerp(startRect.width, rootW, p) else rootW
            val curHeight = if (startRect != null) lerp(startRect.height, rootH, p) else rootH
            val curCorner = if (startRect != null) lerp(rootEntry.cornerRadiusDp, 0f, p).dp else 0.dp
            val contentAlpha = if (startRect != null) ((p - 0.06f) / 0.36f).coerceIn(0f, 1f) else p

            Box(
                modifier = Modifier
                    .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                    .size(
                        width = with(density) { curWidth.coerceAtLeast(1f).toDp() },
                        height = with(density) { curHeight.coerceAtLeast(1f).toDp() }
                    )
                    .shadow(
                        elevation = (18f * (1f - p * 0.5f)).dp,
                        shape = RoundedCornerShape(curCorner),
                        clip = false
                    )
                    .clip(RoundedCornerShape(curCorner))
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(rootWDp, rootHDp)
                        .graphicsLayer {
                            alpha = contentAlpha
                            val innerScale = lerp(0.95f, 1f, p)
                            scaleX = innerScale
                            scaleY = innerScale
                        }
                ) {
                    AnimatedContent(
                        targetState = activeEntry.route,
                        transitionSpec = {
                            if (subStack.size > 1) {
                                (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(180))) togetherWith
                                    fadeOut(tween(140))
                            } else {
                                fadeIn(tween(140)) togetherWith
                                    (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(160)))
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
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onEnterScreen = { viewModel.onEnterEmptyRoomsScreen() },
                                onSelectBuilding = viewModel::selectBuilding,
                                onSelectDate = viewModel::selectRoomDate,
                                onBack = closeTopSub
                            )
                            SubRoute.STUDY_PLAN -> StudyPlanScreen(
                                preferences = preferences,
                                bundle = studyPlanBundle,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onEnterScreen = viewModel::onEnterStudyPlan,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.EXAMS_CALENDAR -> ExamsAndCalendarScreen(
                                preferences = preferences,
                                examTasks = examTasks,
                                otherExams = otherExams,
                                schoolCalendar = schoolCalendar,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onEnterScreen = viewModel::onEnterExamsAndCalendar,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.COUNTDOWNS -> CountdownsScreen(
                                preferences = preferences,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onSaveCountdowns = viewModel::saveCountdowns,
                                onBack = closeTopSub
                            )
                            SubRoute.ELECTIVE -> ElectiveStatusScreen(
                                preferences = preferences,
                                status = electiveStatus,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onEnterScreen = viewModel::onEnterElective,
                                onOpenLogin = viewModel::openLogin,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS -> SettingsHomeScreen(
                                preferences = preferences,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onToggleWeekend = viewModel::setShowWeekend,
                                onSetGlassLevel = viewModel::setGlassLevel,
                                onSetThemeMode = viewModel::setThemeMode,
                                onNavigateSub = { nested -> openSub(nested, null, 20f) },
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_BELLS -> SettingsBellsScreen(
                                preferences = preferences,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onSetDailyUnits = viewModel::setDailyUnits,
                                onSetCustomBells = viewModel::setCustomBells,
                                onBack = closeTopSub
                            )
                            SubRoute.SETTINGS_BG -> SettingsBackgroundScreen(
                                preferences = preferences,
                                backdrop = null,
                                effectiveGlass = GlassLevel.OFF,
                                onSaveBackground = viewModel::setBackgroundSettings,
                                onBack = closeTopSub
                            )
                        }
                    }
                }
            }
        }

        // 4. Unified Identity Authentication WebView Overlay
        activeLoginChannel?.let { channel ->
            UnifiedLoginWebView(
                channel = channel,
                onJwwxSecretKeyCaptured = viewModel::handleJwwxSecretKey,
                onJwglCookiesCaptured = viewModel::handleJwglCookies,
                onDismiss = viewModel::closeLogin
            )
        }

        // 5. Top Floating Toast Feedback
        toastMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xEE1E293B) else Color(0xEE0F172A))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(text = msg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingBottomCapsule(
    activeTab: MainTab,
    navBackdrop: LayerBackdrop,
    effectiveGlass: GlassLevel,
    isDark: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onLongPressToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val items = listOf(
        MainTab.TODAY to "今日",
        MainTab.SCHEDULE to "课表",
        MainTab.GRADES to "成绩",
        MainTab.MINE to "我的"
    )
    val activePillBg = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White
    val activePillInk = if (isDark) Color.White else Color(0xFF0F172A)
    val inactiveInk = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    Row(
        modifier = modifier
            .ahmuLiquidGlass(
                backdrop = navBackdrop,
                glassLevel = effectiveGlass,
                shape = CircleShape,
                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                isDark = isDark,
                tintAlphaOverride = if (effectiveGlass == GlassLevel.FULL) {
                    if (isDark) 0.28f else 0.22f
                } else null
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, label) ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .then(
                        if (selected) Modifier.shadow(
                            elevation = 4.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.08f)
                        ) else Modifier
                    )
                    .clip(CircleShape)
                    .background(if (selected) activePillBg else Color.Transparent)
                    .combinedClickable(
                        onClick = { onSelectTab(tab) },
                        onLongClick = {
                            if (tab == MainTab.TODAY) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressToday()
                            }
                        }
                    )
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) activePillInk else inactiveInk
                )
            }
        }
    }
}
