package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ResonanciaThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "resonancia_prefs")

data class AppPreferences(
    val themeId: ResonanciaThemeId = ResonanciaThemeId.TERMINAL_SOVIETICA,
    val autoScanEnabled: Boolean = true,
    val scanScope: ScanScope = ScanScope.MUSIC_DOWNLOADS,
    val lastScanTime: Long = 0L,
    val normalizationEnabled: Boolean = true,
    val eqEnabled: Boolean = false,
    val activeEqPreset: String = "Plano",
    val globalEqLevels: List<Int> = emptyList(),
    val globalBassBoost: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatAllEnabled: Boolean = true,
    val queueTrackIds: List<Long> = emptyList(),
    val currentTrackId: Long = -1L,
    val currentIndex: Int = 0,
    val lastPositionMs: Long = 0L
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val AUTO_SCAN = booleanPreferencesKey("auto_scan")
        val SCAN_SCOPE = stringPreferencesKey("scan_scope")
        val LAST_SCAN_TIME = longPreferencesKey("last_scan_time")
        val NORM_ENABLED = booleanPreferencesKey("norm_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_LEVELS = stringPreferencesKey("eq_levels")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val REPEAT_ALL = booleanPreferencesKey("repeat_all")
        val QUEUE_IDS = stringPreferencesKey("queue_ids")
        val CURRENT_TRACK_ID = longPreferencesKey("current_track_id")
        val CURRENT_INDEX = intPreferencesKey("current_index")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_ID]?.let { name ->
            ResonanciaThemeId.entries.find { it.name == name }
        } ?: ResonanciaThemeId.TERMINAL_SOVIETICA
        val scope = prefs[Keys.SCAN_SCOPE]?.let { name ->
            ScanScope.entries.find { it.name == name }
        } ?: ScanScope.MUSIC_DOWNLOADS
        AppPreferences(
            themeId = theme,
            autoScanEnabled = prefs[Keys.AUTO_SCAN] ?: true,
            scanScope = scope,
            lastScanTime = prefs[Keys.LAST_SCAN_TIME] ?: 0L,
            normalizationEnabled = prefs[Keys.NORM_ENABLED] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            activeEqPreset = prefs[Keys.EQ_PRESET] ?: "Plano",
            globalEqLevels = prefs[Keys.EQ_LEVELS].orEmpty()
                .split(",").mapNotNull { it.trim().toIntOrNull() },
            globalBassBoost = prefs[Keys.BASS_BOOST] ?: 0,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatAllEnabled = prefs[Keys.REPEAT_ALL] ?: true,
            queueTrackIds = prefs[Keys.QUEUE_IDS].orEmpty()
                .split(",").mapNotNull { it.trim().toLongOrNull() },
            currentTrackId = prefs[Keys.CURRENT_TRACK_ID] ?: -1L,
            currentIndex = prefs[Keys.CURRENT_INDEX] ?: 0,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun setTheme(themeId: ResonanciaThemeId) {
        context.dataStore.edit { it[Keys.THEME_ID] = themeId.name }
    }

    suspend fun setAutoScan(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SCAN] = enabled }
    }

    suspend fun setScanScope(scope: ScanScope) {
        context.dataStore.edit { it[Keys.SCAN_SCOPE] = scope.name }
    }

    suspend fun setLastScanTime(timeMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SCAN_TIME] = timeMs }
    }

    suspend fun setNormalizationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NORM_ENABLED] = enabled }
    }

    suspend fun setEqState(enabled: Boolean, preset: String, levels: List<Int>, bassBoost: Int) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = preset
            it[Keys.EQ_LEVELS] = levels.joinToString(",")
            it[Keys.BASS_BOOST] = bassBoost
        }
    }

    suspend fun setPlaybackModes(shuffle: Boolean, repeatAll: Boolean) {
        context.dataStore.edit {
            it[Keys.SHUFFLE] = shuffle
            it[Keys.REPEAT_ALL] = repeatAll
        }
    }

    suspend fun saveSession(queueIds: List<Long>, currentTrackId: Long, currentIndex: Int, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.QUEUE_IDS] = queueIds.joinToString(",")
            it[Keys.CURRENT_TRACK_ID] = currentTrackId
            it[Keys.CURRENT_INDEX] = currentIndex
            it[Keys.LAST_POSITION_MS] = positionMs
        }
    }

    suspend fun savePositionOnly(positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_POSITION_MS] = positionMs
        }
    }
}
