package com.penotes.app

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.penotes.app.data.ThemeMode
import com.penotes.app.ui.AuthViewModel
import com.penotes.app.ui.PeNotesApp
import com.penotes.app.ui.SettingsViewModel
import com.penotes.app.ui.theme.PeNotesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val authViewModel: AuthViewModel = viewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val view = LocalView.current
            val isLightTheme = settings.themeMode == ThemeMode.LIGHT

            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = isLightTheme
                    isAppearanceLightNavigationBars = isLightTheme
                }
            }

            PeNotesTheme(
                themeMode = settings.themeMode,
                accentColor = settings.accentColor
            ) {
                PeNotesApp(
                    settingsViewModel = settingsViewModel,
                    authViewModel = authViewModel
                )
            }
        }
    }
}
