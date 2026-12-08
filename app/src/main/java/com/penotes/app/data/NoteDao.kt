package com.penotes.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query(
        """
        SELECT * FROM notes
        WHERE userId = :userId
           OR sharedWithUids LIKE '%|' || :userId || '|%'
        ORDER BY timestamp DESC
        """
    )
    fun getAllNotes(userId: String): Flow<List<Note>>

    @Query(
        """
        SELECT * FROM notes
        WHERE isFavorite = 1
          AND (userId = :userId
               OR sharedWithUids LIKE '%|' || :userId || '|%')
        ORDER BY timestamp DESC
        """
    )
    fun getFavoriteNotes(userId: String): Flow<List<Note>>

    @Query(
        """
        SELECT * FROM notes
        WHERE id = :id
          AND (userId = :userId
               OR sharedWithUids LIKE '%|' || :userId || '|%')
        LIMIT 1
        """
    )
    suspend fun getNoteById(id: Long, userId: String): Note?

    @Query(
        """
        SELECT * FROM notes
        WHERE (userId = :userId
               OR sharedWithUids LIKE '%|' || :userId || '|%')
          AND (title LIKE '%' || :query || '%'
               OR content LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        """
    )
    fun searchNotes(userId: String, query: String): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getNoteByRemoteId(remoteId: String): Note?

    @Query("SELECT * FROM notes WHERE userId = :userId AND remoteId IS NULL")
    suspend fun getNotesWithoutRemoteId(userId: String): List<Note>

    @Query(
        """
        SELECT remoteId FROM notes
        WHERE remoteId IS NOT NULL
          AND (userId = :userId
               OR sharedWithUids LIKE '%|' || :userId || '|%')
        """
    )
    suspend fun getRemoteIds(userId: String): List<String>

    @Query(
        """
        SELECT * FROM notes
        WHERE userId = :userId
          AND remoteId IS NULL
          AND title = :title
          AND content = :content
          AND timestamp = :timestamp
        LIMIT 1
        """
    )
    suspend fun findUnsyncedCopy(
        userId: String,
        title: String,
        content: String,
        timestamp: Long
    ): Note?

    @Query("UPDATE notes SET remoteId = :remoteId WHERE id = :id")
    suspend fun setRemoteId(id: Long, remoteId: String)

    @Query("UPDATE notes SET userId = :userId WHERE userId IS NULL")
    suspend fun claimOrphanNotes(userId: String)

    @Insert
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    @Delete
    suspend fun delete(note: Note)
}
