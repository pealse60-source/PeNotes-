package com.penotes.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.penotes.app.data.AccentColor
import com.penotes.app.data.AppSettings
import com.penotes.app.data.SettingsRepository
import com.penotes.app.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(themeMode) }
    }

    fun setAccentColor(accentColor: AccentColor) {
        viewModelScope.launch { repository.setAccentColor(accentColor) }
    }

    fun setNoteTextSize(size: Float) {
        viewModelScope.launch { repository.setNoteTextSize(size) }
    }

    fun setCardCornerRadius(radius: Float) {
        viewModelScope.launch { repository.setCardCornerRadius(radius) }
    }
}
