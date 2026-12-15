package com.haoan.ahmujw.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.ui.components.AhmuFrostedBottomSheet
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.LocalAhmuWindowMetrics
import com.haoan.ahmujw.ui.components.SheetHighlightPill
import com.haoan.ahmujw.ui.components.SheetPrimaryActionButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate

private var emptyRoomsWarmedUp = false

internal fun shortCampusName(raw: String): String {
    val trimmed = CampusNameFormatter.normalize(raw).trim()
    return when {
        trimmed.contains("杏林") -> "杏林路校区"
        trimmed.contains("梅山") -> "梅山路"
        trimmed.contains("翡翠") -> "翡翠路"
        trimmed.contains("见习") -> "见习"
        else -> {
            val cleaned = trimmed
                .replace("（", "")
                .replace("）", "")
                .replace("(", "")
                .replace(")", "")
                .removeSuffix("校区")
                .removeSuffix("学院")
                .trim()
            cleaned.ifBlank { trimmed }
        }
    }
}

private data class RoomDateOption(
    val date: LocalDate,
    val dateStr: String,
    val topLabel: String,
    val dayLabel: String,
    val isWeekend: Boolean
)

@Composable
fun EmptyRoomsScreen(
    preferences: AppPreferences,
    campuses: List<CampusInfo>,
    selectedBuildingId: String,
    selectedDate: String,
    rooms: List<ClassroomOccupancyItem>,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onSelectBuilding: (campusId: String, buildingId: String) -> Unit,
    onSelectDate: (String) -> Unit,
    onBack: () -> Unit
) {
    var fullListReady by remember { mutableStateOf(emptyRoomsWarmedUp) }

    LaunchedEffect(Unit) {
        if (!fullListReady) {
            // Wait until the 550ms open animation fully settles before appending off-screen items
            // so high-res tablets never stutter mid-flight.
            delay(580L)
            fullListReady = true
            emptyRoomsWarmedUp = true
            delay(40L)
        } else {
            delay(600L)
        }
        onEnterScreen()
    }

    var selectedCampusId by remember(campuses, selectedBuildingId, preferences.activeCampusId) {
        val matched = campuses.firstOrNull { c -> c.buildings.any { it.id == selectedBuildingId } }?.id
            ?: campuses.firstOrNull { it.id == preferences.activeCampusId }?.id
            ?: campuses.firstOrNull()?.id.orEmpty()
        mutableStateOf(matched)
    }
    var selectedFloor by remember { mutableStateOf("ALL") }
    var showLocationSheet by remember { mutableStateOf(false) }

    val activeCampus = campuses.firstOrNull { it.id == selectedCampusId } ?: campuses.firstOrNull()
    val buildings = activeCampus?.buildings.orEmpty()
    val activeBuilding = buildings.firstOrNull { it.id == selectedBuildingId } ?: buildings.firstOrNull()
    val metrics = LocalAhmuWindowMetrics.current

    val locationTitle = remember(activeCampus, activeBuilding) {
        val cName = activeCampus?.name?.let(::shortCampusName).orEmpty()
        val bName = activeBuilding?.name.orEmpty()
        when {
            cName.isNotBlank() && bName.isNotBlank() -> "$cName · $bName"
            bName.isNotBlank() -> bName
            cName.isNotBlank() -> cName
            else -> "选择校区与楼栋"
        }
    }

    val floors = remember(rooms) {
        rooms.mapNotNull { r -> r.floor.trim().takeIf { it.isNotEmpty() } }
            .distinct()
            .sortedBy { it.filter(Char::isDigit).toIntOrNull() ?: 99 }
    }

    val filteredRooms = remember(rooms, selectedFloor) {
        rooms.filter { r ->
            selectedFloor == "ALL" || r.floor.trim() == selectedFloor
        }
    }

    val dateOptions = remember {
        val today = LocalDate.now()
        (0L..6L).map { offset ->
            val d = today.plusDays(offset)
            val top = when (offset) {
                0L -> "今天"
                1L -> "明天"
                2L -> "后天"
                else -> when (d.dayOfWeek) {
                    DayOfWeek.MONDAY -> "周一"
                    DayOfWeek.TUESDAY -> "周二"
                    DayOfWeek.WEDNESDAY -> "周三"
                    DayOfWeek.THURSDAY -> "周四"
                    DayOfWeek.FRIDAY -> "周五"
                    DayOfWeek.SATURDAY -> "周六"
                    DayOfWeek.SUNDAY -> "周日"
                }
            }
            val dayText = if (offset > 0L && d.dayOfMonth == 1) {
                "${d.monthValue}/1"
            } else {
                d.dayOfMonth.toString()
            }
            val isWknd = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
            RoomDateOption(
                date = d,
                dateStr = d.toString(),
                topLabel = top,
                dayLabel = dayText,
                isWeekend = isWknd
            )
        }
    }

    val isDark = isDarkPalette(preferences.themeMode)

    SubpageScaffold(
        title = "空教室查询",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset + 2.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                val selBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                val selFg = if (isDark) Color(0xFF0F172A) else Color.White
                val wkndFg = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                val accentCol = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                val dividerCol = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.65f else 0.75f)
                val trackBg = if (isDark) Color(0xFF1B1F28) else Color(0xFFF3F5F8)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .softCardSurface(cornerRadius = 16.dp, isDark = isDark)
                ) {
                    // Row 1: Campus & Building trigger row
                    if (campuses.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLocationSheet = true }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = locationTitle,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "切换楼栋 ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentCol,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.6.dp)
                                .background(dividerCol)
                        )
                    }

                    // Row 2: Unified 7-day frameless calendar strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        dateOptions.forEach { opt ->
                            val isSel = selectedDate == opt.dateStr
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) selBg else Color.Transparent)
                                    .clickable { onSelectDate(opt.dateStr) }
                                    .padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = opt.topLabel,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                    color = when {
                                        isSel -> selFg.copy(alpha = 0.80f)
                                        opt.isWeekend -> wkndFg
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = opt.dayLabel,
                                    fontSize = if (opt.dayLabel.length > 2) 12.sp else 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isSel -> selFg
                                        opt.isWeekend -> wkndFg
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Row 3: Recessed segmented floor track
                    if (floors.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.6.dp)
                                .background(dividerCol)
                        )
                        val floorEntries = remember(floors) {
                            buildList {
                                add("ALL" to "全部")
                                floors.forEach { fl ->
                                    val digits = fl.filter(Char::isDigit)
                                    val shortLabel = when {
                                        digits.isNotEmpty() -> "${digits}F"
                                        fl.endsWith("层") -> fl.removeSuffix("层") + "F"
                                        else -> fl
                                    }
                                    add(fl to shortLabel)
                                }
                            }
                        }
                        if (floorEntries.size <= 7) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(trackBg)
                                    .padding(horizontal = 7.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                floorEntries.forEach { (key, label) ->
                                    val isSel = selectedFloor == key
                                    FloorSegmentItem(
                                        label = label,
                                        selected = isSel,
                                        isDark = isDark,
                                        onClick = { selectedFloor = key },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(trackBg),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(floorEntries, key = { it.first }) { (key, label) ->
                                    val isSel = selectedFloor == key
                                    FloorSegmentItem(
                                        label = label,
                                        selected = isSel,
                                        isDark = isDark,
                                        onClick = { selectedFloor = key },
                                        modifier = Modifier.widthIn(min = 46.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredRooms.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        GlassCard(
                            backdrop = null,
                            glassLevel = GlassLevel.OFF,
                            themeMode = preferences.themeMode,
                            useGlassOnCard = false,
                            cornerRadius = 16.dp
                        ) {
                            Text(
                                text = if (rooms.isEmpty()) "先登录教务或挑一栋楼，帮你找个有插座的好位置 ✨" else "这会儿没找到空教室，换个楼层或日期瞧瞧～",
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            } else {
                val displayedRooms = if (fullListReady) filteredRooms else filteredRooms.take(6)
                if (metrics.isLandscape) {
                    val roomRows = displayedRooms.chunked(2)
                    items(roomRows, key = { row -> row.joinToString("_") { it.roomId.ifBlank { it.roomName } } }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                RoomOccupancyCard(
                                    room = pair[0],
                                    units = preferences.dailyUnits.coerceIn(10, 14),
                                    isDark = isDark
                                )
                            }
                            if (pair.size > 1) {
                                Box(modifier = Modifier.weight(1f)) {
                                    RoomOccupancyCard(
                                        room = pair[1],
                                        units = preferences.dailyUnits.coerceIn(10, 14),
                                        isDark = isDark
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(displayedRooms, key = { it.roomId.ifBlank { it.roomName } }) { room ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            RoomOccupancyCard(
                                room = room,
                                units = preferences.dailyUnits.coerceIn(10, 14),
                                isDark = isDark
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLocationSheet && campuses.isNotEmpty()) {
        CampusBuildingPickerSheet(
            campuses = campuses,
            initialCampusId = activeCampus?.id.orEmpty(),
            selectedBuildingId = activeBuilding?.id.orEmpty(),
            isDark = isDark,
            onDismiss = { showLocationSheet = false },
            onSelect = { cId, bId ->
                selectedCampusId = cId
                selectedFloor = "ALL"
                onSelectBuilding(cId, bId)
            }
        )
    }
}

@Composable
private fun FloorSegmentItem(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val segShape = RoundedCornerShape(8.dp)
    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .let { m ->
                if (selected) {
                    m.softBoxShadow(shape = segShape, blurRadius = 6.dp, offsetY = 1.dp, color = shadowCol)
                        .clip(segShape)
                        .background(MaterialTheme.colorScheme.surface)
                } else {
                    m.clip(segShape)
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CampusBuildingPickerSheet(
    campuses: List<CampusInfo>,
    initialCampusId: String,
    selectedBuildingId: String,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSelect: (campusId: String, buildingId: String) -> Unit
) {
    var sheetCampusId by remember(campuses, initialCampusId) {
        mutableStateOf(initialCampusId.ifBlank { campuses.firstOrNull()?.id.orEmpty() })
    }
    val sheetCampus = campuses.firstOrNull { it.id == sheetCampusId } ?: campuses.firstOrNull()
    val selBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val selFg = if (isDark) Color(0xFF0F172A) else Color.White
    val unselBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.05f)
    val accentBg = AhmuColors.AccentBlue.copy(alpha = if (isDark) 0.22f else 0.12f)
    val accentFg = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue

    AhmuFrostedBottomSheet(
        isDark = isDark,
        onDismiss = onDismiss
    ) { dismiss ->
        SheetHighlightPill(text = "空教室查询", isDark = isDark)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "选择校区与楼栋",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (campuses.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(campuses, key = { it.id }) { campus ->
                    val isSel = campus.id == sheetCampus?.id
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSel) selBg else unselBg)
                            .clickable { sheetCampusId = campus.id }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = shortCampusName(campus.name),
                            fontSize = 12.5.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSel) selFg else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        val campusBuildings = sheetCampus?.buildings.orEmpty()
        if (campusBuildings.isEmpty()) {
            Text(
                text = "当前校区暂无可选楼栋",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                campusBuildings.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { building ->
                            val isSel = building.id == selectedBuildingId
                            val itemShape = RoundedCornerShape(13.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(itemShape)
                                    .background(if (isSel) accentBg else unselBg)
                                    .let { m ->
                                        if (isSel) m.border(1.dp, accentFg.copy(alpha = 0.45f), itemShape) else m
                                    }
                                    .clickable {
                                        onSelect(sheetCampus?.id.orEmpty(), building.id)
                                        dismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = building.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) accentFg else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        SheetPrimaryActionButton(
            text = "收起",
            isDark = isDark,
            onClick = dismiss
        )
    }
}

/**
 * Shared layout for every secondary page: scrolling content fills the whole screen (recorded as a
 * backdrop so the glass buttons refract it), a soft frosted-surface fade masks content that
 * scrolls under the status bar / title bar, and the glass title bar floats on top.
 */
@Composable
internal fun SubpageScaffold(
    title: String,
    preferences: AppPreferences,
    effectiveGlass: GlassLevel,
    onBack: () -> Unit,
    trailing: (@Composable (LayerBackdrop) -> Unit)? = null,
    content: @Composable (topInset: Dp) -> Unit
) {
    val scrollBackdrop = rememberLayerBackdrop()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topInset = statusTop + 60.dp
    val fadeHeight = 18.dp
    val isDark = isDarkPalette(preferences.themeMode)
    val frostedTint = if (isDark) Color(0xFF0E1118) else Color(0xFFF6F8FC)
    val solidStop = topInset.value / (topInset.value + fadeHeight.value)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(scrollBackdrop)) {
            content(topInset)
        }
        // Soft translucent frosted fade mask matching Type 2 secondary-page backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + fadeHeight)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to frostedTint.copy(alpha = 0.78f),
                            solidStop to frostedTint.copy(alpha = 0.52f),
                            1f to frostedTint.copy(alpha = 0f)
                        )
                    )
                )
        )
        Box(modifier = Modifier.statusBarsPadding()) {
            SubpageTopBar(
                title = title,
                preferences = preferences,
                backdrop = scrollBackdrop,
                effectiveGlass = effectiveGlass,
                onBack = onBack,
                trailing = if (trailing != null) {
                    { trailing(scrollBackdrop) }
                } else null
            )
        }
    }
}

@Composable
private fun RoomOccupancyCard(
    room: ClassroomOccupancyItem,
    units: Int,
    isDark: Boolean
) {
    val freeCount = (1..units).count { room.isFreeAt(it) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 15.dp, isDark = isDark)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                val buildingPrefix = room.buildingName.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                Text(
                    text = "$buildingPrefix${room.roomName}",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    if (room.roomType.isNotBlank()) add(room.roomType)
                    if (room.floor.isNotBlank()) add("${room.floor}楼")
                    if (room.capacity > 0) add("${room.capacity}座")
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AhmuColors.AccentBlue.copy(alpha = 0.10f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$freeCount 节空",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                )
            }
        }

        val freeFill = AhmuColors.AccentBlue.copy(alpha = 0.12f)
        val freeStroke = AhmuColors.AccentBlue.copy(alpha = 0.22f)
        val busyFill = if (isDark) Color(0xFF1F242D) else Color(0xFFF5F6F9)
        val freeTextArgb = (if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue).toArgb()
        val busyTextArgb = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f).toArgb()
        val textPaint = remember {
            android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 500, false)
            }
        }

        // Single Canvas pass renders all 1..units pills without creating 13 Box+Text layout nodes per card
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(19.dp)
        ) {
            val gapPx = 3.5.dp.toPx()
            val radiusPx = 5.dp.toPx()
            val strokePx = 1.dp.toPx()
            val cellW = ((size.width - gapPx * (units - 1)) / units).coerceAtLeast(1f)
            textPaint.textSize = 10.sp.toPx()
            val fm = textPaint.fontMetrics
            val textBaselineOffset = -(fm.ascent + fm.descent) / 2f

            for (unit in 1..units) {
                val left = (unit - 1) * (cellW + gapPx)
                val isFree = room.isFreeAt(unit)
                drawRoundRect(
                    color = if (isFree) freeFill else busyFill,
                    topLeft = Offset(left, 0f),
                    size = Size(cellW, size.height),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                if (isFree) {
                    drawRoundRect(
                        color = freeStroke,
                        topLeft = Offset(left + strokePx / 2f, strokePx / 2f),
                        size = Size(cellW - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokePx)
                    )
                }
                textPaint.color = if (isFree) freeTextArgb else busyTextArgb
                textPaint.isStrikeThruText = false
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        unit.toString(),
                        left + cellW / 2f,
                        size.height / 2f + textBaselineOffset,
                        textPaint
                    )
                }
            }
        }
    }
}

@Composable
internal fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                if (selected) Color(0xFF0F172A) else MaterialTheme.colorScheme.surface
            )
            .let { m -> if (!selected) m.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape) else m }
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun SubpageTopBar(
    title: String,
    preferences: AppPreferences,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val metrics = LocalAhmuWindowMetrics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            onClick = onBack,
            backdrop = backdrop,
            glassLevel = effectiveGlass,
            themeMode = preferences.themeMode,
            size = 40.dp
        ) {
            Icon(
                imageVector = AhmuIcons.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontSize = when {
                metrics.isTabletLandscape -> 24.sp
                metrics.isPhoneLandscape -> 21.sp
                else -> 19.sp
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp).widthIn(max = 186.dp)) { trailing() }
        }
    }
}
