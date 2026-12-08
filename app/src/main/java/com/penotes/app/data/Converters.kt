package com.penotes.app.data

import androidx.room.TypeConverter

/**
 * Stores [Note.sharedWithUids] as a delimiter separated string so Room can
 * filter shared notes with a simple LIKE query. Firebase uids never contain
 * the `|` delimiter.
 */
class Converters {

    @TypeConverter
    fun sharedUidsToString(uids: List<String>?): String? {
        if (uids.isNullOrEmpty()) return null
        return uids.joinToString(separator = "", prefix = "|", postfix = "|")
    }

    @TypeConverter
    fun stringToSharedUids(value: String?): List<String>? {
        if (value.isNullOrBlank()) return emptyList()
        return value.split('|').filter { it.isNotBlank() }
    }
}
