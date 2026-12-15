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
import com.haoan.ahmujw.domain.schedule.UpcomingExamNotice
import com.haoan.ahmujw.domain.schedule.WidgetAgendaItem
import com.haoan.ahmujw.domain.schedule.WidgetAgendaKind
import com.haoan.ahmujw.domain.schedule.WidgetDayScheduleState

/**
 * 4x2 Home widget featuring single-column (<= 2 items) or automatic 2-column (> 2 items) cards
 * for classes, exams, and custom schedules, plus an auto-hiding bottom-left upcoming exam notice.
 */
class TodayClassesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.loadSnapshot(context)
        val openAction = WidgetDataLoader.openScheduleAction(context)
        provideContent {
            TodayClassesWidgetContent(
                dayState = snapshot.dayState,
                upcomingExamNotice = snapshot.upcomingExamNotice,
                style = snapshot.style,
                onClickAction = openAction
            )
        }
    }
}

@Composable
private fun TodayClassesWidgetContent(
    dayState: WidgetDayScheduleState,
    upcomingExamNotice: UpcomingExamNotice?,
    style: WidgetStyleConfig,
    onClickAction: Action
) {
    val palette = WidgetDataLoader.buildGlancePalette(style)
    val scale = style.fontScale.coerceIn(0.85f, 1.2f)
    val useTwoColumns = dayState.displayAgenda.size > 2
    val visibleItems = if (useTwoColumns) dayState.displayAgenda.take(4) else dayState.displayAgenda.take(2)
    val hasCustomSchedule = dayState.displayAgenda.any { it.kind == WidgetAgendaKind.SCHEDULE }
    val showExamFooter = style.showExamFooter && upcomingExamNotice != null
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
            .padding(horizontal = 13.dp, vertical = 12.dp)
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

        Spacer(modifier = GlanceModifier.height(7.dp))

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
        } else if (useTwoColumns) {
            val rows = visibleItems.chunked(2)
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                rows.forEachIndexed { rowIdx, pair ->
                    if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(5.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactAgendaTile(
                            item = pair[0],
                            style = style,
                            palette = palette,
                            scale = scale,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        if (pair.size > 1) {
                            CompactAgendaTile(
                                item = pair[1],
                                style = style,
                                palette = palette,
                                scale = scale,
                                modifier = GlanceModifier.defaultWeight()
                            )
                        } else {
                            Spacer(modifier = GlanceModifier.defaultWeight())
                        }
                    }
                }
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

        if (showExamFooter && upcomingExamNotice != null) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val daysStr = when (upcomingExamNotice.daysLeft) {
                    0L -> "今天"
                    1L -> "明天"
                    else -> "${upcomingExamNotice.daysLeft}天后"
                }
                Text(
                    text = "近期考试：${upcomingExamNotice.title} · $daysStr",
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.examWarningText,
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
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (12f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val detailLine = buildString {
                append(item.timeRange)
                if (item.place.isNotBlank()) {
                    append(" · ")
                    append(item.place)
                }
                if (style.showTeacher && item.teacher.isNotEmpty()) {
                    append(" · ")
                    append(item.teacher)
                }
            }
            Text(
                text = detailLine,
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

@Composable
private fun CompactAgendaTile(
    item: WidgetAgendaItem,
    style: WidgetStyleConfig,
    palette: WidgetGlancePalette,
    scale: Float,
    modifier: GlanceModifier = GlanceModifier
) {
    val rowBg = when (item.kind) {
        WidgetAgendaKind.EXAM -> palette.examTintBg
        WidgetAgendaKind.SCHEDULE -> palette.scheduleTintBg
        WidgetAgendaKind.CLASS -> palette.subtleBg
    }

    Row(
        modifier = modifier
            .background(rowBg)
            .cornerRadius(9.dp)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barMod = GlanceModifier
            .width(3.dp)
            .height(22.dp)
            .cornerRadius(2.dp)
            .let { mod ->
                when (item.kind) {
                    WidgetAgendaKind.EXAM -> mod.background(palette.examAccent)
                    WidgetAgendaKind.SCHEDULE -> mod.background(palette.scheduleAccent)
                    WidgetAgendaKind.CLASS -> mod.background(WidgetDataLoader.accentColor(item.title, style.colorScheme))
                }
            }
        Box(modifier = barMod) {}
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = (11.5f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val compactMeta = buildString {
                append(item.timeRange.substringBefore("–"))
                val secondary = item.place.ifBlank {
                    if (item.kind == WidgetAgendaKind.SCHEDULE) item.statusBadge else ""
                }
                if (secondary.isNotBlank()) {
                    append(" · ")
                    append(secondary)
                }
            }
            Text(
                text = compactMeta,
                maxLines = 1,
                style = TextStyle(color = palette.secondaryText, fontSize = (9.5f * scale).sp)
            )
        }
    }
}

class TodayClassesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayClassesWidget()
}
