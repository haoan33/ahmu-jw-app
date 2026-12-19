package com.haoan.ahmujw.data.remote.kjyy

import com.haoan.ahmujw.domain.space.LostLockerItem
import com.haoan.ahmujw.domain.space.SeatItem
import com.haoan.ahmujw.domain.space.SeminarRoomItem
import com.haoan.ahmujw.domain.space.SpaceArea
import com.haoan.ahmujw.domain.space.SpaceAreaMapConfig
import com.haoan.ahmujw.domain.space.SpaceBookingRecord
import com.haoan.ahmujw.domain.space.SpaceDateConfig
import com.haoan.ahmujw.domain.space.SpaceRuleSection
import com.haoan.ahmujw.domain.space.SpaceTimeUtils
import com.haoan.ahmujw.domain.space.TimeRangeMinutes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.JsonNull

object KjyyJsonParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseRoot(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    fun parseAreasFromPick(data: JsonElement?): Pair<List<SpaceArea>, List<String>> {
        val obj = data as? JsonObject ?: return emptyList<SpaceArea>() to emptyList()
        val areas = (obj["area"] as? JsonArray).orEmpty().mapNotNull { el ->
            val a = el as? JsonObject ?: return@mapNotNull null
            val id = a.str("id")
            if (id.isBlank()) return@mapNotNull null
            SpaceArea(
                id = id,
                name = a.str("name"),
                floorName = a.str("nameMerge").split("-").getOrNull(1) ?: "四层",
                typeName = a.str("typeName").ifBlank { "普通座位" },
                totalNum = a.int("total_num"),
                freeNum = a.int("free_num"),
                webPlaneUrl = a.str("web_plane")
            )
        }
        val dateArr = when (val rawDate = obj["date"]) {
            is JsonArray -> rawDate
            is JsonObject -> rawDate["list"] as? JsonArray
            else -> null
        }.orEmpty()
        val dates = dateArr.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.contentOrNull?.takeIf { it.isNotBlank() }
                is JsonObject -> el.str("day").ifBlank { el.str("date").ifBlank { null } }
                JsonNull -> null
                else -> null
            }
        }
        return areas to dates
    }

    fun parseAreaMapConfig(areaId: String, data: JsonElement?): SpaceAreaMapConfig? {
        val obj = data as? JsonObject ?: return null
        val brothers = (obj["brother_area"] as? JsonArray).orEmpty().mapNotNull { el ->
            val b = el as? JsonObject ?: return@mapNotNull null
            val id = b.str("id")
            if (id.isBlank()) return@mapNotNull null
            SpaceArea(
                id = id,
                name = b.str("name"),
                totalNum = b.int("total_num"),
                freeNum = b.int("free_num")
            )
        }
        val dateList = ((obj["date"] as? JsonObject)?.get("list") as? JsonArray).orEmpty().mapNotNull { el ->
            val d = el as? JsonObject ?: return@mapNotNull null
            val day = d.str("day")
            if (day.isBlank()) return@mapNotNull null
            val startStr = d.str("default_start_time").ifBlank { d.str("timeline_start_time").ifBlank { "07:30" } }
            val endStr = d.str("default_end_time").ifBlank { d.str("timeline_end_time").ifBlank { "22:30" } }
            SpaceDateConfig(
                day = day,
                showDay = d.str("show_day").ifBlank { day.takeLast(5) },
                stepMinutes = d.int("step", 30).coerceAtLeast(5),
                minMinutes = d.int("min_time", 60).coerceAtLeast(15),
                maxMinutes = d.int("max_time", 900).coerceAtLeast(60),
                startMinutes = SpaceTimeUtils.hhmmToMins(startStr, 450),
                endMinutes = SpaceTimeUtils.hhmmToMins(endStr, 1350),
                bookStart = d.str("book_start").ifBlank { startStr },
                bookEnd = d.str("book_end").ifBlank { endStr }
            )
        }
        val mapObj = obj["map"] as? JsonObject
        return SpaceAreaMapConfig(
            areaId = areaId,
            areaName = obj.str("name"),
            webPlaneUrl = obj.str("web_plane"),
            mapFreeUrl = mapObj?.str("free").orEmpty(),
            mapConfigUrl = mapObj?.str("config").orEmpty(),
            mapBookUrl = mapObj?.str("book").orEmpty(),
            mapUseUrl = mapObj?.str("use").orEmpty(),
            mapLeaveUrl = mapObj?.str("leave").orEmpty(),
            mapCloseUrl = mapObj?.str("close").orEmpty(),
            brotherAreas = brothers,
            dates = dateList
        )
    }

    fun parseSeats(data: JsonElement?): List<SeatItem> {
        val arr = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["list"] as? JsonArray) ?: (data["data"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return arr.mapNotNull { el ->
            val s = el as? JsonObject ?: return@mapNotNull null
            val id = s.str("id")
            if (id.isBlank()) return@mapNotNull null
            SeatItem(
                id = id,
                no = s.str("no").ifBlank { s.str("name").ifBlank { id } },
                name = s.str("name").ifBlank { s.str("no") },
                areaId = s.str("area"),
                areaName = s.str("area_name"),
                pointX = s.float("point_x", 0f),
                pointY = s.float("point_y", 0f),
                width = s.float("width", 2.4f).coerceAtLeast(1.2f),
                height = s.float("height", 4.0f).coerceAtLeast(2.0f),
                statusCode = s.str("status"),
                statusName = s.str("status_name"),
                isCollected = s.int("is_collect") == 1
            )
        }
    }

    fun parseSeminarDates(data: JsonElement?): List<String> {
        val arr = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["date"] as? JsonArray) ?: (data["list"] as? JsonArray)
            else -> null
        } ?: return emptyList()
        return arr.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.contentOrNull
                is JsonObject -> el.str("day").ifBlank { el.str("date").ifBlank { null } }
                else -> null
            }
        }.filter { it.isNotBlank() }
    }

    fun parseSeminarList(data: JsonElement?): List<SeminarRoomItem> {
        val arr = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["data"] as? JsonArray) ?: (data["list"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return arr.mapNotNull { el ->
            val r = el as? JsonObject ?: return@mapNotNull null
            val id = r.str("id")
            val name = r.str("name").ifBlank { r.str("space_name").ifBlank { r.str("title") } }
            if (id.isBlank() || name.isBlank()) return@mapNotNull null

            val step = r.int("step", 15).coerceAtLeast(5)
            val tags = (r["boutiques"] as? JsonArray ?: r["label"] as? JsonArray).orEmpty().mapNotNull { t ->
                when (t) {
                    is JsonPrimitive -> t.contentOrNull
                    is JsonObject -> t.str("name").ifBlank { null }
                    else -> null
                }
            }
            val occupied = (r["date"] as? JsonArray).orEmpty().mapNotNull { segEl ->
                val seg = segEl as? JsonObject ?: return@mapNotNull null
                val b = seg.int("begin_num", -1)
                val e = seg.int("end_num", -1)
                if (b in 0..1440 && e in 0..1440 && e > b) {
                    // Ignore overnight maintenance marker outside 07:00-23:00 unless overlapping
                    if (e <= 420) null else TimeRangeMinutes(b, e)
                } else {
                    null
                }
            }
            val isLarge = name.contains("研讨室1") || name.contains("研讨室2") || r.int("is_big") == 1 || r.str("type_name").contains("大型")
            val category = r.str("category_name").ifBlank {
                r.str("type_name").ifBlank {
                    if (name.contains("单人")) "单人学习室" else if (isLarge) "大型研讨室" else "多人研讨室"
                }
            }
            val floor = r.str("storey_name").ifBlank {
                r.str("nameMerge").split("-").getOrNull(1).orEmpty().ifBlank {
                    if (name.contains("单人")) "二层" else "三层"
                }
            }
            SeminarRoomItem(
                id = id,
                name = name,
                floorName = floor,
                categoryName = category,
                minCapacity = r.int("min_num", if (name.contains("单人")) 1 else 4).coerceAtLeast(1),
                maxCapacity = r.int("max_num", if (name.contains("单人")) 1 else if (isLarge) 30 else 10).coerceAtLeast(1),
                stepMinutes = step,
                startMinutes = SpaceTimeUtils.hhmmToMins(r.str("start_time").ifBlank { "07:30" }, 450),
                endMinutes = SpaceTimeUtils.hhmmToMins(r.str("end_time").ifBlank { "22:30" }, 1350),
                tags = tags,
                occupiedRanges = occupied,
                isLargeRoom = isLarge,
                isCollected = r.int("is_collect") == 1
            )
        }
    }

    fun parseSeatHistory(data: JsonElement?): List<SpaceBookingRecord> {
        val arr = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["data"] as? JsonArray) ?: (data["list"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return arr.mapNotNull { el ->
            val b = el as? JsonObject ?: return@mapNotNull null
            val id = b.str("id")
            if (id.isBlank()) return@mapNotNull null
            val statusCode = b.str("status")
            val statusName = b.str("status_name")
            val isActive = statusCode in setOf("1", "2", "3", "5", "6", "7") &&
                !statusName.contains("结束") && !statusName.contains("取消") && !statusName.contains("违约")
            val no = b.str("no").ifBlank { b.str("space") }
            val merge = b.str("nameMerge").ifBlank { b.str("area_name") }
            SpaceBookingRecord(
                id = id,
                spaceId = b.str("space"),
                areaId = b.str("area_id").ifBlank { b.str("area") },
                title = if (no.isNotBlank()) "${no} 号座" else b.str("name").ifBlank { "座位预约" },
                location = merge.ifBlank { "图书馆 · 四层阅览区" },
                statusCode = statusCode,
                statusName = statusName.ifBlank { if (isActive) "进行中" else "已结束" },
                beginTime = b.str("beginTime").ifBlank { b.str("begin_time") },
                endTime = b.str("endTime").ifBlank { b.str("end_time") },
                signInTime = b.str("signInTime"),
                canSignIn = isActive && (b.int("oksign") == 1 || statusName.contains("待签到")),
                canLeave = isActive && statusName.contains("使用"),
                canCheckout = isActive && (statusName.contains("使用") || statusName.contains("暂离")),
                canCancel = isActive && (b.int("oksign") == 1 || statusName.contains("预约")),
                isActive = isActive,
                hasLight = b.int("hasLight") == 1,
                lightOn = b.int("lightStatus") == 1,
                lightBrightness = b.int("brightness", 0).coerceIn(0, 100),
                hasRelay = b.int("hasRelay") == 1,
                relayOn = b.int("relayStatus") == 1
            )
        }
    }

    fun parseLostLockers(data: JsonElement?): List<LostLockerItem> {
        val arr = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["list"] as? JsonArray) ?: (data["data"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return arr.mapNotNull { el ->
            val it = el as? JsonObject ?: return@mapNotNull null
            val id = it.str("id").ifBlank { it.str("lockerId") }
            val box = it.str("lockerName").ifBlank { it.str("boxNo").ifBlank { it.str("name").ifBlank { "物品招领柜" } } }
            LostLockerItem(
                id = id.ifBlank { box },
                boxName = box,
                dateText = it.str("date").ifBlank { it.str("createTime").take(10) },
                itemDesc = it.str("goods").ifBlank { it.str("desc").ifBlank { it.str("seatName").ifBlank { "暂存物品" } } },
                statusText = it.str("statusName").ifBlank { it.str("status").ifBlank { "待领取" } }
            )
        }
    }

    fun parseBookingRules(data: JsonElement?): List<SpaceRuleSection> {
        val obj = data as? JsonObject ?: return emptyList()
        val sections = mutableListOf<SpaceRuleSection>()
        val candidates = listOf(
            "seat_rule" to "座位预约",
            "study_rule" to "单人学习室",
            "room_rule" to "中小型研讨室",
            "big_room_rule" to "大型研讨室",
            "lost_rule" to "物品招领柜"
        )
        for ((key, title) in candidates) {
            val raw = obj.str(key)
            if (raw.isNotBlank()) {
                val cleaned = SpaceTimeUtils.stripHtmlBasic(raw)
                if (cleaned.isNotBlank()) {
                    sections.add(SpaceRuleSection(key = key, title = title, content = cleaned))
                }
            }
        }
        return sections
    }

    private fun JsonObject.str(key: String): String {
        val el = this[key] ?: return ""
        return (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    }

    private fun JsonObject.int(key: String, default: Int = 0): Int {
        val el = this[key] ?: return default
        val p = el as? JsonPrimitive ?: return default
        return p.intOrNull ?: p.contentOrNull?.toIntOrNull() ?: default
    }

    private fun JsonObject.float(key: String, default: Float = 0f): Float {
        val el = this[key] ?: return default
        val p = el as? JsonPrimitive ?: return default
        return p.floatOrNull ?: p.contentOrNull?.toFloatOrNull() ?: default
    }

    @Suppress("unused")
    private fun JsonObject.bool(key: String): Boolean {
        val el = this[key] ?: return false
        val p = el as? JsonPrimitive ?: return false
        return p.booleanOrNull ?: (p.contentOrNull == "1" || p.contentOrNull.equals("true", true))
    }
}
