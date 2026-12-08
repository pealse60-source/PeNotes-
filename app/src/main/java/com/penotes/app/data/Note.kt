package com.penotes.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = Folder::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("folderId"),
        Index("userId"),
        Index(value = ["remoteId"], unique = true)
    ]
)
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val content: String,
    val isFavorite: Boolean = false,
    val folderId: Long? = null,
    val colorHex: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    /** Firebase user id that owns the note. Null only for notes created before cloud sync. */
    val userId: String? = null,
    /** Firestore document id used to match local and cloud copies. */
    val remoteId: String? = null,
    /** Firebase uids of users this note is shared with. Stored as `|uid1|uid2|` in Room. */
    val sharedWithUids: List<String>? = emptyList()
)
