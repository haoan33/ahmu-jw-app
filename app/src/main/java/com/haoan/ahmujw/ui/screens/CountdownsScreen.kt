package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@Composable
fun CountdownsScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSaveCountdowns: (List<CountdownItem>) -> Unit,
    onBack: () -> Unit
) {
    var editingItem by remember { mutableStateOf<CountdownItem?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val isDark = isDarkPalette(preferences.themeMode)

    val sortedList = remember(preferences.countdowns, today) {
        preferences.countdowns.sortedBy { cd ->
            runCatching { LocalDate.parse(cd.targetDate.take(10)) }.getOrNull() ?: LocalDate.MAX
        }
    }

    SubpageScaffold(
        title = "倒计时管理",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack,
        trailing = { sb ->
                GlassCircleButton(
                    onClick = {
                        isCreating = true
                        editingItem = CountdownItem(
                            id = System.currentTimeMillis(),
                            title = "",
                            targetDate = today.plusDays(14).toString(),
                            tag = "考试"
                        )
                    },
                    backdrop = sb,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    size = 40.dp
                ) {
                    Icon(
                        imageVector = AhmuIcons.Plus,
                        contentDescription = "新增倒计时",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
        }
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (sortedList.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "还没有倒计时呢，点右上角加个放假或考试目标，日子更有盼头～",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sortedList, key = { it.id }) { cd ->
                    val days = runCatching {
                        ChronoUnit.DAYS.between(today, LocalDate.parse(cd.targetDate.take(10)))
                    }.getOrNull() ?: 0L

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
                            .clickable {
                                isCreating = false
                                editingItem = cd
                            }
                            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = cd.tag,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = cd.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cd.targetDate,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val daysText = when {
                            days > 0 -> "还剩 $days 天"
                            days == 0L -> "今天"
                            else -> "已过 ${-days} 天"
                        }
                        Text(
                            text = daysText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (days in 0..7) AhmuColors.DangerRed else MaterialTheme.colorScheme.primary
                        )

                        IconButton(onClick = {
                            onSaveCountdowns(preferences.countdowns.filterNot { it.id == cd.id })
                        }) {
                            Icon(
                                imageVector = AhmuIcons.Trash,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        CountdownEditBottomSheet(
            initial = item,
            isNew = isCreating,
            isDark = isDark,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                val list = if (isCreating) {
                    preferences.countdowns + updated
                } else {
                    preferences.countdowns.map { if (it.id == updated.id) updated else it }
                }
                onSaveCountdowns(list)
                editingItem = null
            }
        )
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

    com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismiss ->
        com.haoan.ahmujw.ui.components.SheetHighlightPill(
            text = if (isNew) "新建倒计时" else "编辑倒计时",
            isDark = isDark
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (title.isNotBlank()) title else (if (isNew) "添加目标日程" else "修改倒计时"),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("考试", "放假", "自定义").forEach { option ->
                    FilterPillChip(
                        label = option,
                        selected = tag == option,
                        onClick = { tag = option }
                    )
                }
            }
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("目标日期：$dateStr")
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        com.haoan.ahmujw.ui.components.SheetPrimaryActionButton(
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
