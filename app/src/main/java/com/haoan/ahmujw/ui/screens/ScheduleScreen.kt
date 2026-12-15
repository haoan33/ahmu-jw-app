package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.ahmuOrientationGlide
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.haoan.ahmujw.ui.theme.WallpaperInkProfile
import com.haoan.ahmujw.ui.theme.adaptiveTextScrim
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class OpaqueBlockColors(
    val background: Color,
    val titleColor: Color,
    val subColor: Color
)

private fun opaqueBlockPalette(courseName: String, isDark: Boolean): OpaqueBlockColors {
    val idx = (courseName.hashCode() and 0x7FFFFFFF) % 6
    return if (isDark) {
        val bgs = listOf(
            Color(0xFF1E3A8A),
            Color(0xFF115E59),
            Color(0xFF92400E),
            Color(0xFF5B21B6),
            Color(0xFF9D174D),
            Color(0xFF065F46)
        )
        OpaqueBlockColors(
            background = bgs[idx],
            titleColor = Color.White,
            subColor = Color.White.copy(alpha = 0.88f)
        )
    } else {
        val bgs = listOf(
            Color(0xFFDBEAFE),
            Color(0xFFCCFBF1),
            Color(0xFFFEF3C7),
            Color(0xFFEDE9FE),
            Color(0xFFFCE7F3),
            Color(0xFFD1FAE5)
        )
        val inks = listOf(
            Color(0xFF1E3A8A),
            Color(0xFF134E4A),
            Color(0xFF78350F),
            Color(0xFF4C1D95),
            Color(0xFF831843),
            Color(0xFF064E3B)
        )
        OpaqueBlockColors(
            background = bgs[idx],
            titleColor = inks[idx],
            subColor = inks[idx].copy(alpha = 0.85f)
        )
    }
}

