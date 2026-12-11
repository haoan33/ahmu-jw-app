package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.OtherExamsBundle
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private enum class ExamCalTab(val label: String) {
    EXAMS("校内考试"),
    OTHER_EXAMS("校外考试"),
    CALENDAR("查看校历")
}

@Composable
fun ExamsAndCalendarScreen(
    preferences: AppPreferences,
    examTasks: List<ExamTaskItem>,
    otherExams: OtherExamsBundle?,
    schoolCalendar: SchoolCalendarInfo?,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onOpenLogin: (LoginChannel) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    var activeTab by remember { mutableStateOf(ExamCalTab.EXAMS) }
    val today = remember { LocalDate.now() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubpageTopBar(
            title = "考试与校历",
            preferences = preferences,
            backdrop = backdrop,
            effectiveGlass = effectiveGlass,
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExamCalTab.entries.forEach { tab ->
                FilterPillChip(
                    label = tab.label,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                ExamCalTab.EXAMS -> {
                    if (examTasks.isEmpty()) {
                        item {
                            EmptyStateCard("本学期暂未公布考试安排")
                        }
                    } else {
                        items(examTasks, key = { it.examTaskId.ifBlank { it.courseCode + it.date } }) { task ->
                            val daysLeft = runCatching {
                                ChronoUnit.DAYS.between(today, LocalDate.parse(task.date.take(10)))
                            }.getOrNull()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = task.courseName,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val badge = when {
                                        task.finished -> "已结束"
                                        daysLeft == null -> task.examTypeName
                                        daysLeft == 0L -> "今天开考"
                                        daysLeft > 0 -> "还剩 $daysLeft 天"
                                        else -> "已结束"
                                    }
                                    Text(
                                        text = badge,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (!task.finished && daysLeft != null && daysLeft in 0..7) {
                                            AhmuColors.DangerRed
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                                Text(
                                    text = "${task.date}  ${task.timeStart}–${task.timeEnd}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${task.placeName.ifBlank { "考场待定" }} · ${task.examTypeName}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                ExamCalTab.OTHER_EXAMS -> {
                    if (otherExams == null || (otherExams.signedUp.isEmpty() && otherExams.grades.isEmpty())) {
                        item {
                            GlassCard(
                                backdrop = backdrop,
                                glassLevel = effectiveGlass,
                                themeMode = preferences.themeMode,
                                useGlassOnCard = false,
                                cornerRadius = 20.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "暂无校外考试数据，可授权电脑版教务后获取最新报名与四六级成绩。",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = { onOpenLogin(LoginChannel.JWGL_WEBVPN) }) {
                                        Text("WebVPN 授权")
                                    }
                                }
                            }
                        }
                    } else {
                        if (otherExams.signedUp.isNotEmpty()) {
                            item { SectionLabel("已报名考试") }
                            items(otherExams.signedUp, key = { it.signUpId.ifBlank { it.subject } }) { s ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = s.subject,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${s.startDateTime} ~ ${s.endDateTime} · ${s.paymentStatus}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (otherExams.grades.isNotEmpty()) {
                            item { SectionLabel("历年校外成绩") }
                            items(otherExams.grades, key = { it.subject + it.semesterName + it.scoreText }) { g ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = g.subject,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${g.projectName} · ${g.semesterName}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = g.scoreText,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (g.passed) MaterialTheme.colorScheme.primary else AhmuColors.DangerRed
                                    )
                                }
                            }
                        }
                    }
                }

                ExamCalTab.CALENDAR -> {
                    val cal = schoolCalendar
                    if (cal == null) {
                        item {
                            EmptyStateCard("正在获取校历，若长期为空请先登录账号")
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = cal.semesterLabel.ifBlank { "学期校历" },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cal.dateRangeLabel.ifBlank { "${cal.startDateText} ~ ${cal.endDateText}" },
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(cal.weeks, key = { "${it.weekLabel}_${it.monthLabel}" }) { week ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(0.28f)) {
                                    Text(
                                        text = week.weekLabel.ifBlank { "第${week.weekNumber ?: ""}周" },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = week.monthLabel,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.weight(0.72f),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    week.dayCells.forEach { d ->
                                        Text(
                                            text = d.ifBlank { "-" },
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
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

@Composable
private fun EmptyStateCard(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp)
    ) {
        Text(text = text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
    )
}
