package com.haoan.ahmujw

import com.haoan.ahmujw.core.auth.AuthFlowRules
import com.haoan.ahmujw.core.network.KjyyCrypto
import com.haoan.ahmujw.data.remote.kjyy.KjyyJsonParser
import com.haoan.ahmujw.domain.space.SeatStatus
import com.haoan.ahmujw.domain.space.SpaceTimeUtils
import com.haoan.ahmujw.domain.space.TimeRangeMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KjyySpaceUtilsTest {

    @Test
    fun cryptoRoundtripUsesReversedDateKey() {
        val date = LocalDate.of(2026, 12, 20)
        assertEquals("2026122002216202", KjyyCrypto.buildKey(date))
        val plain = """{"id":"641","day":"2026-12-20","start_time":"08:00","end_time":"12:00"}"""
        val cipher = KjyyCrypto.encrypt(plain, date)
        assertTrue(cipher.isNotBlank())
        assertEquals(plain, KjyyCrypto.decrypt(cipher, date))
    }

    @Test
    fun timeUtilsSnapAndOverlapWorkForBoth30And15MinSteps() {
        assertEquals("07:30", SpaceTimeUtils.minsToHhmm(450))
        assertEquals(1350, SpaceTimeUtils.hhmmToMins("22:30"))
        assertEquals(480, SpaceTimeUtils.snapToStep(472f, 30, 450, 1350))
        assertEquals(465, SpaceTimeUtils.snapToStep(472f, 15, 450, 1350))
        assertEquals("2小时30分", SpaceTimeUtils.formatDuration(150))

        val occupied = listOf(TimeRangeMinutes(540, 630), TimeRangeMinutes(840, 900))
        assertFalse(SpaceTimeUtils.hasOverlap(450, 540, occupied))
        assertTrue(SpaceTimeUtils.hasOverlap(510, 570, occupied))
        assertFalse(SpaceTimeUtils.hasOverlap(630, 840, occupied))
    }

    @Test
    fun parserExtractsSeatStep30AndCoordinates() {
        val mapJson = """
            {
              "code": 0,
              "data": {
                "name": "四楼阅览区北",
                "web_plane": "https://example.invalid/floor.jpg",
                "brother_area": [{"id":"7","name":"四楼阅览区北","total_num":112,"free_num":76}],
                "date": {"list": [{"show_day":"12-20","day":"2026-12-20","step":"30","min_time":"60","max_time":"900","default_start_time":"07:30","default_end_time":"22:30"}]}
              }
            }
        """.trimIndent()
        val cfg = KjyyJsonParser.parseAreaMapConfig("7", KjyyJsonParser.parseRoot(mapJson)?.get("data"))
        assertNotNull(cfg)
        assertEquals(30, cfg!!.dates.first().stepMinutes)

        val seatJson = """
            {
              "code": 0,
              "data": {
                "list": [
                  {"id":"641","no":"641","name":"641","area":"7","point_x":"83.75","point_y":"66.34","width":"2.03","height":"3.75","status":"1","status_name":"空闲","is_collect":1},
                  {"id":"642","no":"642","name":"642","area":"7","point_x":"86.0","point_y":"66.34","width":"2.03","height":"3.75","status":"2","status_name":"已预约","is_collect":0}
                ]
              }
            }
        """.trimIndent()
        val seats = KjyyJsonParser.parseSeats(KjyyJsonParser.parseRoot(seatJson)?.get("data"))
        assertEquals(2, seats.size)
        assertEquals(SeatStatus.FREE, seats[0].status)
        assertTrue(seats[0].isCollected)
        assertEquals(SeatStatus.BOOKED, seats[1].status)
    }

    @Test
    fun parserExtractsSeminarStep15AndSmartDeviceFlags() {
        val semJson = """
            {
              "code": 0,
              "data": {
                "data": [
                  {
                    "id":"19",
                    "name":"单人学习室1",
                    "step":"15",
                    "date":[
                      {"begin_num":420,"end_num":30},
                      {"begin_num":510,"end_num":615}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val rooms = KjyyJsonParser.parseSeminarList(KjyyJsonParser.parseRoot(semJson)?.get("data"))
        assertEquals(1, rooms.size)
        assertEquals(15, rooms[0].stepMinutes)
        assertEquals(1, rooms[0].occupiedRanges.size)
        assertEquals(510, rooms[0].occupiedRanges[0].startMin)

        val histJson = """
            {
              "code": 0,
              "data": {
                "data": [
                  {
                    "id":"9001",
                    "space":"685",
                    "area_id":"7",
                    "no":"685",
                    "nameMerge":"图书馆-四层-四楼阅览区北",
                    "status":"3",
                    "status_name":"使用中",
                    "beginTime":"2026-12-20 09:00:00",
                    "endTime":"2026-12-20 12:00:00",
                    "hasLight":1,
                    "lightStatus":1,
                    "brightness":70,
                    "hasRelay":1,
                    "relayStatus":1
                  }
                ]
              }
            }
        """.trimIndent()
        val recs = KjyyJsonParser.parseSeatHistory(KjyyJsonParser.parseRoot(histJson)?.get("data"))
        assertEquals(1, recs.size)
        assertTrue(recs[0].isActive)
        assertTrue(recs[0].hasLight)
        assertTrue(recs[0].lightOn)
        assertEquals(70, recs[0].lightBrightness)
        assertTrue(recs[0].hasRelay)
        assertTrue(recs[0].relayOn)
    }

    @Test
    fun extractsKjyyCasCodeFromRedirectUrl() {
        val u1 = "https://kjyy.ahmu.edu.cn/h5/index.html#/cas?cas=abc123XYZ"
        assertEquals("abc123XYZ", AuthFlowRules.extractKjyyCasCode(u1))
        val u2 = "https://kjyy.ahmu.edu.cn/h5/index.html?cas=token_99&foo=bar#/cas"
        assertEquals("token_99", AuthFlowRules.extractKjyyCasCode(u2))
        assertEquals(null, AuthFlowRules.extractKjyyCasCode("https://sso.ahmu.edu.cn/sso/login?service=https://kjyy.ahmu.edu.cn"))
    }

    @Test
    fun parseAreasFromPickHandlesDateObjectsAndStrings() {
        val pickObjDates = """
            {
              "code": 0,
              "data": {
                "area": [{"id":"7","name":"四楼阅览区北","nameMerge":"图书馆-四层-四楼阅览区北","typeName":"普通座位","total_num":112,"free_num":76}],
                "date": [{"day":"2026-12-20"},{"day":"2026-12-21"}]
              }
            }
        """.trimIndent()
        val (areas1, dates1) = KjyyJsonParser.parseAreasFromPick(KjyyJsonParser.parseRoot(pickObjDates)?.get("data"))
        assertEquals(1, areas1.size)
        assertEquals(listOf("2026-12-20", "2026-12-21"), dates1)

        val pickStrDates = """
            {
              "code": 0,
              "data": {
                "area": [],
                "date": ["2026-12-20", "2026-12-21"]
              }
            }
        """.trimIndent()
        val (_, dates2) = KjyyJsonParser.parseAreasFromPick(KjyyJsonParser.parseRoot(pickStrDates)?.get("data"))
        assertEquals(listOf("2026-12-20", "2026-12-21"), dates2)
    }

    @Test
    fun officialStatusCodesAndMapFreeUrlAreParsed() {
        assertEquals(SeatStatus.FREE, SpaceTimeUtils.parseSeatStatus("1", ""))
        assertEquals(SeatStatus.BOOKED, SpaceTimeUtils.parseSeatStatus("2", ""))
        assertEquals(SeatStatus.BOOKED, SpaceTimeUtils.parseSeatStatus("10", ""))
        assertEquals(SeatStatus.BOOKED, SpaceTimeUtils.parseSeatStatus("11", ""))
        assertEquals(SeatStatus.IN_USE, SpaceTimeUtils.parseSeatStatus("6", ""))
        assertEquals(SeatStatus.IN_USE, SpaceTimeUtils.parseSeatStatus("8", ""))
        assertEquals(SeatStatus.IN_USE, SpaceTimeUtils.parseSeatStatus("9", ""))
        assertEquals(SeatStatus.TEMP_LEAVE, SpaceTimeUtils.parseSeatStatus("7", ""))
        assertEquals(SeatStatus.CLOSED, SpaceTimeUtils.parseSeatStatus("3", ""))
        assertEquals(SeatStatus.CLOSED, SpaceTimeUtils.parseSeatStatus("4", ""))
        assertEquals(SeatStatus.CLOSED, SpaceTimeUtils.parseSeatStatus("5", ""))

        val mapJson = """
            {
              "code": 0,
              "data": {
                "name": "四楼阅览区北",
                "web_plane": "https://example.invalid/overview/floor.jpg",
                "map": {
                  "free": "https://example.invalid/area/7/seat-free.jpg",
                  "book": "https://example.invalid/area/7/seat-book.jpg",
                  "config": "https://example.invalid/area/7/seat-conf.jpg"
                },
                "date": {"list": []}
              }
            }
        """.trimIndent()
        val cfg = KjyyJsonParser.parseAreaMapConfig("7", KjyyJsonParser.parseRoot(mapJson)?.get("data"))
        assertEquals("https://example.invalid/area/7/seat-free.jpg", cfg?.mapFreeUrl)
        assertEquals("https://example.invalid/area/7/seat-book.jpg", cfg?.mapBookUrl)
    }
}
