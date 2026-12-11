package com.haoan.ahmujw.ui.navigation

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun AhmuAppRoot(viewModel: AhmuAppViewModel) {
    val preferences by viewModel.preferences.collectAsState()
    val semesters by viewModel.semesters.collectAsState()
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
    val subStack = remember { mutableStateListOf<SubRoute>() }
    val currentSub = subStack.lastOrNull()

    BackHandler(enabled = currentSub != null) {
        if (subStack.isNotEmpty()) {
            subStack.removeAt(subStack.lastIndex)
        }
    }

    val effectiveGlass = rememberEffectiveGlassLevel(preferences.glassLevel)
    val isDark = isDarkPalette(preferences.themeMode)
    val context = LocalContext.current

    // Decode wallpaper off the main thread when URI changes
    val wallpaperBitmap by produceState<Bitmap?>(initialValue = null, preferences.customBgUri) {
        val rawUri = preferences.customBgUri
        if (rawUri.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(rawUri)
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = 1920
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxOf(w, h) / maxDim.toFloat()
                        decoder.setTargetSize((w / scale).toInt(), (h / scale).toInt())
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
    }

    val activePageKey = when (activeTab) {
        MainTab.TODAY -> "today"
        MainTab.SCHEDULE -> "schedule"
        MainTab.GRADES -> "grades"
        MainTab.MINE -> "mine"
    }
    val hasWallpaperOnPage = currentSub == null &&
        wallpaperBitmap != null &&
        activePageKey in preferences.bgEnabledPages

    // Separate non-cyclic LayerBackdrops: bgBackdrop captures wallpaper/canvas for cards;
    // navBackdrop captures wallpaper + scrolling content for floating capsule & circular buttons.
    val bgBackdrop = rememberLayerBackdrop()
    val navBackdrop = rememberLayerBackdrop()

    val navigateSub: (SubRoute) -> Unit = { route -> subStack.add(route) }
    val popSub: () -> Unit = {
        if (subStack.isNotEmpty()) subStack.removeAt(subStack.lastIndex)
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Background & Main Tab Layer recorded into navBackdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(navBackdrop)
        ) {
            // Base canvas + wallpaper recorded into bgBackdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .layerBackdrop(bgBackdrop)
            ) {
                if (hasWallpaperOnPage && wallpaperBitmap != null) {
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
                        bitmap = wallpaperBitmap!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = preferences.bgOpacity,
                        colorFilter = brightnessFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Primary Tabs (crossfade tuned for minimal overdraw)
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
                        useGlassOnPage = hasWallpaperOnPage || effectiveGlass == GlassLevel.FULL,
                        hasWallpaperOnPage = hasWallpaperOnPage,
                        onNavigateTab = { activeTab = it },
                        onNavigateSub = navigateSub,
                        onReloginClick = { viewModel.openLogin(LoginChannel.JWWX_MOBILE) }
                    )
                    MainTab.SCHEDULE -> ScheduleScreen(
                        preferences = preferences,
                        currentSemester = currentSemester,
                        selectedWeek = selectedWeek,
                        weekCourses = weekCourses,
                        backdrop = bgBackdrop,
                        effectiveGlass = effectiveGlass,
                        useGlassOnPage = hasWallpaperOnPage || effectiveGlass == GlassLevel.FULL,
                        hasWallpaperOnPage = hasWallpaperOnPage,
                        onSelectWeek = viewModel::selectWeek
                    )
                    MainTab.GRADES -> GradesScreen(
                        preferences = preferences,
                        grades = grades,
                        studyPlanBundle = studyPlanBundle,
                        gradeMetrics = gradeMetrics,
                        backdrop = bgBackdrop,
                        effectiveGlass = effectiveGlass,
                        useGlassOnPage = hasWallpaperOnPage || effectiveGlass == GlassLevel.FULL,
                        hasWallpaperOnPage = hasWallpaperOnPage,
                        onEnterScreen = viewModel::onEnterGradesScreen
                    )
                    MainTab.MINE -> MineScreen(
                        preferences = preferences,
                        backdrop = bgBackdrop,
                        effectiveGlass = effectiveGlass,
                        useGlassOnPage = hasWallpaperOnPage || effectiveGlass == GlassLevel.FULL,
                        hasWallpaperOnPage = hasWallpaperOnPage,
                        onNavigateSub = navigateSub,
                        onOpenLogin = viewModel::openLogin,
                        onLogout = viewModel::logout
                    )
                }
            }
        }

        // 2. Floating Liquid-Glass Bottom Capsule (hidden inside subpages)
        if (currentSub == null && activeLoginChannel == null) {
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
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            )
        }

        // 3. Subpages Layer with spring-interpolated slide + fade transition
        AnimatedContent(
            targetState = currentSub,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                    ) { fullWidth -> fullWidth / 3 } + fadeIn(tween(180))) togetherWith
                        fadeOut(tween(140))
                } else {
                    fadeIn(tween(140)) togetherWith
                        (slideOutHorizontally(
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        ) { fullWidth -> fullWidth / 3 } + fadeOut(tween(160)))
                }
            },
            label = "subroute_transition"
        ) { route ->
            if (route != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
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
                            onBack = popSub
                        )
                        SubRoute.STUDY_PLAN -> StudyPlanScreen(
                            preferences = preferences,
                            bundle = studyPlanBundle,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onEnterScreen = viewModel::onEnterStudyPlan,
                            onOpenLogin = viewModel::openLogin,
                            onBack = popSub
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
                            onBack = popSub
                        )
                        SubRoute.COUNTDOWNS -> CountdownsScreen(
                            preferences = preferences,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onSaveCountdowns = viewModel::saveCountdowns,
                            onBack = popSub
                        )
                        SubRoute.ELECTIVE -> ElectiveStatusScreen(
                            preferences = preferences,
                            status = electiveStatus,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onEnterScreen = viewModel::onEnterElective,
                            onOpenLogin = viewModel::openLogin,
                            onBack = popSub
                        )
                        SubRoute.SETTINGS -> SettingsHomeScreen(
                            preferences = preferences,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onToggleWeekend = viewModel::setShowWeekend,
                            onSetGlassLevel = viewModel::setGlassLevel,
                            onSetThemeMode = viewModel::setThemeMode,
                            onNavigateSub = navigateSub,
                            onBack = popSub
                        )
                        SubRoute.SETTINGS_BELLS -> SettingsBellsScreen(
                            preferences = preferences,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onSetDailyUnits = viewModel::setDailyUnits,
                            onSetCustomBells = viewModel::setCustomBells,
                            onBack = popSub
                        )
                        SubRoute.SETTINGS_BG -> SettingsBackgroundScreen(
                            preferences = preferences,
                            backdrop = bgBackdrop,
                            effectiveGlass = effectiveGlass,
                            onSaveBackground = viewModel::setBackgroundSettings,
                            onBack = popSub
                        )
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
    navBackdrop: com.kyant.backdrop.backdrops.LayerBackdrop,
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .ahmuLiquidGlass(
                backdrop = navBackdrop,
                glassLevel = effectiveGlass,
                shape = CircleShape,
                fallbackSurfaceColor = MaterialTheme.colorScheme.surface,
                isDark = isDark
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, label) ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) AhmuColors.AccentBlue else Color.Transparent)
                    .combinedClickable(
                        onClick = { onSelectTab(tab) },
                        onLongClick = {
                            if (tab == MainTab.TODAY) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressToday()
                            }
                        }
                    )
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
