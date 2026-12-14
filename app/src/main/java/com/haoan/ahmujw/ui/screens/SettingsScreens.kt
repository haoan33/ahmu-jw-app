package com.haoan.ahmujw.ui.screens

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.kyant.LiquidSlider
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.notification.LiveNotificationDiagnostic
import com.haoan.ahmujw.ui.state.SubRoute
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun SettingsHomeScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onToggleWeekend: (Boolean) -> Unit,
    onSetGlassLevel: (GlassLevel) -> Unit,
    onSetCardGlassBlur: (Float) -> Unit,
    onSetMenuGlassBlur: (Float) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onNavigateSub: (SubRoute) -> Unit,
    onInspectLiveNotification: () -> LiveNotificationDiagnostic,
    onTriggerTestLiveNotification: (Boolean) -> LiveNotificationDiagnostic,
    onClearTestLiveNotification: () -> LiveNotificationDiagnostic,
    onOpenLiveNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatteryKeepAliveSettings: () -> Unit,
    onBack: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    var liveDiag by remember { mutableStateOf(onInspectLiveNotification()) }
    SubpageScaffold(
        title = "设置",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Weekend toggle row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "显示周末课表",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = preferences.showWeekend,
                        onCheckedChange = onToggleWeekend
                    )
                }
            }

            item {
                SettingNavRow(
                    title = "作息与每日节数",
                    valueText = "${preferences.dailyUnits} 节制",
                    isDark = isDark,
                    onClick = { onNavigateSub(SubRoute.SETTINGS_BELLS) }
                )
            }

            item {
                SettingNavRow(
                    title = "背景设置",
                    valueText = if (preferences.useCustomBg && preferences.customBgUri.isNotBlank()) "自定义图片" else "默认晴空",
                    isDark = isDark,
                    onClick = { onNavigateSub(SubRoute.SETTINGS_BG) }
                )
            }

            // Glass Level row
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "液态玻璃",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            GlassLevel.FULL to "全开",
                            GlassLevel.MEDIUM to "适中",
                            GlassLevel.OFF to "关闭"
                        ).forEach { (level, label) ->
                            FilterPillChip(
                                label = label,
                                selected = preferences.glassLevel == level,
                                onClick = { onSetGlassLevel(level) }
                            )
                        }
                    }
                }
            }

            // Categorized blur strength: Type 5 (main cards) & Type 4 (menus/filters). Type 1 buttons are fixed 0 blur.
            item {
                val blurBackdrop = rememberLayerBackdrop()
                val isLightTheme = !isDark
                val cardShape = RoundedCornerShape(18.dp)
                val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                val shadowCol = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softBoxShadow(cardShape, if (isDark) 18.dp else 14.dp, offsetY = if (isDark) 5.dp else 3.dp, color = shadowCol)
                        .clip(cardShape)
                        .border(1.dp, borderCol, cardShape)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .layerBackdrop(blurBackdrop)
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "主内容卡片模糊",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (preferences.cardGlassBlur < 0.03f) "全透" else "${(preferences.cardGlassBlur * 100).toInt()}%",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiquidSlider(
                            value = { preferences.cardGlassBlur },
                            onValueChange = onSetCardGlassBlur,
                            valueRange = 0f..1f,
                            visibilityThreshold = 0.005f,
                            backdrop = blurBackdrop,
                            isLightTheme = isLightTheme
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "菜单与筛选模糊",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (preferences.menuGlassBlur < 0.03f) "全透" else "${(preferences.menuGlassBlur * 100).toInt()}%",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiquidSlider(
                            value = { preferences.menuGlassBlur },
                            onValueChange = onSetMenuGlassBlur,
                            valueRange = 0f..1f,
                            visibilityThreshold = 0.005f,
                            backdrop = blurBackdrop,
                            isLightTheme = isLightTheme
                        )
                    }
                }
            }

            // Theme Mode row
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "深色模式",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to "跟随系统",
                            ThemeMode.LIGHT to "浅色",
                            ThemeMode.DARK to "深色"
                        ).forEach { (mode, label) ->
                            FilterPillChip(
                                label = label,
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) }
                            )
                        }
                    }
                }
            }

            // Temporary test trigger for Android 16+ Live Updates / ColorOS Fluid Cloud preview
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "上课实况通知测试",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val statusSummary = buildString {
                        append(if (liveDiag.hasNotificationPermission) "通知权限：已允许" else "通知权限：未开启")
                        when (liveDiag.canPostPromoted) {
                            true -> append(" · 实况胶囊：已允许")
                            false -> append(" · 实况胶囊：未开启")
                            null -> if (!liveDiag.isAndroid16OrAbove) append(" · 仅安卓16+支持胶囊")
                        }
                        append(if (liveDiag.canScheduleExactAlarms) " · 准时刷新：已就绪" else " · 准时刷新：未开启")
                        append(if (liveDiag.isIgnoringBatteryOptimizations) " · 后台防杀：已放行" else " · 后台防杀：未放行")
                    }
                    Text(
                        text = "$statusSummary（测试时哪怕把软件划掉，倒计时也会每分钟自动刷新）",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(
                            label = "模拟即将上课",
                            selected = false,
                            onClick = { liveDiag = onTriggerTestLiveNotification(false) }
                        )
                        FilterPillChip(
                            label = "模拟正在上课",
                            selected = liveDiag.isTestPreviewActive,
                            onClick = { liveDiag = onTriggerTestLiveNotification(true) }
                        )
                        FilterPillChip(
                            label = "清除提醒",
                            selected = false,
                            onClick = { liveDiag = onClearTestLiveNotification() }
                        )
                    }
                    SettingsQuickLinkRow(
                        text = "检查「实况通知 / 流体云」开关",
                        isDark = isDark,
                        onClick = {
                            onOpenLiveNotificationSettings()
                            liveDiag = onInspectLiveNotification()
                        }
                    )
                    SettingsQuickLinkRow(
                        text = if (liveDiag.canScheduleExactAlarms) "「准时刷新闹钟」权限已开启 ›" else "开启「准时刷新闹钟」（保证倒计时每分钟更新）",
                        isDark = isDark,
                        onClick = {
                            onOpenExactAlarmSettings()
                            liveDiag = onInspectLiveNotification()
                        }
                    )
                    SettingsQuickLinkRow(
                        text = if (liveDiag.isIgnoringBatteryOptimizations) "「后台唤醒 / 自启动」设置" else "放行「后台自启动」（软件不在后台也能按时弹出）",
                        isDark = isDark,
                        onClick = {
                            onOpenBatteryKeepAliveSettings()
                            liveDiag = onInspectLiveNotification()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsQuickLinkRow(
    text: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingNavRow(
    title: String,
    valueText: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = AhmuIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SettingsBellsScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSetDailyUnits: (Int) -> Unit,
    onSetCustomBells: (List<BellPeriod>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isDarkPalette(preferences.themeMode)
    val resolved = BellScheduleDefaults.resolvePeriods(preferences.customBellPeriods) +
        listOf(BellPeriod(14, "23:10", "23:50"))
    val activePeriods = resolved.take(preferences.dailyUnits.coerceIn(10, 14))

    fun openTimePicker(initial: String, onPicked: (String) -> Unit) {
        val parts = initial.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 30
        TimePickerDialog(context, { _, pickedH, pickedM ->
            onPicked("%02d:%02d".format(pickedH, pickedM))
        }, h, m, true).show()
    }

    SubpageScaffold(
        title = "作息与每日节数",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "每日课程节数",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilterPillChip(
                            label = "－",
                            selected = false,
                            onClick = { onSetDailyUnits((preferences.dailyUnits - 1).coerceIn(10, 14)) }
                        )
                        Text(
                            text = "${preferences.dailyUnits}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FilterPillChip(
                            label = "＋",
                            selected = false,
                            onClick = { onSetDailyUnits((preferences.dailyUnits + 1).coerceIn(10, 14)) }
                        )
                    }
                }
            }

            items(activePeriods, key = { it.unit }) { period ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "第 ${period.unit} 节",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    FilterPillChip(
                        label = period.startTime,
                        selected = false,
                        onClick = {
                            openTimePicker(period.startTime) { newStart ->
                                val next = activePeriods.map {
                                    if (it.unit == period.unit) it.copy(startTime = newStart) else it
                                }
                                onSetCustomBells(next)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(6.dp))
                    FilterPillChip(
                        label = period.endTime,
                        selected = false,
                        onClick = {
                            openTimePicker(period.endTime) { newEnd ->
                                val next = activePeriods.map {
                                    if (it.unit == period.unit) it.copy(endTime = newEnd) else it
                                }
                                onSetCustomBells(next)
                            }
                        }
                    )
                }
            }

            if (preferences.customBellPeriods.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = { onSetCustomBells(emptyList()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("恢复默认作息时间")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsBackgroundScreen(
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onSetUseCustomBg: (Boolean) -> Unit,
    onSaveBackground: (String, Float, Float, Set<String>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isDarkPalette(preferences.themeMode)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onSetUseCustomBg(true)
            onSaveBackground(
                uri.toString(),
                preferences.bgBrightness,
                preferences.bgOpacity,
                preferences.bgEnabledPages
            )
        }
    }

    val legacyImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onSetUseCustomBg(true)
            onSaveBackground(
                uri.toString(),
                preferences.bgBrightness,
                preferences.bgOpacity,
                preferences.bgEnabledPages
            )
        }
    }

    val pagesList = listOf(
        "today" to "今日",
        "schedule" to "课表",
        "grades" to "成绩",
        "mine" to "我的"
    )

    SubpageScaffold(
        title = "背景设置",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top selector: Default (晴空浅蓝) vs Custom Background (switching to Default preserves saved custom URI/settings)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "背景模式",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(
                            label = "默认晴空",
                            selected = !preferences.useCustomBg,
                            onClick = { onSetUseCustomBg(false) }
                        )
                        FilterPillChip(
                            label = "自定义背景",
                            selected = preferences.useCustomBg,
                            onClick = { onSetUseCustomBg(true) }
                        )
                    }
                }
            }

            if (preferences.useCustomBg) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }.onFailure {
                                    runCatching { legacyImagePicker.launch("image/*") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (preferences.customBgUri.isBlank()) "选择相册图片" else "更换背景图")
                        }
                        if (preferences.customBgUri.isNotBlank()) {
                            OutlinedButton(onClick = {
                                onSaveBackground("", 1.0f, 0.85f, preferences.bgEnabledPages)
                            }) {
                                Text("清除")
                            }
                        }
                    }
                }

                item {
                    val sliderBgBackdrop = rememberLayerBackdrop()
                    val isLight = !isDark
                    val cardShape = RoundedCornerShape(18.dp)
                    val borderCol = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)
                    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.32f) else Color(0xFF0F172A).copy(alpha = 0.055f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softBoxShadow(cardShape, if (isDark) 18.dp else 14.dp, offsetY = if (isDark) 5.dp else 3.dp, color = shadowCol)
                            .clip(cardShape)
                            .border(1.dp, borderCol, cardShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .layerBackdrop(sliderBgBackdrop)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "背景亮度  ${(preferences.bgBrightness * 100).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LiquidSlider(
                                value = { preferences.bgBrightness },
                                onValueChange = { b ->
                                    onSaveBackground(preferences.customBgUri, b, preferences.bgOpacity, preferences.bgEnabledPages)
                                },
                                valueRange = 0.35f..1.20f,
                                visibilityThreshold = 0.01f,
                                backdrop = sliderBgBackdrop,
                                isLightTheme = isLight
                            )
                            Text(
                                text = "不透明度  ${(preferences.bgOpacity * 100).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LiquidSlider(
                                value = { preferences.bgOpacity },
                                onValueChange = { op ->
                                    onSaveBackground(preferences.customBgUri, preferences.bgBrightness, op, preferences.bgEnabledPages)
                                },
                                valueRange = 0.15f..1.0f,
                                visibilityThreshold = 0.01f,
                                backdrop = sliderBgBackdrop,
                                isLightTheme = isLight
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 18.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "生效页面",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        pagesList.forEach { (key, label) ->
                            val enabled = key in preferences.bgEnabledPages
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { checked ->
                                        val updated = if (checked) {
                                            preferences.bgEnabledPages + key
                                        } else {
                                            preferences.bgEnabledPages - key
                                        }
                                        onSaveBackground(
                                            preferences.customBgUri,
                                            preferences.bgBrightness,
                                            preferences.bgOpacity,
                                            updated
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ElectiveStatusScreen(
    preferences: AppPreferences,
    status: ElectiveCourseStatus?,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    SubpageScaffold(
        title = "选课开放状态",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        Box(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = topInset + 6.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .softCardSurface(cornerRadius = 22.dp, isDark = isDarkPalette(preferences.themeMode))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (status == null) {
                    Text(
                        text = "请先登录后查询当前选课轮次状态。",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onOpenLogin) {
                        Text("统一身份认证登录")
                    }
                } else {
                    Text(
                        text = if (status.isOpen) "选课系统开放啦，准备冲！" else "还没到选课时间，安心摸鱼～",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (status.isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (status.isOpen) status.message else "${status.message}\n放心去玩不用蹲点刷新，开放时会第一时间告诉你。",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    status.roundTitles.forEach { round ->
                        Text(
                            text = "• $round",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
