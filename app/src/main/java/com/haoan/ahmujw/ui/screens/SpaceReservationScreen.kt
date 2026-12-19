package com.haoan.ahmujw.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.haoan.ahmujw.core.auth.SilentRefreshOutcome
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.data.remote.kjyy.KjyyApiService
import com.haoan.ahmujw.data.remote.kjyy.KjyyAuthExpiredException
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.space.LostLockerItem
import com.haoan.ahmujw.domain.space.SeatItem
import com.haoan.ahmujw.domain.space.SeatStatus
import com.haoan.ahmujw.domain.space.SeminarRoomItem
import com.haoan.ahmujw.domain.space.SpaceArea
import com.haoan.ahmujw.domain.space.SpaceAreaMapConfig
import com.haoan.ahmujw.domain.space.SpaceBookingRecord
import com.haoan.ahmujw.domain.space.SpaceMainTab
import com.haoan.ahmujw.domain.space.SpaceRuleSection
import com.haoan.ahmujw.domain.space.SpaceTimeUtils
import com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.DualTimeRangeSlider
import com.haoan.ahmujw.ui.components.FilterCardHairlineDivider
import com.haoan.ahmujw.ui.components.FilterSegmentItem
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.SheetHighlightPill
import com.haoan.ahmujw.ui.components.SheetPrimaryActionButton
import com.haoan.ahmujw.ui.components.SpaceFloorplanMap
import com.haoan.ahmujw.ui.components.UnifiedFilterCard
import com.haoan.ahmujw.ui.components.filterTrackBackground
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpaceReservationScreen(
    preferences: AppPreferences,
    kjyyApi: KjyyApiService,
    effectiveGlass: GlassLevel,
    onSilentAutoLogin: suspend () -> SilentRefreshOutcome,
    onSaveKjyyToken: (String) -> Unit,
    onClearKjyySession: () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val isDark = isDarkPalette(preferences.themeMode)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val todayStr = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }
    val tomorrowStr = remember { LocalDate.now().plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE) }

    var showLoginOverlay by remember { mutableStateOf(false) }
    var isSilentConnecting by remember { mutableStateOf(false) }
    var silentLoginAttempted by remember { mutableStateOf(false) }
    var silentLoginFailedMsg by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableStateOf(SpaceMainTab.SEATS) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Seat reservation state (step comes dynamically from API: 30 min)
    var seatDates by remember { mutableStateOf(listOf(todayStr, tomorrowStr)) }
    var selectedSeatDate by remember { mutableStateOf(todayStr) }
    var seatAreas by remember { mutableStateOf<List<SpaceArea>>(emptyList()) }
    var activeAreaId by remember { mutableStateOf<String?>(null) }
    var areaMapConfig by remember { mutableStateOf<SpaceAreaMapConfig?>(null) }
    var floorplanBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var seats by remember { mutableStateOf<List<SeatItem>>(emptyList()) }
    var seatStartMin by remember { mutableIntStateOf(480) } // 08:00
    var seatEndMin by remember { mutableIntStateOf(720) }   // 12:00
    var seatStepMin by remember { mutableIntStateOf(30) }
    var seatMinDuration by remember { mutableIntStateOf(60) }
    var seatMapMode by remember { mutableStateOf(true) } // true=map, false=list
    var selectedSeat by remember { mutableStateOf<SeatItem?>(null) }
    var mapScale by remember { mutableFloatStateOf(1f) }
    var mapOffset by remember { mutableStateOf(Offset.Zero) }
    var showFullscreenMap by remember { mutableStateOf(false) }
    var showSeatConfirmSheet by remember { mutableStateOf(false) }
    var showAreaSwitchSheet by remember { mutableStateOf(false) }

    // Study / Seminar room state (step comes dynamically from API: 15 min)
    var roomDates by remember { mutableStateOf(listOf(todayStr, tomorrowStr)) }
    var selectedRoomDate by remember { mutableStateOf(todayStr) }
    var roomSearch by remember { mutableStateOf("") }
    var roomCategoryFilter by remember { mutableStateOf("全部") }
    var seminarRooms by remember { mutableStateOf<List<SeminarRoomItem>>(emptyList()) }
    var inspectedRoom by remember { mutableStateOf<SeminarRoomItem?>(null) }
    var roomStartMin by remember { mutableIntStateOf(540) } // 09:00
    var roomEndMin by remember { mutableIntStateOf(660) }   // 11:00

    // Current bookings, history, lost lockers, rules
    var bookingHistory by remember { mutableStateOf<List<SpaceBookingRecord>>(emptyList()) }
    var lostItems by remember { mutableStateOf<List<LostLockerItem>>(emptyList()) }
    var ruleSections by remember { mutableStateOf<List<SpaceRuleSection>>(emptyList()) }
    var activeRuleIndex by remember { mutableIntStateOf(0) }
    var confirmActionRecord by remember { mutableStateOf<Pair<SpaceBookingRecord, String>?>(null) }

    fun handleAuthError(e: Throwable) {
        if (e is KjyyAuthExpiredException) {
            if (!isSilentConnecting) {
                isSilentConnecting = true
                scope.launch {
                    val outcome = runCatching { onSilentAutoLogin() }.getOrDefault(SilentRefreshOutcome.FAILED)
                    isSilentConnecting = false
                    if (outcome == SilentRefreshOutcome.REFRESHED) {
                        errorMsg = null
                        silentLoginFailedMsg = null
                        onShowToast("已自动复用统一身份认证登录")
                    } else {
                        onClearKjyySession()
                        silentLoginAttempted = true
                        silentLoginFailedMsg = if (outcome == SilentRefreshOutcome.NEEDS_USER_LOGIN) {
                            "统一身份认证已过期，请重新登录一次"
                        } else {
                            "自动连接失败，可重试或手动登录"
                        }
                        errorMsg = silentLoginFailedMsg
                    }
                }
            }
        } else {
            errorMsg = e.message ?: "加载失败"
        }
    }

    fun loadSeatsForArea(areaId: String, day: String, sMin: Int, eMin: Int) {
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching {
                val cfg = kjyyApi.fetchAreaMapConfig(areaId)
                val fetchedSeats = kjyyApi.fetchSeats(
                    areaId = areaId,
                    day = day,
                    startTime = SpaceTimeUtils.minsToHhmm(sMin),
                    endTime = SpaceTimeUtils.minsToHhmm(eMin)
                )
                cfg to fetchedSeats
            }.onSuccess { (cfg, fetchedSeats) ->
                if (cfg != null) {
                    areaMapConfig = cfg
                    val dayCfg = cfg.dates.firstOrNull { it.day == day } ?: cfg.dates.firstOrNull()
                    if (dayCfg != null) {
                        seatStepMin = dayCfg.stepMinutes
                        seatMinDuration = dayCfg.minMinutes
                    }
                    val areaMapImgUrl = cfg.mapFreeUrl.ifBlank { cfg.mapConfigUrl }
                    if (areaMapImgUrl.isNotBlank()) {
                        scope.launch {
                            val bmp = kjyyApi.downloadFloorplanBitmap(areaMapImgUrl)
                            if (activeAreaId == areaId) {
                                floorplanBitmap = bmp
                            }
                        }
                    }
                }
                seats = fetchedSeats
                selectedSeat = selectedSeat?.let { prev -> fetchedSeats.firstOrNull { it.id == prev.id } }
            }.onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun loadSeatPickAndInitial(day: String) {
        if (!preferences.hasKjyySession) return
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching {
                kjyyApi.fetchSeatPick(day)
            }.onSuccess { (areas, dates) ->
                seatAreas = areas
                if (dates.isNotEmpty()) seatDates = dates
                val targetArea = activeAreaId?.takeIf { id -> areas.any { it.id == id } } ?: areas.firstOrNull()?.id
                if (targetArea != null) {
                    activeAreaId = targetArea
                    loadSeatsForArea(targetArea, day, seatStartMin, seatEndMin)
                }
            }.onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun loadRooms(day: String) {
        if (!preferences.hasKjyySession) return
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching {
                val dates = kjyyApi.fetchSeminarDates()
                val list = kjyyApi.fetchSeminarList(day)
                dates to list
            }.onSuccess { (dates, list) ->
                if (dates.isNotEmpty()) roomDates = dates
                seminarRooms = list
            }.onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun loadBookings() {
        if (!preferences.hasKjyySession) return
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching { kjyyApi.fetchSeatHistory(1, 25) }
                .onSuccess { bookingHistory = it }
                .onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun loadLostLockers() {
        if (!preferences.hasKjyySession) return
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching { kjyyApi.fetchLostLockers(1, 25) }
                .onSuccess { lostItems = it }
                .onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun loadRules() {
        if (!preferences.hasKjyySession) return
        scope.launch {
            isLoading = true
            errorMsg = null
            runCatching { kjyyApi.fetchBookingRules() }
                .onSuccess { ruleSections = it }
                .onFailure(::handleAuthError)
            isLoading = false
        }
    }

    fun refreshCurrentTab() {
        if (!preferences.hasKjyySession) return
        when (activeTab) {
            SpaceMainTab.SEATS -> loadSeatPickAndInitial(selectedSeatDate)
            SpaceMainTab.ROOMS -> loadRooms(selectedRoomDate)
            SpaceMainTab.CURRENT -> loadBookings()
            SpaceMainTab.LOST -> loadLostLockers()
            SpaceMainTab.RECORDS -> {
                loadBookings()
                if (ruleSections.isEmpty()) loadRules()
            }
        }
    }

    LaunchedEffect(preferences.hasKjyySession, activeTab) {
        if (preferences.hasKjyySession) {
            silentLoginFailedMsg = null
            refreshCurrentTab()
        } else if (!silentLoginAttempted) {
            silentLoginAttempted = true
            isSilentConnecting = true
            val outcome = runCatching { onSilentAutoLogin() }.getOrDefault(SilentRefreshOutcome.FAILED)
            isSilentConnecting = false
            if (outcome != SilentRefreshOutcome.REFRESHED) {
                silentLoginFailedMsg = if (outcome == SilentRefreshOutcome.NEEDS_USER_LOGIN) {
                    "当前未检测到有效的统一身份认证登录态，请先登录一次（后续自动复用）"
                } else {
                    "未能自动完成统一身份认证换票，可点击重试或手动登录"
                }
            }
        }
    }

    if (showLoginOverlay) {
        KjyyLoginOverlay(
            themeMode = preferences.themeMode,
            effectiveGlass = effectiveGlass,
            onTokenCaptured = { token ->
                showLoginOverlay = false
                onSaveKjyyToken(token)
                onShowToast("空间预约登录成功")
            },
            onDismiss = { showLoginOverlay = false }
        )
        return
    }

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 560

    SubpageScaffold(
        title = "空间预约",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack,
        trailing = if (preferences.hasKjyySession) {
            { scrollBackdrop ->
                GlassCircleButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        refreshCurrentTab()
                    },
                    backdrop = scrollBackdrop,
                    glassLevel = effectiveGlass,
                    themeMode = preferences.themeMode,
                    size = 42.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(AhmuIcons.Refresh, contentDescription = "刷新", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else null
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            if (!preferences.hasKjyySession) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 20.dp, isDark = isDark)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isSilentConnecting) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.4.dp)
                                Column {
                                    Text(
                                        text = "正在自动复用学校登录态…",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "无需重复输入账号密码，请稍候",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "连接图书馆空间预约",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = silentLoginFailedMsg ?: "支持外网直连，无需校园网。优先自动复用教务的统一身份认证登录态；过期后手动登录一次即可长期保存。",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(filterTrackBackground(isDark))
                                        .clickable {
                                            silentLoginAttempted = false
                                            silentLoginFailedMsg = null
                                            isSilentConnecting = true
                                            scope.launch {
                                                val outcome = runCatching { onSilentAutoLogin() }.getOrDefault(SilentRefreshOutcome.FAILED)
                                                isSilentConnecting = false
                                                silentLoginAttempted = true
                                                if (outcome != SilentRefreshOutcome.REFRESHED) {
                                                    silentLoginFailedMsg = if (outcome == SilentRefreshOutcome.NEEDS_USER_LOGIN) {
                                                        "统一身份认证已过期，请点击右侧按钮重新登录"
                                                    } else {
                                                        "自动连接失败，请点击右侧按钮登录"
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("重试自动登录", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    SheetPrimaryActionButton(
                                        text = "统一身份认证登录",
                                        isDark = isDark,
                                        onClick = { showLoginOverlay = true }
                                    )
                                }
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            // Type 7 Unified Filter Card for top tabs + secondary controls
            item {
                UnifiedFilterCard(isDark = isDark) {
                    if (isWideScreen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(filterTrackBackground(isDark))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SpaceMainTab.entries.forEach { tab ->
                                FilterSegmentItem(
                                    label = tab.label,
                                    selected = activeTab == tab,
                                    isDark = isDark,
                                    onClick = {
                                        activeTab = tab
                                        mapScale = 1f
                                        mapOffset = Offset.Zero
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(filterTrackBackground(isDark))
                                .padding(3.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(SpaceMainTab.entries) { tab ->
                                    FilterSegmentItem(
                                        label = tab.label,
                                        selected = activeTab == tab,
                                        isDark = isDark,
                                        onClick = {
                                            activeTab = tab
                                            mapScale = 1f
                                            mapOffset = Offset.Zero
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (activeTab == SpaceMainTab.SEATS) {
                        FilterCardHairlineDivider(isDark = isDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val activeArea = seatAreas.firstOrNull { it.id == activeAreaId }
                            Text(
                                text = activeArea?.let { "${it.floorName} · ${it.name}" } ?: "选择阅览区",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "切换区域 ›",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AhmuColors.AccentBlue,
                                modifier = Modifier.clickable { showAreaSwitchSheet = true }
                            )
                        }
                        FilterCardHairlineDivider(isDark = isDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(filterTrackBackground(isDark))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            seatDates.take(3).forEachIndexed { idx, d ->
                                val tag = when (idx) {
                                    0 -> "今天 ${d.takeLast(5)}"
                                    1 -> "明天 ${d.takeLast(5)}"
                                    else -> d.takeLast(5)
                                }
                                FilterSegmentItem(
                                    label = tag,
                                    selected = selectedSeatDate == d,
                                    isDark = isDark,
                                    onClick = {
                                        selectedSeatDate = d
                                        loadSeatPickAndInitial(d)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else if (activeTab == SpaceMainTab.ROOMS) {
                        FilterCardHairlineDivider(isDark = isDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(filterTrackBackground(isDark))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("全部", "单人学习室", "研讨室").forEach { cat ->
                                FilterSegmentItem(
                                    label = cat,
                                    selected = roomCategoryFilter == cat,
                                    isDark = isDark,
                                    onClick = { roomCategoryFilter = cat },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .softCardSurface(cornerRadius = 14.dp, isDark = isDark)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(errorMsg.orEmpty(), fontSize = 12.5.sp, color = Color(0xFFDC2626), modifier = Modifier.weight(1f))
                        if (errorMsg!!.contains("过期")) {
                            Text(
                                "重新登录",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AhmuColors.AccentBlue,
                                modifier = Modifier.clickable { showLoginOverlay = true }
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                SpaceMainTab.SEATS -> {
                    // Flexible 30-min slider card
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            DualTimeRangeSlider(
                                minMinutes = 450,
                                maxMinutes = 1350,
                                startMinutes = seatStartMin,
                                endMinutes = seatEndMin,
                                stepMinutes = seatStepMin,
                                minGapMinutes = seatMinDuration,
                                isDark = isDark,
                                label = "预约时段",
                                onRangeChange = { s, e ->
                                    seatStartMin = s
                                    seatEndMin = e
                                },
                                onRangeCommit = { s, e ->
                                    activeAreaId?.let { id -> loadSeatsForArea(id, selectedSeatDate, s, e) }
                                }
                            )
                        }
                    }

                    // Area quick cards
                    if (seatAreas.isNotEmpty()) {
                        item {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(seatAreas, key = { it.id }) { area ->
                                    val sel = area.id == activeAreaId
                                    Column(
                                        modifier = Modifier
                                            .width(126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (sel) Color(0xFF2563EB).copy(alpha = if (isDark) 0.24f else 0.10f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .border(
                                                width = if (sel) 1.2.dp else 0.6.dp,
                                                color = if (sel) Color(0xFF2563EB) else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                activeAreaId = area.id
                                                mapScale = 1f
                                                mapOffset = Offset.Zero
                                                loadSeatsForArea(area.id, selectedSeatDate, seatStartMin, seatEndMin)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = area.name.removePrefix("四楼"),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sel) AhmuColors.AccentBlue else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "空 ${area.freeNum} / ${area.totalNum}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Floorplan Map / List card (NO scrollbars!)
                    item {
                        val freeCount = seats.count { it.status == SeatStatus.FREE }
                        val bookedCount = seats.count { it.status == SeatStatus.BOOKED }
                        val useCount = seats.count { it.status == SeatStatus.IN_USE }
                        val leaveCount = seats.count { it.status == SeatStatus.TEMP_LEAVE }
                        val closeCount = seats.count { it.status == SeatStatus.CLOSED }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "座位分布 · 空闲 $freeCount 座",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallChipButton(
                                        text = if (seatMapMode) "列表" else "地图",
                                        isDark = isDark,
                                        onClick = { seatMapMode = !seatMapMode }
                                    )
                                    if (seatMapMode) {
                                        SmallChipButton(
                                            text = "${(mapScale * 100).toInt()}%",
                                            isDark = isDark,
                                            onClick = {
                                                mapScale = 1f
                                                mapOffset = Offset.Zero
                                            }
                                        )
                                        SmallChipButton(
                                            text = "全屏",
                                            isDark = isDark,
                                            onClick = { showFullscreenMap = true }
                                        )
                                    }
                                }
                            }

                            if (seatMapMode) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    SpaceFloorplanMap(
                                        seats = seats,
                                        selectedSeatId = selectedSeat?.id,
                                        floorplanBitmap = floorplanBitmap,
                                        isDark = isDark,
                                        scale = mapScale,
                                        offset = mapOffset,
                                        onTransformChange = { ns, no ->
                                            mapScale = ns
                                            mapOffset = no
                                        },
                                        onSeatTap = { seat ->
                                            if (seat.status == SeatStatus.FREE) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedSeat = seat
                                            } else {
                                                onShowToast("${seat.no}号座当前${seat.status.label}")
                                            }
                                        },
                                        modifier = Modifier
                                            .widthIn(max = if (isWideScreen) 840.dp else 480.dp)
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                    )
                                }
                            } else {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    seats.filter { it.status == SeatStatus.FREE }.forEach { seat ->
                                        val isSel = selectedSeat?.id == seat.id
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSel) Color(0xFF0F172A) else Color(0xFF10B981).copy(alpha = 0.14f)
                                                )
                                                .clickable { selectedSeat = seat }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = seat.no,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSel) Color.White else Color(0xFF059669)
                                            )
                                        }
                                    }
                                }
                            }

                            // 5-status legend
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LegendDot(Color(0xFF10B981), "可用 $freeCount")
                                LegendDot(Color(0xFF2563EB), "预约 $bookedCount")
                                LegendDot(Color(0xFF64748B), "已用 $useCount")
                                LegendDot(Color(0xFFF59E0B), "暂离 $leaveCount")
                                LegendDot(Color(0xFFEF4444), "停用 $closeCount")
                            }
                        }
                    }

                    // Selected seat action card
                    selectedSeat?.let { seat ->
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "已选 ${seat.no} 号座",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$selectedSeatDate · ${SpaceTimeUtils.minsToHhmm(seatStartMin)}–${SpaceTimeUtils.minsToHhmm(seatEndMin)}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SmallChipButton(
                                    text = if (seat.isCollected) "已收藏" else "收藏",
                                    isDark = isDark,
                                    onClick = {
                                        scope.launch {
                                            runCatching { kjyyApi.toggleSeatCollect(seat.id, !seat.isCollected) }
                                                .onSuccess { res ->
                                                    onShowToast(res.message)
                                                    loadSeatsForArea(activeAreaId ?: return@onSuccess, selectedSeatDate, seatStartMin, seatEndMin)
                                                }
                                                .onFailure(::handleAuthError)
                                        }
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF0F172A))
                                        .clickable { showSeatConfirmSheet = true }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("立即预约", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }

                SpaceMainTab.ROOMS -> {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(roomDates.take(7)) { day ->
                                val sel = day == selectedRoomDate
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) Color(0xFF0F172A) else MaterialTheme.colorScheme.surface)
                                        .border(0.6.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedRoomDate = day
                                            loadRooms(day)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = day.takeLast(5),
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = roomSearch,
                            onValueChange = { roomSearch = it },
                            placeholder = { Text("搜索学习室 / 研讨室名称", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val filteredRooms = seminarRooms.filter { r ->
                        val catOk = when (roomCategoryFilter) {
                            "单人学习室" -> r.name.contains("单人") || r.categoryName.contains("单人")
                            "研讨室" -> r.name.contains("研讨") || r.categoryName.contains("研讨")
                            else -> true
                        }
                        val qOk = roomSearch.isBlank() || r.name.contains(roomSearch.trim(), ignoreCase = true)
                        catOk && qOk
                    }

                    items(filteredRooms, key = { it.id }) { room ->
                        val busyCount = room.occupiedRanges.size
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                .clickable {
                                    inspectedRoom = room
                                    roomStartMin = 540
                                    roomEndMin = 660
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(room.name, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        "${room.floorName} · ${room.categoryName} · 步长 ${room.stepMinutes} 分钟${if (room.isLargeRoom) " · 需申请表" else ""}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (busyCount == 0) Color(0xFF10B981).copy(alpha = 0.14f) else Color(0xFF2563EB).copy(alpha = 0.12f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (busyCount == 0) "全天空闲" else "已约 ${busyCount} 段",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (busyCount == 0) Color(0xFF059669) else AhmuColors.AccentBlue
                                    )
                                }
                            }
                            if (room.tags.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    room.tags.take(4).forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(filterTrackBackground(isDark))
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(tag, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SpaceMainTab.CURRENT -> {
                    val activeList = bookingHistory.filter { it.isActive }
                    if (activeList.isEmpty()) {
                        item {
                            EmptyHintCard("当前没有进行中的预约", isDark)
                        }
                    } else {
                        items(activeList, key = { it.id }) { rec ->
                            BookingRecordCard(
                                record = rec,
                                isDark = isDark,
                                onToggleRelay = { on ->
                                    scope.launch {
                                        runCatching { kjyyApi.setRelayStatus(rec.id, rec.areaId, on) }
                                            .onSuccess { res ->
                                                onShowToast(res.message)
                                                loadBookings()
                                            }
                                            .onFailure(::handleAuthError)
                                    }
                                },
                                onToggleLight = { on ->
                                    scope.launch {
                                        runCatching { kjyyApi.setLightStatus(rec.id, rec.areaId, on) }
                                            .onSuccess { res ->
                                                onShowToast(res.message)
                                                loadBookings()
                                            }
                                            .onFailure(::handleAuthError)
                                    }
                                },
                                onBrightnessCommit = { v ->
                                    scope.launch {
                                        runCatching { kjyyApi.setLightBrightness(rec.id, rec.areaId, v) }
                                            .onSuccess { res -> onShowToast(res.message) }
                                            .onFailure(::handleAuthError)
                                    }
                                },
                                onAction = { action -> confirmActionRecord = rec to action }
                            )
                        }
                    }
                }

                SpaceMainTab.LOST -> {
                    if (lostItems.isEmpty()) {
                        item { EmptyHintCard("暂无物品招领记录", isDark) }
                    } else {
                        items(lostItems, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.boxName, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(item.statusText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AhmuColors.AccentBlue)
                                }
                                Text(item.itemDesc, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.dateText.isNotBlank()) {
                                    Text(item.dateText, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                SpaceMainTab.RECORDS -> {
                    if (ruleSections.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("预约规则", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ruleSections.indices.toList()) { idx ->
                                        FilterSegmentItem(
                                            label = ruleSections[idx].title,
                                            selected = idx == activeRuleIndex,
                                            isDark = isDark,
                                            onClick = { activeRuleIndex = idx }
                                        )
                                    }
                                }
                                Text(
                                    text = ruleSections.getOrNull(activeRuleIndex)?.content.orEmpty(),
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(bookingHistory, key = { "hist_${it.id}" }) { rec ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softCardSurface(cornerRadius = 14.dp, isDark = isDark)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rec.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(rec.statusName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(rec.location, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rec.beginTime} – ${rec.endTime}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Area switcher bottom sheet
    if (showAreaSwitchSheet) {
        AhmuFrostedBottomSheet(isDark = isDark, onDismiss = { showAreaSwitchSheet = false }) { dismiss ->
            SheetHighlightPill("图书馆 · 四层", isDark = isDark)
            Spacer(Modifier.height(10.dp))
            Text("切换阅览区域", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            seatAreas.forEach { area ->
                val sel = area.id == activeAreaId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) Color(0xFF2563EB).copy(alpha = 0.12f) else filterTrackBackground(isDark))
                        .clickable {
                            activeAreaId = area.id
                            mapScale = 1f
                            mapOffset = Offset.Zero
                            loadSeatsForArea(area.id, selectedSeatDate, seatStartMin, seatEndMin)
                            dismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(area.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) AhmuColors.AccentBlue else MaterialTheme.colorScheme.onSurface)
                    Text("空 ${area.freeNum} / ${area.totalNum}", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
            }
            SheetPrimaryActionButton(text = "收起", isDark = isDark, onClick = dismiss)
        }
    }

    // Seat booking confirmation sheet
    if (showSeatConfirmSheet && selectedSeat != null) {
        val seat = selectedSeat!!
        AhmuFrostedBottomSheet(isDark = isDark, onDismiss = { showSeatConfirmSheet = false }) { dismiss ->
            SheetHighlightPill("座位预约确认", isDark = isDark)
            Spacer(Modifier.height(10.dp))
            Text("${seat.areaName.ifBlank { "四楼阅览区" }} · ${seat.no} 号座", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(
                "$selectedSeatDate  ${SpaceTimeUtils.minsToHhmm(seatStartMin)} – ${SpaceTimeUtils.minsToHhmm(seatEndMin)}（${SpaceTimeUtils.formatDuration(seatEndMin - seatStartMin)}）",
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            SheetPrimaryActionButton(text = "确认预约", isDark = isDark, onClick = {
                scope.launch {
                    runCatching {
                        kjyyApi.confirmSeatBooking(
                            seatId = seat.id,
                            day = selectedSeatDate,
                            startTime = SpaceTimeUtils.minsToHhmm(seatStartMin),
                            endTime = SpaceTimeUtils.minsToHhmm(seatEndMin)
                        )
                    }.onSuccess { res ->
                        onShowToast(res.message)
                        dismiss()
                        if (res.ok) {
                            activeTab = SpaceMainTab.CURRENT
                            loadBookings()
                        }
                    }.onFailure(::handleAuthError)
                }
            })
        }
    }

    // Study / Seminar room detail & 15-min slider sheet
    inspectedRoom?.let { room ->
        val safeMinStart = room.startMinutes
        val safeMaxEnd = room.endMinutes.coerceAtLeast(safeMinStart + 60)
        val safeStart = roomStartMin.coerceIn(safeMinStart, safeMaxEnd - 60)
        val safeEnd = roomEndMin.coerceIn(safeStart + 60, safeMaxEnd)
        AhmuFrostedBottomSheet(isDark = isDark, onDismiss = { inspectedRoom = null }) { dismiss ->
            SheetHighlightPill("${room.categoryName} · 步长 ${room.stepMinutes} 分钟", isDark = isDark)
            Spacer(Modifier.height(10.dp))
            Text(room.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "${room.floorName} · 容量 ${room.minCapacity}–${room.maxCapacity} 人 · $selectedRoomDate",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            DualTimeRangeSlider(
                minMinutes = safeMinStart,
                maxMinutes = safeMaxEnd,
                startMinutes = safeStart,
                endMinutes = safeEnd,
                stepMinutes = room.stepMinutes,
                minGapMinutes = 60,
                occupiedRanges = room.occupiedRanges,
                isDark = isDark,
                label = "选择时段",
                onRangeChange = { s, e ->
                    roomStartMin = s
                    roomEndMin = e
                }
            )
            if (room.isLargeRoom) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "提示：大型研讨室需填写并上传《大型研讨室使用申请表》，审核通过后生效。",
                    fontSize = 12.sp,
                    color = Color(0xFFD97706)
                )
            }
            Spacer(Modifier.height(14.dp))
            SheetPrimaryActionButton(text = "收起", isDark = isDark, onClick = dismiss)
        }
    }

    // Fullscreen pinch-zoom seat map dialog (ZERO scrollbars!)
    if (showFullscreenMap) {
        Dialog(
            onDismissRequest = { showFullscreenMap = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = areaMapConfig?.areaName ?: "座位分布地图",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallChipButton(
                                text = "重置",
                                isDark = isDark,
                                onClick = {
                                    mapScale = 1f
                                    mapOffset = Offset.Zero
                                }
                            )
                            SmallChipButton(
                                text = "完成",
                                isDark = isDark,
                                onClick = { showFullscreenMap = false }
                            )
                        }
                    }
                    SpaceFloorplanMap(
                        seats = seats,
                        selectedSeatId = selectedSeat?.id,
                        floorplanBitmap = floorplanBitmap,
                        isDark = isDark,
                        scale = mapScale,
                        offset = mapOffset,
                        onTransformChange = { ns, no ->
                            mapScale = ns
                            mapOffset = no
                        },
                        onSeatTap = { seat ->
                            if (seat.status == SeatStatus.FREE) {
                                selectedSeat = seat
                                onShowToast("已选择 ${seat.no} 号座")
                            } else {
                                onShowToast("${seat.no}号座当前${seat.status.label}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    // Confirm sensitive seat action (sign in / leave / checkout / cancel)
    confirmActionRecord?.let { (rec, action) ->
        val (title, path) = when (action) {
            "signin" -> "确认签到" to "/v4/space/signin"
            "leave" -> "确认临时离开" to "/v4/space/leave"
            "checkout" -> "确认完全离开" to "/v4/space/checkout"
            else -> "确认取消预约" to "/v4/space/cancel"
        }
        AhmuFrostedBottomSheet(isDark = isDark, onDismiss = { confirmActionRecord = null }) { dismiss ->
            SheetHighlightPill(rec.title, isDark = isDark)
            Spacer(Modifier.height(10.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            SheetPrimaryActionButton(text = title, isDark = isDark, onClick = {
                scope.launch {
                    runCatching { kjyyApi.performSeatAction(path, rec.id, isCrypto = action != "cancel") }
                        .onSuccess { res ->
                            onShowToast(res.message)
                            dismiss()
                            loadBookings()
                        }
                        .onFailure(::handleAuthError)
                }
            })
        }
    }
}

@Composable
private fun BookingRecordCard(
    record: SpaceBookingRecord,
    isDark: Boolean,
    onToggleRelay: (Boolean) -> Unit,
    onToggleLight: (Boolean) -> Unit,
    onBrightnessCommit: (Int) -> Unit,
    onAction: (String) -> Unit
) {
    var localBrightness by remember(record.id, record.lightBrightness) {
        mutableFloatStateOf(record.lightBrightness.toFloat())
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(record.location, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(record.statusName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
            }
        }
        Text("${record.beginTime} – ${record.endTime}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (record.hasRelay || record.hasLight) {
            FilterCardHairlineDivider(isDark = isDark)
            if (record.hasRelay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("桌面电源", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    Switch(checked = record.relayOn, onCheckedChange = onToggleRelay)
                }
            }
            if (record.hasLight) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("桌面阅览灯", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    Switch(checked = record.lightOn, onCheckedChange = onToggleLight)
                }
                if (record.lightOn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("亮度 ${localBrightness.toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = localBrightness,
                            onValueChange = { localBrightness = it },
                            onValueChangeFinished = { onBrightnessCommit(localBrightness.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(activeTrackColor = Color(0xFF2563EB)),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (record.canSignIn) SmallChipButton("签到", isDark) { onAction("signin") }
            if (record.canLeave) SmallChipButton("暂离", isDark) { onAction("leave") }
            if (record.canCheckout) SmallChipButton("完全离开", isDark) { onAction("checkout") }
            if (record.canCancel) SmallChipButton("取消", isDark) { onAction("cancel") }
        }
    }
}

@Composable
private fun EmptyHintCard(text: String, isDark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
            .padding(vertical = 28.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SmallChipButton(text: String, isDark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(filterTrackBackground(isDark))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
