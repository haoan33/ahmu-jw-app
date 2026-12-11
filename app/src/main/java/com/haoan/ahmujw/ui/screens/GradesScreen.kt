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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.domain.grade.GradeMetrics
import com.haoan.ahmujw.domain.grade.GradeMetricsCalculator
import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop

private enum class GradeFilter(val label: String) {
    ALL("全部"),
    EXAM("考试课"),
    NON_EXAM("非考试课")
}

@Composable
fun GradesScreen(
    preferences: AppPreferences,
    grades: GradeSummary?,
    studyPlanBundle: StudyPlanBundle?,
    gradeMetrics: GradeMetrics,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    preferLightHeaderInk: Boolean,
    onEnterScreen: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    val headerInk = if (preferLightHeaderInk) Color.White else MaterialTheme.colorScheme.onBackground
    val headerShadow = if (preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    } else null

    var selectedSemesterCode by remember { mutableStateOf("ALL") }
    var showSemesterPicker by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(GradeFilter.ALL) }
    var inspectedGrade by remember { mutableStateOf<CourseGradeItem?>(null) }

    val examCodesFromPlan = remember(studyPlanBundle) {
        studyPlanBundle?.groups
            ?.flatMap { it.courses }
            ?.filter { it.examMode.contains("考试") }
            ?.map { it.courseCode }
            ?.toSet()
            .orEmpty()
    }

    val semesterGroups = remember(grades) { grades?.semesters.orEmpty() }

    val displayedLessons = remember(semesterGroups, selectedSemesterCode, filter, examCodesFromPlan) {
        val rawList = if (selectedSemesterCode == "ALL") {
            semesterGroups.flatMap { it.lessons }
        } else {
            semesterGroups.firstOrNull { it.semesterCode == selectedSemesterCode }?.lessons.orEmpty()
        }
        when (filter) {
            GradeFilter.ALL -> rawList
            GradeFilter.EXAM -> rawList.filter { GradeMetricsCalculator.isExamCourse(it, examCodesFromPlan) }
            GradeFilter.NON_EXAM -> rawList.filter { !GradeMetricsCalculator.isExamCourse(it, examCodesFromPlan) }
        }
    }

    val activeSemesterGroup = remember(semesterGroups, selectedSemesterCode) {
        if (selectedSemesterCode == "ALL") null
        else semesterGroups.firstOrNull { it.semesterCode == selectedSemesterCode }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row with top-right Semester rounded pill trigger
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "成绩与绩点",
                    style = TextStyle(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerInk,
                        shadow = headerShadow
                    ),
                    modifier = Modifier.weight(1f)
                )
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 20.dp,
                    onClick = { showSemesterPicker = true }
                ) {
                    Text(
                        text = if (selectedSemesterCode == "ALL") "全部学期 ▾" else "$selectedSemesterCode ▾",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Hero GPA + 智育基本分 metrics card
        item {
            GlassCard(
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "大学总智育基本分",
                            value = gradeMetrics.universityExamBasicScore,
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "本学年智育基本分",
                            value = gradeMetrics.currentYearExamBasicScore,
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = if (activeSemesterGroup != null) "本学期 GPA" else "全部平均绩点",
                            value = activeSemesterGroup?.semesterGpa ?: gradeMetrics.totalGpa,
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "平均考试课绩点",
                            value = gradeMetrics.examCourseAvgGpa,
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "考试课加权分",
                            value = gradeMetrics.examWeightedScore,
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val creditsText = activeSemesterGroup?.semesterCredits ?: grades?.totalCredits ?: "--"
                        Text(
                            text = "已修学分 $creditsText",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "通过 ${gradeMetrics.totalPassedCount} 门 · 未过 ${gradeMetrics.totalFailedCount} 门",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradeFilter.entries.forEach { entry ->
                    val selected = entry == filter
                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = if (selected) 4.dp else 2.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.08f)
                            )
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { filter = entry }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (displayedLessons.isEmpty()) {
            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 20.dp
                ) {
                    Text(
                        text = if (grades == null) "暂无已同步成绩，登录后将自动同步" else "当前筛选下暂无成绩记录",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(displayedLessons, key = { "${it.id}_${it.code}_${it.courseCode}" }) { item ->
                val isExam = GradeMetricsCalculator.isExamCourse(item, examCodesFromPlan)
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 18.dp,
                    onClick = { inspectedGrade = item }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.courseName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isExam) "考试课" else "非考试课",
                                    fontSize = 10.sp,
                                    color = if (isExam) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isExam) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = "${item.credit} 学分 · 绩点 ${item.gpa?.let { "%.2f".format(it) } ?: "--"}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.scoreText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.passed) MaterialTheme.colorScheme.primary else AhmuColors.DangerRed
                        )
                    }
                }
            }
        }
    }

    // Rounded pill-card Semester Picker matching the app's unified rounded language
    if (showSemesterPicker) {
        Dialog(onDismissRequest = { showSemesterPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(26.dp), clip = false)
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "选择学期",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
                SemesterOptionPill(
                    label = "全部学期",
                    selected = selectedSemesterCode == "ALL",
                    onClick = {
                        selectedSemesterCode = "ALL"
                        showSemesterPicker = false
                    }
                )
                semesterGroups.forEach { sem ->
                    SemesterOptionPill(
                        label = "${sem.semesterCode}  (GPA ${sem.semesterGpa})",
                        selected = selectedSemesterCode == sem.semesterCode,
                        onClick = {
                            selectedSemesterCode = sem.semesterCode
                            showSemesterPicker = false
                        }
                    )
                }
            }
        }
    }

    inspectedGrade?.let { item ->
        GradeDetailBottomSheet(
            grade = item,
            isExam = GradeMetricsCalculator.isExamCourse(item, examCodesFromPlan),
            onDismiss = { inspectedGrade = null }
        )
    }
}

@Composable
private fun SemesterOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        if (selected) {
            Text(
                text = "✓",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = if (highlight) 24.sp else 18.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradeDetailBottomSheet(
    grade: CourseGradeItem,
    isExam: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 10.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = grade.courseName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            DetailKeyValueRow("考核性质", if (isExam) "考试课" else "非考试课")
            DetailKeyValueRow("总评成绩", grade.scoreText)
            DetailKeyValueRow("学分 / 绩点", "${grade.credit} 学分  ·  GPA ${grade.gpa?.let { "%.2f".format(it) } ?: "--"}")
            DetailKeyValueRow("课程代码", grade.courseCode.ifBlank { grade.code })

            if (grade.details.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "分项成绩明细",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                grade.details.forEach { d ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = d.type, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = d.scoreText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (d.passed) MaterialTheme.colorScheme.onSurface else AhmuColors.DangerRed
                        )
                    }
                }
            }
        }
    }
}
