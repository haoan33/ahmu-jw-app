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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.HomeTileKind
import com.haoan.ahmujw.ui.components.HomeTileVectorIcon
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.state.MainTab
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@Composable
fun TodayScreen(
    preferences: AppPreferences,
    currentSemester: SemesterInfo?,
    todayCourses: List<CourseScheduleItem>,
    isStaleOver24h: Boolean,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    hasWallpaperOnPage: Boolean,
    preferLightHeaderInk: Boolean,
    hiddenSourceRoute: SubRoute? = null,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateSubWithBounds: (SubRoute, Rect?, (@Composable () -> Unit)?) -> Unit,
    onReloginClick: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val now = remember { LocalDateTime.now() }
    val today = remember { LocalDate.now() }
    val weekNum = remember(currentSemester, today) {
        ScheduleCalculator.computeTeachingWeek(currentSemester, today) ?: 1
    }
    val nextOrCurrent = remember(todayCourses, now) {
        ScheduleCalculator.findCurrentOrNextCourse(todayCourses, now)
    }
    val sortedToday = remember(todayCourses) { todayCourses.sortedBy { it.startTime } }
    var inspectedCourse by remember { mutableStateOf<CourseScheduleItem?>(null) }

    val headerInk = if (preferLightHeaderInk) Color.White else MaterialTheme.colorScheme.onBackground
    val headerSubInk = headerInk.copy(alpha = 0.76f)
    val headerShadow = if (preferLightHeaderInk) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)
    } else null

    var countdownBounds by remember { mutableStateOf<Rect?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val weekdayName = when (today.dayOfWeek.value) {
                        1 -> "周一"
                        2 -> "周二"
                        3 -> "周三"
                        4 -> "周四"
                        5 -> "周五"
                        6 -> "周六"
                        else -> "周日"
                    }
                    Text(
                        text = "$weekdayName · 第 $weekNum 周",
                        style = TextStyle(
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = headerInk,
                            shadow = headerShadow
                        )
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    val semTitle = currentSemester?.let { "${it.year} ${it.season}" } ?: "离线课程表"
                    Text(
                        text = "$semTitle · 今日共有 ${sortedToday.size} 节课",
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = headerSubInk,
                            shadow = headerShadow
                        )
                    )
                }

                if (isStaleOver24h) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AhmuColors.WarnAmberBg)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "超1天未同步，长按「今日」刷新",
                            fontSize = 11.sp,
                            color = if (isDark) AhmuColors.WarnAmberTextDark else AhmuColors.WarnAmberText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (preferences.sessionExpired || preferences.userDisplayName.isBlank()) {
            item {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 18.dp,
                    onClick = onReloginClick
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(AhmuColors.AccentBlue)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (preferences.sessionExpired) "登录已过期，点击重新登录" else "点击登录统一身份认证以同步个人课表",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = AhmuIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Hero next/current class card matching refined prototype
        item {
            val heroModifier = if (useGlassOnPage) {
                Modifier.fillMaxWidth()
            } else {
                val gradient = if (isDark) {
                    Brush.linearGradient(listOf(Color(0xFF171B24), Color(0xFF111827)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEFF4FF)))
                }
                val border = if (isDark) Color(0x3360A5FA) else Color(0x242563EB)
                Modifier
                    .fillMaxWidth()
                    .softBoxShadow(
                        shape = RoundedCornerShape(24.dp),
                        blurRadius = if (isDark) 20.dp else 26.dp,
                        offsetY = if (isDark) 6.dp else 10.dp,
                        color = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF2563EB).copy(alpha = 0.085f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(gradient)
                    .border(1.dp, border, RoundedCornerShape(24.dp))
                    .let { m -> if (nextOrCurrent?.course != null) m.clickable { inspectedCourse = nextOrCurrent.course } else m }
            }

            val heroContent: @Composable () -> Unit = {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    if (nextOrCurrent == null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "今日课程状态",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (sortedToday.isEmpty()) "今天没有课程安排" else "今日课程已全部结束",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        val c = nextOrCurrent.course
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (nextOrCurrent.isOngoing) {
                                        "正在上课 · 余 ${nextOrCurrent.minutesUntilBoundary} 分钟"
                                    } else {
                                        "下一节课 · ${nextOrCurrent.minutesUntilBoundary} 分钟后"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "第 ${c.startUnit}-${c.endUnit} 节",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = c.courseName,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val teacherLine = c.teacherNames.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "任课教师待定"
                        Text(
                            text = "${c.startTime}–${c.endTime}  ·  ${c.fullAddress.ifBlank { c.roomName }}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = teacherLine,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Sleek class progress bar
                        val fraction = remember(nextOrCurrent, now) {
                            if (!nextOrCurrent.isOngoing) 0.12f else {
                                val s = runCatching { LocalTime.parse(c.startTime.trim()) }.getOrNull()
                                val e = runCatching { LocalTime.parse(c.endTime.trim()) }.getOrNull()
                                if (s != null && e != null) {
                                    val total = Duration.between(s, e).toMinutes().coerceAtLeast(1)
                                    val elapsed = Duration.between(s, now.toLocalTime()).toMinutes().coerceIn(0, total)
                                    (elapsed.toFloat() / total.toFloat()).coerceIn(0.08f, 1f)
                                } else 0.45f
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(AhmuColors.AccentBlue, AhmuColors.AccentIndigo)
                                        )
                                    )
                            )
                        }
                    }
                }
            }

            if (useGlassOnPage) {
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = true,
                    cornerRadius = 24.dp,
                    onClick = nextOrCurrent?.course?.let { c -> { inspectedCourse = c } }
                ) {
                    heroContent()
                }
            } else {
                Box(modifier = heroModifier) {
                    heroContent()
                }
            }
        }

        // Remaining today courses card
        if (sortedToday.isNotEmpty()) {
            item {
                val nowTime = LocalTime.now()
                GlassCard(
                    backdrop = backdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    useGlassOnCard = useGlassOnPage,
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "今日日程",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        sortedToday.forEach { course ->
                            val start = runCatching { LocalTime.parse(course.startTime.trim()) }.getOrNull()
                            val end = runCatching { LocalTime.parse(course.endTime.trim()) }.getOrNull()
                            val status = when {
                                start != null && end != null && !nowTime.isBefore(start) && nowTime.isBefore(end) -> "上课中"
                                end != null && !nowTime.isBefore(end) -> "已结"
                                else -> "待上"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { inspectedCourse = course }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .background(courseAccentColor(course.courseName))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = course.courseName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val t = course.teacherNames.firstOrNull()?.let { " · $it" }.orEmpty()
                                    Text(
                                        text = "${course.startTime}–${course.endTime} · ${course.roomName}$t",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = status,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (status == "已结") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2x2 shortcut tiles matching prototype vertical cards + sourceBounds tracking
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeShortcutTile(
                        title = "空教室查询",
                        subtitle = "校区楼栋 · 按楼层/节次",
                        kind = HomeTileKind.EMPTY_ROOMS,
                        backdrop = backdrop,
                        effectiveGlass = effectiveGlass,
                        preferences = preferences,
                        useGlassOnPage = useGlassOnPage,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (hiddenSourceRoute == SubRoute.EMPTY_ROOMS) 0f else 1f),
                        onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.EMPTY_ROOMS, rect, content) }
                    )
                    HomeShortcutTile(
                        title = "成绩与绩点",
                        subtitle = "智育基本分 · 各科成绩",
                        kind = HomeTileKind.GRADES,
                        backdrop = backdrop,
                        effectiveGlass = effectiveGlass,
                        preferences = preferences,
                        useGlassOnPage = useGlassOnPage,
                        modifier = Modifier.weight(1f),
                        onClickWithBounds = { _, _ -> onNavigateTab(MainTab.GRADES) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeShortcutTile(
                        title = "培养计划",
                        subtitle = "大一至大五 · 考核分类",
                        kind = HomeTileKind.PLAN,
                        backdrop = backdrop,
                        effectiveGlass = effectiveGlass,
                        preferences = preferences,
                        useGlassOnPage = useGlassOnPage,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (hiddenSourceRoute == SubRoute.STUDY_PLAN) 0f else 1f),
                        onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.STUDY_PLAN, rect, content) }
                    )
                    HomeShortcutTile(
                        title = "考试与校历",
                        subtitle = "校内外考试 · 教学周历",
                        kind = HomeTileKind.EXAMS,
                        backdrop = backdrop,
                        effectiveGlass = effectiveGlass,
                        preferences = preferences,
                        useGlassOnPage = useGlassOnPage,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (hiddenSourceRoute == SubRoute.EXAMS_CALENDAR) 0f else 1f),
                        onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.EXAMS_CALENDAR, rect, content) }
                    )
                }
            }
        }

        // Countdown summary card with sourceBounds tracking
        item {
            val activeCountdowns = remember(preferences.countdowns, today) {
                preferences.countdowns.mapNotNull { cd ->
                    val d = runCatching { LocalDate.parse(cd.targetDate.take(10)) }.getOrNull() ?: return@mapNotNull null
                    cd to ChronoUnit.DAYS.between(today, d)
                }.sortedBy { it.second }
            }

            val countdownBody: @Composable () -> Unit = {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "倒计时",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "管理 (${preferences.countdowns.size}) ›",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (activeCountdowns.isEmpty()) {
                        Text(
                            text = "点击添加考试或放假倒计时",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            activeCountdowns.take(3).forEach { (cd, days) ->
                                val isUrgent = days in 0..7
                                val pillBg = if (isUrgent) {
                                    AhmuColors.DangerRed.copy(alpha = if (isDark) 0.22f else 0.12f)
                                } else {
                                    AhmuColors.AccentBlue.copy(alpha = if (isDark) 0.22f else 0.11f)
                                }
                                val pillFg = if (isUrgent) {
                                    if (isDark) Color(0xFFFCA5A5) else AhmuColors.DangerRed
                                } else {
                                    if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                                }
                                val daysText = when {
                                    days > 0 -> "剩 $days 天"
                                    days == 0L -> "就在今天"
                                    else -> "已过 ${-days} 天"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cd.title,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${cd.tag} · ${cd.targetDate.take(10)}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(pillBg)
                                            .padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = daysText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = pillFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            GlassCard(
                modifier = Modifier
                    .onGloballyPositioned { countdownBounds = it.boundsInRoot() }
                    .alpha(if (hiddenSourceRoute == SubRoute.COUNTDOWNS) 0f else 1f),
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 22.dp,
                onClick = { onNavigateSubWithBounds(SubRoute.COUNTDOWNS, countdownBounds, countdownBody) }
            ) {
                countdownBody()
            }
        }
    }

    inspectedCourse?.let { course ->
        CourseDetailBottomSheet(
            course = course,
            isDark = isDark,
            onDismiss = { inspectedCourse = null }
        )
    }
}

@Composable
private fun HomeShortcutTile(
    title: String,
    subtitle: String,
    kind: HomeTileKind,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    preferences: AppPreferences,
    useGlassOnPage: Boolean,
    modifier: Modifier = Modifier,
    onClickWithBounds: (Rect?, @Composable () -> Unit) -> Unit
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }

    val tileBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeTileVectorIcon(kind = kind)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    GlassCard(
        modifier = modifier.onGloballyPositioned { bounds = it.boundsInRoot() },
        backdrop = backdrop,
        glassLevel = effectiveGlass,
        themeMode = preferences.themeMode,
        useGlassOnCard = useGlassOnPage,
        cornerRadius = 22.dp,
        onClick = { onClickWithBounds(bounds, tileBody) }
    ) {
        tileBody()
    }
}

internal fun courseAccentColor(courseName: String): Color {
    val accents = listOf(
        Color(0xFF2563EB),
        Color(0xFF0D9488),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFDB2777),
        Color(0xFF059669)
    )
    return accents[(courseName.hashCode() and 0x7FFFFFFF) % accents.size]
}
