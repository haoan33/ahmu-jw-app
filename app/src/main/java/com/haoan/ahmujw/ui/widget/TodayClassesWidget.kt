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
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import java.time.LocalTime

/**
 * 4x2 Home widget featuring left vertical-stripe class cards and a bottom-left upcoming exam reminder.
 */
class TodayClassesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        provideContent {
            TodayClassesWidgetContent(
                currentWeek = snapshot.currentWeek,
                todayCourses = snapshot.todayCourses,
                upcomingExam = snapshot.upcomingExam,
                upcomingExamDaysLeft = snapshot.upcomingExamDaysLeft
            )
        }
    }
}

@Composable
private fun TodayClassesWidgetContent(
    currentWeek: Int,
    todayCourses: List<CourseScheduleItem>,
    upcomingExam: ExamTaskItem?,
    upcomingExamDaysLeft: Long?
) {
    val nowTime = LocalTime.now()
    val visibleCourses = todayCourses
        .sortedBy { it.startTime }
        .take(3)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetDataLoader.surfaceBg)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "今日课程 · 第 $currentWeek 周",
                style = TextStyle(
                    color = WidgetDataLoader.primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${todayCourses.size} 节",
                style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 11.sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (visibleCourses.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "今天没有安排课程，好好休息一下",
                    style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 12.sp)
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                visibleCourses.forEachIndexed { idx, course ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.height(5.dp))
                    StripeCourseRow(course = course, nowTime = nowTime)
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val examSummary = if (upcomingExam != null && upcomingExamDaysLeft != null) {
                val daysStr = if (upcomingExamDaysLeft == 0L) "今天" else "${upcomingExamDaysLeft}天后"
                "近期考试：${upcomingExam.courseName} · $daysStr"
            } else {
                "近期暂无待考安排"
            }
            Text(
                text = examSummary,
                maxLines = 1,
                style = TextStyle(
                    color = if (upcomingExam != null) WidgetDataLoader.examWarningText else WidgetDataLoader.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun StripeCourseRow(course: CourseScheduleItem, nowTime: LocalTime) {
    val start = runCatching { LocalTime.parse(course.startTime.trim()) }.getOrNull()
    val end = runCatching { LocalTime.parse(course.endTime.trim()) }.getOrNull()
    val statusText = when {
        start != null && end != null && !nowTime.isBefore(start) && nowTime.isBefore(end) -> "上课中"
        end != null && !nowTime.isBefore(end) -> "已结"
        else -> "待上"
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetDataLoader.subtleBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(24.dp)
                .cornerRadius(2.dp)
                .background(WidgetDataLoader.accentColor(course.courseName))
        ) {}
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = course.courseName,
                maxLines = 1,
                style = TextStyle(
                    color = WidgetDataLoader.primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val teacherStr = course.teacherNames.firstOrNull()?.let { " · $it" }.orEmpty()
            Text(
                text = "${course.startTime}–${course.endTime} · ${course.roomName}$teacherStr",
                maxLines = 1,
                style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 10.sp)
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = statusText,
            style = TextStyle(
                color = if (statusText == "已结") WidgetDataLoader.secondaryText else WidgetDataLoader.blueAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

class TodayClassesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayClassesWidget()
}
