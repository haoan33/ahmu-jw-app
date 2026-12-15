package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.OtherExamsBundle
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.CalendarDayKind
import com.haoan.ahmujw.domain.schedule.CalendarDaySummary
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.SchoolCalendarHelper
import com.haoan.ahmujw.domain.schedule.SemesterCalendarBounds
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.WebVpnRefreshNoticeBottomSheet
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private enum class ExamOnlyTab(val label: String) {
    EXAMS("校内考试"),
    OTHER_EXAMS("校外考试")
}

@Composable
fun ExamsAndCalendarScreen(
    preferences: AppPreferences,
    examTasks: List<ExamTaskItem>,
    otherExams: OtherExamsBundle?,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    var activeTab by remember { mutableStateOf(ExamOnlyTab.EXAMS) }
    val today = remember { LocalDate.now() }
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current

    SubpageScaffold(
        title = "考试安排",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (metrics.isLandscape) Modifier.widthIn(max = 760.dp) else Modifier),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ExamOnlyTab.entries.forEach { tab ->
                        FilterPillChip(
                            label = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab }
                        )
                    }
                }
            }
            when (activeTab) {
                ExamOnlyTab.EXAMS -> {
                    if (examTasks.isEmpty()) {
                        item {
                            EmptyStateCard("本学期还没出考试安排，先安心过好当下～", isDark)
                        }
                    } else {
                        items(examTasks, key = { it.examTaskId.ifBlank { it.courseCode + it.date } }) { task ->
                            val daysLeft = runCatching {
                                ChronoUnit.DAYS.between(today, LocalDate.parse(task.date.take(10)))
                            }.getOrNull()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = task.courseName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val badge = when {
                                        task.finished -> "已考完"
                                        daysLeft == null -> task.examTypeName
                                        daysLeft == 0L -> "今天开考"
                                        daysLeft == 1L -> "明天开考"
                                        daysLeft > 0 -> "还剩 $daysLeft 天"
                                        else -> "已考完"
                                    }
                                    Text(
                                        text = badge,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (!task.finished && daysLeft != null && daysLeft in 0..7) {
                                            AhmuColors.DangerRed
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                                Text(
                                    text = "${task.date}  ${task.timeStart}–${task.timeEnd}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val normalizedPlace = CampusNameFormatter.normalize(task.placeName).ifBlank { "考场待定" }
                                Text(
                                    text = "$normalizedPlace · ${task.examTypeName}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                ExamOnlyTab.OTHER_EXAMS -> {
                    if (otherExams == null || (otherExams.signedUp.isEmpty() && otherExams.grades.isEmpty())) {
                        item {
                            GlassCard(
                                backdrop = backdrop,
                                glassLevel = effectiveGlass,
                                themeMode = preferences.themeMode,
                                useGlassOnCard = false,
                                cornerRadius = 22.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "还没拉到四六级和考证记录，登录后马上同步给你看。",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = onOpenLogin) {
                                        Text("统一身份认证登录")
                                    }
                                }
                            }
                        }
                    } else {
                        if (otherExams.signedUp.isNotEmpty()) {
                            item { SectionLabel("已报名考试") }
                            items(otherExams.signedUp, key = { it.signUpId.ifBlank { it.subject } }) { s ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = s.subject,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${s.startDateTime} ~ ${s.endDateTime} · ${s.paymentStatus}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (otherExams.grades.isNotEmpty()) {
                            item { SectionLabel("历年校外成绩") }
                            items(otherExams.grades, key = { it.subject + it.semesterName + it.scoreText }) { g ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = g.subject,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${g.projectName} · ${g.semesterName}",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = g.scoreText,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (g.passed) MaterialTheme.colorScheme.primary else AhmuColors.DangerRed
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
fun SchoolCalendarScreen(
    preferences: AppPreferences,
    currentSemester: SemesterInfo?,
    examTasks: List<ExamTaskItem>,
    schoolCalendar: SchoolCalendarInfo?,
    semesterCourses: List<CourseScheduleItem>,
    syncedCalendarMonths: Set<YearMonth>,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onManualRefresh: (onNeedWebVpnNotice: () -> Unit) -> Unit,
    onSelectCalendarMonth: (YearMonth) -> Unit,
    onSaveCustomSchedules: (List<CustomScheduleItem>) -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    val today = remember { LocalDate.now() }
    val isDark = isDarkPalette(preferences.themeMode)
    var showRefreshNoticeSheet by remember { mutableStateOf(false) }

    SubpageScaffold(
        title = "学期校历",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack,
        trailing = { sb ->
            GlassCircleButton(
                onClick = { onManualRefresh { showRefreshNoticeSheet = true } },
                backdrop = sb,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                size = 40.dp
            ) {
                Icon(
                    imageVector = AhmuIcons.Refresh,
                    contentDescription = "刷新学期校历",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val bounds = SchoolCalendarHelper.resolveBounds(currentSemester, schoolCalendar, today)
            if (bounds == null) {
                item {
                    EmptyStateCard("还没拉到当前学期信息，先登录同步一下课表就能看啦～", isDark)
                }
            } else {
                item(key = "monthly_calendar_section") {
                    ClassicMonthlySchoolCalendar(
                        bounds = bounds,
                        schoolCalendar = schoolCalendar,
                        semesterCourses = semesterCourses,
                        examTasks = examTasks,
                        customSchedules = preferences.customSchedules,
                        syncedCalendarMonths = syncedCalendarMonths,
                        today = today,
                        isDark = isDark,
                        onSelectCalendarMonth = onSelectCalendarMonth,
                        onSaveCustomSchedules = onSaveCustomSchedules,
                        onOpenLogin = { onManualRefresh { showRefreshNoticeSheet = true } }
                    )
                }
            }
        }
    }

    if (showRefreshNoticeSheet) {
        WebVpnRefreshNoticeBottomSheet(
            pageTitle = "学期校历",
            isDark = isDark,
            onDismiss = { showRefreshNoticeSheet = false },
            onConfirmReloginAndRefresh = onOpenLogin
        )
    }
}

@Composable
private fun ClassicMonthlySchoolCalendar(
    bounds: SemesterCalendarBounds,
    schoolCalendar: SchoolCalendarInfo?,
    semesterCourses: List<CourseScheduleItem>,
    examTasks: List<ExamTaskItem>,
    customSchedules: List<CustomScheduleItem>,
    syncedCalendarMonths: Set<YearMonth>,
    today: LocalDate,
    isDark: Boolean,
    onSelectCalendarMonth: (YearMonth) -> Unit,
    onSaveCustomSchedules: (List<CustomScheduleItem>) -> Unit,
    onOpenLogin: () -> Unit
) {
    var editingSchedule by remember { mutableStateOf<CustomScheduleItem?>(null) }
    var isCreatingSchedule by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val initialMonth = remember(bounds) { SchoolCalendarHelper.initialMonthFor(bounds, today) }
    val initialPage = remember(bounds, initialMonth) {
        bounds.months.indexOf(initialMonth).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage) { bounds.months.size }
    var selectedDate by remember(bounds) {
        mutableStateOf(SchoolCalendarHelper.initialSelectedDate(bounds, today))
    }

    val displayedMonth = bounds.months.getOrElse(pagerState.currentPage) { initialMonth }

    // Silently sync the displayed month's courses so every day shows accurate "有课/无课"
    LaunchedEffect(displayedMonth) {
        onSelectCalendarMonth(displayedMonth)
    }

    val schoolHolidaySet = remember(schoolCalendar) {
        schoolCalendar?.holidayDates
            ?.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.toSet()
            .orEmpty()
    }
    val coursesByDate = remember(semesterCourses) {
        semesterCourses
            .mapNotNull { c ->
                val d = runCatching { LocalDate.parse(c.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                d to c
            }
            .groupBy({ it.first }, { it.second })
    }
    val examsByDate = remember(examTasks) {
        examTasks
            .mapNotNull { e ->
                val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                d to e
            }
            .groupBy({ it.first }, { it.second })
    }
    val schedulesByDate = remember(customSchedules) {
        customSchedules
            .mapNotNull { s ->
                val d = runCatching { LocalDate.parse(s.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                d to s
            }
            .groupBy({ it.first }, { it.second })
    }
    val milestones = remember(bounds) { SchoolCalendarHelper.buildMilestones(bounds) }
    val currentWeekNum = remember(bounds, today) { SchoolCalendarHelper.computeTeachingWeek(bounds, today) }

    val selectedSummary = remember(
        selectedDate, bounds, schoolHolidaySet, coursesByDate, examsByDate, schedulesByDate, syncedCalendarMonths
    ) {
        val ym = YearMonth.from(selectedDate)
        val hasMonthData = (ym in syncedCalendarMonths) ||
            coursesByDate.keys.any { YearMonth.from(it) == ym }
        SchoolCalendarHelper.summarizeDay(
            date = selectedDate,
            bounds = bounds,
            schoolHolidaySet = schoolHolidaySet,
            coursesByDate = coursesByDate,
            examsByDate = examsByDate,
            customSchedulesByDate = schedulesByDate,
            isMonthSynced = hasMonthData
        )
    }

    val accentBlue = AhmuColors.AccentBlue
    val holidayAccent = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    val holidayBg = if (isDark) Color(0xFFFB7185).copy(alpha = 0.13f) else Color(0xFFFFF1F2)
    val weekendText = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
    val selectedBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val selectedFg = if (isDark) Color(0xFF0F172A) else Color.White
    val metrics = LocalAhmuWindowMetrics.current

    val monthCalendarCard: @Composable () -> Unit = {
        // 1. Main Monthly Calendar Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            // Semester context line + "回到今天" quick action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val weekDesc = if (currentWeekNum != null) {
                    "第${currentWeekNum}周 / 共${bounds.totalWeeks}周"
                } else {
                    "共${bounds.totalWeeks}教学周"
                }
                Text(
                    text = "${bounds.semesterTitle} · $weekDesc",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val showBackToToday = displayedMonth != initialMonth || selectedDate != today
                if (showBackToToday) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentBlue.copy(alpha = if (isDark) 0.20f else 0.10f))
                            .clickable {
                                selectedDate = SchoolCalendarHelper.initialSelectedDate(bounds, today)
                                scope.launch { pagerState.animateScrollToPage(initialPage) }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "今天",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Color(0xFF93C5FD) else accentBlue
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Month title + prev/next arrows
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val monthGridForHeader = remember(displayedMonth) {
                    SchoolCalendarHelper.buildMonthGrid(displayedMonth)
                }
                val weekNumsInMonth = remember(monthGridForHeader, bounds) {
                    monthGridForHeader.flatten().filterNotNull()
                        .mapNotNull { SchoolCalendarHelper.computeTeachingWeek(bounds, it) }
                        .distinct()
                }
                val weekSpanText = when {
                    weekNumsInMonth.isEmpty() -> ""
                    weekNumsInMonth.size == 1 -> "第${weekNumsInMonth.first()}周"
                    else -> "第${weekNumsInMonth.first()}–${weekNumsInMonth.last()}周"
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${displayedMonth.year}年${displayedMonth.monthValue}月",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (weekSpanText.isNotEmpty()) {
                        Text(
                            text = weekSpanText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }

                val canPrev = pagerState.currentPage > 0
                val canNext = pagerState.currentPage < bounds.months.lastIndex
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonthStepperButton(
                        symbol = "‹",
                        enabled = canPrev,
                        isDark = isDark,
                        onClick = {
                            if (canPrev) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
                        }
                    )
                    MonthStepperButton(
                        symbol = "›",
                        enabled = canNext,
                        isDark = isDark,
                        onClick = {
                            if (canNext) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Weekday Header Row (Week column + Mon..Sun)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "周",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(26.dp)
                )
                val labels = listOf("一", "二", "三", "四", "五", "六", "日")
                labels.forEachIndexed { idx, wd ->
                    Text(
                        text = wd,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (idx >= 5) {
                            weekendText.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Swipeable Month Grid Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) { page ->
                val ym = bounds.months[page]
                val weekRows = remember(ym) { SchoolCalendarHelper.buildMonthGrid(ym) }
                val isMonthSynced = (ym in syncedCalendarMonths) ||
                    coursesByDate.keys.any { YearMonth.from(it) == ym }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekRows.forEach { rowDates ->
                        val rowWeekNum = rowDates.firstNotNullOfOrNull { d ->
                            d?.let { SchoolCalendarHelper.computeTeachingWeek(bounds, it) }
                        }
                        val isCurrentWeekRow = rowWeekNum != null && rowWeekNum == currentWeekNum

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Teaching week number on the left
                            Box(
                                modifier = Modifier.width(26.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (rowWeekNum != null) {
                                    Text(
                                        text = "$rowWeekNum",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isCurrentWeekRow) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCurrentWeekRow) {
                                            accentBlue
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.60f)
                                        },
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            rowDates.forEach { date ->
                                if (date == null) {
                                    Box(modifier = Modifier.weight(1f).height(48.dp))
                                } else {
                                    val summary = SchoolCalendarHelper.summarizeDay(
                                        date = date,
                                        bounds = bounds,
                                        schoolHolidaySet = schoolHolidaySet,
                                        coursesByDate = coursesByDate,
                                        examsByDate = examsByDate,
                                        customSchedulesByDate = schedulesByDate,
                                        isMonthSynced = isMonthSynced
                                    )
                                    val isSelected = date == selectedDate
                                    val isToday = date == today

                                    CalendarDayCell(
                                        summary = summary,
                                        isSelected = isSelected,
                                        isToday = isToday,
                                        accentBlue = accentBlue,
                                        holidayAmber = holidayAccent,
                                        holidayBg = holidayBg,
                                        weekendText = weekendText,
                                        selectedBg = selectedBg,
                                        selectedFg = selectedFg,
                                        isDark = isDark,
                                        onClick = { selectedDate = date },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Compact legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LegendDotItem(color = accentBlue, label = "有课")
                LegendDotItem(color = AhmuColors.DangerRed, label = "考试")
                LegendDotItem(color = Color(0xFF10B981), label = "日程")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "休",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = holidayAccent
                    )
                    Text(
                        text = "节假日",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "左右滑切换月份",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
    }

    val detailAndMilestonesBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 2. Selected Day Schedule & Holiday Detail Card ("上不上课 / 放不放假 / 日程" at a glance)
            SelectedDayAgendaCard(
            summary = selectedSummary,
            today = today,
            isDark = isDark,
            accentBlue = accentBlue,
            holidayAmber = holidayAccent,
            onAddSchedule = { date ->
                isCreatingSchedule = true
                editingSchedule = CustomScheduleItem(
                    id = System.currentTimeMillis(),
                    title = "",
                    date = date.toString(),
                    allDay = false,
                    time = "19:00",
                    place = "",
                    tag = "学业"
                )
            },
            onEditSchedule = { sc ->
                isCreatingSchedule = false
                editingSchedule = sc
            },
            onDeleteSchedule = { id ->
                onSaveCustomSchedules(customSchedules.filterNot { it.id == id })
            }
        )

        // 3. Semester Milestones Quick-Jump Bar
        if (milestones.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(milestones, key = { it.label + it.date.toString() }) { ms ->
                    val isPicked = selectedDate == ms.date
                    val chipBg = when {
                        isPicked -> selectedBg
                        ms.isHoliday -> holidayBg
                        isDark -> Color(0xFF1A202C)
                        else -> Color.White
                    }
                    val chipText = when {
                        isPicked -> selectedFg
                        ms.isHoliday -> holidayAccent
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(
                                width = 0.8.dp,
                                color = if (isPicked) Color.Transparent
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable {
                                selectedDate = ms.date
                                val targetPage = bounds.months.indexOf(YearMonth.from(ms.date))
                                if (targetPage >= 0) {
                                    scope.launch { pagerState.animateScrollToPage(targetPage) }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = ms.label,
                            fontSize = 12.sp,
                            fontWeight = if (isPicked || ms.isHoliday) FontWeight.SemiBold else FontWeight.Medium,
                            color = chipText
                        )
                    }
                }
            }
        }

        // 4. Subtle optional hint if desktop school calendar HTML has not been synced yet
        if (schoolCalendar == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                    .clickable { onOpenLogin() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "当前已按本学期自动生成月历，点右上角刷新按钮可同步学校官方放假标注",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }
    }

    if (metrics.isLandscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1.12f)) {
                monthCalendarCard()
            }
            Box(modifier = Modifier.weight(1f)) {
                detailAndMilestonesBlock()
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            monthCalendarCard()
            detailAndMilestonesBlock()
        }
    }

    editingSchedule?.let { sc ->
        CustomScheduleEditBottomSheet(
            initial = sc,
            isNew = isCreatingSchedule,
            isDark = isDark,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                val list = if (isCreatingSchedule) {
                    customSchedules + updated
                } else {
                    customSchedules.map { if (it.id == updated.id) updated else it }
                }
                onSaveCustomSchedules(list)
                editingSchedule = null
            }
        )
    }
}

@Composable
private fun MonthStepperButton(
    symbol: String,
    enabled: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isDark) Color.White.copy(alpha = if (enabled) 0.08f else 0.03f)
    else Color(0xFF0F172A).copy(alpha = if (enabled) 0.06f else 0.025f)
    val fg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.88f else 0.25f)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun CalendarDayCell(
    summary: CalendarDaySummary,
    isSelected: Boolean,
    isToday: Boolean,
    accentBlue: Color,
    holidayAmber: Color,
    holidayBg: Color,
    weekendText: Color,
    selectedBg: Color,
    selectedFg: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cellShape = RoundedCornerShape(13.dp)
    val cellBg = when {
        isSelected -> selectedBg
        isToday -> accentBlue.copy(alpha = if (isDark) 0.20f else 0.11f)
        summary.inSemester && summary.kind == CalendarDayKind.HOLIDAY -> holidayBg
        else -> Color.Transparent
    }
    val todayBorder = if (!isSelected && isToday) {
        Modifier.border(1.dp, accentBlue.copy(alpha = 0.55f), cellShape)
    } else {
        Modifier
    }
    val dayColor = when {
        isSelected -> selectedFg
        !summary.inSemester -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
        isToday -> if (isDark) Color(0xFF93C5FD) else accentBlue
        summary.isWeekend -> weekendText
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .height(42.dp)
            .padding(horizontal = 1.5.dp)
            .clip(cellShape)
            .background(cellBg)
            .then(todayBorder)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // Top-right corner micro-badge: "考" (exam) or "休" (holiday/rest)
        val cornerText = when {
            summary.exams.isNotEmpty() -> "考"
            summary.inSemester && summary.isSchoolHoliday && summary.courses.isEmpty() -> "休"
            else -> null
        }
        if (cornerText != null) {
            val cornerColor = when {
                isSelected && cornerText == "考" -> if (isDark) AhmuColors.DangerRed else Color(0xFFFCA5A5)
                isSelected -> if (isDark) holidayAmber else Color(0xFFFDE68A)
                cornerText == "考" -> AhmuColors.DangerRed
                else -> holidayAmber
            }
            Text(
                text = cornerText,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = cornerColor,
                lineHeight = 9.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 3.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = summary.date.dayOfMonth.toString(),
                fontSize = 14.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                color = dayColor,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier.height(11.dp),
                contentAlignment = Alignment.Center
            ) {
                val fest = summary.festivalShortName
                when {
                    fest != null -> {
                        Text(
                            text = fest,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = when {
                                isSelected -> selectedFg.copy(alpha = 0.85f)
                                !summary.inSemester -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                else -> holidayAmber
                            },
                            lineHeight = 10.sp,
                            maxLines = 1
                        )
                    }
                    summary.courses.isNotEmpty() || summary.exams.isNotEmpty() || summary.customSchedules.isNotEmpty() -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (summary.courses.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) {
                                                if (isDark) accentBlue else Color(0xFF93C5FD)
                                            } else accentBlue
                                        )
                                )
                            }
                            if (summary.exams.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(AhmuColors.DangerRed)
                                )
                            }
                            if (summary.customSchedules.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayAgendaCard(
    summary: CalendarDaySummary,
    today: LocalDate,
    isDark: Boolean,
    accentBlue: Color,
    holidayAmber: Color,
    onAddSchedule: (LocalDate) -> Unit,
    onEditSchedule: (CustomScheduleItem) -> Unit,
    onDeleteSchedule: (Long) -> Unit
) {
    val wdLabel = when (summary.date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    val dateTitle = "${summary.date.monthValue}月${summary.date.dayOfMonth}日 $wdLabel"
    val todayTag = if (summary.date == today) " · 今天" else ""
    val weekTag = summary.teachingWeek?.let { "第${it}教学周" } ?: "非本学期教学周"

    val totalUnits = summary.courses.sumOf { (it.endUnit - it.startUnit + 1).coerceAtLeast(1) }
    val (statusLabel, statusBg, statusFg) = when (summary.kind) {
        CalendarDayKind.EXAM -> Triple(
            if (summary.courses.isNotEmpty()) "有考试 · 有课" else "有考试",
            AhmuColors.DangerRed.copy(alpha = if (isDark) 0.22f else 0.12f),
            if (isDark) Color(0xFFFCA5A5) else AhmuColors.DangerRed
        )
        CalendarDayKind.HAS_CLASS -> Triple(
            "有课 · 共${totalUnits}节",
            accentBlue.copy(alpha = if (isDark) 0.22f else 0.12f),
            if (isDark) Color(0xFF93C5FD) else accentBlue
        )
        CalendarDayKind.HOLIDAY -> Triple(
            "${summary.festivalFullName ?: "节假日"} · 不上课",
            holidayAmber.copy(alpha = if (isDark) 0.22f else 0.14f),
            holidayAmber
        )
        CalendarDayKind.WEEKEND_FREE -> Triple(
            "周末 · 不上课",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        CalendarDayKind.WEEKDAY_FREE -> Triple(
            "当天无课",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        CalendarDayKind.TEACHING_UNSYNCED -> Triple(
            "教学日",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        CalendarDayKind.OUTSIDE_TERM -> Triple(
            "非本学期",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$dateTitle$todayTag",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (summary.festivalFullName != null && summary.kind != CalendarDayKind.HOLIDAY) {
                        "$weekTag · ${summary.festivalFullName}"
                    } else {
                        weekTag
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val scheduleGreen = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheduleGreen.copy(alpha = if (isDark) 0.18f else 0.12f))
                    .clickable { onAddSchedule(summary.date) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "+ 日程",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheduleGreen
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusBg)
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Text(
                    text = statusLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusFg
                )
            }
        }

        if (summary.isSchoolHoliday && summary.courses.isNotEmpty()) {
            Text(
                text = "校历标注节假日，但课表显示当天仍有排课，请注意上课时间。",
                fontSize = 12.sp,
                color = holidayAmber
            )
        }

        if (summary.exams.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.exams.forEach { exam ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AhmuColors.DangerRed.copy(alpha = if (isDark) 0.14f else 0.07f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(AhmuColors.DangerRed)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${exam.courseName}（${exam.examTypeName.ifBlank { "考试" }}）",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val examPlace = CampusNameFormatter.normalize(exam.placeName).ifBlank { "考场待定" }
                            Text(
                                text = "${exam.timeStart}–${exam.timeEnd} · $examPlace",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (summary.courses.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.courses.forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isDark) Color.White.copy(alpha = 0.05f)
                                else Color(0xFF0F172A).copy(alpha = 0.035f)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(accentBlue)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.courseName,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val roomText = c.fullAddress.ifBlank { c.roomName.ifBlank { "地点待定" } }
                            Text(
                                text = "${c.startTime}–${c.endTime} · 第${c.startUnit}–${c.endUnit}节 · $roomText",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (summary.customSchedules.isNotEmpty()) {
            val scheduleGreen = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.customSchedules.forEach { sc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheduleGreen.copy(alpha = if (isDark) 0.14f else 0.08f))
                            .border(
                                width = 1.dp,
                                color = scheduleGreen.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onEditSchedule(sc) }
                            .padding(start = 10.dp, top = 7.dp, bottom = 7.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(scheduleGreen)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = sc.title,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = sc.tag.ifBlank { "日程" },
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheduleGreen,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(scheduleGreen.copy(alpha = 0.16f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            val timeText = if (sc.allDay) "全天" else sc.time.ifBlank { "全天" }
                            val placeText = if (sc.place.isNotBlank()) " · ${sc.place}" else ""
                            Text(
                                text = "$timeText$placeText",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { onDeleteSchedule(sc.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AhmuIcons.Trash,
                                contentDescription = "删除日程",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (summary.courses.isEmpty() && summary.exams.isEmpty() && summary.customSchedules.isEmpty()) {
            val emptyDesc = when (summary.kind) {
                CalendarDayKind.HOLIDAY -> "当天为${summary.festivalFullName ?: "学校节假日"}，全天不上课！快约上搭子出去玩～"
                CalendarDayKind.WEEKEND_FREE -> "周末无课也无考试，今天怎么开心怎么来～"
                CalendarDayKind.WEEKDAY_FREE -> "难得工作日全天无课，去觅食还是补个回笼觉？"
                CalendarDayKind.TEACHING_UNSYNCED -> "正在同步本月课表，稍等一下就能看到当天排课啦。"
                CalendarDayKind.OUTSIDE_TERM -> "不在本学期教学周里，放飞自我模式开启！"
                else -> "当天无安排。"
            }
            Text(
                text = emptyDesc,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyStateCard(text: String, isDark: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
            .padding(14.dp)
    ) {
        Text(text = text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 2.dp, start = 2.dp)
    )
}
