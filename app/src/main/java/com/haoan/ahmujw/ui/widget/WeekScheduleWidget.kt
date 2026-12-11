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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 4x4 Home widget presenting the full 7-day weekly timetable overview.
 */
class WeekScheduleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        provideContent {
            WeekScheduleWidgetContent(
                currentWeek = snapshot.currentWeek,
                weekCourses = snapshot.weekCourses
            )
        }
    }
}

@Composable
private fun WeekScheduleWidgetContent(
    currentWeek: Int,
    weekCourses: List<CourseScheduleItem>
) {
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val grouped = weekCourses.groupBy { item ->
        runCatching { LocalDate.parse(item.date).dayOfWeek.value }.getOrDefault(1)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetDataLoader.surfaceBg)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第 $currentWeek 周课表",
                style = TextStyle(
                    color = WidgetDataLoader.primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "本周共 ${weekCourses.size} 门次",
                style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 10.sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxSize()
        ) {
            (1..7).forEach { dayNum ->
                val date = monday.plusDays((dayNum - 1).toLong())
                val isToday = date == today
                val dayItems = grouped[dayNum].orEmpty().sortedBy { it.startUnit }.take(4)

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayLabels[dayNum - 1],
                        style = TextStyle(
                            color = if (isToday) WidgetDataLoader.blueAccent else WidgetDataLoader.secondaryText,
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))

                    dayItems.forEach { course ->
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(WidgetDataLoader.courseBlockProvider(course.courseName))
                                .cornerRadius(6.dp)
                                .padding(horizontal = 3.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = course.courseName,
                                maxLines = 2,
                                style = TextStyle(
                                    color = WidgetDataLoader.primaryText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            if (course.roomName.isNotBlank()) {
                                Text(
                                    text = course.roomName,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = WidgetDataLoader.secondaryText,
                                        fontSize = 8.sp
                                    )
                                )
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(3.dp))
                    }
                }
            }
        }
    }
}

class WeekScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekScheduleWidget()
}
