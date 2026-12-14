package com.haoan.ahmujw.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import java.time.DayOfWeek
import java.time.LocalDate

private sealed interface GridCellItem {
    data class Exam(val exam: ExamTaskItem) : GridCellItem
    data class Schedule(val schedule: CustomScheduleItem) : GridCellItem
    data class Course(val course: CourseScheduleItem) : GridCellItem
}

/**
 * 4x4 Home widget presenting a true time-axis weekly timetable grid with left period/time
 * labels (`1-2 / 08:30`, `3-4 / 10:10`, `5-7 / 14:00`, `8 / 16:30`, `晚 / 19:00`) and distinct
 * color blocks for courses, exams, and custom schedules.
 */
class WeekScheduleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        val openAction = WidgetDataLoader.openScheduleAction(context)
        provideContent {
            WeekScheduleWidgetContent(
                currentWeek = snapshot.currentWeek,
                weekCourses = snapshot.weekCourses,
                weekExams = snapshot.weekExams,
                weekSchedules = snapshot.weekSchedules,
                customBellPeriods = snapshot.customBellPeriods,
                showWeekend = snapshot.showWeekend,
                style = snapshot.style,
                onClickAction = openAction
            )
        }
    }
}

@Composable
private fun WeekScheduleWidgetContent(
    currentWeek: Int,
    weekCourses: List<CourseScheduleItem>,
    weekExams: List<ExamTaskItem>,
    weekSchedules: List<CustomScheduleItem>,
    customBellPeriods: List<BellPeriod>,
    showWeekend: Boolean,
    style: WidgetStyleConfig,
    onClickAction: Action
) {
    val palette = WidgetDataLoader.buildGlancePalette(style)
    val scale = style.fontScale.coerceIn(0.85f, 1.15f)
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val dayCount = if (showWeekend) 7 else 5
    val bands = WidgetDataLoader.resolveWeekGridBands(customBellPeriods)

    val coursesByDay = weekCourses.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }
    val examsByDay = weekExams.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }
    val schedulesByDay = weekSchedules.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }

    fun pickCellItem(dayNum: Int, bandIdx: Int): GridCellItem? {
        examsByDay[dayNum].orEmpty().firstOrNull { ex ->
            WidgetDataLoader.bandIndexForTime(ex.timeStart, false) == bandIdx
        }?.let { return GridCellItem.Exam(it) }

        coursesByDay[dayNum].orEmpty().firstOrNull { c ->
            val startBand = WidgetDataLoader.bandIndexForUnit(c.startUnit)
            val endBand = WidgetDataLoader.bandIndexForUnit(c.endUnit)
            bandIdx in startBand..endBand
        }?.let { return GridCellItem.Course(it) }

        schedulesByDay[dayNum].orEmpty().firstOrNull { sc ->
            WidgetDataLoader.bandIndexForTime(sc.time, sc.allDay) == bandIdx
        }?.let { return GridCellItem.Schedule(it) }

        return null
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.surfaceBg)
            .cornerRadius(style.cornerRadiusDp.dp)
            .clickable(onClickAction)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第 $currentWeek 周 · 课表与日程",
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (13f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            val extra = buildString {
                if (weekExams.isNotEmpty()) append("考试${weekExams.size}")
                if (weekSchedules.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append("日程${weekSchedules.size}")
                }
            }
            Text(
                text = if (extra.isNotEmpty()) "${weekCourses.size}课 · $extra" else "本周共 ${weekCourses.size} 门次",
                style = TextStyle(color = palette.secondaryText, fontSize = (10f * scale).sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Day header row with left time-axis column header
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier.width(30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "节/时",
                    style = TextStyle(color = palette.secondaryText, fontSize = (8.5f * scale).sp)
                )
            }
            (1..dayCount).forEach { dayNum ->
                val date = monday.plusDays((dayNum - 1).toLong())
                val isToday = date == today
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayLabels[dayNum - 1],
                        style = TextStyle(
                            color = if (isToday) palette.blueAccent else palette.secondaryText,
                            fontSize = (10f * scale).sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        // 5 evenly proportioned time-slot rows so courses sit cleanly at their real times
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            bands.forEachIndexed { bandIdx, (unitLabel, timeStr) ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier.width(30.dp).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = unitLabel,
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = (8.5f * scale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = timeStr,
                            style = TextStyle(
                                color = palette.secondaryText,
                                fontSize = (7.2f * scale).sp
                            )
                        )
                    }

                    (1..dayCount).forEach { dayNum ->
                        val cell = pickCellItem(dayNum, bandIdx)
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .padding(1.5.dp)
                        ) {
                            when (cell) {
                                null -> Spacer(modifier = GlanceModifier.fillMaxSize())
                                is GridCellItem.Exam -> {
                                    Column(
                                        modifier = GlanceModifier
                                            .fillMaxSize()
                                            .background(palette.examTintBg)
                                            .cornerRadius(6.dp)
                                            .padding(horizontal = 3.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "考·${cell.exam.courseName}",
                                            maxLines = 2,
                                            style = TextStyle(
                                                color = palette.examAccent,
                                                fontSize = (8.5f * scale).sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        if (cell.exam.placeName.isNotBlank()) {
                                            Text(
                                                text = cell.exam.placeName,
                                                maxLines = 1,
                                                style = TextStyle(color = palette.secondaryText, fontSize = (7.5f * scale).sp)
                                            )
                                        }
                                    }
                                }
                                is GridCellItem.Schedule -> {
                                    Column(
                                        modifier = GlanceModifier
                                            .fillMaxSize()
                                            .background(palette.scheduleTintBg)
                                            .cornerRadius(6.dp)
                                            .padding(horizontal = 3.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "日程·${cell.schedule.title}",
                                            maxLines = 2,
                                            style = TextStyle(
                                                color = palette.scheduleAccent,
                                                fontSize = (8.5f * scale).sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = if (cell.schedule.allDay) "全天" else cell.schedule.time,
                                            maxLines = 1,
                                            style = TextStyle(color = palette.secondaryText, fontSize = (7.5f * scale).sp)
                                        )
                                    }
                                }
                                is GridCellItem.Course -> {
                                    Column(
                                        modifier = GlanceModifier
                                            .fillMaxSize()
                                            .background(WidgetDataLoader.courseBlockProvider(cell.course.courseName, style))
                                            .cornerRadius(6.dp)
                                            .padding(horizontal = 3.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = cell.course.courseName,
                                            maxLines = 2,
                                            style = TextStyle(
                                                color = palette.primaryText,
                                                fontSize = (8.5f * scale).sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                        if (cell.course.roomName.isNotBlank()) {
                                            Text(
                                                text = cell.course.roomName,
                                                maxLines = 1,
                                                style = TextStyle(color = palette.secondaryText, fontSize = (7.5f * scale).sp)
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

class WeekScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekScheduleWidget()
}
