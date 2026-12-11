package com.haoan.ahmujw.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoan.ahmujw.core.crypto.KeystoreCrypto
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.GlassLevel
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
    val activeCampusId: String = "41",
    val useWebVpn: Boolean = true,
    val sessionExpired: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val customBellPeriods: List<BellPeriod> = emptyList()
)

/**
 * Stores encrypted `jwwx` / `jwgl` credentials and user settings in Jetpack DataStore.
 */
class EncryptedSessionStore(
    private val context: Context,
    private val crypto: KeystoreCrypto = KeystoreCrypto()
) {
    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<AppPreferences> = context.ahmuPrefsDataStore.data.map { prefs ->
        val glassRaw = prefs[KEY_GLASS_LEVEL] ?: GlassLevel.FULL.name
        val glass = GlassLevel.entries.firstOrNull { it.name == glassRaw } ?: GlassLevel.FULL
        val customBells = prefs[KEY_CUSTOM_BELLS]?.let { raw ->
            runCatching { json.decodeFromString<List<BellPeriod>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()
        AppPreferences(
            glassLevel = glass,
            activeCampusId = prefs[KEY_CAMPUS_ID] ?: "41",
            useWebVpn = prefs[KEY_USE_WEBVPN] ?: true,
            sessionExpired = prefs[KEY_SESSION_EXPIRED] ?: false,
            lastSyncEpochMs = prefs[KEY_LAST_SYNC_MS] ?: 0L,
            customBellPeriods = customBells
        )
    }

    suspend fun saveJwwxSession(session: JwwxSession) {
        val encrypted = crypto.encrypt(json.encodeToString(session))
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_JWWX_SESSION_ENC] = encrypted
            prefs[KEY_SESSION_EXPIRED] = false
        }
    }

    suspend fun loadJwwxSession(): JwwxSession? {
        val encrypted = context.ahmuPrefsDataStore.data.first()[KEY_JWWX_SESSION_ENC] ?: return null
        return runCatching {
            json.decodeFromString<JwwxSession>(crypto.decrypt(encrypted))
        }.getOrNull()
    }

    suspend fun saveJwglSession(session: JwglSession) {
        val encrypted = crypto.encrypt(json.encodeToString(session))
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_JWGL_SESSION_ENC] = encrypted
            prefs[KEY_USE_WEBVPN] = session.useWebVpn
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
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_SESSION_EXPIRED] = expired
        }
    }

    suspend fun updateLastSyncTime(epochMs: Long) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_LAST_SYNC_MS] = epochMs
        }
    }

    suspend fun setGlassLevel(level: GlassLevel) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_GLASS_LEVEL] = level.name
        }
    }

    suspend fun setCustomBellPeriods(periods: List<BellPeriod>) {
        context.ahmuPrefsDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_BELLS] = json.encodeToString(periods)
        }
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
            prefs[KEY_SESSION_EXPIRED] = false
        }
    }

    private companion object {
        val KEY_JWWX_SESSION_ENC = stringPreferencesKey("jwwx_session_enc")
        val KEY_JWGL_SESSION_ENC = stringPreferencesKey("jwgl_session_enc")
        val KEY_GLASS_LEVEL = stringPreferencesKey("glass_level")
        val KEY_CAMPUS_ID = stringPreferencesKey("active_campus_id")
        val KEY_USE_WEBVPN = booleanPreferencesKey("use_webvpn")
        val KEY_SESSION_EXPIRED = booleanPreferencesKey("session_expired")
        val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        val KEY_CUSTOM_BELLS = stringPreferencesKey("custom_bell_periods")
    }
}
