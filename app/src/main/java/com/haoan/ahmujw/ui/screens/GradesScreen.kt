package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.domain.grade.GradeMetrics
import com.haoan.ahmujw.domain.grade.GradeMetricsCalculator
import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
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
    onEnterScreen: () -> Unit,
    onOpenSemesterPopup: (
        anchorBounds: Rect?,
        selectedCode: String,
        options: List<Pair<String, String>>,
        onSelect: (String) -> Unit
    ) -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    val headerInk = if (preferLightHeaderInk) Color.White else MaterialTheme.colorScheme.onBackground
    val subInk = headerInk.copy(alpha = 0.78f)
    val headerShadow = if (preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    } else null

    var selectedSemesterCode by remember { mutableStateOf("ALL") }
    var filter by remember { mutableStateOf(GradeFilter.ALL) }
    var inspectedGrade by remember { mutableStateOf<CourseGradeItem?>(null) }
    var triggerBounds by remember { mutableStateOf<Rect?>(null) }

    val examCodesFromPlan = remember(studyPlanBundle) {
        studyPlanBundle?.groups
            ?.flatMap { it.courses }
            ?.filter { it.examMode.contains("考试") }
            ?.map { it.courseCode }
            ?.toSet()
            .orEmpty()
    }

    val semesterGroups = remember(grades) { grades?.semesters.orEmpty() }

    // Map each lesson alongside its semester code so merged card rows show semester tag like prototype
    val displayedLessons = remember(semesterGroups, selectedSemesterCode, filter, examCodesFromPlan) {
        val rawList = if (selectedSemesterCode == "ALL") {
            semesterGroups.flatMap { sem -> sem.lessons.map { it to sem.semesterCode } }
        } else {
            semesterGroups.firstOrNull { it.semesterCode == selectedSemesterCode }
                ?.let { sem -> sem.lessons.map { it to sem.semesterCode } }
                .orEmpty()
        }
        when (filter) {
            GradeFilter.ALL -> rawList
            GradeFilter.EXAM -> rawList.filter { GradeMetricsCalculator.isExamCourse(it.first, examCodesFromPlan) }
            GradeFilter.NON_EXAM -> rawList.filter { !GradeMetricsCalculator.isExamCourse(it.first, examCodesFromPlan) }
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Larger header + spacing + top-right anchored liquid-glass semester selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "成绩",
                        style = TextStyle(
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = headerInk,
                            shadow = headerShadow
                        )
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = "累计学分 ${grades?.totalCredits ?: "--"} · 共 ${gradeMetrics.totalPassedCount + gradeMetrics.totalFailedCount} 门",
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = subInk,
                            shadow = headerShadow
                        )
                    )
                }
                GlassCard(
                    modifier = Modifier.onGloballyPositioned { triggerBounds = it.boundsInRoot() },
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage || effectiveGlass != GlassLevel.OFF,
                    cornerRadius = 20.dp,
                    onClick = {
                        val options = listOf("ALL" to "全部学期") + semesterGroups.map { sem ->
                            sem.semesterCode to "${sem.semesterCode} (GPA ${sem.semesterGpa})"
                        }
                        onOpenSemesterPopup(triggerBounds, selectedSemesterCode, options) { code ->
                            selectedSemesterCode = code
                        }
                    }
                ) {
                    Text(
                        text = if (selectedSemesterCode == "ALL") "全部学期 ▾" else "$selectedSemesterCode ▾",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Hero GPA + 智育基本分 metrics card
        item {
            val heroShape = RoundedCornerShape(24.dp)
            val heroDark = isDarkPalette(preferences.themeMode)
            val heroBorder = if (heroDark) Color(0x3360A5FA) else Color(0x242563EB)
            val faintInk = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            val heroInner: @Composable () -> Unit = {
                val heroBg = if (useGlassOnPage) Modifier else Modifier.background(
                    Brush.linearGradient(
                        colors = if (heroDark) listOf(Color(0xFF171B24), Color(0xFF111827))
                        else listOf(Color.White, Color(0xFFEFF4FF))
                    )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(heroBg)
                        .border(1.dp, heroBorder, heroShape)
                        .padding(horizontal = 17.dp, vertical = 15.dp)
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
                            highlight = false,
                            bigValue = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(11.dp))
                    HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(11.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SmallMetric(
                            label = if (activeSemesterGroup != null) "本学期绩点" else "全部平均绩点",
                            value = activeSemesterGroup?.semesterGpa ?: gradeMetrics.totalGpa,
                            labelColor = faintInk,
                            modifier = Modifier.weight(1f)
                        )
                        SmallMetric(
                            label = "平均考试课绩点",
                            value = gradeMetrics.examCourseAvgGpa,
                            labelColor = faintInk,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            if (useGlassOnPage) {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = true,
                    cornerRadius = 24.dp
                ) { heroInner() }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softBoxShadow(
                            shape = heroShape,
                            blurRadius = if (heroDark) 20.dp else 26.dp,
                            offsetY = if (heroDark) 6.dp else 10.dp,
                            color = if (heroDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF2563EB).copy(alpha = 0.085f)
                        )
                        .clip(heroShape)
                ) { heroInner() }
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
                            .softBoxShadow(
                                shape = CircleShape,
                                blurRadius = if (selected) 10.dp else 6.dp,
                                offsetY = 2.dp,
                                color = Color(0xFF0F172A).copy(alpha = if (selected) 0.10f else 0.04f)
                            )
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            )
                            .let { m -> if (!selected) m.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape) else m }
                            .clickable { filter = entry }
                            .padding(horizontal = 15.dp, vertical = 7.dp)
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

        // All grades merged into ONE unified rounded card with thin hairline dividers (like prototype screenshot)
        item {
            GlassCard(
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 22.dp
            ) {
                if (displayedLessons.isEmpty()) {
                    Text(
                        text = if (grades == null) "暂无已同步成绩，登录后将自动同步" else "当前筛选下暂无成绩记录",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(20.dp)
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        displayedLessons.forEachIndexed { idx, (item, semCode) ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.6.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            val isExam = GradeMetricsCalculator.isExamCourse(item, examCodesFromPlan)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { inspectedGrade = item }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.courseName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = if (isExam) "考试课" else "考查课",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isExam) MaterialTheme.colorScheme.primary else Color(0xFF6366F1),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isExam) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                    else Color(0xFF6366F1).copy(alpha = 0.12f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$semCode · ${item.credit} 学分",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = item.scoreText,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.passed) MaterialTheme.colorScheme.onSurface else AhmuColors.DangerRed
                                    )
                                    Text(
                                        text = "绩点 ${item.gpa?.let { "%.2f".format(it).trimEnd('0').trimEnd('.') } ?: "--"}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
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
private fun MetricTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
    bigValue: Boolean = highlight
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            fontSize = if (bigValue) 26.sp else 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SmallMetric(
    label: String,
    value: String,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(text = label, fontSize = 11.5.sp, color = labelColor, maxLines = 1)
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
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