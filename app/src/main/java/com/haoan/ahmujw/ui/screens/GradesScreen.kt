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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.ahmuOrientationGlide
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.haoan.ahmujw.ui.theme.WallpaperInkProfile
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
    inkProfile: WallpaperInkProfile,
    onEnterScreen: () -> Unit,
    onOpenSemesterPopup: (
        anchorBounds: Rect?,
        selectedCode: String,
        options: List<Pair<String, String>>,
        onSelect: (String) -> Unit
    ) -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    val leftInk = inkProfile.topLeft
    val headerInk = leftInk.primaryColor
    val subInk = leftInk.secondaryColor
    val headerShadow = leftInk.shadow

    var selectedSemesterCode by remember { mutableStateOf("ALL") }
    var filter by remember { mutableStateOf(GradeFilter.ALL) }
    var inspectedGrade by remember { mutableStateOf<Pair<CourseGradeItem, String>?>(null) }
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
    val selectedScopeExamAvgGpa = remember(activeSemesterGroup, gradeMetrics.examCourseAvgGpa, examCodesFromPlan) {
        if (activeSemesterGroup != null) {
            GradeMetricsCalculator.computeExamCourseAvgGpa(activeSemesterGroup.lessons, examCodesFromPlan)
        } else {
            gradeMetrics.examCourseAvgGpa
        }
    }
    val metrics = LocalAhmuWindowMetrics.current

    val headerBlock: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .ahmuOrientationGlide("grades_head"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "成绩",
                    style = TextStyle(
                        fontSize = when {
                            metrics.isTabletLandscape -> 34.sp
                            metrics.isPhoneLandscape -> 26.sp
                            else -> 29.sp
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = headerInk,
                        shadow = headerShadow
                    )
                )
                Spacer(modifier = Modifier.height(if (metrics.isPhoneLandscape) 2.dp else 7.dp))
                Text(
                    text = "累计学分 ${grades?.totalCredits ?: "--"} · 共 ${gradeMetrics.totalPassedCount + gradeMetrics.totalFailedCount} 门",
                    style = TextStyle(
                        fontSize = if (metrics.isTabletLandscape) 14.sp else 13.sp,
                        color = subInk,
                        shadow = headerShadow
                    )
                )
            }
            com.haoan.ahmujw.ui.components.LiquidGlassPillButton(
                modifier = Modifier.onGloballyPositioned { triggerBounds = it.boundsInRoot() },
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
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

    val heroCardBlock: @Composable () -> Unit = {
        val heroShape = RoundedCornerShape(24.dp)
        val heroDark = isDarkPalette(preferences.themeMode)
        val heroBorder = if (heroDark) Color(0x3D60A5FA) else Color(0x282563EB)
        val faintInk = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        val gpaNumeric = (activeSemesterGroup?.semesterGpa ?: gradeMetrics.totalGpa).toDoubleOrNull()
        val cheerTag = when {
            gpaNumeric == null || gpaNumeric <= 0.0 -> "蓄力中"
            gpaNumeric >= 3.8 -> "学霸在线 ✨"
            gpaNumeric >= 3.3 -> "稳稳拿捏"
            else -> "稳步前进"
        }
        val heroGradient = if (useGlassOnPage) {
            Brush.linearGradient(
                colors = if (heroDark) listOf(Color(0x241E3A8A), Color(0x42172554))
                else listOf(Color(0x16FFFFFF), Color(0x52DBEAFE), Color(0x66C7D2FE))
            )
        } else {
            Brush.linearGradient(
                colors = if (heroDark) listOf(Color(0xFF171B24), Color(0xFF111C33))
                else listOf(Color(0xFFFFFFFF), Color(0xFFEDF4FF), Color(0xFFE0EBFF))
            )
        }
        val heroInner: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroGradient)
                    .border(1.dp, heroBorder, heroShape)
                    .padding(horizontal = 17.dp, vertical = 15.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "每一分都算数，这学期辛苦啦 ✨",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (heroDark) 0.22f else 0.11f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = cheerTag,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmallMetric(
                        label = if (activeSemesterGroup != null) "本学期平均绩点" else "平均绩点",
                        value = activeSemesterGroup?.semesterGpa?.ifBlank { "--" } ?: gradeMetrics.totalGpa,
                        labelColor = faintInk,
                        modifier = Modifier.weight(1f)
                    )
                    SmallMetric(
                        label = "平均考试课绩点",
                        value = selectedScopeExamAvgGpa,
                        labelColor = faintInk,
                        modifier = Modifier.weight(1f)
                    )
                    SmallMetric(
                        label = "大学总考试课绩点",
                        value = gradeMetrics.examCourseAvgGpa,
                        labelColor = faintInk,
                        modifier = Modifier.weight(1.12f)
                    )
                }
            }
        }
        if (useGlassOnPage) {
            GlassCard(
                modifier = Modifier.ahmuOrientationGlide("grades_hero"),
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
                    .ahmuOrientationGlide("grades_hero")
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

    val filterChipsBlock: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .ahmuOrientationGlide("grades_chips"),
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

    val gradesListBlock: @Composable () -> Unit = {
        GlassCard(
            modifier = Modifier.ahmuOrientationGlide("grades_list"),
            backdrop = backdrop,
            glassLevel = effectiveGlass,
            themeMode = preferences.themeMode,
            useGlassOnCard = useGlassOnPage,
            cornerRadius = 18.dp
        ) {
            if (displayedLessons.isEmpty()) {
                Text(
                    text = if (grades == null) "还没拉到成绩单，登录同步后第一时间给你算绩点 ✨" else "这个分类下暂时还没有成绩记录哦～",
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    displayedLessons.forEachIndexed { idx, (item, semCode) ->
                        if (idx > 0) {
                            HorizontalDivider(
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                        val isExam = GradeMetricsCalculator.isExamCourse(item, examCodesFromPlan)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectedGrade = item to semCode }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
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

    if (metrics.isLandscape) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(
                    start = 16.dp,
                    end = metrics.navRailReservedEndDp + 16.dp,
                    top = if (metrics.isPhoneLandscape) 8.dp else 14.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (metrics.isPhoneLandscape) 8.dp else 12.dp)
        ) {
            headerBlock()
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (metrics.isPhoneLandscape) 10.dp else 14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(if (metrics.isPhoneLandscape) 268.dp else 326.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    heroCardBlock()
                    filterChipsBlock()
                    GlassCard(
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = useGlassOnPage,
                        cornerRadius = 16.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "当前筛选范围",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${displayedLessons.size} 门课程",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { gradesListBlock() }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { headerBlock() }
            item { heroCardBlock() }
            item { filterChipsBlock() }
            item { gradesListBlock() }
        }
    }

    inspectedGrade?.let { (item, semCode) ->
        GradeDetailBottomSheet(
            grade = item,
            semesterCode = semCode,
            isExam = GradeMetricsCalculator.isExamCourse(item, examCodesFromPlan),
            isDark = isDarkPalette(preferences.themeMode),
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
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun GradeDetailBottomSheet(
    grade: CourseGradeItem,
    semesterCode: String,
    isExam: Boolean,
    isDark: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    onDismiss: () -> Unit
) {
    com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismiss ->
        val pillText = buildString {
            append(if (isExam) "考试课" else "非考试课")
            if (semesterCode.isNotBlank()) {
                append(" · $semesterCode")
            }
        }
        com.haoan.ahmujw.ui.components.SheetHighlightPill(text = pillText, isDark = isDark)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = grade.courseName,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DetailKeyValueRow("成绩", grade.scoreText)
            val gpaStr = grade.gpa?.let { "%.1f".format(it).removeSuffix(".0") } ?: "--"
            val creditStr = grade.credit.toString().removeSuffix(".0")
            DetailKeyValueRow("绩点 / 学分", "$gpaStr / $creditStr 学分")
            if (grade.details.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "成绩构成",
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val tileBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.04f)
                    grade.details.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { d ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(tileBg)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = d.type,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = d.scoreText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (d.passed) MaterialTheme.colorScheme.onSurface else AhmuColors.DangerRed,
                                        maxLines = 1
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        com.haoan.ahmujw.ui.components.SheetPrimaryActionButton(
            text = "收起",
            isDark = isDark,
            onClick = dismiss
        )
    }
}