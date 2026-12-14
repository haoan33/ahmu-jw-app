package com.haoan.ahmujw.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 4x4 Home widget presenting the full weekly overview with distinct color blocks for
 * courses, exams (red tint), and custom schedules (emerald tint).
 */
class WeekScheduleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        provideContent {
            WeekScheduleWidgetContent(
                currentWeek = snapshot.currentWeek,
                weekCourses = snapshot.weekCourses,
                weekExams = snapshot.weekExams,
                weekSchedules = snapshot.weekSchedules,
                showWeekend = snapshot.showWeekend,
                style = snapshot.style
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
    showWeekend: Boolean,
    style: WidgetStyleConfig
) {
    val palette = WidgetDataLoader.buildGlancePalette(style)
    val scale = style.fontScale.coerceIn(0.85f, 1.2f)
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val dayCount = if (showWeekend) 7 else 5

    val coursesGrouped = weekCourses.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }
    val examsGrouped = weekExams.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }
    val schedulesGrouped = weekSchedules.groupBy { item ->
        runCatching { LocalDate.parse(item.date.take(10)).dayOfWeek.value }.getOrDefault(1)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.surfaceBg)
            .cornerRadius(style.cornerRadiusDp.dp)
            .clickable(actionStartActivity<MainActivity>())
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

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxSize()
        ) {
            (1..dayCount).forEach { dayNum ->
                val date = monday.plusDays((dayNum - 1).toLong())
                val isToday = date == today
                val dayExams = examsGrouped[dayNum].orEmpty()
                val dayCourses = coursesGrouped[dayNum].orEmpty().sortedBy { it.startUnit }
                val daySchedules = schedulesGrouped[dayNum].orEmpty()

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayLabels[dayNum - 1],
                        style = TextStyle(
                            color = if (isToday) palette.blueAccent else palette.secondaryText,
                            fontSize = (10f * scale).sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))

                    var shown = 0
                    dayExams.forEach { ex ->
                        if (shown < 4) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(palette.examTintBg)
                                    .cornerRadius(6.dp)
                                    .padding(horizontal = 3.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "考·${ex.courseName}",
                                    maxLines = 2,
                                    style = TextStyle(
                                        color = palette.examAccent,
                                        fontSize = (9f * scale).sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                if (ex.placeName.isNotBlank()) {
                                    Text(
                                        text = ex.placeName,
                                        maxLines = 1,
                                        style = TextStyle(color = palette.secondaryText, fontSize = (8f * scale).sp)
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            shown++
                        }
                    }

                    dayCourses.forEach { course ->
                        if (shown < 4) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(WidgetDataLoader.courseBlockProvider(course.courseName, style))
                                    .cornerRadius(6.dp)
                                    .padding(horizontal = 3.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = course.courseName,
                                    maxLines = 2,
                                    style = TextStyle(
                                        color = palette.primaryText,
                                        fontSize = (9f * scale).sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                if (course.roomName.isNotBlank()) {
                                    Text(
                                        text = course.roomName,
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = palette.secondaryText,
                                            fontSize = (8f * scale).sp
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            shown++
                        }
                    }

                    daySchedules.forEach { sch ->
                        if (shown < 4) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(palette.scheduleTintBg)
                                    .cornerRadius(6.dp)
                                    .padding(horizontal = 3.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "日程·${sch.title}",
                                    maxLines = 2,
                                    style = TextStyle(
                                        color = palette.scheduleAccent,
                                        fontSize = (9f * scale).sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = if (sch.allDay) "全天" else sch.time,
                                    maxLines = 1,
                                    style = TextStyle(color = palette.secondaryText, fontSize = (8f * scale).sp)
                                )
                            }
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            shown++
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