@Composable
fun ScheduleScreen(
    preferences: AppPreferences,
    currentSemester: SemesterInfo?,
    selectedWeek: Int,
    observeWeekCourses: (Int) -> Flow<List<CourseScheduleItem>>,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    inkProfile: WallpaperInkProfile,
    onSelectWeek: (Int) -> Unit,
    onOpenWeekPopup: (anchorBounds: Rect?, selectedWeek: Int) -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current
    var inspectedCourse by remember { mutableStateOf<CourseScheduleItem?>(null) }
    var weekTriggerBounds by remember { mutableStateOf<Rect?>(null) }

    val pagerState = rememberPagerState(
        initialPage = (selectedWeek - 1).coerceIn(0, 24),
        pageCount = { 25 }
    )
    val latestSelectedWeek by rememberUpdatedState(selectedWeek)

    // Ensure the currently displayed week is always synced when opening Schedule tab
    LaunchedEffect(currentSemester?.id) {
        if (currentSemester != null) {
            onSelectWeek(latestSelectedWeek)
        }
    }

    // Sync user swipes -> ViewModel selectedWeek (uses latestSelectedWeek so swiping back to initial week still triggers)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + 1 }
            .distinctUntilChanged()
            .collect { week ->
                if (week != latestSelectedWeek) {
                    onSelectWeek(week)
                }
            }
    }

    // Sync programmatic week picker selection -> smooth animated pager scroll
    LaunchedEffect(selectedWeek) {
        val targetPage = (selectedWeek - 1).coerceIn(0, 24)
        if (pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    val dayCount = if (preferences.showWeekend) 7 else 5
    val unitCount = preferences.dailyUnits.coerceIn(10, 14)
    val bellPeriods = remember(preferences.customBellPeriods, unitCount) {
        val resolved = BellScheduleDefaults.resolvePeriods(preferences.customBellPeriods)
        if (unitCount <= resolved.size) resolved.take(unitCount)
        else resolved + BellScheduleDefaults.Bell14Fallback
    }
    val today = remember { LocalDate.now() }

    val leftInk = inkProfile.topLeft
    val rightInk = inkProfile.topRight
    val weekRowInk = inkProfile.scheduleWeekRow
    val axisInk = inkProfile.scheduleLeftAxis

    val headerTextColor = leftInk.primaryColor
    val headerShadow = leftInk.shadow
    val weekHeaderColor = weekRowInk.primaryColor
    val weekSubColor = weekRowInk.secondaryColor
    val weekShadow = weekRowInk.shadow
    val axisPrimaryColor = axisInk.primaryColor
    val axisSecondaryColor = axisInk.secondaryColor
    val axisShadow = axisInk.shadow
    val gridLineColor = when {
        weekRowInk.isLightInk -> Color.White.copy(alpha = 0.14f)
        preferences.useCustomBg -> Color.Black.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.06f)
    }

    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M/d") }
    val scrollState = rememberScrollState()
    val axisWidthDp = when {
        metrics.isTabletLandscape -> 48.dp
        metrics.isPhoneLandscape -> 44.dp
        else -> 38.dp
    }
    val railEndPad = if (metrics.isLandscape) metrics.navRailReservedEndDp + 6.dp else 6.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .then(if (metrics.isLandscape) Modifier.displayCutoutPadding() else Modifier)
            .padding(top = if (metrics.isPhoneLandscape) 8.dp else 14.dp)
    ) {
        val semDesc = currentSemester?.let { "${it.year} 第${it.termNumber}学期" } ?: "当前学期"
        if (metrics.isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = metrics.navRailReservedEndDp + 16.dp)
                    .ahmuOrientationGlide("sched_head"),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "第 ${pagerState.currentPage + 1} 周课表 ▾",
                    style = TextStyle(
                        fontSize = if (metrics.isPhoneLandscape) 26.sp else 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = headerTextColor,
                        shadow = headerShadow
                    ),
                    modifier = Modifier
                        .adaptiveTextScrim(leftInk)
                        .onGloballyPositioned { weekTriggerBounds = it.boundsInRoot() }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenWeekPopup(weekTriggerBounds, selectedWeek) }
                )
                Text(
                    text = "$semDesc · $unitCount 节制 · 本周也要元气满满 ✨",
                    style = TextStyle(
                        fontSize = if (metrics.isPhoneLandscape) 12.5.sp else 14.sp,
                        color = rightInk.secondaryColor,
                        shadow = rightInk.shadow
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.adaptiveTextScrim(rightInk)
                )
            }
        } else {
            // Aligned with Today/Grades/Mine header (top = 14.dp, horizontal = 16.dp) with no rounded clip cutting off text
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .adaptiveTextScrim(leftInk)
                    .ahmuOrientationGlide("sched_head")
                    .onGloballyPositioned { weekTriggerBounds = it.boundsInRoot() }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onOpenWeekPopup(weekTriggerBounds, selectedWeek) }
            ) {
                Text(
                    text = "第 ${pagerState.currentPage + 1} 周课表 ▾",
                    style = TextStyle(
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = headerTextColor,
                        shadow = headerShadow
                    )
                )
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = "$semDesc · $unitCount 节制 · 本周也要元气满满 ✨",
                    style = TextStyle(
                        fontSize = 13.sp,
                        color = leftInk.secondaryColor,
                        shadow = headerShadow
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(if (metrics.isPhoneLandscape) 6.dp else 10.dp))

        // HorizontalPager for native finger-following left/right week swipe animation
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .ahmuOrientationGlide("sched_board")
        ) { page ->
            val pageWeek = page + 1
            val weekFlow = remember(pageWeek) { observeWeekCourses(pageWeek) }
            val pageCourses by weekFlow.collectAsState(initial = emptyList())
            val weekRange = remember(currentSemester, pageWeek, today) {
                currentSemester?.let { ScheduleCalculator.weekDateRange(it.startDate, pageWeek) }
                    ?: (today.with(DayOfWeek.MONDAY).plusWeeks((pageWeek - 1).toLong()) to
                        today.with(DayOfWeek.SUNDAY).plusWeeks((pageWeek - 1).toLong()))
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Weekday Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = axisWidthDp, end = railEndPad)
                ) {
                    (0 until dayCount).forEach { idx ->
                        val date = weekRange.first.plusDays(idx.toLong())
                        val isToday = date == today
                        if (metrics.isLandscape) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isToday) AhmuColors.AccentBlue else Color.Transparent)
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dayNames[idx],
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isToday) Color.White else weekHeaderColor,
                                        shadow = if (isToday) null else weekShadow
                                    )
                                )
                                Text(
                                    text = date.format(dateFormatter),
                                    style = TextStyle(
                                        fontSize = 10.5.sp,
                                        color = if (isToday) Color.White.copy(alpha = 0.9f) else weekSubColor,
                                        shadow = if (isToday) null else weekShadow
                                    )
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isToday) AhmuColors.AccentBlue else Color.Transparent)
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayNames[idx],
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isToday) Color.White else weekHeaderColor,
                                        shadow = if (isToday) null else weekShadow
                                    )
                                )
                                Text(
                                    text = date.format(dateFormatter),
                                    style = TextStyle(
                                        fontSize = 10.sp,
                                        color = if (isToday) Color.White.copy(alpha = 0.9f) else weekSubColor,
                                        shadow = if (isToday) null else weekShadow
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Timetable Grid
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val unitHeightDp = when {
                        metrics.isTabletLandscape -> maxOf(72.dp, maxHeight / unitCount)
                        metrics.isPhoneLandscape -> maxOf(54.dp, maxHeight / unitCount)
                        else -> 56.dp
                    }
                    val totalHeight = unitHeightDp * unitCount
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                bottom = if (metrics.isLandscape) 14.dp else 112.dp,
                                end = railEndPad
                            )
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                            // Time Axis
                            Column(modifier = Modifier.width(axisWidthDp).height(totalHeight)) {
                                bellPeriods.forEach { period ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(unitHeightDp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "${period.unit}",
                                            maxLines = 1,
                                            softWrap = false,
                                            style = TextStyle(
                                                fontSize = if (metrics.isTabletLandscape) 12.sp else 11.sp,
                                                lineHeight = if (metrics.isTabletLandscape) 14.sp else 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = axisPrimaryColor,
                                                shadow = axisShadow
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = period.startTime,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = TextStyle(
                                                fontSize = if (metrics.isTabletLandscape) 9.5.sp else 8.5.sp,
                                                lineHeight = if (metrics.isTabletLandscape) 11.sp else 10.sp,
                                                color = axisSecondaryColor,
                                                shadow = axisShadow
                                            )
                                        )
                                        Text(
                                            text = period.endTime,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = TextStyle(
                                                fontSize = if (metrics.isTabletLandscape) 9.5.sp else 8.5.sp,
                                                lineHeight = if (metrics.isTabletLandscape) 11.sp else 10.sp,
                                                color = axisSecondaryColor.copy(alpha = axisSecondaryColor.alpha * 0.78f),
                                                shadow = axisShadow
                                            )
                                        )
                                    }
                                }
                            }

                            // Columns + Opaque Course Blocks
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(totalHeight)
                            ) {
                                val colWidth = maxWidth / dayCount

                                Column(modifier = Modifier.fillMaxSize()) {
                                    repeat(unitCount) {
                                        Spacer(modifier = Modifier.height(unitHeightDp - 0.5.dp))
                                        HorizontalDivider(thickness = 0.5.dp, color = gridLineColor)
                                    }
                                }

                                pageCourses.forEach { course ->
                                    val parsedDate = runCatching { LocalDate.parse(course.date) }.getOrNull() ?: return@forEach
                                    val dayIndex = parsedDate.dayOfWeek.value - 1
                                    if (dayIndex !in 0 until dayCount) return@forEach

                                    val startU = course.startUnit.coerceIn(1, unitCount)
                                    val endU = course.endUnit.coerceIn(startU, unitCount)
                                    val span = (endU - startU + 1).coerceAtLeast(1)

                                    val colors = opaqueBlockPalette(course.courseName, isDark)
                                    val blockGap = if (metrics.isTabletLandscape) 4.dp else 3.dp
                                    val blockHeight = unitHeightDp * span - blockGap
                                    val topOffset = unitHeightDp * (startU - 1) + blockGap / 2
                                    val leftOffset = colWidth * dayIndex + blockGap / 2

                                    // Generous line limits so tall blocks never truncate full names/rooms/teachers
                                    val maxTitleLines = when (span) {
                                        1 -> 2
                                        2 -> 6
                                        3 -> 8
                                        else -> 11
                                    }

                                    Column(
                                        modifier = Modifier
                                            .offset(x = leftOffset, y = topOffset)
                                            .width(colWidth - blockGap)
                                            .height(blockHeight)
                                            .softBoxShadow(
                                                shape = RoundedCornerShape(if (metrics.isTabletLandscape) 12.dp else 10.dp),
                                                blurRadius = 8.dp,
                                                offsetY = 2.dp,
                                                color = if (isDark) Color.Black.copy(alpha = 0.25f) else Color(0xFF0F172A).copy(alpha = 0.05f)
                                            )
                                            .clip(RoundedCornerShape(if (metrics.isTabletLandscape) 12.dp else 10.dp))
                                            .background(colors.background)
                                            .clickable { inspectedCourse = course }
                                            .padding(
                                                horizontal = if (metrics.isTabletLandscape) 7.dp else 3.5.dp,
                                                vertical = if (metrics.isTabletLandscape) 7.dp else 4.dp
                                            ),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = course.courseName,
                                            fontSize = if (metrics.isTabletLandscape) 12.sp else 10.sp,
                                            lineHeight = if (metrics.isTabletLandscape) 15.sp else 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.titleColor,
                                            maxLines = maxTitleLines,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(if (metrics.isTabletLandscape) 2.dp else 0.dp)) {
                                            if (course.roomName.isNotBlank()) {
                                                Text(
                                                    text = "@${course.roomName}",
                                                    fontSize = if (metrics.isTabletLandscape) 10.sp else 8.5.sp,
                                                    lineHeight = if (metrics.isTabletLandscape) 12.5.sp else 10.sp,
                                                    color = colors.subColor,
                                                    maxLines = if (span >= 2) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (course.teacherNames.isNotEmpty() && span >= 2) {
                                                Text(
                                                    text = course.teacherNames.joinToString("·"),
                                                    fontSize = if (metrics.isTabletLandscape) 10.sp else 8.5.sp,
                                                    lineHeight = if (metrics.isTabletLandscape) 12.5.sp else 10.sp,
                                                    color = colors.subColor,
                                                    maxLines = if (span >= 3) 2 else 1,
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
    }

    inspectedCourse?.let { course ->
        CourseDetailBottomSheet(
            course = course,
            isDark = isDark,
            onDismiss = { inspectedCourse = null }
        )
    }
}

private val BellScheduleDefaults.Bell14Fallback: List<BellPeriod>
    get() = listOf(BellPeriod(14, "23:10", "23:50"))

@Composable
fun CourseDetailBottomSheet(
    course: CourseScheduleItem,
    isDark: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    onDismiss: () -> Unit
) {
    com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismiss ->
        val unitPill = buildString {
            append("第 ${course.startUnit}")
            if (course.endUnit > course.startUnit) append("–${course.endUnit}")
            append(" 节")
            if (course.startTime.isNotBlank() && course.endTime.isNotBlank()) {
                append(" · ${course.startTime}–${course.endTime}")
            }
        }
        com.haoan.ahmujw.ui.components.SheetHighlightPill(text = unitPill, isDark = isDark)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = course.courseName,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DetailKeyValueRow("上课地点", course.fullAddress.ifBlank { course.roomName.ifBlank { "待定" } })
            DetailKeyValueRow("授课教师", course.teacherNames.joinToString("、").ifBlank { "待定" })
            if (course.weeksText.isNotBlank()) {
                DetailKeyValueRow("教学周次", course.weeksText)
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        com.haoan.ahmujw.ui.components.SheetPrimaryActionButton(
            text = "收起",
            isDark = isDark,
            onClick = dismiss
        )
    }
}

@Composable
internal fun DetailKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(82.dp)
        )
        Text(
            text = value,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End
        )
    }
}
