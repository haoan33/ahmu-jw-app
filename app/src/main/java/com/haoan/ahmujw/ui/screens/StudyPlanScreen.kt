package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.StudyPlanCourse
import com.haoan.ahmujw.ui.auth.LoginChannel
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop

private fun formatSuggestedTerm(termIndex: Int): String {
    val gradeNames = listOf("大一", "大二", "大三", "大四", "大五")
    val yearIdx = ((termIndex - 1) / 2).coerceIn(0, gradeNames.lastIndex)
    val half = if (termIndex % 2 == 1) "上" else "下"
    return "${gradeNames[yearIdx]}$half"
}

@Composable
fun StudyPlanScreen(
    preferences: AppPreferences,
    bundle: StudyPlanBundle?,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onOpenLogin: (LoginChannel) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    var showCompletionTab by remember { mutableStateOf(false) }
    var selectedExamFilter by remember { mutableStateOf("全部") }
    var selectedTermFilter by remember { mutableStateOf<Int?>(null) }

    val availableTerms = remember(bundle) {
        bundle?.groups
            ?.flatMap { it.courses }
            ?.flatMap { it.suggestedTerms }
            ?.distinct()
            ?.sorted()
            .orEmpty()
    }

    val filteredGroups = remember(bundle, selectedExamFilter, selectedTermFilter) {
        bundle?.groups.orEmpty().mapNotNull { group ->
            val matched = group.courses.filter { c ->
                val examOk = when (selectedExamFilter) {
                    "考试课" -> c.examMode.contains("考试")
                    "考查课" -> c.examMode.contains("考查") || !c.examMode.contains("考试")
                    else -> true
                }
                val termOk = selectedTermFilter == null || selectedTermFilter in c.suggestedTerms
                examOk && termOk
            }
            if (matched.isEmpty()) null else group.copy(courses = matched)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubpageTopBar(
            title = "培养计划",
            preferences = preferences,
            backdrop = backdrop,
            effectiveGlass = effectiveGlass,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (bundle == null || bundle.groups.isEmpty()) {
                item {
                    GlassCard(
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = false,
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "培养计划数据来自电脑版教务系统，请完成授权后自动拉取。",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { onOpenLogin(LoginChannel.JWGL_WEBVPN) }) {
                                    Text("WebVPN 授权")
                                }
                                Button(onClick = { onOpenLogin(LoginChannel.JWGL_DIRECT) }) {
                                    Text("校园网直连")
                                }
                            }
                        }
                    }
                }
            } else {
                // Plan vs Completion switch
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(
                            label = "方案课程列表",
                            selected = !showCompletionTab,
                            onClick = { showCompletionTab = false }
                        )
                        if (bundle.completion != null) {
                            FilterPillChip(
                                label = "完成情况核查",
                                selected = showCompletionTab,
                                onClick = { showCompletionTab = true }
                            )
                        }
                    }
                }

                if (!showCompletionTab) {
                    // Exam mode filter
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("全部", "考试课", "考查课").forEach { mode ->
                                FilterPillChip(
                                    label = mode,
                                    selected = selectedExamFilter == mode,
                                    onClick = { selectedExamFilter = mode }
                                )
                            }
                        }
                    }

                    // Suggested grade term filter (大一上 .. 大五下)
                    if (availableTerms.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterPillChip(
                                        label = "全部学期",
                                        selected = selectedTermFilter == null,
                                        onClick = { selectedTermFilter = null }
                                    )
                                }
                                items(availableTerms) { term ->
                                    FilterPillChip(
                                        label = formatSuggestedTerm(term),
                                        selected = selectedTermFilter == term,
                                        onClick = { selectedTermFilter = if (selectedTermFilter == term) null else term }
                                    )
                                }
                            }
                        }
                    }

                    filteredGroups.forEach { group ->
                        item(key = "hdr_${group.category}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.category,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                group.subtotalCredits?.let { cr ->
                                    Text(
                                        text = "$cr 学分",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        items(group.courses, key = { "${group.category}_${it.courseCode}_${it.seqIndex}" }) { course ->
                            StudyPlanCourseCard(course = course)
                        }
                    }
                } else {
                    val comp = bundle.completion
                    if (comp != null) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "总要求 ${comp.requiredCredits} 学分 · 已获 ${comp.earnedCredits} 学分",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "审核状态：${comp.auditStatus.ifBlank { "已核查" }}  ·  GPA ${comp.gpa}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(comp.groups, key = { it.title }) { g ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = g.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${g.earnedCredits}/${g.requiredCredits}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                g.courses.forEach { c ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = c.courseName,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${c.earnedCredits}分 · ${c.scoreText.ifBlank { "未修" }}",
                                            fontSize = 12.sp,
                                            color = if (c.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
private fun StudyPlanCourseCard(course: StudyPlanCourse) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = course.courseName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${course.credits} 学分",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isExam = course.examMode.contains("考试")
            PlanTagChip(
                text = course.examMode.ifBlank { if (isExam) "考试" else "考查" },
                highlighted = isExam
            )
            val termsLabel = course.suggestedTerms
                .map(::formatSuggestedTerm)
                .joinToString("/")
                .ifBlank { "学期不限" }
            PlanTagChip(text = "建议 $termsLabel", highlighted = false)
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${course.totalHours}学时",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlanTagChip(text: String, highlighted: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (highlighted) AhmuColors.AccentBlue.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlighted) AhmuColors.AccentBlue else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
