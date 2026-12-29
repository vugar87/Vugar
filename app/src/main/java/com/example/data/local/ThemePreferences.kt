package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class CellTapMode {
    QUICK_INCREMENT, OPEN_EDITOR
}

private val Context.kadroDataStore: DataStore<Preferences> by preferencesDataStore(name = "kadro_prefs")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val tapModeKey = stringPreferencesKey("cell_tap_mode")
    private val summarySortKey = stringPreferencesKey("summary_sort_mode")
    private val shareIdKey = stringPreferencesKey("cloud_share_id")
    private val shareEnabledKey = booleanPreferencesKey("cloud_share_enabled")
    private val viewerBaseUrlKey = stringPreferencesKey("cloud_viewer_base_url")
    private val lastCloudSyncMillisKey = longPreferencesKey("cloud_last_sync_millis")

    val themeMode: Flow<ThemeMode> = context.kadroDataStore.data.map { prefs ->
        when (prefs[themeKey]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val cellTapMode: Flow<CellTapMode> = context.kadroDataStore.data.map { prefs ->
        when (prefs[tapModeKey]) {
            CellTapMode.OPEN_EDITOR.name -> CellTapMode.OPEN_EDITOR
            else -> CellTapMode.QUICK_INCREMENT
        }
    }

    val summarySortModeName: Flow<String> = context.kadroDataStore.data.map { prefs ->
        prefs[summarySortKey] ?: "ORDER"
    }

    val cloudShareId: Flow<String?> = context.kadroDataStore.data.map { prefs ->
        prefs[shareIdKey]?.takeIf { it.isNotBlank() }
    }

    val cloudShareEnabled: Flow<Boolean> = context.kadroDataStore.data.map { prefs ->
        prefs[shareEnabledKey] ?: true
    }

    val cloudViewerBaseUrl: Flow<String> = context.kadroDataStore.data.map { prefs ->
        prefs[viewerBaseUrlKey] ?: ""
    }

    val lastCloudSyncMillis: Flow<Long?> = context.kadroDataStore.data.map { prefs ->
        prefs[lastCloudSyncMillisKey]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.kadroDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setCellTapMode(mode: CellTapMode) {
        context.kadroDataStore.edit { prefs ->
            prefs[tapModeKey] = mode.name
        }
    }

    suspend fun setSummarySortModeName(name: String) {
        context.kadroDataStore.edit { prefs ->
            prefs[summarySortKey] = name
        }
    }

    suspend fun setCloudShareId(shareId: String) {
        context.kadroDataStore.edit { prefs ->
            prefs[shareIdKey] = shareId
        }
    }

    suspend fun setCloudShareEnabled(enabled: Boolean) {
        context.kadroDataStore.edit { prefs ->
            prefs[shareEnabledKey] = enabled
        }
    }

    suspend fun setCloudViewerBaseUrl(url: String) {
        context.kadroDataStore.edit { prefs ->
            prefs[viewerBaseUrlKey] = url.trim().trimEnd('/')
        }
    }

    suspend fun setLastCloudSyncMillis(epochMillis: Long) {
        context.kadroDataStore.edit { prefs ->
            prefs[lastCloudSyncMillisKey] = epochMillis
        }
    }
}
