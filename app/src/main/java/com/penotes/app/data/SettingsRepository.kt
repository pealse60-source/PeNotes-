package com.penotes.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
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
    val accentColor: AccentColor = AccentColor.BLUE,
    val noteTextSize: Float = DEFAULT_NOTE_TEXT_SIZE,
    val cardCornerRadius: Float = DEFAULT_CARD_CORNER_RADIUS
) {
    companion object {
        const val DEFAULT_NOTE_TEXT_SIZE = 16f
        const val DEFAULT_CARD_CORNER_RADIUS = 20f
        const val MIN_NOTE_TEXT_SIZE = 12f
        const val MAX_NOTE_TEXT_SIZE = 24f
        const val MIN_CARD_CORNER_RADIUS = 0f
        const val MAX_CARD_CORNER_RADIUS = 32f
    }
}

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode")
    private val accentKey = stringPreferencesKey("accent_color")
    private val noteTextSizeKey = floatPreferencesKey("note_text_size")
    private val cardCornerRadiusKey = floatPreferencesKey("card_corner_radius")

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
                } ?: AccentColor.BLUE,
                noteTextSize = preferences[noteTextSizeKey]
                    ?.coerceIn(
                        AppSettings.MIN_NOTE_TEXT_SIZE,
                        AppSettings.MAX_NOTE_TEXT_SIZE
                    )
                    ?: AppSettings.DEFAULT_NOTE_TEXT_SIZE,
                cardCornerRadius = preferences[cardCornerRadiusKey]
                    ?.coerceIn(
                        AppSettings.MIN_CARD_CORNER_RADIUS,
                        AppSettings.MAX_CARD_CORNER_RADIUS
                    )
                    ?: AppSettings.DEFAULT_CARD_CORNER_RADIUS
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

    suspend fun setNoteTextSize(size: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[noteTextSizeKey] = size.coerceIn(
                AppSettings.MIN_NOTE_TEXT_SIZE,
                AppSettings.MAX_NOTE_TEXT_SIZE
            )
        }
    }

    suspend fun setCardCornerRadius(radius: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[cardCornerRadiusKey] = radius.coerceIn(
                AppSettings.MIN_CARD_CORNER_RADIUS,
                AppSettings.MAX_CARD_CORNER_RADIUS
            )
        }
    }
}
