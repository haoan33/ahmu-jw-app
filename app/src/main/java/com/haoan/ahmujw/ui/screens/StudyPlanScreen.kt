package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.StudyPlanCourse
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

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
    onOpenLogin: () -> Unit,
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
                val isExam = c.examMode.contains("考试")
                val examOk = when (selectedExamFilter) {
                    "考试课" -> isExam
                    "考查课" -> !isExam
                    else -> true
                }
                val termOk = selectedTermFilter == null || selectedTermFilter in c.suggestedTerms
                examOk && termOk
            }
            if (matched.isEmpty()) null else group.copy(courses = matched)
        }
    }

    val isDark = isDarkPalette(preferences.themeMode)

    SubpageScaffold(
        title = "培养计划",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (bundle == null || bundle.groups.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        GlassCard(
                            backdrop = backdrop,
                            glassLevel = GlassLevel.OFF,
                            themeMode = preferences.themeMode,
                            useGlassOnCard = false,
                            cornerRadius = 22.dp
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "连接电脑版教务后即可同步培养计划，离毕业还差多少学分一目了然 ✨（不影响平时课表和成绩）",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onOpenLogin) {
                                    Text("连接电脑版教务")
                                }
                            }
                        }
                    }
                }
            } else {
                if (preferences.jwglSessionExpired) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                                    .clickable(onClick = onOpenLogin)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "电脑版教务连接已断开（不影响课表和成绩），如需更新培养计划请点此重新验证",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "重新连接",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AhmuColors.AccentBlue
                                )
                            }
                        }
                    }
                }
                // Plan vs Completion switch
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                    item {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("全部", "考试课", "考查课").forEach { mode ->
                                FilterPillChip(
                                    label = mode,
                                    selected = selectedExamFilter == mode,
                                    onClick = { selectedExamFilter = mode }
                                )
                            }
                        }
                    }

                    if (availableTerms.isNotEmpty()) {
                        item {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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

                    // Each category merged inside ONE rounded card with thin hairline dividers
                    items(filteredGroups, key = { it.category }) { group ->
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.category,
                                    fontSize = 14.sp,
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
                            ) {
                                group.courses.forEachIndexed { idx, course ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.6.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                    StudyPlanCourseRow(course = course)
                                }
                            }
                        }
                    }
                } else {
                    val comp = bundle.completion
                    if (comp != null) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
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
                                    .padding(horizontal = 16.dp)
                                    .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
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
private fun StudyPlanCourseRow(course: StudyPlanCourse) {
    val isExam = course.examMode.contains("考试")
    val termsLabel = course.suggestedTerms
        .map { "${formatSuggestedTerm(it)}（第${it}学期）" }
        .joinToString(" / ")
        .ifBlank { "学期不限" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = course.courseName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                // User rule: 考试课 -> RED (#E11D48), 考查课/考察课 -> BLUE (#2563EB)
                val badgeBg = if (isExam) Color(0x1AE11D48) else Color(0x1A2563EB)
                val badgeFg = if (isExam) Color(0xFFE11D48) else AhmuColors.AccentBlue
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isExam) "考试课" else "考查课",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (course.isRequired) "必修" else "选修",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "$termsLabel · ${course.category}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val deptStr = course.department.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            Text(
                text = "${course.totalHours}学时$deptStr",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            val creditStr = if (course.credits % 1.0 == 0.0) {
                course.credits.toInt().toString()
            } else {
                course.credits.toString()
            }
            Text(
                text = creditStr,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "学分",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
