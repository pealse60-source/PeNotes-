package com.penotes.app.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.penotes.app.R

data class NoteColorOption(
    val hex: String?,
    @StringRes val labelRes: Int
)

val NoteColorOptions = listOf(
    NoteColorOption(null, R.string.note_color_default),
    NoteColorOption("#FFF3C4", R.string.note_color_yellow),
    NoteColorOption("#DDF5D8", R.string.note_color_green),
    NoteColorOption("#DCE9FF", R.string.note_color_blue),
    NoteColorOption("#FFE0EA", R.string.note_color_pink),
    NoteColorOption("#EADDFF", R.string.note_color_purple),
    NoteColorOption("#FFE8D6", R.string.note_color_orange)
)

@Composable
fun noteCardBackground(colorHex: String?): Color {
    val parsedColor = remember(colorHex) { parseNoteColorHex(colorHex) }
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return parsedColor
        ?.copy(alpha = if (isLightTheme) 0.85f else 0.22f)
        ?.compositeOver(MaterialTheme.colorScheme.surface)
        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
}

@Composable
fun noteEditorBackground(colorHex: String?): Color {
    val parsedColor = remember(colorHex) { parseNoteColorHex(colorHex) }
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    return parsedColor
        ?.copy(alpha = if (isLightTheme) 0.75f else 0.18f)
        ?.compositeOver(MaterialTheme.colorScheme.background)
        ?: MaterialTheme.colorScheme.background
}

fun parseNoteColorHex(colorHex: String?): Color? =
    colorHex
        ?.takeIf { it.isNotBlank() }
        ?.let { hex ->
            runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
        }
