package com.haoan.ahmujw.ui.screens

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.domain.model.WidgetBgStyle
import com.haoan.ahmujw.domain.model.WidgetColorScheme
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.OemWidgetBrand
import com.haoan.ahmujw.domain.schedule.WidgetAgendaItem
import com.haoan.ahmujw.domain.schedule.WidgetAgendaKind
import com.haoan.ahmujw.domain.schedule.WidgetScheduleResolver
import com.haoan.ahmujw.ui.widget.WidgetDataLoader
import kotlin.math.roundToInt
import com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.LandscapeBgFit
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.SheetHighlightPill
import com.haoan.ahmujw.ui.components.SheetPrimaryActionButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidSlider
import com.haoan.ahmujw.ui.components.kyant.LiquidToggle
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.notification.LiveNotificationDiagnostic
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
fun SettingsHomeScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onNavigateSub: (SubRoute) -> Unit,
    onBack: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current
    val scheduleSummary = "${if (preferences.showWeekend) "含周末" else "仅工作日"} · ${preferences.dailyUnits}节"
    val themeSummary = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> "跟随系统"
        ThemeMode.LIGHT -> "浅色"
        ThemeMode.DARK -> "深色"
    }
    val glassSummary = when (preferences.glassLevel) {
        GlassLevel.FULL -> "玻璃全开"
        GlassLevel.MEDIUM -> "玻璃适中"
        GlassLevel.OFF -> "玻璃关闭"
    }

    SubpageScaffold(
        title = "设置",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (metrics.isLandscape) Modifier.widthIn(max = 680.dp) else Modifier),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                    ) {
                        SettingGroupRow(
                            title = "课表",
                            valueText = scheduleSummary,
                            onClick = { onNavigateSub(SubRoute.SETTINGS_SCHEDULE) }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingGroupRow(
                            title = "外观",
                            valueText = "$themeSummary · $glassSummary",
                            onClick = { onNavigateSub(SubRoute.SETTINGS_APPEARANCE) }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingGroupRow(
                            title = "通知与小组件",
                            valueText = "提醒 · 小组件",
                            onClick = { onNavigateSub(SubRoute.SETTINGS_NOTIF_WIDGET) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsAppearanceScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSetGlassLevel: (GlassLevel) -> Unit,
    onSetCardGlassBlur: (Float) -> Unit,
    onSetMenuGlassBlur: (Float) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onNavigateBackground: () -> Unit,
    onBack: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current

    SubpageScaffold(
        title = "外观",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (metrics.isLandscape) Modifier.widthIn(max = 680.dp) else Modifier),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SettingNavRow(
                        title = "背景设置",
                        valueText = if (preferences.useCustomBg && preferences.customBgUri.isNotBlank()) "自定义图片" else "默认晴空",
                        isDark = isDark,
                        onClick = onNavigateBackground
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "深色模式",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeMode.SYSTEM to "跟随系统",
                                    ThemeMode.LIGHT to "浅色",
                                    ThemeMode.DARK to "深色"
                                ).forEach { (mode, label) ->
                                    FilterPillChip(
                                        label = label,
                                        selected = preferences.themeMode == mode,
                                        onClick = { onSetThemeMode(mode) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "液态玻璃",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    GlassLevel.FULL to "全开",
                                    GlassLevel.MEDIUM to "适中",
                                    GlassLevel.OFF to "关闭"
                                ).forEach { (level, label) ->
                                    FilterPillChip(
                                        label = label,
                                        selected = preferences.glassLevel == level,
                                        onClick = { onSetGlassLevel(level) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val blurBackdrop = rememberLayerBackdrop()
                    val isLightTheme = !isDark
                    val cardShape = RoundedCornerShape(18.dp)
                    val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softBoxShadow(cardShape, if (isDark) 18.dp else 14.dp, offsetY = if (isDark) 5.dp else 3.dp, color = shadowCol)
                            .clip(cardShape)
                            .border(1.dp, borderCol, cardShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .layerBackdrop(blurBackdrop)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "主内容卡片模糊",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (preferences.cardGlassBlur < 0.03f) "全透" else "${(preferences.cardGlassBlur * 100).toInt()}%",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LiquidSlider(
                                value = { preferences.cardGlassBlur },
                                onValueChange = onSetCardGlassBlur,
                                valueRange = 0f..1f,
                                visibilityThreshold = 0.005f,
                                backdrop = blurBackdrop,
                                isLightTheme = isLightTheme
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "菜单与筛选模糊",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (preferences.menuGlassBlur < 0.03f) "全透" else "${(preferences.menuGlassBlur * 100).toInt()}%",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LiquidSlider(
                                value = { preferences.menuGlassBlur },
                                onValueChange = onSetMenuGlassBlur,
                                valueRange = 0f..1f,
                                visibilityThreshold = 0.005f,
                                backdrop = blurBackdrop,
                                isLightTheme = isLightTheme
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class PermissionGuideType {
    LIVE_CLASS,
    BACKGROUND_WAKE,
    EXAM_REMINDER
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsNotifWidgetScreen(
    preferences: AppPreferences,
    todayCourses: List<CourseScheduleItem>,
    semesterCourses: List<CourseScheduleItem>,
    examTasks: List<ExamTaskItem>,
    effectiveGlass: GlassLevel,
    onInspectDiagnostic: () -> LiveNotificationDiagnostic,
    onSetLiveClassEnabled: (Boolean) -> Unit,
    onSetPreClassMinutes: (Int) -> Unit,
    onSetBackgroundWakeEnabled: (Boolean) -> Unit,
    onSetExamReminderEnabled: (Boolean) -> Unit,
    onSaveWidgetStyle: (WidgetStyleConfig) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenLiveNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatteryKeepAliveSettings: () -> Unit,
    onBack: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val style = preferences.widgetStyle
    var diag by remember { mutableStateOf(onInspectDiagnostic()) }
    var guideSheetType by remember { mutableStateOf<PermissionGuideType?>(null) }

    var previewSize by remember { mutableStateOf(WidgetPreviewSize.SIZE_4X2) }
    var previewDayMode by remember { mutableStateOf(WidgetPreviewDayMode.TODAY) }
    var stageBg by remember { mutableStateOf(WidgetPreviewStageBg.WALLPAPER) }

    val detectedBrand = remember { OemWidgetBrand.detectCurrentDevice() }
    var selectedGuideBrand by remember { mutableStateOf(detectedBrand) }
    var showAllBrands by remember { mutableStateOf(false) }

    var cornerSliderPos by remember { mutableStateOf(style.cornerRadiusDp.toFloat()) }
    LaunchedEffect(style.cornerRadiusDp) {
        if (kotlin.math.abs(cornerSliderPos - style.cornerRadiusDp.toFloat()) >= 1f) {
            cornerSliderPos = style.cornerRadiusDp.toFloat()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                diag = onInspectDiagnostic()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val today = remember { LocalDate.now() }
    val tomorrow = remember(today) { today.plusDays(1) }
    val todayStr = today.toString()
    val tomorrowStr = tomorrow.toString()

    val tomorrowCourses = remember(semesterCourses, tomorrowStr) {
        semesterCourses.filter { it.date.take(10) == tomorrowStr }
    }
    val todayExams = remember(examTasks, todayStr) {
        examTasks.filter { it.date.take(10) == todayStr }
    }
    val tomorrowExams = remember(examTasks, tomorrowStr) {
        examTasks.filter { it.date.take(10) == tomorrowStr }
    }
    val todaySchedules = remember(preferences.customSchedules, todayStr) {
        preferences.customSchedules.filter { it.date.take(10) == todayStr }
    }
    val tomorrowSchedules = remember(preferences.customSchedules, tomorrowStr) {
        preferences.customSchedules.filter { it.date.take(10) == tomorrowStr }
    }

    val previewAgenda = remember(
        previewDayMode, todayCourses, tomorrowCourses, todayExams, tomorrowExams, todaySchedules, tomorrowSchedules, style.tomorrowSwitchHour
    ) {
        when (previewDayMode) {
            WidgetPreviewDayMode.TODAY -> WidgetScheduleResolver.resolve(
                todayCourses = todayCourses,
                tomorrowCourses = tomorrowCourses,
                currentWeek = 1,
                tomorrowWeek = 1,
                now = LocalDateTime.now(),
                tomorrowSwitchHour = style.tomorrowSwitchHour,
                todayExams = todayExams,
                tomorrowExams = tomorrowExams,
                todaySchedules = todaySchedules,
                tomorrowSchedules = tomorrowSchedules
            )
            WidgetPreviewDayMode.TOMORROW -> WidgetScheduleResolver.resolve(
                todayCourses = emptyList(),
                tomorrowCourses = tomorrowCourses.ifEmpty {
                    listOf(
                        CourseScheduleItem(
                            lessonId = 0L,
                            lessonNo = "01",
                            courseCode = "DEMO",
                            courseName = "医学英语视听说",
                            date = tomorrowStr,
                            startUnit = 1,
                            endUnit = 2,
                            startTime = "08:00",
                            endTime = "09:40",
                            roomName = "E201",
                            buildingName = "知源楼东",
                            fullAddress = "知源楼东 E201",
                            teacherNames = listOf("李老师"),
                            weeksText = "1-16",
                            weekState = "normal"
                        )
                    )
                },
                currentWeek = 1,
                tomorrowWeek = 1,
                now = LocalDateTime.now(),
                tomorrowSwitchHour = 0,
                todayExams = emptyList(),
                tomorrowExams = tomorrowExams,
                todaySchedules = emptyList(),
                tomorrowSchedules = tomorrowSchedules.ifEmpty {
                    listOf(
                        CustomScheduleItem(
                            id = -1L,
                            title = "自定义日程示例",
                            date = tomorrowStr,
                            allDay = false,
                            time = "19:00",
                            place = "图书馆 3 楼",
                            tag = "日程"
                        )
                    )
                }
            )
            WidgetPreviewDayMode.EMPTY -> WidgetScheduleResolver.resolve(
                todayCourses = emptyList(),
                tomorrowCourses = emptyList(),
                currentWeek = 1,
                tomorrowWeek = 1,
                now = LocalDateTime.now(),
                tomorrowSwitchHour = 0
            )
        }
    }

    val upcomingExamNotices = remember(examTasks, preferences.countdowns, today) {
        WidgetScheduleResolver.resolveUpcomingExamNotices(
            exams = examTasks,
            countdowns = preferences.countdowns,
            today = today,
            nowTime = LocalDateTime.now().toLocalTime()
        )
    }

    SubpageScaffold(
        title = "通知与小组件",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 通知提醒设置
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "通知提醒",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "上课与日程实况提醒",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val permWarn = when {
                                !diag.hasNotificationPermission -> "需开启通知权限"
                                diag.canPostPromoted == false -> "可进一步开启实况胶囊"
                                else -> null
                            }
                            if (permWarn != null) {
                                Text(
                                    text = permWarn,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidToggle(
                            selected = { preferences.liveClassReminderEnabled },
                            onSelect = { checked ->
                                onSetLiveClassEnabled(checked)
                                diag = onInspectDiagnostic()
                                if (checked && (!diag.hasNotificationPermission || diag.canPostPromoted == false)) {
                                    guideSheetType = PermissionGuideType.LIVE_CLASS
                                }
                            },
                            isLightTheme = !isDark
                        )
                    }

                    if (preferences.liveClassReminderEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "提前",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(30, 45, 60, 90).forEach { mins ->
                                FilterPillChip(
                                    label = "${mins}分",
                                    selected = preferences.preClassReminderMinutes == mins,
                                    onClick = { onSetPreClassMinutes(mins) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "离后台准点唤醒",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!diag.canScheduleExactAlarms || !diag.isIgnoringBatteryOptimizations) {
                                Text(
                                    text = "建议放行后台省电与自启动",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidToggle(
                            selected = { preferences.backgroundReminderWakeEnabled },
                            onSelect = { checked ->
                                onSetBackgroundWakeEnabled(checked)
                                diag = onInspectDiagnostic()
                                if (checked && (!diag.canScheduleExactAlarms || !diag.isIgnoringBatteryOptimizations)) {
                                    guideSheetType = PermissionGuideType.BACKGROUND_WAKE
                                }
                            },
                            isLightTheme = !isDark
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "近期考试提醒",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidToggle(
                            selected = { preferences.examReminderEnabled },
                            onSelect = { checked ->
                                onSetExamReminderEnabled(checked)
                                diag = onInspectDiagnostic()
                                if (checked && !diag.hasNotificationPermission) {
                                    guideSheetType = PermissionGuideType.EXAM_REMINDER
                                }
                            },
                            isLightTheme = !isDark
                        )
                    }
                }
            }

            // 2. 桌面小组件实时预览（紧凑内嵌在二级页里，单行平衡工具栏）
            item {
                val stageBrush = when (stageBg) {
                    WidgetPreviewStageBg.WALLPAPER -> Brush.linearGradient(
                        listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFFEC4899))
                    )
                    WidgetPreviewStageBg.LIGHT -> Brush.linearGradient(
                        listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    )
                    WidgetPreviewStageBg.DARK -> Brush.linearGradient(
                        listOf(Color(0xFF1E293B), Color(0xFF09090B))
                    )
                }
                val barChipBg = if (stageBg == WidgetPreviewStageBg.LIGHT) {
                    Color(0xFF0F172A).copy(alpha = 0.08f)
                } else {
                    Color.Black.copy(alpha = 0.24f)
                }
                val barActiveBg = if (stageBg == WidgetPreviewStageBg.LIGHT) {
                    Color.White
                } else {
                    Color.White.copy(alpha = 0.92f)
                }
                val barIdleText = if (stageBg == WidgetPreviewStageBg.LIGHT) {
                    Color(0xFF334155)
                } else {
                    Color.White.copy(alpha = 0.90f)
                }
                val barActiveText = Color(0xFF0F172A)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 20.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "桌面小组件预览与样式",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "重置默认",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onSaveWidgetStyle(WidgetStyleConfig(tomorrowSwitchHour = style.tomorrowSwitchHour))
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(stageBrush)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 单行左对齐尺寸切换 + 右对齐状态/背景快捷切换，告别左上角三排杂乱与右侧留白
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(barChipBg)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                WidgetPreviewSize.entries.forEach { sz ->
                                    val selected = previewSize == sz
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) barActiveBg else Color.Transparent)
                                            .clickable { previewSize = sz }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = sz.shortLabel,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) barActiveText else barIdleText
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(barChipBg)
                                        .clickable {
                                            previewDayMode = when (previewDayMode) {
                                                WidgetPreviewDayMode.TODAY -> WidgetPreviewDayMode.TOMORROW
                                                WidgetPreviewDayMode.TOMORROW -> WidgetPreviewDayMode.EMPTY
                                                WidgetPreviewDayMode.EMPTY -> WidgetPreviewDayMode.TODAY
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "状态：${previewDayMode.shortLabel}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = barIdleText
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(barChipBg)
                                        .clickable {
                                            stageBg = when (stageBg) {
                                                WidgetPreviewStageBg.WALLPAPER -> WidgetPreviewStageBg.LIGHT
                                                WidgetPreviewStageBg.LIGHT -> WidgetPreviewStageBg.DARK
                                                WidgetPreviewStageBg.DARK -> WidgetPreviewStageBg.WALLPAPER
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = stageBg.shortLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = barIdleText
                                    )
                                }
                            }
                        }

                        WidgetLivePreviewCard(
                            size = previewSize,
                            style = style,
                            isSystemDark = isDark,
                            stageBg = stageBg,
                            dayState = previewAgenda,
                            semesterCourses = semesterCourses,
                            customSchedules = preferences.customSchedules,
                            upcomingExamNotices = upcomingExamNotices,
                            showWeekend = preferences.showWeekend
                        )
                    }

                    // 样式选项区（合在同一模块节奏里）
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("次日课表自动切换", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = "当天课程上完或当天无课时，2×2 与 4×2 自动切到明日安排",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0 to "上完即切",
                                19 to "19:00",
                                20 to "20:00",
                                21 to "21:00"
                            ).forEach { (hour, label) ->
                                FilterPillChip(
                                    label = label,
                                    selected = style.tomorrowSwitchHour == hour,
                                    onClick = { onSaveWidgetStyle(style.copy(tomorrowSwitchHour = hour)) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("深浅外观", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemeMode.SYSTEM to "跟随系统",
                                ThemeMode.LIGHT to "浅色",
                                ThemeMode.DARK to "深色"
                            ).forEach { (mode, label) ->
                                FilterPillChip(
                                    label = label,
                                    selected = style.themeMode == mode,
                                    onClick = { onSaveWidgetStyle(style.copy(themeMode = mode)) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("背景风格", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                WidgetBgStyle.SOLID to "纯色卡片",
                                WidgetBgStyle.FROSTED to "半透明磨砂",
                                WidgetBgStyle.TRANSPARENT to "全透明贴纸"
                            ).forEach { (bg, label) ->
                                FilterPillChip(
                                    label = label,
                                    selected = style.bgStyle == bg,
                                    onClick = { onSaveWidgetStyle(style.copy(bgStyle = bg)) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("课程配色", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                WidgetColorScheme.MINIMAL to "极简黑白灰",
                                WidgetColorScheme.SOFT_BLUE to "柔和浅蓝",
                                WidgetColorScheme.COLORFUL to "多彩课块"
                            ).forEach { (cs, label) ->
                                FilterPillChip(
                                    label = label,
                                    selected = style.colorScheme == cs,
                                    onClick = { onSaveWidgetStyle(style.copy(colorScheme = cs)) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("文字大小", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                0.9f to "紧凑",
                                1.0f to "标准",
                                1.1f to "偏大"
                            ).forEach { (sc, label) ->
                                FilterPillChip(
                                    label = label,
                                    selected = kotlin.math.abs(style.fontScale - sc) < 0.04f,
                                    onClick = { onSaveWidgetStyle(style.copy(fontScale = sc)) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("显示授课老师", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        LiquidToggle(
                            selected = { style.showTeacher },
                            onSelect = { onSaveWidgetStyle(style.copy(showTeacher = it)) },
                            isLightTheme = !isDark
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4×2 显示近期考试卡片", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        LiquidToggle(
                            selected = { style.showExamFooter },
                            onSelect = { onSaveWidgetStyle(style.copy(showExamFooter = it)) },
                            isLightTheme = !isDark
                        )
                    }
                }
            }

            // 3. 透明度与圆角调节（与自定义背景页完全一致的液态玻璃滑块）
            item {
                val widgetSliderBackdrop = rememberLayerBackdrop()
                val isLight = !isDark
                val cardShape = RoundedCornerShape(18.dp)
                val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                val shadowCol = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softBoxShadow(cardShape, if (isDark) 18.dp else 14.dp, offsetY = if (isDark) 5.dp else 3.dp, color = shadowCol)
                        .clip(cardShape)
                        .border(1.dp, borderCol, cardShape)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .layerBackdrop(widgetSliderBackdrop)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (style.bgStyle == WidgetBgStyle.FROSTED) {
                            Text(
                                text = "背景不透明度  ${(style.bgOpacity * 100).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LiquidSlider(
                                value = { style.bgOpacity.coerceIn(0.20f, 1.0f) },
                                onValueChange = { op ->
                                    onSaveWidgetStyle(style.copy(bgOpacity = op))
                                },
                                valueRange = 0.20f..1.0f,
                                visibilityThreshold = 0.01f,
                                backdrop = widgetSliderBackdrop,
                                isLightTheme = isLight
                            )
                        }

                        Text(
                            text = "卡片圆角  ${cornerSliderPos.roundToInt().coerceIn(10, 28)}dp",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LiquidSlider(
                            value = { cornerSliderPos.coerceIn(10f, 28f) },
                            onValueChange = { r ->
                                cornerSliderPos = r
                                val rounded = r.roundToInt().coerceIn(10, 28)
                                if (rounded != style.cornerRadiusDp) {
                                    onSaveWidgetStyle(style.copy(cornerRadiusDp = rounded))
                                }
                            },
                            valueRange = 10f..28f,
                            visibilityThreshold = 0.05f,
                            backdrop = widgetSliderBackdrop,
                            isLightTheme = isLight
                        )
                    }
                }
            }

            // 4. 如何添加到桌面（自动识别用户设备品牌，支持切换看其他品牌）
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 20.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "如何添加到桌面",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val badgeText = if (selectedGuideBrand == detectedBrand) {
                                "已识别你的设备：${selectedGuideBrand.systemTitle}"
                            } else {
                                "当前查看：${selectedGuideBrand.systemTitle}"
                            }
                            Text(
                                text = badgeText,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Text(
                            text = if (showAllBrands) "收起" else "其他品牌 ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showAllBrands = !showAllBrands }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    if (showAllBrands) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(OemWidgetBrand.entries) { brand ->
                                val label = if (brand == detectedBrand) "${brand.shortLabel}(本机)" else brand.shortLabel
                                FilterPillChip(
                                    label = label,
                                    selected = selectedGuideBrand == brand,
                                    onClick = { selectedGuideBrand = brand }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedGuideBrand.steps.forEachIndexed { idx, stepText ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = stepText,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Text(
                        text = selectedGuideBrand.tip,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    guideSheetType?.let { type ->
        NotificationPermissionGuideSheet(
            type = type,
            diag = diag,
            isDark = isDark,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onOpenLiveNotificationSettings = onOpenLiveNotificationSettings,
            onOpenExactAlarmSettings = onOpenExactAlarmSettings,
            onOpenBatteryKeepAliveSettings = onOpenBatteryKeepAliveSettings,
            onDismiss = { guideSheetType = null }
        )
    }
}

@Composable
private fun NotificationPermissionGuideSheet(
    type: PermissionGuideType,
    diag: LiveNotificationDiagnostic,
    isDark: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenLiveNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatteryKeepAliveSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val (title, desc) = when (type) {
        PermissionGuideType.LIVE_CLASS ->
            "需要开启通知与实时活动权限" to
                "开启后，上课前和上课时才能把进度和倒计时展示在通知栏和顶部胶囊上。"
        PermissionGuideType.BACKGROUND_WAKE ->
            "需要允许准时唤醒与后台运行" to
                "为了避免手机省电拦截导致漏掉上课提醒，建议放行「准时闹钟」和「后台运行」。"
        PermissionGuideType.EXAM_REMINDER ->
            "需要开启系统通知权限" to
                "开启通知权限后，考前 3 天内才能准时提醒你考试时间和考场。"
    }

    AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismiss ->
        SheetHighlightPill(text = "权限引导", isDark = isDark)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = desc,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (type) {
                PermissionGuideType.LIVE_CLASS -> {
                    if (!diag.hasNotificationPermission) {
                        SheetPrimaryActionButton(
                            text = "去开启系统通知权限",
                            isDark = isDark,
                            onClick = {
                                onOpenNotificationSettings()
                                dismiss()
                            }
                        )
                    } else if (diag.canPostPromoted == false) {
                        SheetPrimaryActionButton(
                            text = "去开启实况胶囊展示",
                            isDark = isDark,
                            onClick = {
                                onOpenLiveNotificationSettings()
                                dismiss()
                            }
                        )
                    }
                }
                PermissionGuideType.BACKGROUND_WAKE -> {
                    if (!diag.canScheduleExactAlarms) {
                        SheetPrimaryActionButton(
                            text = "去开启准时提醒权限",
                            isDark = isDark,
                            onClick = {
                                onOpenExactAlarmSettings()
                                dismiss()
                            }
                        )
                    }
                    if (!diag.isIgnoringBatteryOptimizations) {
                        OutlinedButton(
                            onClick = {
                                onOpenBatteryKeepAliveSettings()
                                dismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("去放行后台省电与自启动")
                        }
                    }
                }
                PermissionGuideType.EXAM_REMINDER -> {
                    SheetPrimaryActionButton(
                        text = "去开启系统通知权限",
                        isDark = isDark,
                        onClick = {
                            onOpenNotificationSettings()
                            dismiss()
                        }
                    )
                }
            }
            TextButton(
                onClick = dismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("我知道了", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private enum class WidgetPreviewSize(val shortLabel: String) {
    SIZE_2X2("2×2"),
    SIZE_4X2("4×2"),
    SIZE_4X4("4×4")
}

private enum class WidgetPreviewDayMode(val shortLabel: String) {
    TODAY("今日"),
    TOMORROW("明日"),
    EMPTY("无课")
}

private enum class WidgetPreviewStageBg(val shortLabel: String) {
    WALLPAPER("彩底"),
    LIGHT("浅底"),
    DARK("深底")
}

@Composable
private fun WidgetLivePreviewCard(
    size: WidgetPreviewSize,
    style: WidgetStyleConfig,
    isSystemDark: Boolean,
    stageBg: WidgetPreviewStageBg,
    dayState: com.haoan.ahmujw.domain.schedule.WidgetDayScheduleState,
    semesterCourses: List<CourseScheduleItem>,
    customSchedules: List<CustomScheduleItem>,
    upcomingExamNotices: List<com.haoan.ahmujw.domain.schedule.UpcomingExamNotice>,
    showWeekend: Boolean
) {
    val widgetDark = when (style.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemDark
    }
    val bgAlpha = when (style.bgStyle) {
        WidgetBgStyle.SOLID -> 1.0f
        WidgetBgStyle.FROSTED -> style.bgOpacity.coerceIn(0.2f, 1.0f)
        WidgetBgStyle.TRANSPARENT -> 0.06f
    }
    val cardBg = if (widgetDark) Color(0xFF16181D).copy(alpha = bgAlpha) else Color.White.copy(alpha = bgAlpha)
    val borderCol = if (style.bgStyle == WidgetBgStyle.TRANSPARENT) {
        Color.White.copy(alpha = 0.35f)
    } else if (widgetDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.08f)
    }
    val transparentOnDarkBackdrop = style.bgStyle == WidgetBgStyle.TRANSPARENT && stageBg != WidgetPreviewStageBg.LIGHT
    val primaryText = when {
        transparentOnDarkBackdrop -> Color.White
        widgetDark -> Color(0xFFF1F5F9)
        else -> Color(0xFF0F172A)
    }
    val secondaryText = when {
        transparentOnDarkBackdrop -> Color.White.copy(alpha = 0.82f)
        widgetDark -> Color(0xFF94A3B8)
        else -> Color(0xFF64748B)
    }
    val rowBg = if (widgetDark) Color.White.copy(alpha = 0.08f) else Color(0xFFF3F5F9).copy(alpha = 0.92f)
    val blueAccent = if (widgetDark || transparentOnDarkBackdrop) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val examAccent = if (widgetDark || transparentOnDarkBackdrop) Color(0xFFF87171) else Color(0xFFDC2626)
    val scheduleAccent = if (widgetDark || transparentOnDarkBackdrop) Color(0xFF34D399) else Color(0xFF059669)
    val scale = style.fontScale.coerceIn(0.85f, 1.15f)
    val shape = RoundedCornerShape(style.cornerRadiusDp.dp)

    when (size) {
        WidgetPreviewSize.SIZE_2X2 -> {
            val top = dayState.displayAgenda.firstOrNull { !it.isFinished } ?: dayState.displayAgenda.firstOrNull()
            Column(
                modifier = Modifier
                    .width(184.dp)
                    .height(184.dp)
                    .clip(shape)
                    .background(cardBg)
                    .border(1.dp, borderCol, shape)
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (dayState.isShowingTomorrow) "明日 · 预览" else "今天 · 预览",
                        fontSize = (11f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (top?.kind) {
                            WidgetAgendaKind.EXAM -> examAccent
                            WidgetAgendaKind.SCHEDULE -> scheduleAccent
                            else -> blueAccent
                        }
                    )
                    if (top != null) {
                        Text(
                            text = if (top.kind == WidgetAgendaKind.CLASS) top.statusBadge else top.unitLabel.ifBlank { top.statusBadge },
                            fontSize = (11f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            color = when (top.kind) {
                                WidgetAgendaKind.EXAM -> examAccent
                                WidgetAgendaKind.SCHEDULE -> scheduleAccent
                                else -> blueAccent
                            }
                        )
                    }
                }
                if (top == null) {
                    Column {
                        Text("明日前暂无安排", fontSize = (15f * scale).sp, fontWeight = FontWeight.Bold, color = primaryText)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("今日已结束，明日无课和日程", fontSize = (11.5f * scale).sp, color = secondaryText)
                    }
                } else {
                    Column {
                        Text(top.title, fontSize = (14.5f * scale).sp, fontWeight = FontWeight.Bold, color = primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(top.timeRange, fontSize = (11f * scale).sp, color = secondaryText)
                        val detailLine = buildString {
                            if (top.place.isNotBlank()) append(top.place)
                            if (style.showTeacher && top.teacher.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append(top.teacher)
                            }
                        }
                        if (detailLine.isNotEmpty()) {
                            Text(detailLine, fontSize = (11.5f * scale).sp, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text(
                    text = if (dayState.displayAgenda.isNotEmpty()) "共 ${dayState.displayAgenda.size} 项安排" else "点击查看课表",
                    fontSize = (10.5f * scale).sp,
                    color = secondaryText
                )
            }
        }
        WidgetPreviewSize.SIZE_4X2 -> {
            val effectiveAgenda = WidgetScheduleResolver.appendUpcomingExamCardsIfNeeded(
                dayState = dayState,
                upcomingExamNotices = upcomingExamNotices,
                showExamCards = style.showExamFooter
            )
            val useTwoColumns = effectiveAgenda.size > 2
            val previewItems = if (useTwoColumns) effectiveAgenda.take(4) else effectiveAgenda.take(2)
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(shape)
                    .background(cardBg)
                    .border(1.dp, borderCol, shape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = WidgetScheduleResolver.resolveWidgetHeaderTitle(dayState, includeWeek = false),
                        fontSize = (13f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${effectiveAgenda.size} 项", fontSize = (11f * scale).sp, color = secondaryText)
                }

                if (previewItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (dayState.isShowingTomorrow) "近期暂无安排，好好休息一下" else "今天没有安排课程与日程，好好休息一下",
                            fontSize = (12f * scale).sp,
                            color = secondaryText
                        )
                    }
                } else if (useTwoColumns) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { item ->
                                    val barColor = when (item.kind) {
                                        WidgetAgendaKind.EXAM -> examAccent
                                        WidgetAgendaKind.SCHEDULE -> scheduleAccent
                                        WidgetAgendaKind.CLASS -> when (style.colorScheme) {
                                            WidgetColorScheme.MINIMAL -> Color(0xFF64748B)
                                            WidgetColorScheme.SOFT_BLUE -> blueAccent
                                            WidgetColorScheme.COLORFUL -> listOf(Color(0xFF2563EB), Color(0xFF8B5CF6), Color(0xFFD97706))[kotlin.math.abs(item.title.hashCode()) % 3]
                                        }
                                    }
                                    val itemRowBg = when (item.kind) {
                                        WidgetAgendaKind.EXAM -> examAccent.copy(alpha = 0.14f)
                                        WidgetAgendaKind.SCHEDULE -> scheduleAccent.copy(alpha = 0.14f)
                                        WidgetAgendaKind.CLASS -> rowBg
                                    }
                                    val compactPlace = CampusNameFormatter.toCompactRoomLabel(item.place)
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(itemRowBg)
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                fontSize = (11.5f * scale).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val compactMeta = buildString {
                                                append(WidgetScheduleResolver.toCompactTimeText(item.timeRange))
                                                if (compactPlace.isNotBlank()) {
                                                    append(" · ")
                                                    append(compactPlace)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = compactMeta,
                                                    fontSize = (9.5f * scale).sp,
                                                    color = secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (item.statusBadge.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = item.statusBadge,
                                                        fontSize = (9.5f * scale).sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = barColor,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewItems.forEach { item ->
                            val barColor = when (item.kind) {
                                WidgetAgendaKind.EXAM -> examAccent
                                WidgetAgendaKind.SCHEDULE -> scheduleAccent
                                WidgetAgendaKind.CLASS -> when (style.colorScheme) {
                                    WidgetColorScheme.MINIMAL -> Color(0xFF64748B)
                                    WidgetColorScheme.SOFT_BLUE -> blueAccent
                                    WidgetColorScheme.COLORFUL -> listOf(Color(0xFF2563EB), Color(0xFF8B5CF6), Color(0xFFD97706))[kotlin.math.abs(item.title.hashCode()) % 3]
                                }
                            }
                            val itemRowBg = when (item.kind) {
                                WidgetAgendaKind.EXAM -> examAccent.copy(alpha = 0.14f)
                                WidgetAgendaKind.SCHEDULE -> scheduleAccent.copy(alpha = 0.14f)
                                WidgetAgendaKind.CLASS -> rowBg
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(itemRowBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                                Spacer(modifier = Modifier.width(9.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        fontSize = (12.5f * scale).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val detailLine = buildString {
                                        append(item.timeRange)
                                        if (item.place.isNotBlank()) {
                                            append(" · ")
                                            append(item.place)
                                        }
                                        if (style.showTeacher && item.teacher.isNotEmpty()) {
                                            append(" · ")
                                            append(item.teacher)
                                        }
                                    }
                                    Text(
                                        text = detailLine,
                                        fontSize = (10f * scale).sp,
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item.statusBadge,
                                    fontSize = (10.5f * scale).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = barColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        WidgetPreviewSize.SIZE_4X4 -> {
            val today = LocalDate.now()
            val monday = today.with(DayOfWeek.MONDAY)
            val labels = listOf("一", "二", "三", "四", "五", "六", "日")
            val dayCount = if (showWeekend) 7 else 5
            val bands = WidgetDataLoader.resolveWeekGridBands(emptyList())
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(cardBg)
                    .border(1.dp, borderCol, shape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("本周课表与日程", fontSize = (13f * scale).sp, fontWeight = FontWeight.Bold, color = primaryText)
                    Text("日程 ${customSchedules.size} 项", fontSize = (10.5f * scale).sp, color = secondaryText)
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "节/时",
                        fontSize = (8.5f * scale).sp,
                        color = secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(30.dp)
                    )
                    (1..dayCount).forEach { dayNum ->
                        val dateStr = monday.plusDays((dayNum - 1).toLong()).toString()
                        Text(
                            text = labels[dayNum - 1],
                            fontSize = (10f * scale).sp,
                            fontWeight = if (dateStr == today.toString()) FontWeight.Bold else FontWeight.Medium,
                            color = if (dateStr == today.toString()) blueAccent else secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                bands.forEachIndexed { bandIdx, (unitLbl, timeLbl) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.width(30.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(unitLbl, fontSize = (8.5f * scale).sp, fontWeight = FontWeight.Bold, color = primaryText)
                            Text(timeLbl, fontSize = (7.2f * scale).sp, color = secondaryText)
                        }
                        (1..dayCount).forEach { dayNum ->
                            val dateStr = monday.plusDays((dayNum - 1).toLong()).toString()
                            val course = semesterCourses.firstOrNull { c ->
                                c.date.take(10) == dateStr &&
                                    bandIdx in WidgetDataLoader.bandIndexForUnit(c.startUnit)..WidgetDataLoader.bandIndexForUnit(c.endUnit)
                            }
                            val sch = customSchedules.firstOrNull { sc ->
                                sc.date.take(10) == dateStr &&
                                    WidgetDataLoader.bandIndexForTime(sc.time, sc.allDay) == bandIdx
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .padding(1.5.dp)
                            ) {
                                when {
                                    course != null -> Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(blueAccent.copy(alpha = 0.16f))
                                            .padding(horizontal = 3.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = "${course.courseName}\n${course.roomName}",
                                            fontSize = (7.8f * scale).sp,
                                            lineHeight = (9.5f * scale).sp,
                                            color = primaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    sch != null -> Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(scheduleAccent.copy(alpha = 0.2f))
                                            .padding(horizontal = 3.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = "日程·${sch.title}",
                                            fontSize = (7.8f * scale).sp,
                                            lineHeight = (9.5f * scale).sp,
                                            color = scheduleAccent,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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
}

@Composable
private fun SettingsQuickLinkRow(
    text: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingGroupRow(
    title: String,
    valueText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (valueText.isNotBlank()) {
            Text(
                text = valueText,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingNavRow(
    title: String,
    valueText: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SettingsScheduleScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onToggleWeekend: (Boolean) -> Unit,
    onSetDailyUnits: (Int) -> Unit,
    onSetCustomBells: (List<BellPeriod>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current
    val resolved = BellScheduleDefaults.resolvePeriods(preferences.customBellPeriods) +
        listOf(BellPeriod(14, "23:10", "23:50"))
    val activePeriods = resolved.take(preferences.dailyUnits.coerceIn(10, 14))

    fun openTimePicker(initial: String, onPicked: (String) -> Unit) {
        val parts = initial.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 30
        TimePickerDialog(context, { _, pickedH, pickedM ->
            onPicked("%02d:%02d".format(pickedH, pickedM))
        }, h, m, true).show()
    }

    SubpageScaffold(
        title = "课表",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (metrics.isLandscape) Modifier.widthIn(max = 680.dp) else Modifier),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "显示周末课表",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            LiquidToggle(
                                selected = { preferences.showWeekend },
                                onSelect = onToggleWeekend,
                                isLightTheme = !isDark
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "每日节数",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilterPillChip(
                                    label = "－",
                                    selected = false,
                                    onClick = { onSetDailyUnits((preferences.dailyUnits - 1).coerceIn(10, 14)) }
                                )
                                Text(
                                    text = "${preferences.dailyUnits}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FilterPillChip(
                                    label = "＋",
                                    selected = false,
                                    onClick = { onSetDailyUnits((preferences.dailyUnits + 1).coerceIn(10, 14)) }
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                    ) {
                        activePeriods.forEachIndexed { idx, period ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "第 ${period.unit} 节",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterPillChip(
                                    label = period.startTime,
                                    selected = false,
                                    onClick = {
                                        openTimePicker(period.startTime) { newStart ->
                                            val next = activePeriods.map {
                                                if (it.unit == period.unit) it.copy(startTime = newStart) else it
                                            }
                                            onSetCustomBells(next)
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(6.dp))
                                FilterPillChip(
                                    label = period.endTime,
                                    selected = false,
                                    onClick = {
                                        openTimePicker(period.endTime) { newEnd ->
                                            val next = activePeriods.map {
                                                if (it.unit == period.unit) it.copy(endTime = newEnd) else it
                                            }
                                            onSetCustomBells(next)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (preferences.customBellPeriods.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { onSetCustomBells(emptyList()) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("恢复默认作息")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsBackgroundScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSetUseCustomBg: (Boolean) -> Unit,
    onSaveBackground: (String, Float, Float, Set<String>) -> Unit,
    onSaveLandscapeBackground: (fit: String, landscapeUri: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current
    val activeFit = remember(preferences.landscapeBgFit) {
        LandscapeBgFit.fromKey(preferences.landscapeBgFit)
    }
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onSetUseCustomBg(true)
            onSaveBackground(
                uri.toString(),
                preferences.bgBrightness,
                preferences.bgOpacity,
                preferences.bgEnabledPages
            )
        }
    }

    val legacyImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onSetUseCustomBg(true)
            onSaveBackground(
                uri.toString(),
                preferences.bgBrightness,
                preferences.bgOpacity,
                preferences.bgEnabledPages
            )
        }
    }

    val landscapeMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onSetUseCustomBg(true)
            onSaveLandscapeBackground(LandscapeBgFit.SEPARATE_IMAGE.storageKey, uri.toString())
        }
    }

    val landscapeLegacyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onSetUseCustomBg(true)
            onSaveLandscapeBackground(LandscapeBgFit.SEPARATE_IMAGE.storageKey, uri.toString())
        }
    }

    val pagesList = listOf(
        "today" to "今日",
        "schedule" to "课表",
        "grades" to "成绩",
        "mine" to "我的"
    )

    SubpageScaffold(
        title = "背景设置",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (metrics.isLandscape) Modifier.widthIn(max = 680.dp) else Modifier),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top selector: Default (晴空浅蓝) vs Custom Background (switching to Default preserves saved custom URI/settings)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "背景模式",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(
                            label = "默认晴空",
                            selected = !preferences.useCustomBg,
                            onClick = { onSetUseCustomBg(false) }
                        )
                        FilterPillChip(
                            label = "自定义背景",
                            selected = preferences.useCustomBg,
                            onClick = { onSetUseCustomBg(true) }
                        )
                    }
                }
            }

            if (preferences.useCustomBg) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }.onFailure {
                                    runCatching { legacyImagePicker.launch("image/*") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (preferences.customBgUri.isBlank()) "选择相册图片" else "更换背景图")
                        }
                        if (preferences.customBgUri.isNotBlank()) {
                            OutlinedButton(onClick = {
                                onSaveBackground("", 1.0f, 0.85f, preferences.bgEnabledPages)
                            }) {
                                Text("清除")
                            }
                        }
                    }
                }

                // Landscape adaptation for vertical custom wallpaper
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "横屏适配方式",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LandscapeBgFit.entries.forEach { fit ->
                                FilterPillChip(
                                    label = fit.label,
                                    selected = activeFit == fit,
                                    onClick = {
                                        onSaveLandscapeBackground(fit.storageKey, preferences.customLandscapeBgUri)
                                    }
                                )
                            }
                        }
                        if (activeFit == LandscapeBgFit.SEPARATE_IMAGE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            landscapeMediaPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }.onFailure {
                                            runCatching { landscapeLegacyPicker.launch("image/*") }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (preferences.customLandscapeBgUri.isBlank()) "选择横屏图片" else "更换横屏图片")
                                }
                                if (preferences.customLandscapeBgUri.isNotBlank()) {
                                    OutlinedButton(onClick = {
                                        onSaveLandscapeBackground(LandscapeBgFit.SEPARATE_IMAGE.storageKey, "")
                                    }) {
                                        Text("清除")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    val sliderBgBackdrop = rememberLayerBackdrop()
                    val isLight = !isDark
                    val cardShape = RoundedCornerShape(18.dp)
                    val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softBoxShadow(cardShape, if (isDark) 18.dp else 14.dp, offsetY = if (isDark) 5.dp else 3.dp, color = shadowCol)
                            .clip(cardShape)
                            .border(1.dp, borderCol, cardShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .layerBackdrop(sliderBgBackdrop)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "背景亮度  ${(preferences.bgBrightness * 100).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LiquidSlider(
                                value = { preferences.bgBrightness },
                                onValueChange = { b ->
                                    onSaveBackground(preferences.customBgUri, b, preferences.bgOpacity, preferences.bgEnabledPages)
                                },
                                valueRange = 0.35f..1.20f,
                                visibilityThreshold = 0.01f,
                                backdrop = sliderBgBackdrop,
                                isLightTheme = isLight
                            )
                            Text(
                                text = "不透明度  ${(preferences.bgOpacity * 100).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LiquidSlider(
                                value = { preferences.bgOpacity },
                                onValueChange = { op ->
                                    onSaveBackground(preferences.customBgUri, preferences.bgBrightness, op, preferences.bgEnabledPages)
                                },
                                valueRange = 0.15f..1.0f,
                                visibilityThreshold = 0.01f,
                                backdrop = sliderBgBackdrop,
                                isLightTheme = isLight
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "生效页面",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        pagesList.forEachIndexed { idx, (key, label) ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                            val enabled = key in preferences.bgEnabledPages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                LiquidToggle(
                                    selected = { enabled },
                                    onSelect = { checked ->
                                        val updated = if (checked) {
                                            preferences.bgEnabledPages + key
                                        } else {
                                            preferences.bgEnabledPages - key
                                        }
                                        onSaveBackground(
                                            preferences.customBgUri,
                                            preferences.bgBrightness,
                                            preferences.bgOpacity,
                                            updated
                                        )
                                    },
                                    isLightTheme = !isDark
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

@Composable
fun ElectiveStatusScreen(
    preferences: AppPreferences,
    status: ElectiveCourseStatus?,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }
    val metrics = LocalAhmuWindowMetrics.current

    SubpageScaffold(
        title = "选课",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = topInset + 6.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (metrics.isLandscape) Modifier.widthIn(max = 680.dp) else Modifier)
                    .softCardSurface(cornerRadius = 16.dp, isDark = isDarkPalette(preferences.themeMode))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status == null) {
                    Text(
                        text = "连接电脑版教务后即可查询当前选课轮次状态（不影响课表和成绩）。",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onOpenLogin) {
                        Text("连接电脑版教务")
                    }
                } else {
                    if (preferences.jwglSessionExpired) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                .clickable(onClick = onOpenLogin)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "当前展示的是上次缓存，点此重新连接获取最新选课状态",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "重新连接",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = if (status.isOpen) "选课系统开放啦，准备冲！" else "还没到选课时间，安心摸鱼～",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (status.isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (status.isOpen) status.message else "${status.message}\n放心去玩不用蹲点刷新，开放时会第一时间告诉你。",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    status.roundTitles.forEach { round ->
                        Text(
                            text = "• $round",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
