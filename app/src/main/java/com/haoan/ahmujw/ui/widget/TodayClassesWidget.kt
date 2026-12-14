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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import com.haoan.ahmujw.domain.schedule.WidgetAgendaItem
import com.haoan.ahmujw.domain.schedule.WidgetAgendaKind
import com.haoan.ahmujw.domain.schedule.WidgetDayScheduleState

/**
 * 4x2 Home widget featuring visually distinct rows for classes, exams, and custom schedules,
 * automatic rollover to tomorrow after today's items finish, and an optional bottom exam reminder.
 */
class TodayClassesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        val openAction = WidgetDataLoader.openScheduleAction(context)
        provideContent {
            TodayClassesWidgetContent(
                dayState = snapshot.dayState,
                upcomingExam = snapshot.upcomingExam,
                upcomingExamDaysLeft = snapshot.upcomingExamDaysLeft,
                style = snapshot.style,
                onClickAction = openAction
            )
        }
    }
}

@Composable
private fun TodayClassesWidgetContent(
    dayState: WidgetDayScheduleState,
    upcomingExam: ExamTaskItem?,
    upcomingExamDaysLeft: Long?,
    style: WidgetStyleConfig,
    onClickAction: Action
) {
    val palette = WidgetDataLoader.buildGlancePalette(style)
    val scale = style.fontScale.coerceIn(0.85f, 1.2f)
    val visibleItems = dayState.displayAgenda.take(3)
    val hasCustomSchedule = dayState.displayAgenda.any { it.kind == WidgetAgendaKind.SCHEDULE }
    val headerTitle = when {
        dayState.isShowingTomorrow && hasCustomSchedule -> "明日课程与日程 · 第 ${dayState.displayWeek} 周"
        dayState.isShowingTomorrow -> "明日课程 · 第 ${dayState.displayWeek} 周"
        hasCustomSchedule -> "今日课程与日程 · 第 ${dayState.displayWeek} 周"
        else -> "今日课程 · 第 ${dayState.displayWeek} 周"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.surfaceBg)
            .cornerRadius(style.cornerRadiusDp.dp)
            .clickable(onClickAction)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = headerTitle,
                maxLines = 1,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (13f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${dayState.displayAgenda.size} 项",
                style = TextStyle(color = palette.secondaryText, fontSize = (11f * scale).sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (visibleItems.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (dayState.isShowingTomorrow) "明日没有安排课程与日程，好好休息一下" else "今天没有安排课程与日程，好好休息一下",
                    style = TextStyle(color = palette.secondaryText, fontSize = (12f * scale).sp)
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                visibleItems.forEachIndexed { idx, item ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.height(5.dp))
                    AgendaRow(
                        item = item,
                        style = style,
                        palette = palette,
                        scale = scale
                    )
                }
            }
        }

        if (style.showExamFooter) {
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
                        color = if (upcomingExam != null) palette.examWarningText else palette.secondaryText,
                        fontSize = (11f * scale).sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
private fun AgendaRow(
    item: WidgetAgendaItem,
    style: WidgetStyleConfig,
    palette: WidgetGlancePalette,
    scale: Float
) {
    val rowBg = when (item.kind) {
        WidgetAgendaKind.EXAM -> palette.examTintBg
        WidgetAgendaKind.SCHEDULE -> palette.scheduleTintBg
        WidgetAgendaKind.CLASS -> palette.subtleBg
    }
    val kindLabel = when (item.kind) {
        WidgetAgendaKind.EXAM -> "[考试] "
        WidgetAgendaKind.SCHEDULE -> "[日程] "
        WidgetAgendaKind.CLASS -> ""
    }
    val badgeColor = when {
        item.kind == WidgetAgendaKind.EXAM -> palette.examAccent
        item.kind == WidgetAgendaKind.SCHEDULE -> palette.scheduleAccent
        item.isFinished -> palette.secondaryText
        else -> palette.blueAccent
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(rowBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barMod = GlanceModifier
            .width(3.dp)
            .height(24.dp)
            .cornerRadius(2.dp)
            .let { mod ->
                when (item.kind) {
                    WidgetAgendaKind.EXAM -> mod.background(palette.examAccent)
                    WidgetAgendaKind.SCHEDULE -> mod.background(palette.scheduleAccent)
                    WidgetAgendaKind.CLASS -> mod.background(WidgetDataLoader.accentColor(item.title, style.colorScheme))
                }
            }
        Box(modifier = barMod) {}
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "$kindLabel${item.title}",
                maxLines = 1,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (12f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val teacherStr = if (style.showTeacher && item.teacher.isNotEmpty()) " · ${item.teacher}" else ""
            Text(
                text = "${item.timeRange} · ${item.place}$teacherStr",
                maxLines = 1,
                style = TextStyle(color = palette.secondaryText, fontSize = (10f * scale).sp)
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = item.statusBadge,
            style = TextStyle(
                color = badgeColor,
                fontSize = (10f * scale).sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

class TodayClassesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayClassesWidget()
}
