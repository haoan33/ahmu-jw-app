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
import com.haoan.ahmujw.domain.schedule.NextOrCurrentCourse
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import java.time.LocalDateTime

/**
 * 2x2 Home widget displaying the current/next class, room, teacher, and remaining count today.
 */
class NextClassWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        val now = LocalDateTime.now()
        val nextOrCurrent = ScheduleCalculator.findCurrentOrNextCourse(snapshot.todayCourses, now)
        val remainingCount = snapshot.todayCourses.count { c ->
            val end = c.endTime.trim()
            end >= "%02d:%02d".format(now.hour, now.minute)
        }

        provideContent {
            NextClassWidgetContent(
                currentWeek = snapshot.currentWeek,
                target = nextOrCurrent,
                remainingCount = remainingCount
            )
        }
    }
}

@Composable
private fun NextClassWidgetContent(
    currentWeek: Int,
    target: NextOrCurrentCourse?,
    remainingCount: Int
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetDataLoader.surfaceBg)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第 $currentWeek 周",
                style = TextStyle(
                    color = WidgetDataLoader.blueAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (target != null) {
                val badgeText = if (target.isOngoing) "上课中" else "${target.minutesUntilBoundary}分后"
                Text(
                    text = badgeText,
                    style = TextStyle(
                        color = WidgetDataLoader.blueAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (target == null) {
            Text(
                text = "今日课程已结束",
                style = TextStyle(
                    color = WidgetDataLoader.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "暂无待上课程",
                style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 12.sp)
            )
        } else {
            val course = target.course
            Text(
                text = course.courseName,
                maxLines = 2,
                style = TextStyle(
                    color = WidgetDataLoader.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = "${course.startTime}–${course.endTime}",
                style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 11.sp)
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = course.roomName.ifBlank { "待定教室" },
                    maxLines = 1,
                    style = TextStyle(
                        color = WidgetDataLoader.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                if (course.teacherNames.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "· ${course.teacherNames.first()}",
                        maxLines = 1,
                        style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 11.sp)
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = if (remainingCount > 0) "今日余 $remainingCount 节" else "点击查看课表",
            style = TextStyle(color = WidgetDataLoader.secondaryText, fontSize = 10.sp)
        )
    }
}

class NextClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextClassWidget()
}
