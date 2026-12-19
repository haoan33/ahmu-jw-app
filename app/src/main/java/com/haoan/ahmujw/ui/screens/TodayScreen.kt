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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.CalendarDayKind
import com.haoan.ahmujw.domain.schedule.CalendarDaySummary
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.CustomSchedulePolicy
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.domain.schedule.SchoolCalendarHelper
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.HomeTileKind
import com.haoan.ahmujw.ui.components.HomeTileVectorIcon
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.ahmuOrientationGlide
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.state.MainTab
import com.haoan.ahmujw.ui.state.SubRoute
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.haoan.ahmujw.ui.theme.WallpaperInkProfile
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private data class FreeDayPrompt(
    val badge: String,
    val title: String,
    val subtitle: String,
    val tip: String
)

private val FreeDayPrompts = listOf(
    FreeDayPrompt(
        badge = "✨ 今日全天无课",
        title = "今天没课！去吃顿好的吧 🍜",
        subtitle = "食堂二楼还是出门探店？先睡个自然醒，再喊上饭搭子出发～",
        tip = "今日宜：睡饱觉 · 觅食 · 散步"
    ),
    FreeDayPrompt(
        badge = "🎉 解锁自由日",
        title = "恭喜获得「一整天自由时间」",
        subtitle = "不用赶早八的日子真香！去操场吹吹风、逛个街，或回宿舍追部剧吧",
        tip = "今日宜：出门玩 · 拍好看照片"
    ),
    FreeDayPrompt(
        badge = "☀️ 快乐无课日",
        title = "今天不用打卡教室啦，去哪玩？",
        subtitle = "奶茶三分糖加波霸，还是去图书馆吹空调假装很用功？全听你的",
        tip = "今日宜：奶茶续命 · 轻松躺平"
    ),
    FreeDayPrompt(
        badge = "🌿 难得空闲",
        title = "课表空空如也，心情满满当当",
        subtitle = "别光在床上刷手机啦，出去晒晒太阳、吃顿热乎的火锅或小烧烤吧",
        tip = "今日宜：约朋友 · 犒劳自己"
    ),
    FreeDayPrompt(
        badge = "🐟 摸鱼合法化",
        title = "今日零课程，安心给自己放个假",
        subtitle = "学累了一周正好充充电，想卷就去自习室，想歇就理直气壮休息",
        tip = "今日宜：补觉 · 听歌 · 放空"
    )
)

