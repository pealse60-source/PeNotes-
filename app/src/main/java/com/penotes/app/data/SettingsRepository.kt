package com.penotes.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode(val storageValue: String) {
    LIGHT("light"),
    DARK("dark"),
    AMOLED("amoled")
}

enum class AccentColor(val storageValue: String) {
    BLUE("blue"),
    GREEN("green"),
    PURPLE("purple")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentColor: AccentColor = AccentColor.BLUE
)

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode")
    private val accentKey = stringPreferencesKey("accent_color")

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AppSettings(
                themeMode = ThemeMode.entries.firstOrNull {
                    it.storageValue == preferences[themeKey]
                } ?: ThemeMode.LIGHT,
                accentColor = AccentColor.entries.firstOrNull {
                    it.storageValue == preferences[accentKey]
                } ?: AccentColor.BLUE
            )
        }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[themeKey] = themeMode.storageValue
        }
    }

    suspend fun setAccentColor(accentColor: AccentColor) {
        context.settingsDataStore.edit { preferences ->
            preferences[accentKey] = accentColor.storageValue
        }
    }
}
