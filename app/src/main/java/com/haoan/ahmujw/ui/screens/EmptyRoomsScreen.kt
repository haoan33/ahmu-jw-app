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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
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
import com.haoan.ahmujw.ui.components.softBoxShadow
import com.haoan.ahmujw.ui.components.softCardSurface
import com.haoan.ahmujw.ui.theme.AhmuColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.time.LocalDate

private enum class RoomPeriodPreset(val label: String, val range: IntRange?) {
    ALL("全部节次", null),
    MORNING("1–4 节", 1..4),
    AFTERNOON("5–8 节", 5..8),
    EVENING("9–13 节", 9..13)
}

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
    onOpenCampusPopup: (
        anchorBounds: Rect?,
        selectedCampusId: String,
        options: List<Pair<String, String>>,
        onSelect: (String) -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onEnterScreen() }

    var selectedCampusId by remember(campuses, selectedBuildingId) {
        val matched = campuses.firstOrNull { c -> c.buildings.any { it.id == selectedBuildingId } }?.id
            ?: campuses.firstOrNull()?.id.orEmpty()
        mutableStateOf(matched)
    }
    var selectedFloor by remember { mutableStateOf("ALL") }
    var periodPreset by remember { mutableStateOf(RoomPeriodPreset.ALL) }
    var campusTriggerBounds by remember { mutableStateOf<Rect?>(null) }

    val activeCampus = campuses.firstOrNull { it.id == selectedCampusId } ?: campuses.firstOrNull()
    val buildings = activeCampus?.buildings.orEmpty()

    val floors = remember(rooms) {
        rooms.mapNotNull { r -> r.floor.trim().takeIf { it.isNotEmpty() } }
            .distinct()
            .sortedBy { it.filter(Char::isDigit).toIntOrNull() ?: 99 }
    }

    val filteredRooms = remember(rooms, selectedFloor, periodPreset) {
        rooms.filter { r ->
            val floorMatch = selectedFloor == "ALL" || r.floor.trim() == selectedFloor
            val rangeMatch = periodPreset.range?.let { rng -> r.isFreeInRange(rng.first, rng.last) } ?: true
            floorMatch && rangeMatch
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

    SubpageScaffold(
        title = "空教室查询",
        preferences = preferences,
        effectiveGlass = effectiveGlass,
        onBack = onBack
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset + 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (campuses.isNotEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { campusTriggerBounds = it.boundsInRoot() },
                        backdrop = backdrop,
                        glassLevel = GlassLevel.OFF,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = false,
                        cornerRadius = 18.dp,
                        onClick = {
                            val opts = campuses.map { it.id to it.name }
                            onOpenCampusPopup(campusTriggerBounds, activeCampus?.id.orEmpty(), opts) { cId ->
                                selectedCampusId = cId
                                selectedFloor = "ALL"
                                campuses.firstOrNull { it.id == cId }?.buildings?.firstOrNull()?.id?.let(onSelectBuilding)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "校区",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = activeCampus?.name ?: "选择校区",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "▾",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (buildings.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(buildings, key = { it.id }) { b ->
                            FilterPillChip(
                                label = b.name,
                                selected = b.id == selectedBuildingId,
                                onClick = {
                                    selectedFloor = "ALL"
                                    onSelectBuilding(b.id)
                                }
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RoomPeriodPreset.entries) { preset ->
                        FilterPillChip(
                            label = preset.label,
                            selected = periodPreset == preset,
                            onClick = { periodPreset = preset }
                        )
                    }
                    items(dateOptions) { (label, dateStr) ->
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
                            val label = if (floor.endsWith("层") || floor.endsWith("F")) floor else "${floor}楼"
                            FilterPillChip(
                                label = label,
                                selected = selectedFloor == floor,
                                onClick = { selectedFloor = floor }
                            )
                        }
                    }
                }
            }

            if (filteredRooms.isEmpty()) {
                item {
                    GlassCard(
                        backdrop = backdrop,
                        glassLevel = GlassLevel.OFF,
                        themeMode = preferences.themeMode,
                        useGlassOnCard = false,
                        cornerRadius = 22.dp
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

/**
 * Shared layout for every secondary page: scrolling content fills the whole screen (recorded as a
 * backdrop so the glass buttons refract it), a soft background-coloured fade masks content that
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
    val bg = MaterialTheme.colorScheme.background
    val solidStop = topInset.value / (topInset.value + fadeHeight.value)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(scrollBackdrop)) {
            content(topInset)
        }
        // Fade mask hiding list elements that slide up behind the title bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + fadeHeight)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to bg.copy(alpha = 0.98f),
                            solidStop to bg.copy(alpha = 0.92f),
                            1f to bg.copy(alpha = 0f)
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
            .softCardSurface(cornerRadius = 22.dp, isDark = isDark)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val buildingPrefix = room.buildingName.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                Text(
                    text = "$buildingPrefix${room.roomName}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    if (room.roomType.isNotBlank()) add(room.roomType)
                    if (room.floor.isNotBlank()) add("${room.floor}楼")
                    if (room.capacity > 0) add("${room.capacity}座")
                }.joinToString(" · ")
                Text(
                    text = meta,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AhmuColors.AccentBlue.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$freeCount 节空",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            (1..units).forEach { unit ->
                val isFree = room.isFreeAt(unit)
                val chipShape = RoundedCornerShape(6.dp)
                val chipMod = if (isFree) {
                    Modifier
                        .background(AhmuColors.AccentBlue.copy(alpha = 0.12f), chipShape)
                        .border(1.dp, AhmuColors.AccentBlue.copy(alpha = 0.22f), chipShape)
                } else {
                    Modifier.background(
                        if (isDark) Color(0xFF1F242D) else Color(0xFFF5F6F9),
                        chipShape
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .then(chipMod),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$unit",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isFree) {
                            if (isDark) Color(0xFF93C5FD) else AhmuColors.AccentBlue
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                        textDecoration = if (isFree) TextDecoration.None else TextDecoration.LineThrough,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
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
            .softBoxShadow(
                shape = CircleShape,
                blurRadius = if (selected) 10.dp else 6.dp,
                offsetY = 2.dp,
                color = Color(0xFF0F172A).copy(alpha = if (selected) 0.10f else 0.04f)
            )
            .clip(CircleShape)
            .background(
                if (selected) Color(0xFF0F172A) else MaterialTheme.colorScheme.surface
            )
            .let { m -> if (!selected) m.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape) else m }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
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
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp).widthIn(max = 176.dp)) { trailing() }
        }
    }
}
