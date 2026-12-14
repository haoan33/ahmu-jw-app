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
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import com.haoan.ahmujw.domain.schedule.WidgetAgendaKind
import com.haoan.ahmujw.domain.schedule.WidgetDayScheduleState

/**
 * 2x2 Home widget displaying the current/next class, exam, or custom schedule today,
 * and rolling over seamlessly to tomorrow when today has no remaining classes/events.
 */
class NextClassWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        val openAction = WidgetDataLoader.openScheduleAction(context)
        provideContent {
            NextClassWidgetContent(
                dayState = snapshot.dayState,
                style = snapshot.style,
                onClickAction = openAction
            )
        }
    }
}

@Composable
private fun NextClassWidgetContent(
    dayState: WidgetDayScheduleState,
    style: WidgetStyleConfig,
    onClickAction: Action
) {
    val palette = WidgetDataLoader.buildGlancePalette(style)
    val scale = style.fontScale.coerceIn(0.85f, 1.2f)

    val topAgenda = dayState.displayAgenda.firstOrNull { !it.isFinished } ?: dayState.displayAgenda.firstOrNull()

    val kindAccent = when (topAgenda?.kind) {
        WidgetAgendaKind.EXAM -> palette.examAccent
        WidgetAgendaKind.SCHEDULE -> palette.scheduleAccent
        else -> palette.blueAccent
    }
    val kindLabel = when (topAgenda?.kind) {
        WidgetAgendaKind.EXAM -> "考试"
        WidgetAgendaKind.SCHEDULE -> "日程"
        else -> "课程"
    }

    val badgeText = when {
        topAgenda == null -> ""
        dayState.isShowingTomorrow -> if (topAgenda.kind == WidgetAgendaKind.CLASS) "明日" else "明日·$kindLabel"
        topAgenda.kind == WidgetAgendaKind.CLASS -> topAgenda.statusBadge
        else -> kindLabel
    }

    val footerText = when {
        dayState.isShowingTomorrow && dayState.displayAgenda.isNotEmpty() ->
            "明日共 ${dayState.displayAgenda.size} 项"
        dayState.isShowingTomorrow -> "点击查看课表"
        dayState.displayAgenda.isNotEmpty() -> {
            if (dayState.remainingTodayCount > 0) "今日余 ${dayState.remainingTodayCount} 节"
            else "今日共 ${dayState.displayAgenda.size} 项"
        }
        else -> "点击查看课表"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.surfaceBg)
            .cornerRadius(style.cornerRadiusDp.dp)
            .clickable(onClickAction)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (dayState.isShowingTomorrow) "明日 · 第 ${dayState.displayWeek} 周" else "第 ${dayState.displayWeek} 周",
                style = TextStyle(
                    color = kindAccent,
                    fontSize = (11f * scale).sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (badgeText.isNotEmpty()) {
                Text(
                    text = badgeText,
                    style = TextStyle(
                        color = kindAccent,
                        fontSize = (11f * scale).sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (topAgenda == null) {
            Text(
                text = "明日前暂无安排",
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (15f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "今日已结束，明日无课和日程",
                style = TextStyle(color = palette.secondaryText, fontSize = (11.5f * scale).sp)
            )
        } else {
            if (topAgenda.kind != WidgetAgendaKind.CLASS) {
                Box(
                    modifier = GlanceModifier
                        .background(
                            if (topAgenda.kind == WidgetAgendaKind.EXAM) palette.examTintBg else palette.scheduleTintBg
                        )
                        .cornerRadius(6.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$kindLabel · ${topAgenda.unitLabel}",
                        style = TextStyle(
                            color = kindAccent,
                            fontSize = (10f * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
            }
            Text(
                text = topAgenda.title,
                maxLines = 2,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (15f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(5.dp))
            Text(
                text = topAgenda.timeRange,
                style = TextStyle(color = palette.secondaryText, fontSize = (11f * scale).sp)
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = topAgenda.place,
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryText,
                        fontSize = (12f * scale).sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                if (style.showTeacher && topAgenda.teacher.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "· ${topAgenda.teacher}",
                        maxLines = 1,
                        style = TextStyle(color = palette.secondaryText, fontSize = (11f * scale).sp)
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = footerText,
            style = TextStyle(color = palette.secondaryText, fontSize = (10.5f * scale).sp)
        )
    }
}

class NextClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextClassWidget()
}
