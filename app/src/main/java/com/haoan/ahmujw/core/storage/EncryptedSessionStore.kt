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
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.ThemeMode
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

data class AppPreferences(
    val glassLevel: GlassLevel = GlassLevel.FULL,
    val glassBlur: Float = 0.68f,
    val cardGlassBlur: Float = 0.68f,
    val menuGlassBlur: Float = 0.55f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showWeekend: Boolean = true,
    val dailyUnits: Int = 13,
    val activeCampusId: String = "41",
    val useWebVpn: Boolean = true,
    val sessionExpired: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val customBellPeriods: List<BellPeriod> = emptyList(),
    val useCustomBg: Boolean = false,
    val customBgUri: String = "",
    val bgBrightness: Float = 1.0f,
    val bgOpacity: Float = 0.85f,
    val bgEnabledPages: Set<String> = setOf("today", "schedule", "grades", "mine"),
    val countdowns: List<CountdownItem> = emptyList(),
    val userDisplayName: String = "",
    val userCode: String = "",
    val userDepart: String = ""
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

        val bgPages = prefs[KEY_BG_PAGES]?.split(",")?.filter(String::isNotBlank)?.toSet()
            ?: setOf("today", "schedule", "grades", "mine")

        val legacyBlur = (prefs[KEY_GLASS_BLUR] ?: 0.68f).coerceIn(0f, 1f)
        val cardBlur = (prefs[KEY_CARD_GLASS_BLUR] ?: legacyBlur).coerceIn(0f, 1f)
        val menuBlur = (prefs[KEY_MENU_GLASS_BLUR] ?: (prefs[KEY_GLASS_BLUR] ?: 0.55f)).coerceIn(0f, 1f)
        val bgUri = prefs[KEY_BG_URI] ?: ""
        val useCustomBg = prefs[KEY_USE_CUSTOM_BG] ?: bgUri.isNotBlank()

        AppPreferences(
            glassLevel = glass,
            glassBlur = cardBlur,
            cardGlassBlur = cardBlur,
            menuGlassBlur = menuBlur,
            themeMode = theme,
            showWeekend = prefs[KEY_SHOW_WEEKEND] ?: true,
            dailyUnits = (prefs[KEY_DAILY_UNITS] ?: 13).coerceIn(10, 14),
            activeCampusId = prefs[KEY_CAMPUS_ID] ?: "41",
            useWebVpn = prefs[KEY_USE_WEBVPN] ?: true,
            sessionExpired = prefs[KEY_SESSION_EXPIRED] ?: false,
            lastSyncEpochMs = prefs[KEY_LAST_SYNC_MS] ?: 0L,
            customBellPeriods = customBells,
            useCustomBg = useCustomBg,
            customBgUri = bgUri,
            bgBrightness = (prefs[KEY_BG_BRIGHTNESS] ?: 1.0f).coerceIn(0.3f, 1.2f),
            bgOpacity = (prefs[KEY_BG_OPACITY] ?: 0.85f).coerceIn(0.15f, 1.0f),
            bgEnabledPages = bgPages,
            countdowns = countdowns,
            userDisplayName = prefs[KEY_USER_NAME] ?: "",
            userCode = prefs[KEY_USER_CODE] ?: "",
            userDepart = prefs[KEY_USER_DEPART] ?: ""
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
            prefs[KEY_SESSION_EXPIRED] = false
        }
    }

    suspend fun loadJwglSession(): JwglSession? {
        val encrypted = context.ahmuPrefsDataStore.data.first()[KEY_JWGL_SESSION_ENC] ?: return null
        return runCatching {
            json.decodeFromString<JwglSession>(crypto.decrypt(encrypted))
        }.getOrNull()
    }

    suspend fun markSessionExpired(expired: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_SESSION_EXPIRED] = expired }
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

    suspend fun saveCountdowns(items: List<CountdownItem>) {
        context.ahmuPrefsDataStore.edit { prefs -> prefs[KEY_COUNTDOWNS] = json.encodeToString(items) }
    }

    suspend fun setCampusAndVpn(campusId: String, useWebVpn: Boolean) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_CAMPUS_ID] = campusId
            prefs[KEY_USE_WEBVPN] = useWebVpn
        }
    }

    suspend fun clearAllSessions() {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs.remove(KEY_JWWX_SESSION_ENC)
            prefs.remove(KEY_JWGL_SESSION_ENC)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_USER_CODE)
            prefs.remove(KEY_USER_DEPART)
            prefs[KEY_SESSION_EXPIRED] = false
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
        val KEY_USE_WEBVPN = booleanPreferencesKey("use_webvpn")
        val KEY_SESSION_EXPIRED = booleanPreferencesKey("session_expired")
        val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        val KEY_CUSTOM_BELLS = stringPreferencesKey("custom_bell_periods")
        val KEY_BG_URI = stringPreferencesKey("custom_bg_uri")
        val KEY_BG_BRIGHTNESS = floatPreferencesKey("bg_brightness")
        val KEY_BG_OPACITY = floatPreferencesKey("bg_opacity")
        val KEY_BG_PAGES = stringPreferencesKey("bg_enabled_pages")
        val KEY_COUNTDOWNS = stringPreferencesKey("countdowns_json")
        val KEY_USER_NAME = stringPreferencesKey("user_display_name")
        val KEY_USER_CODE = stringPreferencesKey("user_code")
        val KEY_USER_DEPART = stringPreferencesKey("user_depart")
    }
}
