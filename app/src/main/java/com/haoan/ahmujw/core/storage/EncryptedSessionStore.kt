package com.haoan.ahmujw.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoan.ahmujw.core.crypto.KeystoreCrypto
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.ahmuPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ahmu_jw_prefs")

@Serializable
data class JwwxSession(
    val token: String,
    val dynamicSecret: String,
    val userCode: String = "",
    val userName: String = "",
    val departName: String = "",
    val bizTypeId: String = "1",
    val campusId: String = "",
    val roleId: Int = 1,
    val identity: Int = 0
)

@Serializable
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAtMs: Long = Long.MAX_VALUE,
    val secure: Boolean = false,
    val httpOnly: Boolean = false
)

@Serializable
data class JwglSession(
    val cookies: List<StoredCookie> = emptyList(),
    val useWebVpn: Boolean = true
)

@Serializable
data class KjyySession(
    val token: String,
    val savedAtEpochMs: Long = 0L
)

data class AppPreferences(
    val glassLevel: GlassLevel = GlassLevel.FULL,
    val glassBlur: Float = 0.68f,
    val cardGlassBlur: Float = 0.68f,
    val menuGlassBlur: Float = 0.55f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showWeekend: Boolean = true,
    val dailyUnits: Int = 13,
    val activeCampusId: String = "41",
    val lastEmptyRoomBuildingId: String = "",
    val useWebVpn: Boolean = true,
    val sessionExpired: Boolean = false,
    val jwglSessionExpired: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val customBellPeriods: List<BellPeriod> = emptyList(),
    val useCustomBg: Boolean = false,
    val customBgUri: String = "",
    val customLandscapeBgUri: String = "",
    val landscapeBgFit: String = "ambient",
    val bgBrightness: Float = 1.0f,
    val bgOpacity: Float = 0.85f,
    val bgEnabledPages: Set<String> = setOf("today", "schedule", "grades", "mine"),
    val countdowns: List<CountdownItem> = emptyList(),
    val customSchedules: List<CustomScheduleItem> = emptyList(),
    val liveClassReminderEnabled: Boolean = true,
    val preClassReminderMinutes: Int = 60,
    val backgroundReminderWakeEnabled: Boolean = true,
    val examReminderEnabled: Boolean = true,
    val widgetStyle: WidgetStyleConfig = WidgetStyleConfig(),
    val userDisplayName: String = "",
    val userCode: String = "",
    val userDepart: String = "",
    val hasShownTeachingBackHint: Boolean = false,
    val hasKjyySession: Boolean = false
)

/**
 * Stores encrypted `jwwx` / `jwgl` credentials and app preferences in Jetpack DataStore.
 */
