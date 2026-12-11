package com.haoan.ahmujw.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.ui.components.AhmuIcons
import com.haoan.ahmujw.ui.components.GlassCard
import com.haoan.ahmujw.ui.components.GlassCircleButton
import com.haoan.ahmujw.ui.components.isDarkPalette
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.time.LocalDate

@Composable
fun EmptyRoomsScreen(
    preferences: AppPreferences,
    campuses: List<CampusInfo>,
    selectedBuildingId: String,
    selectedDate: String,
    rooms: List<ClassroomOccupancyItem>,
    backdrop: LayerBackdrop?,
    effectiveGlass: GlassLevel,
    onEnterScreen: () -> Unit,
    onSelectBuilding: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    var selectedCampusId by remember(campuses, selectedBuildingId) {
        val matched = campuses.firstOrNull { c -> c.buildings.any { it.id == selectedBuildingId } }?.id
            ?: campuses.firstOrNull()?.id.orEmpty()
        mutableStateOf(matched)
    }
    var selectedFloor by remember { mutableStateOf("ALL") }
    var onlyCurrentlyFreeUnit by remember { mutableStateOf<Int?>(null) }

    val activeCampus = campuses.firstOrNull { it.id == selectedCampusId } ?: campuses.firstOrNull()
    val buildings = activeCampus?.buildings.orEmpty()

    val floors = remember(rooms) {
        rooms.mapNotNull { r -> r.floor.trim().takeIf { it.isNotEmpty() } }
            .distinct()
            .sortedBy { it.filter(Char::isDigit).toIntOrNull() ?: 99 }
    }

    val filteredRooms = remember(rooms, selectedFloor, onlyCurrentlyFreeUnit) {
        rooms.filter { r ->
            val floorMatch = selectedFloor == "ALL" || r.floor.trim() == selectedFloor
            val unitMatch = onlyCurrentlyFreeUnit == null || r.isFreeAt(onlyCurrentlyFreeUnit!!)
            floorMatch && unitMatch
        }
    }

    val dateOptions = remember {
        val today = LocalDate.now()
        listOf(
            "今天" to today.toString(),
            "明天" to today.plusDays(1).toString(),
            "后天" to today.plusDays(2).toString()
        )
    }

    val isDark = isDarkPalette(preferences.themeMode)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubpageTopBar(
            title = "空教室查询",
            preferences = preferences,
            backdrop = backdrop,
            effectiveGlass = effectiveGlass,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Campus switcher
            if (campuses.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(campuses, key = { it.id }) { campus ->
                            val selected = campus.id == activeCampus?.id
                            FilterPillChip(
                                label = campus.name,
                                selected = selected,
                                onClick = {
                                    selectedCampusId = campus.id
                                    selectedFloor = "ALL"
                                    campus.buildings.firstOrNull()?.id?.let(onSelectBuilding)
                                }
                            )
                        }
                    }
                }
            }

            // Building switcher
            if (buildings.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(buildings, key = { it.id }) { b ->
                            val selected = b.id == selectedBuildingId
                            FilterPillChip(
                                label = b.name,
                                selected = selected,
                                onClick = {
                                    selectedFloor = "ALL"
                                    onSelectBuilding(b.id)
                                }
                            )
                        }
                    }
                }
            }

            // Date + Floor selectors
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dateOptions.forEach { (label, dateStr) ->
                        FilterPillChip(
                            label = label,
                            selected = selectedDate == dateStr,
                            onClick = { onSelectDate(dateStr) }
                        )
                    }
                }
            }

            if (floors.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterPillChip(
                                label = "全部楼层",
                                selected = selectedFloor == "ALL",
                                onClick = { selectedFloor = "ALL" }
                            )
                        }
                        items(floors) { floor ->
                            val label = if (floor.endsWith("层") || floor.endsWith("F")) floor else "${floor}F"
                            FilterPillChip(
                                label = label,
                                selected = selectedFloor == floor,
                                onClick = { selectedFloor = floor }
                            )
                        }
                    }
                }
            }

            // Period filter quick strip
            item {
                val maxU = preferences.dailyUnits.coerceIn(10, 14)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterPillChip(
                            label = "全天视图",
                            selected = onlyCurrentlyFreeUnit == null,
                            onClick = { onlyCurrentlyFreeUnit = null }
                        )
                    }
                    items((1..maxU).toList()) { u ->
                        FilterPillChip(
                            label = "第${u}节空",
                            selected = onlyCurrentlyFreeUnit == u,
                            onClick = { onlyCurrentlyFreeUnit = if (onlyCurrentlyFreeUnit == u) null else u }
                        )
                    }
                }
            }

            if (filteredRooms.isEmpty()) {
                item {
                    GlassCard(
                        backdrop = backdrop,
                        glassLevel = effectiveGlass,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = false,
                        cornerRadius = 20.dp
                    ) {
                        Text(
                            text = if (rooms.isEmpty()) "请先登录手机版教务或选择楼栋" else "当前筛选条件下暂无符合教室",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(filteredRooms, key = { it.roomId.ifBlank { it.roomName } }) { room ->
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
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = room.roomName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            val meta = buildList {
                if (room.floor.isNotBlank()) add("${room.floor}F")
                if (room.capacity > 0) add("${room.capacity}座")
                if (room.roomType.isNotBlank()) add(room.roomType)
            }.joinToString(" · ")
            Text(
                text = "$meta · 空 $freeCount 节",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Visual occupancy grid across periods
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            (1..units).forEach { unit ->
                val isFree = room.isFreeAt(unit)
                val bg = if (isFree) {
                    if (isDark) Color(0xFF065F46) else Color(0xFFDCFCE7)
                } else {
                    if (isDark) Color(0xFF7F1D1D) else Color(0xFFFEE2E2)
                }
                val fg = if (isFree) {
                    if (isDark) Color(0xFFA7F3D0) else Color(0xFF166534)
                } else {
                    if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$unit",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        textAlign = TextAlign.Center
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
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) AhmuColors.AccentBlue else MaterialTheme.colorScheme.surface
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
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
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}
