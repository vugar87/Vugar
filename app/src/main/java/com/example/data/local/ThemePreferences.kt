package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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
}
