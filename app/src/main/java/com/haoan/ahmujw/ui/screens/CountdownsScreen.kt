package com.haoan.ahmujw.ui.screens

import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.SheetPrimaryActionButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidToggle
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private fun parseScheduleClock(raw: String): LocalTime? {
    val parts = raw.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return LocalTime.of(h, m)
}

private fun isScheduleExpired(sc: CustomScheduleItem, now: LocalDateTime): Boolean {
    val scDate = runCatching { LocalDate.parse(sc.date.take(10)) }.getOrNull() ?: return false
    val today = now.toLocalDate()
    if (scDate.isBefore(today)) return true
    if (scDate.isAfter(today)) return false
    if (sc.allDay) return false
    val startTime = parseScheduleClock(sc.time) ?: return false
    return now.isAfter(LocalDateTime.of(scDate, startTime).plusMinutes(30))
}

private enum class CountdownTab(val label: String) {
    ALL("全部"),
    COUNTDOWNS("倒计时"),
    SCHEDULES("自定义日程")
}

@Composable
fun CountdownsScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSaveCountdowns: (List<CountdownItem>) -> Unit,
    onSaveCustomSchedules: (List<CustomScheduleItem>) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(CountdownTab.ALL) }
    var showCreateTypeChooser by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CountdownItem?>(null) }
    var isCreatingCountdown by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<CustomScheduleItem?>(null) }
    var isCreatingSchedule by remember { mutableStateOf(false) }
    var showExpiredSchedules by remember { mutableStateOf(false) }

    val now = remember(preferences.customSchedules) { LocalDateTime.now() }
    val today = remember(now) { now.toLocalDate() }
    val isDark = isDarkPalette(preferences.themeMode)
    val metrics = LocalAhmuWindowMetrics.current
    val scheduleGreen = if (isDark) Color(0xFF34D399) else Color(0xFF059669)

    val sortedCountdowns = remember(preferences.countdowns, today) {
        preferences.countdowns.sortedBy { cd ->
            runCatching { LocalDate.parse(cd.targetDate.take(10)) }.getOrNull() ?: LocalDate.MAX
        }
    }

    val (activeSchedules, expiredSchedules) = remember(preferences.customSchedules, now) {
        val (expired, active) = preferences.customSchedules.partition { isScheduleExpired(it, now) }
        val activeSorted = active.sortedWith(
            compareBy<CustomScheduleItem> { it.date.take(10) }
                .thenBy { if (it.allDay) "" else it.time }
                .thenBy { it.id }
        )
        val expiredSorted = expired.sortedWith(
            compareByDescending<CustomScheduleItem> { it.date.take(10) }
                .thenByDescending { if (it.allDay) "" else it.time }
                .thenByDescending { it.id }
        )
        activeSorted to expiredSorted
    }

    SubpageScaffold(
        title = "倒计时与日程",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack,
        trailing = { sb ->
            GlassCircleButton(
                onClick = { showCreateTypeChooser = true },
                backdrop = sb,
                glassLevel = effectiveGlass,
                themeMode = preferences.themeMode,
                size = 40.dp
            ) {
                Icon(
                    imageVector = AhmuIcons.Plus,
                    contentDescription = "新增",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (metrics.isLandscape) Modifier.widthIn(max = 760.dp) else Modifier),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    CountdownTab.entries.forEach { tab ->
                        FilterPillChip(
                            label = when (tab) {
                                CountdownTab.ALL -> "全部"
                                CountdownTab.COUNTDOWNS -> "倒计时 (${preferences.countdowns.size})"
                                CountdownTab.SCHEDULES -> "日程 (${activeSchedules.size})"
                            },
                            selected = activeTab == tab,
                            onClick = { activeTab = tab }
                        )
                    }
                }
            }

            if (activeTab == CountdownTab.ALL || activeTab == CountdownTab.SCHEDULES) {
                item {
                    Text(
                        text = "自定义日程",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, start = 2.dp)
                    )
                }

                if (activeSchedules.isEmpty() && expiredSchedules.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "还没有日程，点右上角「+」即可新建",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    if (activeSchedules.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "暂无待办日程",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(activeSchedules, key = { "sch_${it.id}" }) { sc ->
                            CompactScheduleCard(
                                sc = sc,
                                isDark = isDark,
                                accentColor = scheduleGreen,
                                expired = false,
                                onEdit = {
                                    isCreatingSchedule = false
                                    editingSchedule = sc
                                },
                                onDelete = {
                                    onSaveCustomSchedules(preferences.customSchedules.filterNot { it.id == sc.id })
                                }
                            )
                        }
                    }

                    if (expiredSchedules.isNotEmpty()) {
                        item(key = "expired_schedules_toggle") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.06f else 0.045f))
                                    .clickable { showExpiredSchedules = !showExpiredSchedules }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "已过期日程 (${expiredSchedules.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (showExpiredSchedules) "收起 ▴" else "展开 ▾",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (showExpiredSchedules) {
                            items(expiredSchedules, key = { "sch_exp_${it.id}" }) { sc ->
                                CompactScheduleCard(
                                    sc = sc,
                                    isDark = isDark,
                                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    expired = true,
                                    onEdit = {
                                        isCreatingSchedule = false
                                        editingSchedule = sc
                                    },
                                    onDelete = {
                                        onSaveCustomSchedules(preferences.customSchedules.filterNot { it.id == sc.id })
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == CountdownTab.ALL || activeTab == CountdownTab.COUNTDOWNS) {
                item {
                    Text(
                        text = "重要倒计时",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                    )
                }

                if (sortedCountdowns.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "还没有倒计时，加个考试或放假目标吧",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(sortedCountdowns, key = { "cd_${it.id}" }) { cd ->
                        val days = runCatching {
                            ChronoUnit.DAYS.between(today, LocalDate.parse(cd.targetDate.take(10)))
                        }.getOrNull() ?: 0L

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                                .clickable {
                                    isCreatingCountdown = false
                                    editingItem = cd
                                }
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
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
                                        text = cd.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = cd.tag,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = cd.targetDate,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))
                            val daysText = when {
                                days > 0 -> "还剩 $days 天"
                                days == 0L -> "今天"
                                else -> "已过 ${-days} 天"
                            }
                            Text(
                                text = daysText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (days in 0..7) AhmuColors.DangerRed else MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onSaveCountdowns(preferences.countdowns.filterNot { it.id == cd.id })
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AhmuIcons.Trash,
                                    contentDescription = "删除",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreateTypeChooser) {
        AhmuFrostedBottomSheet(
            isDark = isDark,
            onDismiss = { showCreateTypeChooser = false }
        ) { dismissAnimated ->
            Text(
                text = "新建",
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                        .border(
                            width = 1.dp,
                            color = scheduleGreen.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(15.dp)
                        )
                        .clickable {
                            dismissAnimated()
                            isCreatingSchedule = true
                            editingSchedule = CustomScheduleItem(
                                id = System.currentTimeMillis(),
                                title = "",
                                date = today.toString(),
                                allDay = false,
                                time = "19:00",
                                place = "",
                                tag = "学业"
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scheduleGreen)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "新建日程",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "记录值班、实验或会议安排",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = AhmuIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(15.dp)
                        )
                        .clickable {
                            dismissAnimated()
                            isCreatingCountdown = true
                            editingItem = CountdownItem(
                                id = System.currentTimeMillis(),
                                title = "",
                                targetDate = today.plusDays(14).toString(),
                                tag = "考试"
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "新建倒计时",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "记录考试、放假等目标日期",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = AhmuIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    editingItem?.let { item ->
        CountdownEditBottomSheet(
            initial = item,
            isNew = isCreatingCountdown,
            isDark = isDark,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                val list = if (isCreatingCountdown) {
                    preferences.countdowns + updated
                } else {
                    preferences.countdowns.map { if (it.id == updated.id) updated else it }
                }
                onSaveCountdowns(list)
                editingItem = null
            }
        )
    }

    editingSchedule?.let { sc ->
        CustomScheduleEditBottomSheet(
            initial = sc,
            isNew = isCreatingSchedule,
            isDark = isDark,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                val list = if (isCreatingSchedule) {
                    preferences.customSchedules + updated
                } else {
                    preferences.customSchedules.map { if (it.id == updated.id) updated else it }
                }
                onSaveCustomSchedules(list)
                editingSchedule = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomScheduleEditBottomSheet(
    initial: CustomScheduleItem,
    isNew: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (CustomScheduleItem) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var dateStr by remember { mutableStateOf(initial.date.take(10)) }
    var allDay by remember { mutableStateOf(initial.allDay) }
    var timeStr by remember { mutableStateOf(initial.time.ifBlank { "19:00" }) }
    var place by remember { mutableStateOf(initial.place) }
    var tag by remember { mutableStateOf(initial.tag.ifBlank { "学业" }) }
    var showDatePicker by remember { mutableStateOf(false) }

    AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { _ ->
        Text(
            text = if (isNew) "新建日程" else "编辑日程",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            CompactSheetTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "日程内容，如：课题组例会",
                isDark = isDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactPickerField(
                    label = "日期",
                    value = dateStr,
                    isDark = isDark,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.28f)
                )
                CompactPickerField(
                    label = "时间",
                    value = if (allDay) "全天" else timeStr,
                    enabled = !allDay,
                    isDark = isDark,
                    onClick = {
                        val parts = timeStr.split(":").mapNotNull { it.toIntOrNull() }
                        val h = parts.getOrNull(0)?.coerceIn(0, 23) ?: 19
                        val m = parts.getOrNull(1)?.coerceIn(0, 59) ?: 0
                        TimePickerDialog(
                            context,
                            { _, pickedH, pickedM ->
                                timeStr = "%02d:%02d".format(pickedH, pickedM)
                            },
                            h,
                            m,
                            true
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "全天日程",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                LiquidToggle(
                    selected = { allDay },
                    onSelect = { allDay = it },
                    isLightTheme = !isDark
                )
            }
            CompactSheetTextField(
                value = place,
                onValueChange = { place = it },
                placeholder = "地点或备注（选填）",
                isDark = isDark
            )
            CompactTagGrid(
                options = listOf("学业", "工作", "社团", "勤工俭学", "志愿", "竞赛", "生活", "提醒"),
                selected = tag,
                isDark = isDark,
                onSelect = { tag = it }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        SheetPrimaryActionButton(
            text = "保存日程",
            isDark = isDark,
            enabled = title.trim().isNotEmpty(),
            onClick = {
                onSave(
                    initial.copy(
                        title = title.trim(),
                        date = dateStr,
                        allDay = allDay,
                        time = if (allDay) "" else timeStr,
                        place = place.trim(),
                        tag = tag.ifBlank { "日程" }
                    )
                )
            }
        )
    }

    if (showDatePicker) {
        val initialMillis = remember(dateStr) {
            runCatching { LocalDate.parse(dateStr.take(10)) }
                .getOrElse { LocalDate.now() }
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        dateStr = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountdownEditBottomSheet(
    initial: CountdownItem,
    isNew: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (CountdownItem) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var tag by remember { mutableStateOf(initial.tag) }
    var dateStr by remember { mutableStateOf(initial.targetDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { _ ->
        Text(
            text = if (isNew) "新建倒计时" else "编辑倒计时",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            CompactSheetTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "倒计时名称，如：期末考试",
                isDark = isDark
            )
            CompactPickerField(
                label = "目标日期",
                value = dateStr,
                isDark = isDark,
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            )
            CompactTagGrid(
                options = listOf("考试", "考证", "放假", "竞赛", "截止", "实践", "纪念", "自定义"),
                selected = tag,
                isDark = isDark,
                onSelect = { tag = it }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        SheetPrimaryActionButton(
            text = "保存",
            isDark = isDark,
            enabled = title.trim().isNotEmpty(),
            onClick = {
                onSave(initial.copy(title = title.trim(), tag = tag, targetDate = dateStr))
            }
        )
    }

    if (showDatePicker) {
        val initialMillis = remember(dateStr) {
            runCatching { LocalDate.parse(dateStr.take(10)) }
                .getOrElse { LocalDate.now() }
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        dateStr = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun CompactSheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.78f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.12f)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 13.dp),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun CompactPickerField(
    label: String,
    value: String,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.04f else 0.045f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        isDark -> Color.White.copy(alpha = 0.14f)
        else -> Color(0xFF0F172A).copy(alpha = 0.12f)
    }
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.85f else 0.45f),
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.42f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CompactTagGrid(
    options: List<String>,
    selected: String,
    isDark: Boolean,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { option ->
                    val isSelected = selected == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                                } else {
                                    if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.82f)
                                }
                            )
                            .let { m ->
                                if (!isSelected) {
                                    m.border(
                                        1.dp,
                                        if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.10f),
                                        CircleShape
                                    )
                                } else m
                            }
                            .clickable { onSelect(option) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSelected) {
                                if (isDark) Color(0xFF0F172A) else Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactScheduleCard(
    sc: CustomScheduleItem,
    isDark: Boolean,
    accentColor: Color,
    expired: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (expired) 0.66f else 1f)
            .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (expired) 0.16f else 0.30f),
                shape = RoundedCornerShape(15.dp)
            )
            .clickable(onClick = onEdit)
            .padding(start = 11.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(9.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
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
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accentColor.copy(alpha = 0.13f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            val timeDesc = if (sc.allDay) "全天" else sc.time.ifBlank { "全天" }
            val placeDesc = if (sc.place.isNotBlank()) " · ${sc.place}" else ""
            Text(
                text = "${sc.date} · $timeDesc$placeDesc",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AhmuIcons.Trash,
                contentDescription = "删除日程",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
