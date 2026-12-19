package com.haoan.ahmujw.domain.space

import kotlinx.serialization.Serializable

enum class SeatStatus(val label: String) {
    FREE("可用"),
    BOOKED("预约"),
    IN_USE("已用"),
    TEMP_LEAVE("暂离"),
    CLOSED("停用"),
    UNAVAILABLE("不可用")
}

@Serializable
data class SpaceArea(
    val id: String,
    val name: String,
    val floorName: String = "四层",
    val typeName: String = "普通座位",
    val totalNum: Int = 0,
    val freeNum: Int = 0,
    val webPlaneUrl: String = ""
)

@Serializable
data class SpaceDateConfig(
    val day: String,
    val showDay: String,
    val stepMinutes: Int = 30,
    val minMinutes: Int = 60,
    val maxMinutes: Int = 900,
    val startMinutes: Int = 450,
    val endMinutes: Int = 1350,
    val bookStart: String = "07:30",
    val bookEnd: String = "22:30"
)

@Serializable
data class SpaceAreaMapConfig(
    val areaId: String,
    val areaName: String,
    val webPlaneUrl: String = "",
    val mapFreeUrl: String = "",
    val mapConfigUrl: String = "",
    val mapBookUrl: String = "",
    val mapUseUrl: String = "",
    val mapLeaveUrl: String = "",
    val mapCloseUrl: String = "",
    val brotherAreas: List<SpaceArea> = emptyList(),
    val dates: List<SpaceDateConfig> = emptyList()
)

@Serializable
data class SeatItem(
    val id: String,
    val no: String,
    val name: String,
    val areaId: String,
    val areaName: String = "",
    val pointX: Float = 0f,
    val pointY: Float = 0f,
    val width: Float = 2.4f,
    val height: Float = 4.0f,
    val statusCode: String = "",
    val statusName: String = "",
    val isCollected: Boolean = false
) {
    val status: SeatStatus
        get() = SpaceTimeUtils.parseSeatStatus(statusCode, statusName)
}

@Serializable
data class TimeRangeMinutes(
    val startMin: Int,
    val endMin: Int
)

@Serializable
data class SeminarRoomItem(
    val id: String,
    val name: String,
    val floorName: String = "",
    val categoryName: String = "",
    val minCapacity: Int = 1,
    val maxCapacity: Int = 1,
    val stepMinutes: Int = 15,
    val startMinutes: Int = 450,
    val endMinutes: Int = 1350,
    val tags: List<String> = emptyList(),
    val occupiedRanges: List<TimeRangeMinutes> = emptyList(),
    val isLargeRoom: Boolean = false,
    val isCollected: Boolean = false
)

@Serializable
data class SpaceBookingRecord(
    val id: String,
    val spaceId: String = "",
    val areaId: String = "",
    val title: String = "",
    val location: String = "",
    val statusCode: String = "",
    val statusName: String = "",
    val beginTime: String = "",
    val endTime: String = "",
    val signInTime: String = "",
    val canSignIn: Boolean = false,
    val canLeave: Boolean = false,
    val canCheckout: Boolean = false,
    val canCancel: Boolean = false,
    val isActive: Boolean = false,
    val hasLight: Boolean = false,
    val lightOn: Boolean = false,
    val lightBrightness: Int = 0,
    val hasRelay: Boolean = false,
    val relayOn: Boolean = false
)

@Serializable
data class LostLockerItem(
    val id: String,
    val boxName: String,
    val dateText: String = "",
    val itemDesc: String = "",
    val statusText: String = ""
)

@Serializable
data class SpaceRuleSection(
    val key: String,
    val title: String,
    val content: String
)

enum class SpaceMainTab(val label: String) {
    SEATS("座位预约"),
    ROOMS("学习/研讨"),
    CURRENT("当前预约"),
    LOST("物品招领"),
    RECORDS("记录/规则")
}
