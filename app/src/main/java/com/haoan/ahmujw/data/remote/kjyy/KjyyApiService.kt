package com.haoan.ahmujw.data.remote.kjyy

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.haoan.ahmujw.core.network.KjyyCrypto
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.domain.space.LostLockerItem
import com.haoan.ahmujw.domain.space.SeatItem
import com.haoan.ahmujw.domain.space.SeminarRoomItem
import com.haoan.ahmujw.domain.space.SpaceArea
import com.haoan.ahmujw.domain.space.SpaceAreaMapConfig
import com.haoan.ahmujw.domain.space.SpaceBookingRecord
import com.haoan.ahmujw.domain.space.SpaceRuleSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class KjyyAuthExpiredException(message: String = "空间预约登录已过期") : IOException(message)

data class KjyyActionResult(
    val ok: Boolean,
    val message: String
)

/**
 * Direct HTTPS client for AHMU Library Space Reservation (`https://kjyy.ahmu.edu.cn`).
 * Accessible without campus VPN; authenticates via persisted `bearer` token captured from CAS H5 login.
 */
class KjyyApiService(
    private val sessionStore: EncryptedSessionStore
) {
    private val baseUrl = "https://kjyy.ahmu.edu.cn"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val floorplanCache = ConcurrentHashMap<String, Bitmap>()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private suspend fun postRaw(
        path: String,
        body: JsonObject = buildJsonObject {},
        isCrypto: Boolean = false
    ): JsonObject = withContext(Dispatchers.IO) {
        val session = sessionStore.loadKjyySession() ?: throw KjyyAuthExpiredException("请先登录空间预约")
        val normalizedToken = session.token.trim().removePrefix("bearer").removePrefix("Bearer").trim()
        if (normalizedToken.isBlank()) throw KjyyAuthExpiredException("请先登录空间预约")

        val payloadJson = if (isCrypto) {
            val cipherText = if (body.isEmpty()) "" else KjyyCrypto.encrypt(body.toString())
            buildJsonObject { put("aesjson", JsonPrimitive(cipherText)) }.toString()
        } else {
            body.toString()
        }

        val req = Request.Builder()
            .url(baseUrl + path)
            .header("authorization", "bearer$normalizedToken")
            .header("Accept", "application/json, text/plain, */*")
            .post(payloadJson.toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw KjyyAuthExpiredException()
            }
            if (!resp.isSuccessful) {
                throw IOException("空间预约请求失败（HTTP ${resp.code}）")
            }
            val parsed = KjyyJsonParser.parseRoot(raw)
                ?: throw IOException("响应解析失败")
            val code = parsed.safeInt("code", -1)
            if (code == 401 || code == 1001 || code == 10001 || code == -100) {
                throw KjyyAuthExpiredException()
            }
            parsed
        }
    }

    private fun extractData(root: JsonObject): JsonElement? = root["data"]

    private fun extractMsg(root: JsonObject, fallback: String): String =
        root.safeStr("msg").takeIf { it.isNotBlank() }
            ?: root.safeStr("message").takeIf { it.isNotBlank() }
            ?: fallback

    private fun JsonObject.safeInt(key: String, default: Int = -1): Int {
        val p = this[key] as? JsonPrimitive ?: return default
        return p.intOrNull ?: p.contentOrNull?.toIntOrNull() ?: default
    }

    private fun JsonObject.safeStr(key: String): String {
        val p = this[key] as? JsonPrimitive ?: return ""
        return p.contentOrNull?.trim().orEmpty()
    }

    /** Exchanges the one-time `cas` code from `/v4/login/cas` redirect for a bearer token. */
    suspend fun exchangeCasCodeForToken(casCode: String): String = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("cas", JsonPrimitive(casCode)) }.toString()
        val req = Request.Builder()
            .url("$baseUrl/v4/login/user")
            .header("Accept", "application/json, text/plain, */*")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("空间预约认证失败（HTTP ${resp.code}）")
            }
            val parsed = KjyyJsonParser.parseRoot(raw)
                ?: throw IOException("空间预约认证响应解析失败")
            val code = parsed.safeInt("code", -1)
            if (code != 0) {
                throw KjyyAuthExpiredException(extractMsg(parsed, "空间预约认证失败"))
            }
            val dataObj = parsed["data"] as? JsonObject
            val memberObj = dataObj?.get("member") as? JsonObject
            val token = (memberObj?.safeStr("token").orEmpty().ifBlank { dataObj?.safeStr("token").orEmpty() })
                .removePrefix("bearer")
                .removePrefix("Bearer")
                .trim()
                .orEmpty()
            if (token.isBlank()) {
                throw IOException("未获取到空间预约凭证")
            }
            token
        }
    }

    suspend fun fetchSeatPick(day: String): Pair<List<SpaceArea>, List<String>> {
        val root = postRaw("/v4/space/pick", buildJsonObject { put("day", JsonPrimitive(day)) })
        return KjyyJsonParser.parseAreasFromPick(extractData(root))
    }

    suspend fun fetchAreaMapConfig(areaId: String): SpaceAreaMapConfig? {
        val root = postRaw("/v4/Space/map", buildJsonObject { put("id", JsonPrimitive(areaId)) })
        return KjyyJsonParser.parseAreaMapConfig(areaId, extractData(root))
    }

    suspend fun fetchSeats(
        areaId: String,
        day: String,
        startTime: String,
        endTime: String
    ): List<SeatItem> {
        val root = postRaw(
            "/v4/Space/seat",
            buildJsonObject {
                put("id", JsonPrimitive(areaId))
                put("day", JsonPrimitive(day))
                put("start_time", JsonPrimitive(startTime))
                put("end_time", JsonPrimitive(endTime))
            }
        )
        return KjyyJsonParser.parseSeats(extractData(root))
    }

    suspend fun confirmSeatBooking(
        seatId: String,
        day: String,
        startTime: String,
        endTime: String
    ): KjyyActionResult {
        val root = postRaw(
            "/v4/space/confirm",
            buildJsonObject {
                put("id", JsonPrimitive(seatId))
                put("day", JsonPrimitive(day))
                put("start_time", JsonPrimitive(startTime))
                put("end_time", JsonPrimitive(endTime))
            },
            isCrypto = true
        )
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, if (code == 0 || code == 1) "预约成功" else "预约失败"))
    }

    suspend fun toggleSeatCollect(seatId: String, collect: Boolean): KjyyActionResult {
        val path = if (collect) "/v4/member/collectseat" else "/v4/member/uncollectseat"
        val root = postRaw(path, buildJsonObject { put("id", JsonPrimitive(seatId)) })
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, if (collect) "已收藏" else "已取消收藏"))
    }

    suspend fun fetchSeminarDates(): List<String> {
        val root = postRaw("/v4/seminar/siftdate", buildJsonObject {})
        return KjyyJsonParser.parseSeminarDates(extractData(root))
    }

    suspend fun fetchSeminarList(day: String, limit: Int = 50): List<SeminarRoomItem> {
        val root = postRaw(
            "/v4/seminar/list",
            buildJsonObject {
                put("day", JsonPrimitive(day))
                put("page", JsonPrimitive(1))
                put("limit", JsonPrimitive(limit))
            }
        )
        return KjyyJsonParser.parseSeminarList(extractData(root))
    }

    suspend fun fetchSeatHistory(page: Int = 1, limit: Int = 20): List<SpaceBookingRecord> {
        val root = postRaw(
            "/v4/member/seat",
            buildJsonObject {
                put("page", JsonPrimitive(page))
                put("limit", JsonPrimitive(limit))
            }
        )
        return KjyyJsonParser.parseSeatHistory(extractData(root))
    }

    suspend fun fetchLostLockers(page: Int = 1, size: Int = 20): List<LostLockerItem> {
        val root = postRaw(
            "/reserve/lostlocker/list",
            buildJsonObject {
                put("page", JsonPrimitive(page))
                put("size", JsonPrimitive(size))
            }
        )
        return KjyyJsonParser.parseLostLockers(extractData(root))
    }

    suspend fun fetchBookingRules(): List<SpaceRuleSection> {
        val root = postRaw("/v4/index/bookingRules", buildJsonObject {})
        return KjyyJsonParser.parseBookingRules(extractData(root))
    }

    suspend fun setRelayStatus(id: String, areaId: String, on: Boolean): KjyyActionResult {
        val root = postRaw(
            "/reserve/smartDevice/setRelayStatus",
            buildJsonObject {
                put("id", JsonPrimitive(id))
                put("area_id", JsonPrimitive(areaId))
                put("status", JsonPrimitive(if (on) 1 else 0))
            }
        )
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, if (on) "电源已开启" else "电源已关闭"))
    }

    suspend fun setLightStatus(id: String, areaId: String, on: Boolean): KjyyActionResult {
        val root = postRaw(
            "/reserve/smartDevice/setLightStatus",
            buildJsonObject {
                put("id", JsonPrimitive(id))
                put("area_id", JsonPrimitive(areaId))
                put("status", JsonPrimitive(if (on) 1 else 0))
            }
        )
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, if (on) "阅览灯已开启" else "阅览灯已关闭"))
    }

    suspend fun setLightBrightness(id: String, areaId: String, brightness: Int): KjyyActionResult {
        val root = postRaw(
            "/reserve/smartDevice/setLightBrightness",
            buildJsonObject {
                put("id", JsonPrimitive(id))
                put("area_id", JsonPrimitive(areaId))
                put("brightness", JsonPrimitive(brightness.coerceIn(0, 100)))
            }
        )
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, "亮度已调整为 ${brightness.coerceIn(0, 100)}%"))
    }

    suspend fun performSeatAction(path: String, bookingId: String, isCrypto: Boolean = true): KjyyActionResult {
        val root = postRaw(path, buildJsonObject { put("id", JsonPrimitive(bookingId)) }, isCrypto = isCrypto)
        val code = root.safeInt("code", -1)
        return KjyyActionResult(code == 0 || code == 1, extractMsg(root, if (code == 0 || code == 1) "操作成功" else "操作失败"))
    }

    suspend fun downloadFloorplanBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        floorplanCache[url]?.let { if (!it.isRecycled) return@withContext it }
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val bytes = resp.body?.bytes() ?: return@runCatching null
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also { bmp ->
                    floorplanCache[url] = bmp
                }
            }
        }.getOrNull()
    }
}