@Composable
fun TodayScreen(
    preferences: AppPreferences,
    currentSemester: SemesterInfo?,
    todayCourses: List<CourseScheduleItem>,
    schoolCalendar: SchoolCalendarInfo?,
    semesterCourses: List<CourseScheduleItem>,
    examTasks: List<ExamTaskItem>,
    syncedCalendarMonths: Set<YearMonth>,
    isStaleOver24h: Boolean,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    useGlassOnPage: Boolean,
    inkProfile: WallpaperInkProfile,
    hiddenSourceRoute: SubRoute? = null,
    onEnsureCalendarLoaded: () -> Unit = {},
    onNavigateTab: (MainTab) -> Unit,
    onNavigateSubWithBounds: (SubRoute, Rect?, (@Composable () -> Unit)?) -> Unit,
    onReloginClick: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000L)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = LocalDateTime.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val today = now.toLocalDate()
    val weekNum = remember(currentSemester, today) {
        ScheduleCalculator.computeTeachingWeek(currentSemester, today) ?: 1
    }
    val nextOrCurrent = remember(todayCourses, now) {
        ScheduleCalculator.findCurrentOrNextCourse(todayCourses, now)
    }
    val sortedToday = remember(todayCourses, today) {
        todayCourses
            .filter { it.date.take(10) == today.toString() }
            .sortedBy { it.startTime }
    }
    var inspectedCourse by remember { mutableStateOf<CourseScheduleItem?>(null) }
    var freePromptIndex by remember(today) { mutableIntStateOf(today.dayOfYear % FreeDayPrompts.size) }
    var selectedCalDate by remember(today) { mutableStateOf(today) }

    LaunchedEffect(currentSemester?.id) {
        if (currentSemester != null) {
            onEnsureCalendarLoaded()
        }
    }

    val leftInk = inkProfile.topLeft
    val rightInk = inkProfile.topRight
    val headerInk = leftInk.primaryColor
    val headerSubInk = leftInk.secondaryColor
    val headerShadow = leftInk.shadow

    var calCountdownBounds by remember { mutableStateOf<Rect?>(null) }
    val metrics = LocalAhmuWindowMetrics.current

    val headerBlock: @Composable () -> Unit = {
        val weekdayName = when (today.dayOfWeek.value) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }
        val semTitle = currentSemester?.let { "${it.year} ${it.season}" } ?: "离线课程表"
        val moodSuffix = when {
            sortedToday.isEmpty() -> "今日无课，开心万岁"
            nextOrCurrent == null -> "今日课程已全部通关"
            else -> "今日 ${sortedToday.size} 节课，加油冲"
        }

        if (metrics.isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .ahmuOrientationGlide("today_head"),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$weekdayName · 第 $weekNum 周",
                    style = TextStyle(
                        fontSize = if (metrics.isPhoneLandscape) 26.sp else 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = headerInk,
                        shadow = headerShadow
                    )
                )
                Spacer(modifier = Modifier.weight(1f))
                if (isStaleOver24h) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AhmuColors.WarnAmberBg)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "超1天没刷新 · 长按「今日」同步",
                            fontSize = 11.sp,
                            color = if (isDark) AhmuColors.WarnAmberTextDark else AhmuColors.WarnAmberText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Text(
                    text = "$semTitle · $moodSuffix",
                    style = TextStyle(
                        fontSize = if (metrics.isPhoneLandscape) 12.5.sp else 14.sp,
                        color = rightInk.secondaryColor,
                        shadow = rightInk.shadow
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .ahmuOrientationGlide("today_head"),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                    Text(
                        text = "$semTitle · $moodSuffix",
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
                            text = "超1天没刷新啦，长按「今日」拉新数据",
                            fontSize = 11.sp,
                            color = if (isDark) AhmuColors.WarnAmberTextDark else AhmuColors.WarnAmberText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    val reloginBannerBlock: (@Composable () -> Unit)? = if (preferences.sessionExpired || preferences.userDisplayName.isBlank()) {
        {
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
                        text = if (preferences.sessionExpired) "登录过期啦，点这里重新登录一下" else "点击登录统一身份认证以同步个人课表",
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
    } else null

    val heroCardBlock: @Composable () -> Unit = {
        val heroShape = RoundedCornerShape(24.dp)
        val heroBorder = if (isDark) Color(0x3D60A5FA) else Color(0x282563EB)
        val heroGlassWash = if (isDark) {
            Brush.linearGradient(listOf(Color(0x241E3A8A), Color(0x42172554)))
        } else {
            Brush.linearGradient(listOf(Color(0x16FFFFFF), Color(0x52DBEAFE), Color(0x66C7D2FE)))
        }
        val heroSolidGradient = if (isDark) {
            Brush.linearGradient(listOf(Color(0xFF171B24), Color(0xFF111C33)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEDF4FF), Color(0xFFE0EBFF)))
        }
        val heroModifier = Modifier
            .fillMaxWidth()
            .ahmuOrientationGlide("today_hero")
            .softBoxShadow(
                shape = heroShape,
                blurRadius = if (isDark) 20.dp else 26.dp,
                offsetY = if (isDark) 6.dp else 10.dp,
                color = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF2563EB).copy(alpha = 0.085f)
            )
            .clip(heroShape)
            .background(heroSolidGradient)
            .border(1.dp, heroBorder, heroShape)
            .let { m -> if (nextOrCurrent?.course != null) m.clickable { inspectedCourse = nextOrCurrent.course } else m }

        val heroContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (useGlassOnPage) {
                            Modifier
                                .background(heroGlassWash)
                                .border(1.dp, heroBorder, heroShape)
                        } else Modifier
                    )
                    .padding(if (metrics.isTabletLandscape) 22.dp else if (metrics.isPhoneLandscape) 14.dp else 18.dp)
            ) {
                    if (nextOrCurrent == null) {
                        if (sortedToday.isEmpty()) {
                            val fp = FreeDayPrompts[freePromptIndex % FreeDayPrompts.size]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = fp.badge,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isDark) Color.White.copy(alpha = 0.08f)
                                            else Color(0xFF0F172A).copy(alpha = 0.055f)
                                        )
                                        .clickable { freePromptIndex = (freePromptIndex + 1) % FreeDayPrompts.size }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "换个主意 ↻",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = fp.title,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = fp.subtitle,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(11.dp))
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Spacer(modifier = Modifier.height(9.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fp.tip,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "想去自习？找空教室 ›",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        // Pass null bounds so it uses native Android slide-in page transition instead of app-icon morph
                                        onNavigateSubWithBounds(SubRoute.EMPTY_ROOMS, null, null)
                                    }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "🎉 今日课程已通关",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "已完成 ${sortedToday.size} / ${sortedToday.size} 堂",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "今天全部下课啦！晚上吃啥犒劳自己？",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = "辛苦听课一整天，早点吃饭歇会儿，明天也继续元气满满～",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val c = nextOrCurrent.course
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                val mins = nextOrCurrent.minutesUntilBoundary.toInt().coerceAtLeast(1)
                                val timeSpan = if (mins >= 60) {
                                    val h = mins / 60
                                    val m = mins % 60
                                    if (m == 0) "$h 小时" else "$h 小时 $m 分钟"
                                } else {
                                    "$mins 分钟"
                                }
                                Text(
                                    text = if (nextOrCurrent.isOngoing) {
                                        "正在上课 · 认真听讲 · 余 $timeSpan"
                                    } else if (mins >= 60) {
                                        "${timeSpan}后上课"
                                    } else {
                                        "${timeSpan}后上课 · 别迟到啦"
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
                            fontSize = if (metrics.isTabletLandscape) 23.sp else 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val teacherLine = c.teacherNames.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "任课教师待定"
                        val placeText = CampusNameFormatter.normalize(c.fullAddress.ifBlank { c.roomName })
                        Text(
                            text = "${c.startTime}–${c.endTime}  ·  $placeText",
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
                    modifier = Modifier.ahmuOrientationGlide("today_hero"),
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

    val remainingTodayCourses = remember(sortedToday, now) {
        sortedToday.filter { course ->
            val courseDate = runCatching { LocalDate.parse(course.date.take(10)) }.getOrNull() ?: today
            val end = CustomSchedulePolicy.parseClock(course.endTime)
            if (end == null) {
                !courseDate.isBefore(today)
            } else {
                now.isBefore(LocalDateTime.of(courseDate, end))
            }
        }
    }

    val remainingScheduleBlock: (@Composable () -> Unit)? = if (remainingTodayCourses.isNotEmpty()) {
        {
            GlassCard(
                modifier = Modifier.ahmuOrientationGlide("today_rest"),
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 22.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(if (metrics.isTabletLandscape) 18.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "今日日程 · 还剩 ${remainingTodayCourses.size} 场",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    remainingTodayCourses.forEach { course ->
                        val courseDate = runCatching { LocalDate.parse(course.date.take(10)) }.getOrNull() ?: today
                        val start = CustomSchedulePolicy.parseClock(course.startTime)
                        val end = CustomSchedulePolicy.parseClock(course.endTime)
                        val isOngoing = start != null && end != null &&
                            !now.isBefore(LocalDateTime.of(courseDate, start)) &&
                            now.isBefore(LocalDateTime.of(courseDate, end))
                        val status = if (isOngoing) "上课中" else "待上"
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
                                val roomDisplay = CampusNameFormatter.normalize(course.roomName)
                                Text(
                                    text = "${course.startTime}–${course.endTime} · $roomDisplay$t",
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
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    } else null

    val quickTilesBlock: @Composable () -> Unit = {
        val tileGap = if (metrics.isTabletLandscape) 12.dp else if (metrics.isPhoneLandscape) 8.dp else 10.dp
        val compactTile = metrics.isPhoneLandscape
        val spaciousTile = metrics.isTabletLandscape
        Column(
            modifier = Modifier.ahmuOrientationGlide("today_quick"),
            verticalArrangement = Arrangement.spacedBy(tileGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(tileGap)
            ) {
                HomeShortcutTile(
                    title = "空教室查询",
                    subtitle = "去哪自习不扑空",
                    kind = HomeTileKind.EMPTY_ROOMS,
                    backdrop = backdrop,
                    effectiveGlass = effectiveGlass,
                    preferences = preferences,
                    useGlassOnPage = useGlassOnPage,
                    compactHorizontal = compactTile,
                    spaciousTablet = spaciousTile,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (hiddenSourceRoute == SubRoute.EMPTY_ROOMS) 0f else 1f),
                    onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.EMPTY_ROOMS, rect, content) }
                )
                HomeShortcutTile(
                    title = "教学平台",
                    subtitle = "签到 · 课程资源",
                    kind = HomeTileKind.TEACHING_PLATFORM,
                    backdrop = backdrop,
                    effectiveGlass = effectiveGlass,
                    preferences = preferences,
                    useGlassOnPage = useGlassOnPage,
                    compactHorizontal = compactTile,
                    spaciousTablet = spaciousTile,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (hiddenSourceRoute == SubRoute.TEACHING_PLATFORM) 0f else 1f),
                    quickActionLabel = "扫码",
                    onQuickActionClick = { onNavigateSubWithBounds(SubRoute.QR_SCANNER, null, null) },
                    onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.TEACHING_PLATFORM, rect, content) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(tileGap)
            ) {
                HomeShortcutTile(
                    title = "培养计划",
                    subtitle = "离毕业还差几步",
                    kind = HomeTileKind.PLAN,
                    backdrop = backdrop,
                    effectiveGlass = effectiveGlass,
                    preferences = preferences,
                    useGlassOnPage = useGlassOnPage,
                    compactHorizontal = compactTile,
                    spaciousTablet = spaciousTile,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (hiddenSourceRoute == SubRoute.STUDY_PLAN) 0f else 1f),
                    onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.STUDY_PLAN, rect, content) }
                )
                HomeShortcutTile(
                    title = "考试安排",
                    subtitle = "校内期末 & 四六级",
                    kind = HomeTileKind.EXAMS,
                    backdrop = backdrop,
                    effectiveGlass = effectiveGlass,
                    preferences = preferences,
                    useGlassOnPage = useGlassOnPage,
                    compactHorizontal = compactTile,
                    spaciousTablet = spaciousTile,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (hiddenSourceRoute == SubRoute.EXAMS_CALENDAR) 0f else 1f),
                    onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.EXAMS_CALENDAR, rect, content) }
                )
            }
            HomeShortcutTile(
                title = "空间预约",
                subtitle = "图书馆座位 · 学习室 · 研讨室",
                kind = HomeTileKind.SPACE_RESERVATION,
                backdrop = backdrop,
                effectiveGlass = effectiveGlass,
                preferences = preferences,
                useGlassOnPage = useGlassOnPage,
                compactHorizontal = compactTile,
                spaciousTablet = spaciousTile,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (hiddenSourceRoute == SubRoute.SPACE_RESERVATION) 0f else 1f),
                onClickWithBounds = { rect, content -> onNavigateSubWithBounds(SubRoute.SPACE_RESERVATION, rect, content) }
            )
        }
    }

    val calendarCountdownsBlock: @Composable () -> Unit = {
            val bounds = remember(currentSemester, schoolCalendar, today) {
                SchoolCalendarHelper.resolveBounds(currentSemester, schoolCalendar, today)
            }
            val schoolHolidaySet = remember(schoolCalendar) {
                schoolCalendar?.holidayDates
                    ?.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.toSet()
                    .orEmpty()
            }
            val coursesByDate = remember(semesterCourses, todayCourses) {
                (semesterCourses + todayCourses)
                    .distinctBy { "${it.lessonId}_${it.date}_${it.startUnit}" }
                    .mapNotNull { c ->
                        val d = runCatching { LocalDate.parse(c.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                        d to c
                    }
                    .groupBy({ it.first }, { it.second })
            }
            val examsByDate = remember(examTasks) {
                examTasks
                    .mapNotNull { e ->
                        val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                        d to e
                    }
                    .groupBy({ it.first }, { it.second })
            }
            val schedulesByDate = remember(preferences.customSchedules) {
                preferences.customSchedules
                    .mapNotNull { s ->
                        val d = runCatching { LocalDate.parse(s.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                        d to s
                    }
                    .groupBy({ it.first }, { it.second })
            }
            val activeCountdowns = remember(preferences.countdowns, today) {
                preferences.countdowns.mapNotNull { cd ->
                    val d = runCatching { LocalDate.parse(cd.targetDate.take(10)) }.getOrNull() ?: return@mapNotNull null
                    cd to ChronoUnit.DAYS.between(today, d)
                }.sortedBy { it.second }
            }
            val upcomingSchedules = remember(preferences.customSchedules, now) {
                preferences.customSchedules
                    .filterNot { CustomSchedulePolicy.isExpired(it, now) }
                    .sortedWith(compareBy({ it.date }, { if (it.allDay) "" else it.time }))
            }

            val weekMonday = remember(today) { today.with(DayOfWeek.MONDAY) }
            val currentWeekDates = remember(weekMonday) { (0L..6L).map { weekMonday.plusDays(it) } }
            val activeStripDate = if (selectedCalDate in currentWeekDates) selectedCalDate else today

            val nextHolidayInfo = remember(bounds, today) {
                if (bounds == null) null
                else SchoolCalendarHelper.buildMilestones(bounds)
                    .firstOrNull { it.isHoliday && !it.date.isBefore(today) }
                    ?.let { ms ->
                        val days = ChronoUnit.DAYS.between(today, ms.date)
                        val name = ms.label.substringBefore(" ")
                        name to days
                    }
            }

            val accentBlue = AhmuColors.AccentBlue
            val holidayAccent = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
            val holidayBg = if (isDark) Color(0xFFFB7185).copy(alpha = 0.13f) else Color(0xFFFFF1F2)
            val weekendText = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
            val selectedBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
            val selectedFg = if (isDark) Color(0xFF0F172A) else Color.White

            val mergedCardBody: @Composable () -> Unit = {
                Column(modifier = Modifier.fillMaxWidth().padding(if (metrics.isTabletLandscape) 18.dp else 15.dp)) {
                    // Header: Title + Week Progress Pill + "完整月历 ›"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "校历与倒计时",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (bounds != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val pct = ((weekNum.toFloat() / bounds.totalWeeks.coerceAtLeast(1)) * 100f)
                                .toInt()
                                .coerceIn(1, 100)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accentBlue.copy(alpha = if (isDark) 0.22f else 0.10f))
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = "第 $weekNum 周 · $pct%",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFF93C5FD) else accentBlue
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "完整月历 ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onNavigateSubWithBounds(SubRoute.CALENDAR, calCountdownBounds, null)
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    if (bounds != null) {
                        Spacer(modifier = Modifier.height(11.dp))

                        // 7-day interactive weekly calendar strip
                        val ym = YearMonth.from(today)
                        val isMonthSynced = (ym in syncedCalendarMonths) ||
                            coursesByDate.keys.any { YearMonth.from(it) == ym }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val wdLabels = listOf("一", "二", "三", "四", "五", "六", "日")
                            currentWeekDates.forEachIndexed { idx, d ->
                                val summary = SchoolCalendarHelper.summarizeDay(
                                    date = d,
                                    bounds = bounds,
                                    schoolHolidaySet = schoolHolidaySet,
                                    coursesByDate = coursesByDate,
                                    examsByDate = examsByDate,
                                    customSchedulesByDate = schedulesByDate,
                                    isMonthSynced = isMonthSynced
                                )
                                val isSel = d == activeStripDate
                                val isTodayCell = d == today
                                val cellShape = RoundedCornerShape(13.dp)
                                val cellBg = when {
                                    isSel -> selectedBg
                                    isTodayCell -> accentBlue.copy(alpha = if (isDark) 0.20f else 0.11f)
                                    summary.inSemester && summary.kind == CalendarDayKind.HOLIDAY -> holidayBg
                                    else -> Color.Transparent
                                }
                                val cellBorder = if (!isSel && isTodayCell) {
                                    Modifier.border(1.dp, accentBlue.copy(alpha = 0.55f), cellShape)
                                } else Modifier

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(cellShape)
                                        .background(cellBg)
                                        .then(cellBorder)
                                        .clickable { selectedCalDate = d }
                                        .padding(vertical = if (metrics.isTabletLandscape) 10.dp else 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val corner = when {
                                        summary.exams.isNotEmpty() -> "考"
                                        summary.inSemester && summary.isSchoolHoliday && summary.courses.isEmpty() -> "休"
                                        else -> null
                                    }
                                    if (corner != null) {
                                        Text(
                                            text = corner,
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isSel -> if (isDark) holidayAccent else Color(0xFFFDA4AF)
                                                corner == "考" -> AhmuColors.DangerRed
                                                else -> holidayAccent
                                            },
                                            lineHeight = 8.sp,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 1.dp, end = 3.dp)
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = wdLabels[idx],
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = when {
                                                isSel -> selectedFg.copy(alpha = 0.72f)
                                                idx >= 5 -> weekendText.copy(alpha = 0.78f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            lineHeight = 11.sp
                                        )
                                        Text(
                                            text = d.dayOfMonth.toString(),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isSel -> selectedFg
                                                !summary.inSemester -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                                isTodayCell -> if (isDark) Color(0xFF93C5FD) else accentBlue
                                                idx >= 5 -> weekendText
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            lineHeight = 16.sp
                                        )
                                        Box(
                                            modifier = Modifier.height(10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val fest = summary.festivalShortName
                                            when {
                                                fest != null -> Text(
                                                    text = fest,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSel) selectedFg.copy(alpha = 0.88f) else holidayAccent,
                                                    lineHeight = 9.sp,
                                                    maxLines = 1
                                                )
                                                summary.courses.isNotEmpty() || summary.exams.isNotEmpty() || summary.customSchedules.isNotEmpty() -> {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                                                        if (summary.courses.isNotEmpty()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(
                                                                        if (isSel) {
                                                                            if (isDark) accentBlue else Color(0xFF93C5FD)
                                                                        } else accentBlue
                                                                    )
                                                            )
                                                        }
                                                        if (summary.exams.isNotEmpty()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(AhmuColors.DangerRed)
                                                            )
                                                        }
                                                        if (summary.customSchedules.isNotEmpty()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(0xFF10B981))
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

                        // Compact tapped-day brief bar
                        val activeSummary = SchoolCalendarHelper.summarizeDay(
                            date = activeStripDate,
                            bounds = bounds,
                            schoolHolidaySet = schoolHolidaySet,
                            coursesByDate = coursesByDate,
                            examsByDate = examsByDate,
                            customSchedulesByDate = schedulesByDate,
                            isMonthSynced = isMonthSynced
                        )
                        Spacer(modifier = Modifier.height(9.dp))
                        TodayCalendarDayBrief(
                            summary = activeSummary,
                            today = today,
                            isDark = isDark,
                            accentBlue = accentBlue,
                            holidayAccent = holidayAccent
                        )
                    }

                    // Divider + Merged Countdowns Section
                    Spacer(modifier = Modifier.height(11.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "倒计时与日程",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (nextHolidayInfo != null) {
                            Spacer(modifier = Modifier.width(7.dp))
                            val (hName, hDays) = nextHolidayInfo
                            Text(
                                text = if (hDays == 0L) "今天$hName 🎉" else "距$hName 剩 $hDays 天",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Text(
                            text = "管理 (${preferences.countdowns.size + upcomingSchedules.size}) ›",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onNavigateSubWithBounds(SubRoute.COUNTDOWNS, calCountdownBounds, null)
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    if (activeCountdowns.isEmpty() && upcomingSchedules.isEmpty()) {
                        val upcomingMilestones = remember(bounds, today) {
                            if (bounds == null) emptyList()
                            else SchoolCalendarHelper.buildMilestones(bounds)
                                .filter { !it.date.isBefore(today) }
                                .take(3)
                        }
                        if (metrics.isTabletLandscape && upcomingMilestones.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                upcomingMilestones.forEach { ms ->
                                    val days = ChronoUnit.DAYS.between(today, ms.date)
                                    val daysText = if (days == 0L) "就在今天" else "剩 $days 天"
                                    val pillBg = if (ms.isHoliday) {
                                        holidayAccent.copy(alpha = if (isDark) 0.22f else 0.11f)
                                    } else {
                                        accentBlue.copy(alpha = if (isDark) 0.22f else 0.11f)
                                    }
                                    val pillFg = if (ms.isHoliday) {
                                        if (isDark) Color(0xFFFDA4AF) else holidayAccent
                                    } else {
                                        if (isDark) Color(0xFF93C5FD) else accentBlue
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isDark) Color.White.copy(alpha = 0.045f)
                                                else Color(0xFF0F172A).copy(alpha = 0.03f)
                                            )
                                            .clickable {
                                                onNavigateSubWithBounds(SubRoute.CALENDAR, calCountdownBounds, null)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ms.label,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${if (ms.isHoliday) "校历假期" else "学期节点"} · ${ms.date}",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(pillBg)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = daysText,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pillFg
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "点右上角「管理」还可添加自定义倒计时或日程，同步到桌面小组件～",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = "点右上角「管理」加个放假倒计时或自定义日程，都能同步到小组件～",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            upcomingSchedules.take(1).forEach { sc ->
                                val scheduleGreen = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
                                val scDate = runCatching { LocalDate.parse(sc.date.take(10)) }.getOrNull()
                                val scDays = scDate?.let { ChronoUnit.DAYS.between(today, it) }
                                val rightLabel = when (scDays) {
                                    0L -> if (sc.allDay) "今天全天" else "今天 ${sc.time}"
                                    1L -> if (sc.allDay) "明天全天" else "明天 ${sc.time}"
                                    else -> sc.date.take(10)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onNavigateSubWithBounds(SubRoute.COUNTDOWNS, calCountdownBounds, null)
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = sc.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Text(
                                                text = sc.tag.ifBlank { "日程" },
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = scheduleGreen,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(scheduleGreen.copy(alpha = 0.14f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        val subLine = if (sc.place.isNotBlank()) {
                                            sc.place
                                        } else {
                                            val timePart = if (sc.allDay) "全天" else sc.time.ifBlank { "全天" }
                                            "${sc.date.take(10)} · $timePart"
                                        }
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = subLine,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(scheduleGreen.copy(alpha = 0.14f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = rightLabel,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheduleGreen
                                        )
                                    }
                                }
                            }
                            activeCountdowns.take(if (metrics.isTabletLandscape) 3 else 2).forEach { (cd, days) ->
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onNavigateSubWithBounds(SubRoute.COUNTDOWNS, calCountdownBounds, null)
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cd.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "${cd.tag} · ${cd.targetDate.take(10)}",
                                            fontSize = 11.5.sp,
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
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = daysText,
                                            fontSize = 11.5.sp,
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
                    .ahmuOrientationGlide("today_cal")
                    .onGloballyPositioned { calCountdownBounds = it.boundsInRoot() }
                    .alpha(
                        if (hiddenSourceRoute == SubRoute.CALENDAR || hiddenSourceRoute == SubRoute.COUNTDOWNS) 0f else 1f
                    ),
                backdrop = backdrop,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                useGlassOnCard = useGlassOnPage,
                cornerRadius = 22.dp
            ) {
                mergedCardBody()
            }
    }

    if (metrics.isLandscape) {
        val colGap = if (metrics.isPhoneLandscape) 10.dp else 16.dp
        val stackGap = if (metrics.isPhoneLandscape) 10.dp else 16.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = metrics.navRailReservedEndDp + 16.dp,
                    top = if (metrics.isPhoneLandscape) 8.dp else 14.dp,
                    bottom = 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(stackGap)
        ) {
            headerBlock()
            reloginBannerBlock?.invoke()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(colGap),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1.12f),
                    verticalArrangement = Arrangement.spacedBy(stackGap)
                ) {
                    heroCardBlock()
                    remainingScheduleBlock?.invoke()
                    quickTilesBlock()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(stackGap)
                ) {
                    calendarCountdownsBlock()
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
            if (reloginBannerBlock != null) {
                item { reloginBannerBlock() }
            }
            item { heroCardBlock() }
            if (remainingScheduleBlock != null) {
                item { remainingScheduleBlock() }
            }
            item { quickTilesBlock() }
            item { calendarCountdownsBlock() }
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
private fun TodayCalendarDayBrief(
    summary: CalendarDaySummary,
    today: LocalDate,
    isDark: Boolean,
    accentBlue: Color,
    holidayAccent: Color
) {
    val wdLabel = when (summary.date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    val dateLabel = "${summary.date.monthValue}月${summary.date.dayOfMonth}日 $wdLabel${if (summary.date == today) " · 今天" else ""}"
    val (detail, chipText, chipBg, chipFg) = when (summary.kind) {
        CalendarDayKind.EXAM -> {
            val first = summary.exams.firstOrNull()
            Quadruple(
                first?.let { "${it.courseName} · ${it.timeStart}，黑笔证件别忘啦" } ?: "当天有考试，稳住必过",
                "有考试 · 稳住",
                AhmuColors.DangerRed.copy(alpha = if (isDark) 0.22f else 0.12f),
                if (isDark) Color(0xFFFCA5A5) else AhmuColors.DangerRed
            )
        }
        CalendarDayKind.HAS_CLASS -> {
            val first = summary.courses.firstOrNull()
            val extra = if (summary.courses.size > 1) " 等 ${summary.courses.size} 门" else ""
            Quadruple(
                first?.let { "${it.courseName}$extra · 冲完就自由" } ?: "当天有课，按时去教室哦",
                "有课 · ${summary.courses.size} 堂",
                accentBlue.copy(alpha = if (isDark) 0.22f else 0.11f),
                if (isDark) Color(0xFF93C5FD) else accentBlue
            )
        }
        CalendarDayKind.HOLIDAY -> Quadruple(
            summary.festivalFullName?.let { "${it}学校放假！快约上搭子出去玩～" } ?: "校历标注节假日，全天不上课，安心躺平～",
            "${summary.festivalShortName ?: "节假日"} · 放假",
            holidayAccent.copy(alpha = if (isDark) 0.22f else 0.12f),
            holidayAccent
        )
        CalendarDayKind.WEEKEND_FREE -> if (summary.customSchedules.isNotEmpty()) {
            Quadruple(
                "日程：${summary.customSchedules.first().title}",
                "日程 ${summary.customSchedules.size}项",
                Color(0xFF10B981).copy(alpha = if (isDark) 0.22f else 0.14f),
                if (isDark) Color(0xFF34D399) else Color(0xFF059669)
            )
        } else {
            Quadruple(
                "没有课也没有考试，今天怎么开心怎么来",
                "周末躺平日",
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CalendarDayKind.WEEKDAY_FREE -> if (summary.customSchedules.isNotEmpty()) {
            Quadruple(
                "日程：${summary.customSchedules.first().title}",
                "日程 ${summary.customSchedules.size}项",
                Color(0xFF10B981).copy(alpha = if (isDark) 0.22f else 0.14f),
                if (isDark) Color(0xFF34D399) else Color(0xFF059669)
            )
        } else {
            Quadruple(
                "难得工作日没课，去觅食还是补个回笼觉？",
                "全天无课 ✨",
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CalendarDayKind.TEACHING_UNSYNCED -> Quadruple(
            "正在同步本周课表，稍后即可查看排课",
            "教学日",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        CalendarDayKind.OUTSIDE_TERM -> Quadruple(
            "不在教学周里，放飞自我模式开启！",
            "假期中",
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isDark) Color.White.copy(alpha = 0.055f)
                else Color(0xFF0F172A).copy(alpha = 0.035f)
            )
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dateLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(chipBg)
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = chipText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = chipFg,
                maxLines = 1
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun HomeShortcutTile(
    title: String,
    subtitle: String,
    kind: HomeTileKind,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    preferences: AppPreferences,
    useGlassOnPage: Boolean,
    compactHorizontal: Boolean = false,
    spaciousTablet: Boolean = false,
    modifier: Modifier = Modifier,
    quickActionLabel: String? = null,
    onQuickActionClick: (() -> Unit)? = null,
    onClickWithBounds: ((Rect?, @Composable () -> Unit) -> Unit)?
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }

    val quickActionChip: (@Composable () -> Unit)? = if (quickActionLabel != null && onQuickActionClick != null) {
        {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .clickable(onClick = onQuickActionClick)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = AhmuIcons.QrScan,
                    contentDescription = quickActionLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = quickActionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    } else null

    val tileBody: @Composable () -> Unit = {
        if (compactHorizontal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeTileVectorIcon(kind = kind)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (onClickWithBounds == null) 0.70f else 1f
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                quickActionChip?.invoke()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (spaciousTablet) 18.dp else 14.dp,
                        vertical = if (spaciousTablet) 22.dp else 14.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (spaciousTablet) 12.dp else 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeTileVectorIcon(kind = kind)
                    if (quickActionChip != null) {
                        Spacer(modifier = Modifier.weight(1f))
                        quickActionChip()
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = title,
                        fontSize = if (spaciousTablet) 15.5.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (onClickWithBounds == null) 0.70f else 1f
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        fontSize = if (spaciousTablet) 12.sp else 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
        onClick = onClickWithBounds?.let { cb -> { cb(bounds, tileBody) } }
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
