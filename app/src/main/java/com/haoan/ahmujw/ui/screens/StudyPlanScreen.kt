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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.StudyPlanCourse
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.FilterCardHairlineDivider
import com.haoan.ahmujw.ui.components.FilterSegmentItem
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.UnifiedFilterCard
import com.haoan.ahmujw.ui.components.WebVpnRefreshNoticeBottomSheet
import com.haoan.ahmujw.ui.components.filterCardHairlineColor
import com.haoan.ahmujw.ui.components.filterTrackBackground
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay

private var studyPlanWarmedUp = false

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
    precomputedTerms: List<Int> = emptyList(),
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onManualRefresh: (onNeedWebVpnNotice: () -> Unit) -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    var fullListReady by remember { mutableStateOf(studyPlanWarmedUp) }

    LaunchedEffect(Unit) {
        if (!fullListReady) {
            // Wait until the 550ms open animation fully settles before appending off-screen rows
            // so high-res tablets never stutter mid-flight.
            delay(580L)
            fullListReady = true
            studyPlanWarmedUp = true
            delay(40L)
        } else {
            delay(600L)
        }
        onEnterScreen()
    }

    var showCompletionTab by remember { mutableStateOf(false) }
    var selectedExamFilter by remember { mutableStateOf("全部") }
    var selectedTermFilter by remember { mutableStateOf<Int?>(null) }
    var showRefreshNoticeSheet by remember { mutableStateOf(false) }

    val availableTerms = if (precomputedTerms.isNotEmpty() || bundle == null) {
        precomputedTerms
    } else {
        remember(bundle) {
            bundle.groups
                .flatMap { it.courses }
                .flatMap { it.suggestedTerms }
                .distinct()
                .sorted()
        }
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
    val dividerCol = filterCardHairlineColor(isDark)

    SubpageScaffold(
        title = "培养计划",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack,
        trailing = { sb ->
            GlassCircleButton(
                onClick = { onManualRefresh { showRefreshNoticeSheet = true } },
                backdrop = sb,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                size = 40.dp
            ) {
                Icon(
                    imageVector = AhmuIcons.Refresh,
                    contentDescription = "刷新培养计划",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.Top
        ) {
            if (bundle == null || bundle.groups.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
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
                                    text = "连接电脑版教务后即可同步培养计划，离毕业还差多少学分一目了然 ✨（本机缓存后平时无需反复刷新）",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { onManualRefresh { showRefreshNoticeSheet = true } }) {
                                    Text("连接并同步培养计划")
                                }
                            }
                        }
                    }
                }
            } else {
                // Type 7 Unified Filter Card combining view switch, exam mode, and suggested term
                item {
                    val hasCompletion = bundle.completion != null
                    val selBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                    val selFg = if (isDark) Color(0xFF0F172A) else Color.White
                    val accentCol = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                    val accentBg = if (isDark) Color(0xFF60A5FA).copy(alpha = 0.18f) else AhmuColors.AccentBlue.copy(alpha = 0.10f)
                    val trackBg = filterTrackBackground(isDark)

                    UnifiedFilterCard(
                        isDark = isDark,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                    ) {
                        if (hasCompletion) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    false to "方案课程列表",
                                    true to "完成情况核查"
                                ).forEach { (isCompTab, label) ->
                                    val isSel = showCompletionTab == isCompTab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSel) selBg else Color.Transparent)
                                            .clickable { showCompletionTab = isCompTab }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) selFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        if (!showCompletionTab) {
                            if (hasCompletion) {
                                FilterCardHairlineDivider(isDark = isDark)
                            }

                            // Exam mode filter row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("全部", "考试课", "考查课").forEach { mode ->
                                    val isSel = selectedExamFilter == mode
                                    val useDarkPill = !hasCompletion
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSel && useDarkPill -> selBg
                                                    isSel -> accentBg
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { selectedExamFilter = mode }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                isSel && useDarkPill -> selFg
                                                isSel -> accentCol
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Suggested term recessed track
                            if (availableTerms.isNotEmpty()) {
                                FilterCardHairlineDivider(isDark = isDark)
                                val termEntries = remember(availableTerms) {
                                    buildList<Pair<Int?, String>> {
                                        add(null to "全部学期")
                                        availableTerms.forEach { term ->
                                            add(term to formatSuggestedTerm(term))
                                        }
                                    }
                                }
                                if (termEntries.size <= 5) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(trackBg)
                                            .padding(horizontal = 7.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        termEntries.forEach { (termVal, label) ->
                                            val isSel = selectedTermFilter == termVal
                                            FilterSegmentItem(
                                                label = label,
                                                selected = isSel,
                                                isDark = isDark,
                                                onClick = {
                                                    selectedTermFilter = if (termVal != null && selectedTermFilter == termVal) null else termVal
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else {
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(trackBg),
                                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        items(termEntries, key = { it.first ?: -1 }) { (termVal, label) ->
                                            val isSel = selectedTermFilter == termVal
                                            FilterSegmentItem(
                                                label = label,
                                                selected = isSel,
                                                isDark = isDark,
                                                onClick = {
                                                    selectedTermFilter = if (termVal != null && selectedTermFilter == termVal) null else termVal
                                                },
                                                modifier = Modifier.widthIn(min = 56.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!showCompletionTab) {

                    // Flatten each group's courses into virtualized LazyColumn rows while visually
                    // stitching them into ONE seamless rounded card with hairline dividers (0dp gaps).
                    val surfaceBg = if (isDark) Color(0xFF141821) else Color.White
                    val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                    var coldBudget = if (fullListReady) Int.MAX_VALUE else 7
                    filteredGroups.forEach { group ->
                        if (coldBudget <= 0) return@forEach
                        val totalCourses = group.courses
                        val visibleCourses = if (coldBudget >= totalCourses.size) {
                            coldBudget -= totalCourses.size
                            totalCourses
                        } else {
                            val slice = totalCourses.take(coldBudget)
                            coldBudget = 0
                            slice
                        }
                        item(key = "hdr_${group.category}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.category,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                group.subtotalCredits?.let { cr ->
                                    Text(
                                        text = "$cr 学分",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            items = visibleCourses,
                            key = { idx, c -> "c_${group.category}_${c.courseCode}_$idx" }
                        ) { idx, course ->
                            val isFirst = idx == 0
                            val isLast = idx == totalCourses.lastIndex
                            if (!isFirst && !isLast) {
                                // Fast path for middle rows (majority of viewport): 0 clips, 0 nested Boxes, 1 draw pass
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .drawBehind {
                                            val bPx = 1.dp.toPx()
                                            drawRect(color = surfaceBg)
                                            drawRect(color = borderCol, topLeft = Offset.Zero, size = Size(bPx, size.height))
                                            drawRect(color = borderCol, topLeft = Offset(size.width - bPx, 0f), size = Size(bPx, size.height))
                                            val padX = 16.dp.toPx() + bPx
                                            drawLine(
                                                color = dividerCol,
                                                start = Offset(padX, 0.3.dp.toPx()),
                                                end = Offset(size.width - padX, 0.3.dp.toPx()),
                                                strokeWidth = 0.6.dp.toPx()
                                            )
                                        }
                                        .padding(horizontal = 1.dp)
                                ) {
                                    StudyPlanCourseRow(course = course)
                                }
                            } else {
                                val outerShape = when {
                                    isFirst && isLast -> RoundedCornerShape(16.dp)
                                    isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                                    else -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                                }
                                val innerShape = when {
                                    isFirst && isLast -> RoundedCornerShape(15.dp)
                                    isFirst -> RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
                                    else -> RoundedCornerShape(bottomStart = 15.dp, bottomEnd = 15.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            bottom = if (isLast) 10.dp else 0.dp
                                        )
                                        .clip(outerShape)
                                        .background(borderCol)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 1.dp,
                                                end = 1.dp,
                                                top = if (isFirst) 1.dp else 0.dp,
                                                bottom = if (isLast) 1.dp else 0.dp
                                            )
                                            .clip(innerShape)
                                            .background(surfaceBg)
                                            .drawBehind {
                                                if (idx > 0) {
                                                    val padX = 16.dp.toPx()
                                                    drawLine(
                                                        color = dividerCol,
                                                        start = Offset(padX, 0.3.dp.toPx()),
                                                        end = Offset(size.width - padX, 0.3.dp.toPx()),
                                                        strokeWidth = 0.6.dp.toPx()
                                                    )
                                                }
                                            }
                                    ) {
                                        StudyPlanCourseRow(course = course)
                                    }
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
                                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                    .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "总要求 ${comp.requiredCredits} 学分 · 已获 ${comp.earnedCredits} 学分",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "审核状态：${comp.auditStatus.ifBlank { "已核查" }}  ·  GPA ${comp.gpa}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(comp.groups, key = { it.title }) { g ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                    .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = g.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${g.earnedCredits}/${g.requiredCredits}",
                                        fontSize = 12.sp,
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
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${c.earnedCredits}分 · ${c.scoreText.ifBlank { "未修" }}",
                                            fontSize = 11.5.sp,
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

    if (showRefreshNoticeSheet) {
        WebVpnRefreshNoticeBottomSheet(
            pageTitle = "培养计划",
            isDark = isDark,
            onDismiss = { showRefreshNoticeSheet = false },
            onConfirmReloginAndRefresh = onOpenLogin
        )
    }
}

@Composable
private fun StudyPlanCourseRow(course: StudyPlanCourse) {
    val isExam = course.examMode.contains("考试")
    val metaLine = remember(course.courseCode, course.suggestedTerms, course.totalHours, course.department) {
        val terms = course.suggestedTerms
            .map(::formatSuggestedTerm)
            .joinToString("/")
            .ifBlank { "不限学期" }
        buildList {
            add(terms)
            if (course.totalHours > 0) add("${course.totalHours}学时")
            if (course.department.isNotBlank()) add(course.department)
        }.joinToString(" · ")
    }
    val reqBadgeBg = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = course.courseName,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                // User rule: 考试课 -> RED (#E11D48), 考查课/考察课 -> BLUE (#2563EB)
                val badgeBg = if (isExam) Color(0x1AE11D48) else Color(0x1A2563EB)
                val badgeFg = if (isExam) Color(0xFFE11D48) else AhmuColors.AccentBlue
                Text(
                    text = if (isExam) "考试" else "考查",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier
                        .drawBehind {
                            val r = 5.dp.toPx()
                            drawRoundRect(color = badgeBg, cornerRadius = CornerRadius(r, r))
                        }
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                Text(
                    text = if (course.isRequired) "必修" else "选修",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .drawBehind {
                            val r = 5.dp.toPx()
                            drawRoundRect(color = reqBadgeBg, cornerRadius = CornerRadius(r, r))
                        }
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            Text(
                text = metaLine,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            val creditStr = if (course.credits % 1.0 == 0.0) {
                course.credits.toInt().toString()
            } else {
                course.credits.toString()
            }
            Text(
                text = creditStr,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 16.sp
            )
            Text(
                text = "学分",
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 11.sp
            )
        }
    }
}
