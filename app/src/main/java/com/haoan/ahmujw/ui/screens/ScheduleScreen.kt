package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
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
    weekCourses: List<CourseScheduleItem>,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    hasWallpaperOnPage: Boolean,
    preferLightHeaderInk: Boolean,
    onSelectWeek: (Int) -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    var showWeekPicker by remember { mutableStateOf(false) }
    var inspectedCourse by remember { mutableStateOf<CourseScheduleItem?>(null) }

    val dayCount = if (preferences.showWeekend) 7 else 5
    val unitCount = preferences.dailyUnits.coerceIn(10, 14)
    val bellPeriods = remember(preferences.customBellPeriods, unitCount) {
        val resolved = BellScheduleDefaults.resolvePeriods(preferences.customBellPeriods)
        if (unitCount <= resolved.size) resolved.take(unitCount)
        else resolved + BellScheduleDefaults.Bell14Fallback
    }
    val today = remember { LocalDate.now() }
    val weekRange = remember(currentSemester, selectedWeek, today) {
        currentSemester?.let { ScheduleCalculator.weekDateRange(it.startDate, selectedWeek) }
            ?: (today.with(DayOfWeek.MONDAY) to today.with(DayOfWeek.SUNDAY))
    }

    // Ensure high legibility over dark mode & custom backgrounds
    val lightInkOverDarkOrWallpaper = preferLightHeaderInk
    val headerTextColor = if (lightInkOverDarkOrWallpaper) Color.White else AhmuColors.LightInk
    val axisTextColor = if (lightInkOverDarkOrWallpaper) Color.White.copy(alpha = 0.88f) else AhmuColors.LightInkSecondary
    val gridLineColor = if (lightInkOverDarkOrWallpaper) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.06f)
    val headerShadow = if (preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    } else null

    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M/d") }
    val scrollState = rememberScrollState()
    val unitHeightDp = 52.dp
    val axisWidthDp = 38.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 10.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showWeekPicker = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "第 $selectedWeek 周课表 ▾",
                    style = TextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerTextColor,
                        shadow = headerShadow
                    )
                )
                val semDesc = currentSemester?.let { "${it.year} 第${it.termNumber}学期" } ?: "当前学期"
                Text(
                    text = "$semDesc · $unitCount 节制",
                    style = TextStyle(
                        fontSize = 12.sp,
                        color = axisTextColor,
                        shadow = headerShadow
                    )
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            GlassCard(
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "‹",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = selectedWeek > 1) { onSelectWeek(selectedWeek - 1) }
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                    Text(
                        text = "本周",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                val curr = ScheduleCalculator.computeTeachingWeek(currentSemester, LocalDate.now()) ?: 1
                                onSelectWeek(curr)
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(
                        text = "›",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = selectedWeek < 25) { onSelectWeek(selectedWeek + 1) }
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Weekday Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = axisWidthDp, end = 6.dp)
        ) {
            (0 until dayCount).forEach { idx ->
                val date = weekRange.first.plusDays(idx.toLong())
                val isToday = date == today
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
                            color = if (isToday) Color.White else headerTextColor,
                            shadow = if (isToday) null else headerShadow
                        )
                    )
                    Text(
                        text = date.format(dateFormatter),
                        style = TextStyle(
                            fontSize = 10.sp,
                            color = if (isToday) Color.White.copy(alpha = 0.9f) else axisTextColor,
                            shadow = if (isToday) null else headerShadow
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Timetable Grid
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 112.dp, end = 6.dp)
        ) {
            val totalHeight = unitHeightDp * unitCount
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
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = headerTextColor,
                                    shadow = headerShadow
                                )
                            )
                            Text(
                                text = period.startTime,
                                style = TextStyle(
                                    fontSize = 8.5.sp,
                                    color = axisTextColor,
                                    shadow = headerShadow
                                )
                            )
                        }
                    }
                }

                // Columns + Course Blocks
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(totalHeight)
                ) {
                    val colWidth = maxWidth / dayCount

                    // Subtle horizontal period dividers
                    Column(modifier = Modifier.fillMaxSize()) {
                        repeat(unitCount) {
                            Spacer(modifier = Modifier.height(unitHeightDp - 0.5.dp))
                            HorizontalDivider(thickness = 0.5.dp, color = gridLineColor)
                        }
                    }

                    // Opaque course blocks
                    weekCourses.forEach { course ->
                        val parsedDate = runCatching { LocalDate.parse(course.date) }.getOrNull() ?: return@forEach
                        val dayIndex = parsedDate.dayOfWeek.value - 1
                        if (dayIndex !in 0 until dayCount) return@forEach

                        val startU = course.startUnit.coerceIn(1, unitCount)
                        val endU = course.endUnit.coerceIn(startU, unitCount)
                        val span = (endU - startU + 1).coerceAtLeast(1)

                        val colors = opaqueBlockPalette(course.courseName, isDark)
                        val blockHeight = unitHeightDp * span - 3.dp
                        val topOffset = unitHeightDp * (startU - 1) + 1.5.dp
                        val leftOffset = colWidth * dayIndex + 1.5.dp

                        Column(
                            modifier = Modifier
                                .offset(x = leftOffset, y = topOffset)
                                .width(colWidth - 3.dp)
                                .height(blockHeight)
                                .shadow(2.dp, RoundedCornerShape(10.dp), clip = false)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background) // Strictly opaque for readability over wallpaper
                                .clickable { inspectedCourse = course }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = course.courseName,
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.titleColor,
                                maxLines = if (span >= 2) 3 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Column {
                                if (course.roomName.isNotBlank()) {
                                    Text(
                                        text = "@${course.roomName}",
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp,
                                        color = colors.subColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (course.teacherNames.isNotEmpty() && span >= 2) {
                                    Text(
                                        text = course.teacherNames.joinToString("·"),
                                        fontSize = 8.5.sp,
                                        lineHeight = 10.sp,
                                        color = colors.subColor,
                                        maxLines = 1,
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

    if (showWeekPicker) {
        val currentTeachingWeek = remember(currentSemester) {
            ScheduleCalculator.computeTeachingWeek(currentSemester, LocalDate.now())
        }
        Dialog(onDismissRequest = { showWeekPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(28.dp), clip = false)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择教学周",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (currentTeachingWeek != null) {
                        Text(
                            text = "当前第 $currentTeachingWeek 周",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                val rows = (1..20).chunked(4)
                rows.forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowWeeks.forEach { w ->
                            val isSelected = w == selectedWeek
                            val isCurr = w == currentTeachingWeek
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isCurr -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        }
                                    )
                                    .clickable {
                                        showWeekPicker = false
                                        onSelectWeek(w)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "第${w}周",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected || isCurr) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isSelected -> Color.White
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

    inspectedCourse?.let { course ->
        CourseDetailBottomSheet(
            course = course,
            onDismiss = { inspectedCourse = null }
        )
    }
}

private val BellScheduleDefaults.Bell14Fallback: List<com.haoan.ahmujw.domain.model.BellPeriod>
    get() = listOf(com.haoan.ahmujw.domain.model.BellPeriod(14, "23:10", "23:50"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailBottomSheet(
    course: CourseScheduleItem,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 10.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = course.courseName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            DetailKeyValueRow("授课教师", course.teacherNames.joinToString("、").ifBlank { "待定" })
            DetailKeyValueRow("上课时间", "${course.date} · 第 ${course.startUnit}-${course.endUnit} 节 (${course.startTime}–${course.endTime})")
            DetailKeyValueRow("上课地点", course.fullAddress.ifBlank { course.roomName.ifBlank { "待定" } })
            if (course.weeksText.isNotBlank()) {
                DetailKeyValueRow("周次分布", course.weeksText)
            }
            if (course.courseCode.isNotBlank()) {
                DetailKeyValueRow("课程代码", "${course.courseCode}  ${course.lessonNo}".trim())
            }
        }
    }
}

@Composable
internal fun DetailKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(82.dp)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start
        )
    }
}
