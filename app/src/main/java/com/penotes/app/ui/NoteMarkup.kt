package com.penotes.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit

private val boldPattern = Regex("""\*\*([^*\n]+)\*\*""")
private val italicPattern = Regex("""(?<!\*)\*([^*\n]+)\*(?!\*)""")
private val headingPattern = Regex("""(?m)^(#{1,3})[ \t]+(.+)$""")
private val listPattern = Regex("""(?m)^([ \t]*)([-*+])[ \t]+(.+)$""")
private val checklistPattern = Regex("""(?m)^([ \t]*)(\[[ xX]\])[ \t]+(.+)$""")

fun noteMarkupAnnotatedString(
    text: String,
    markerColor: Color,
    headingFontSize: TextUnit
): AnnotatedString = buildAnnotatedString {
    append(text)

    headingPattern.findAll(text).forEach { match ->
        addRangeStyle(
            match.groups[1]!!.range,
            SpanStyle(color = markerColor, fontWeight = FontWeight.Bold)
        )
        addRangeStyle(
            match.groups[2]!!.range,
            SpanStyle(fontSize = headingFontSize, fontWeight = FontWeight.Bold)
        )
    }

    listPattern.findAll(text).forEach { match ->
        addRangeStyle(
            match.groups[2]!!.range,
            SpanStyle(color = markerColor, fontWeight = FontWeight.Bold)
        )
    }

    checklistPattern.findAll(text).forEach { match ->
        addRangeStyle(
            match.groups[2]!!.range,
            SpanStyle(color = markerColor, fontWeight = FontWeight.Bold)
        )
        if (match.groupValues[2].contains('x', ignoreCase = true)) {
            addRangeStyle(
                match.groups[3]!!.range,
                SpanStyle(textDecoration = TextDecoration.LineThrough)
            )
        }
    }

    boldPattern.findAll(text).forEach { match ->
        addRangeStyle(match.groups[1]!!.range, SpanStyle(fontWeight = FontWeight.Bold))
    }

    italicPattern.findAll(text).forEach { match ->
        addRangeStyle(match.groups[1]!!.range, SpanStyle(fontStyle = FontStyle.Italic))
    }
}

private fun AnnotatedString.Builder.addRangeStyle(range: IntRange, style: SpanStyle) {
    addStyle(style, range.first, range.last + 1)
}

class NoteMarkupTransformation(
    private val markerColor: Color,
    private val headingFontSize: TextUnit
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(
            text = noteMarkupAnnotatedString(
                text = text.text,
                markerColor = markerColor,
                headingFontSize = headingFontSize
            ),
            offsetMapping = OffsetMapping.Identity
        )
    }
}

fun TextFieldValue.wrapWithMarkup(prefix: String, suffix: String = prefix): TextFieldValue {
    val start = selection.min
    val end = selection.max
    val selected = text.substring(start, end)
    val newText = text.substring(0, start) + prefix + selected + suffix + text.substring(end)
    val newSelection = if (start == end) {
        TextRange(start + prefix.length)
    } else {
        TextRange(start + prefix.length, start + prefix.length + selected.length)
    }
    return TextFieldValue(newText, newSelection)
}

fun TextFieldValue.withLinePrefix(prefix: String): TextFieldValue {
    val start = selection.min
    val end = selection.max
    val lineStart = if (start == 0) {
        0
    } else {
        val previousNewline = text.lastIndexOf('\n', start - 1)
        if (previousNewline < 0) 0 else previousNewline + 1
    }
    val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    val newStart = (start + prefix.length).coerceAtMost(newText.length)
    val newEnd = (end + prefix.length).coerceAtMost(newText.length)
    return TextFieldValue(newText, TextRange(newStart, newEnd))
}
