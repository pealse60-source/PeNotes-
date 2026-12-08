package com.penotes.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.penotes.app.data.AccentColor
import com.penotes.app.data.ThemeMode

private data class AccentColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color
)

private fun AccentColor.lightColors(): AccentColors = when (this) {
    AccentColor.BLUE -> AccentColors(
        primary = BluePrimary,
        onPrimary = Color.White,
        primaryContainer = BluePrimaryContainer,
        onPrimaryContainer = BlueOnPrimaryContainer
    )
    AccentColor.GREEN -> AccentColors(
        primary = GreenPrimary,
        onPrimary = Color.White,
        primaryContainer = GreenPrimaryContainer,
        onPrimaryContainer = GreenOnPrimaryContainer
    )
    AccentColor.PURPLE -> AccentColors(
        primary = PurplePrimary,
        onPrimary = Color.White,
        primaryContainer = PurplePrimaryContainer,
        onPrimaryContainer = PurpleOnPrimaryContainer
    )
}

private fun AccentColor.darkColors(): AccentColors = when (this) {
    AccentColor.BLUE -> AccentColors(
        primary = BlueDarkPrimary,
        onPrimary = BlueDarkOnPrimary,
        primaryContainer = BlueDarkPrimaryContainer,
        onPrimaryContainer = BlueOnDarkPrimaryContainer
    )
    AccentColor.GREEN -> AccentColors(
        primary = GreenDarkPrimary,
        onPrimary = GreenDarkOnPrimary,
        primaryContainer = GreenDarkPrimaryContainer,
        onPrimaryContainer = GreenOnDarkPrimaryContainer
    )
    AccentColor.PURPLE -> AccentColors(
        primary = PurpleDarkPrimary,
        onPrimary = PurpleDarkOnPrimary,
        primaryContainer = PurpleDarkPrimaryContainer,
        onPrimaryContainer = PurpleOnDarkPrimaryContainer
    )
}

private fun lightScheme(accentColor: AccentColor): ColorScheme {
    val accent = accentColor.lightColors()
    return lightColorScheme(
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primaryContainer = accent.primaryContainer,
        onPrimaryContainer = accent.onPrimaryContainer,
        background = LightBackground,
        surface = LightSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurface = LightOnSurface,
        onSurfaceVariant = LightOnSurfaceVariant,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant
    )
}

private fun darkScheme(accentColor: AccentColor, amoled: Boolean): ColorScheme {
    val accent = accentColor.darkColors()
    return darkColorScheme(
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primaryContainer = accent.primaryContainer,
        onPrimaryContainer = accent.onPrimaryContainer,
        background = if (amoled) AmoledBackground else DarkBackground,
        surface = if (amoled) AmoledSurface else DarkSurface,
        surfaceVariant = if (amoled) AmoledSurfaceVariant else DarkSurfaceVariant,
        onSurface = if (amoled) AmoledOnSurface else DarkOnSurface,
        onSurfaceVariant = if (amoled) AmoledOnSurfaceVariant else DarkOnSurfaceVariant,
        outline = if (amoled) AmoledOutline else DarkOutline,
        outlineVariant = if (amoled) AmoledOutlineVariant else DarkOutlineVariant
    )
}

@Composable
fun PeNotesTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    accentColor: AccentColor = AccentColor.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> lightScheme(accentColor)
        ThemeMode.DARK -> darkScheme(accentColor, amoled = false)
        ThemeMode.AMOLED -> darkScheme(accentColor, amoled = true)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