class EncryptedSessionStore(
    private val context: Context,
    private val crypto: KeystoreCrypto = KeystoreCrypto()
) {
    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<AppPreferences> = context.ahmuPrefsDataStore.data.map { prefs ->
        val glassRaw = prefs[KEY_GLASS_LEVEL] ?: GlassLevel.FULL.name
        val glass = GlassLevel.entries.firstOrNull { it.name == glassRaw } ?: GlassLevel.FULL

        val themeRaw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = ThemeMode.entries.firstOrNull { it.name == themeRaw } ?: ThemeMode.SYSTEM

        val customBells = prefs[KEY_CUSTOM_BELLS]?.let { raw ->
            runCatching { json.decodeFromString<List<BellPeriod>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()

        val countdowns = prefs[KEY_COUNTDOWNS]?.let { raw ->
            runCatching { json.decodeFromString<List<CountdownItem>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()

        val customSchedules = prefs[KEY_CUSTOM_SCHEDULES]?.let { raw ->
            runCatching { json.decodeFromString<List<CustomScheduleItem>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()

        val bgPages = prefs[KEY_BG_PAGES]?.split(",")?.filter(String::isNotBlank)?.toSet()
            ?: setOf("today", "schedule", "grades", "mine")

        val legacyBlur = (prefs[KEY_GLASS_BLUR] ?: 0.68f).coerceIn(0f, 1f)
        val cardBlur = (prefs[KEY_CARD_GLASS_BLUR] ?: legacyBlur).coerceIn(0f, 1f)
        val menuBlur = (prefs[KEY_MENU_GLASS_BLUR] ?: (prefs[KEY_GLASS_BLUR] ?: 0.55f)).coerceIn(0f, 1f)
        val bgUri = prefs[KEY_BG_URI] ?: ""
        val useCustomBg = prefs[KEY_USE_CUSTOM_BG] ?: bgUri.isNotBlank()

        val widgetStyle = prefs[KEY_WIDGET_STYLE]?.let { raw ->
            runCatching { json.decodeFromString<WidgetStyleConfig>(raw) }.getOrNull()
        } ?: WidgetStyleConfig()

        AppPreferences(
            glassLevel = glass,
            glassBlur = cardBlur,
            cardGlassBlur = cardBlur,
            menuGlassBlur = menuBlur,
            themeMode = theme,
            showWeekend = prefs[KEY_SHOW_WEEKEND] ?: true,
            dailyUnits = (prefs[KEY_DAILY_UNITS] ?: 13).coerceIn(10, 14),
            activeCampusId = prefs[KEY_CAMPUS_ID] ?: "41",
            lastEmptyRoomBuildingId = prefs[KEY_LAST_EMPTY_ROOM_BUILDING_ID] ?: "",
            useWebVpn = prefs[KEY_USE_WEBVPN] ?: true,
            sessionExpired = prefs[KEY_SESSION_EXPIRED] ?: false,
            jwglSessionExpired = prefs[KEY_JWGL_SESSION_EXPIRED] ?: false,
            lastSyncEpochMs = prefs[KEY_LAST_SYNC_MS] ?: 0L,
            customBellPeriods = customBells,
            useCustomBg = useCustomBg,
            customBgUri = bgUri,
            customLandscapeBgUri = prefs[KEY_LANDSCAPE_BG_URI] ?: "",
            landscapeBgFit = prefs[KEY_LANDSCAPE_BG_FIT] ?: "ambient",
            bgBrightness = (prefs[KEY_BG_BRIGHTNESS] ?: 1.0f).coerceIn(0.3f, 1.2f),
            bgOpacity = (prefs[KEY_BG_OPACITY] ?: 0.85f).coerceIn(0.15f, 1.0f),
            bgEnabledPages = bgPages,
            countdowns = countdowns,
            customSchedules = customSchedules,
            liveClassReminderEnabled = prefs[KEY_LIVE_CLASS_REMINDER] ?: true,
            preClassReminderMinutes = (prefs[KEY_PRE_CLASS_MINUTES] ?: 60).coerceIn(15, 120),
            backgroundReminderWakeEnabled = prefs[KEY_BG_WAKE_ENABLED] ?: true,
            examReminderEnabled = prefs[KEY_EXAM_REMINDER] ?: true,
            widgetStyle = widgetStyle,
            userDisplayName = prefs[KEY_USER_NAME] ?: "",
            userCode = prefs[KEY_USER_CODE] ?: "",
            userDepart = prefs[KEY_USER_DEPART] ?: "",
            hasShownTeachingBackHint = prefs[KEY_SHOWN_TEACHING_BACK_HINT] ?: false,
            hasKjyySession = !prefs[KEY_KJYY_SESSION_ENC].isNullOrBlank()
        )
    }

    suspend fun saveJwwxSession(session: JwwxSession) {
        val encrypted = crypto.encrypt(json.encodeToString(session))
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_JWWX_SESSION_ENC] = encrypted
            prefs[KEY_SESSION_EXPIRED] = false
            if (session.userName.isNotBlank()) prefs[KEY_USER_NAME] = session.userName
            if (session.userCode.isNotBlank()) prefs[KEY_USER_CODE] = session.userCode
            if (session.departName.isNotBlank()) prefs[KEY_USER_DEPART] = session.departName
            if (session.campusId.isNotBlank()) prefs[KEY_CAMPUS_ID] = session.campusId
        }
    }

    suspend fun loadJwwxSession(): JwwxSession? {
        val encrypted = context.ahmuPrefsDataStore.data.first()[KEY_JWWX_SESSION_ENC] ?: return null
        return runCatching {
            json.decodeFromString<JwwxSession>(crypto.decrypt(encrypted))
        }.getOrNull()
    }

    suspend fun saveJwglSession(session: JwglSession) {
        val normalized = session.copy(useWebVpn = true)
        val encrypted = crypto.encrypt(json.encodeToString(normalized))
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_JWGL_SESSION_ENC] = encrypted
            prefs[KEY_USE_WEBVPN] = true
            prefs[KEY_JWGL_SESSION_EXPIRED] = false
        }
    }

    suspend fun loadJwglSession(): JwglSession? {
        val encrypted = context.ahmuPrefsDataStore.data.first()[KEY_JWGL_SESSION_ENC] ?: return null
        return runCatching {
            json.decodeFromString<JwglSession>(crypto.decrypt(encrypted))
        }.getOrNull()
    }

    suspend fun saveKjyySession(session: KjyySession) {
        val encrypted = crypto.encrypt(json.encodeToString(session))
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_KJYY_SESSION_ENC] = encrypted
        }
    }

    suspend fun loadKjyySession(): KjyySession? {
        val encrypted = context.ahmuPrefsDataStore.data.first()[KEY_KJYY_SESSION_ENC] ?: return null
        return runCatching {
            json.decodeFromString<KjyySession>(crypto.decrypt(encrypted))
        }.getOrNull()
    }

    suspend fun clearKjyySession() {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs.remove(KEY_KJYY_SESSION_ENC)
        }
    }

    suspend fun markSessionExpired(expired: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_SESSION_EXPIRED] = expired }
    }

    suspend fun markJwglSessionExpired(expired: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_JWGL_SESSION_EXPIRED] = expired }
    }

    suspend fun updateLastSyncTime(epochMs: Long) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_LAST_SYNC_MS] = epochMs }
    }

    suspend fun setGlassLevel(level: GlassLevel) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_GLASS_LEVEL] = level.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setGlassBlur(level: Float) {
        val v = level.coerceIn(0f, 1f)
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_GLASS_BLUR] = v
            prefs[KEY_CARD_GLASS_BLUR] = v
        }
    }

    suspend fun setCardGlassBlur(level: Float) {
        val v = level.coerceIn(0f, 1f)
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_CARD_GLASS_BLUR] = v
            prefs[KEY_GLASS_BLUR] = v
        }
    }

    suspend fun setMenuGlassBlur(level: Float) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_MENU_GLASS_BLUR] = level.coerceIn(0f, 1f)
        }
    }

    suspend fun setUseCustomBg(enabled: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_USE_CUSTOM_BG] = enabled
        }
    }

    suspend fun setShowWeekend(show: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_SHOW_WEEKEND] = show }
    }

    suspend fun setDailyUnits(units: Int) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_DAILY_UNITS] = units.coerceIn(10, 14) }
    }

    suspend fun setCustomBellPeriods(periods: List<BellPeriod>) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_CUSTOM_BELLS] = json.encodeToString(periods) }
    }

    suspend fun setBackgroundSettings(
        uri: String,
        brightness: Float,
        opacity: Float,
        enabledPages: Set<String>
    ) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_BG_URI] = uri
            prefs[KEY_BG_BRIGHTNESS] = brightness.coerceIn(0.3f, 1.2f)
            prefs[KEY_BG_OPACITY] = opacity.coerceIn(0.15f, 1.0f)
            prefs[KEY_BG_PAGES] = enabledPages.joinToString(",")
        }
    }

    suspend fun setLandscapeBackgroundSettings(
        fit: String,
        landscapeUri: String
    ) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_LANDSCAPE_BG_FIT] = fit
            prefs[KEY_LANDSCAPE_BG_URI] = landscapeUri
        }
    }

    suspend fun saveCountdowns(items: List<CountdownItem>) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_COUNTDOWNS] = json.encodeToString(items) }
    }

    suspend fun saveCustomSchedules(items: List<CustomScheduleItem>) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_CUSTOM_SCHEDULES] = json.encodeToString(items) }
    }

    suspend fun setCampusAndVpn(campusId: String, useWebVpn: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_CAMPUS_ID] = campusId
            prefs[KEY_USE_WEBVPN] = useWebVpn
        }
    }

    suspend fun setLastEmptyRoomLocation(campusId: String, buildingId: String) {
        context.ahmuPrefsDataStore.edit { prefs ->
            if (campusId.isNotBlank()) prefs[KEY_CAMPUS_ID] = campusId
            if (buildingId.isNotBlank()) prefs[KEY_LAST_EMPTY_ROOM_BUILDING_ID] = buildingId
        }
    }

    suspend fun setLiveClassReminderEnabled(enabled: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_LIVE_CLASS_REMINDER] = enabled }
    }

    suspend fun setPreClassReminderMinutes(minutes: Int) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_PRE_CLASS_MINUTES] = minutes.coerceIn(15, 120) }
    }

    suspend fun setBackgroundReminderWakeEnabled(enabled: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_BG_WAKE_ENABLED] = enabled }
    }

    suspend fun setExamReminderEnabled(enabled: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_EXAM_REMINDER] = enabled }
    }

    suspend fun saveWidgetStyle(config: WidgetStyleConfig) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_WIDGET_STYLE] = json.encodeToString(config) }
    }

    suspend fun markTeachingBackHintShown() {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_SHOWN_TEACHING_BACK_HINT] = true }
    }

    suspend fun clearAllSessions() {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs.remove(KEY_JWWX_SESSION_ENC)
            prefs.remove(KEY_JWGL_SESSION_ENC)
            prefs.remove(KEY_KJYY_SESSION_ENC)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_USER_CODE)
            prefs.remove(KEY_USER_DEPART)
            prefs[KEY_SESSION_EXPIRED] = false
            prefs[KEY_JWGL_SESSION_EXPIRED] = false
        }
    }

    private companion object {
        val KEY_JWWX_SESSION_ENC = stringPreferencesKey("jwwx_session_enc")
        val KEY_JWGL_SESSION_ENC = stringPreferencesKey("jwgl_session_enc")
        val KEY_GLASS_LEVEL = stringPreferencesKey("glass_level")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_GLASS_BLUR = floatPreferencesKey("glass_blur")
        val KEY_CARD_GLASS_BLUR = floatPreferencesKey("card_glass_blur")
        val KEY_MENU_GLASS_BLUR = floatPreferencesKey("menu_glass_blur")
        val KEY_USE_CUSTOM_BG = booleanPreferencesKey("use_custom_bg")
        val KEY_SHOW_WEEKEND = booleanPreferencesKey("show_weekend")
        val KEY_DAILY_UNITS = intPreferencesKey("daily_units")
        val KEY_CAMPUS_ID = stringPreferencesKey("active_campus_id")
        val KEY_LAST_EMPTY_ROOM_BUILDING_ID = stringPreferencesKey("last_empty_room_building_id")
        val KEY_USE_WEBVPN = booleanPreferencesKey("use_webvpn")
        val KEY_SESSION_EXPIRED = booleanPreferencesKey("session_expired")
        val KEY_JWGL_SESSION_EXPIRED = booleanPreferencesKey("jwgl_session_expired")
        val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        val KEY_CUSTOM_BELLS = stringPreferencesKey("custom_bell_periods")
        val KEY_BG_URI = stringPreferencesKey("custom_bg_uri")
        val KEY_LANDSCAPE_BG_URI = stringPreferencesKey("custom_landscape_bg_uri")
        val KEY_LANDSCAPE_BG_FIT = stringPreferencesKey("landscape_bg_fit")
        val KEY_BG_BRIGHTNESS = floatPreferencesKey("bg_brightness")
        val KEY_BG_OPACITY = floatPreferencesKey("bg_opacity")
        val KEY_BG_PAGES = stringPreferencesKey("bg_enabled_pages")
        val KEY_COUNTDOWNS = stringPreferencesKey("countdowns_json")
        val KEY_CUSTOM_SCHEDULES = stringPreferencesKey("custom_schedules_json")
        val KEY_USER_NAME = stringPreferencesKey("user_display_name")
        val KEY_USER_CODE = stringPreferencesKey("user_code")
        val KEY_USER_DEPART = stringPreferencesKey("user_depart")
        val KEY_LIVE_CLASS_REMINDER = booleanPreferencesKey("live_class_reminder_enabled")
        val KEY_PRE_CLASS_MINUTES = intPreferencesKey("pre_class_reminder_minutes")
        val KEY_BG_WAKE_ENABLED = booleanPreferencesKey("bg_reminder_wake_enabled")
        val KEY_EXAM_REMINDER = booleanPreferencesKey("exam_reminder_enabled")
        val KEY_WIDGET_STYLE = stringPreferencesKey("widget_style_json")
        val KEY_SHOWN_TEACHING_BACK_HINT = booleanPreferencesKey("shown_teaching_back_hint")
        val KEY_KJYY_SESSION_ENC = stringPreferencesKey("kjyy_session_enc")
    }
}
