package com.penotes.app.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.Filter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Single source of truth for notes: writes go to Room first and are mirrored to
 * Firestore asynchronously. A snapshot listener pulls remote changes back into Room.
 */
class NotesRepository private constructor(context: Context) {

    private val noteDao = AppDatabase.getInstance(context).noteDao()

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var listener: ListenerRegistration? = null
    private var syncJob: Job? = null
    private var syncedUserId: String? = null

    // region Local reads

    fun allNotes(userId: String): Flow<List<Note>> = noteDao.getAllNotes(userId)

    fun favoriteNotes(userId: String): Flow<List<Note>> = noteDao.getFavoriteNotes(userId)

    fun searchNotes(userId: String, query: String): Flow<List<Note>> =
        noteDao.searchNotes(userId, query)

    suspend fun getNote(id: Long, userId: String): Note? =
        withContext(Dispatchers.IO) { noteDao.getNoteById(id, userId) }

    // endregion

    // region Local writes + cloud mirror

    /**
     * Inserts or updates the note in Room and mirrors it to Firestore.
     * New notes always receive a document id before the local insert, so the
     * snapshot listener can match the cloud document with the local row.
     * The cloud write is queued rather than awaited: with offline persistence a
     * pending write never completes, which would otherwise block the UI.
     */
    suspend fun saveNote(note: Note): Note = withContext(Dispatchers.IO) {
        val ownerId = note.userId ?: return@withContext note
        val stored = if (note.id == 0L) {
            val prepared = note.copy(remoteId = note.remoteId ?: UUID.randomUUID().toString())
            prepared.copy(id = noteDao.insert(prepared))
        } else {
            val existing = noteDao.getNoteById(note.id, ownerId)
            val prepared = if (note.remoteId == null && existing != null) {
                note.copy(remoteId = UUID.randomUUID().toString())
            } else {
                note
            }
            noteDao.update(prepared)
            prepared
        }
        submitNoteWrite(stored)
        stored
    }

    suspend fun deleteNote(note: Note) = withContext(Dispatchers.IO) {
        noteDao.delete(note)
        val remoteId = note.remoteId ?: return@withContext
        // Queued locally by Firestore; no need to wait for the server ack.
        runCatching {
            firestore.collection(COLLECTION_NOTES).document(remoteId).delete()
        }
        Unit
    }

    /**
     * Sends the current note to Firestore without waiting for the server ack.
     * Called synchronously from [saveNote] so consecutive saves are submitted
     * to the Firestore write queue in the same order the user produced them.
     */
    private fun submitNoteWrite(note: Note) {
        val ownerId = note.userId ?: FirebaseAuth.getInstance().currentUser?.uid ?: return
        val remoteId = note.remoteId ?: return
        runCatching {
            firestore.collection(COLLECTION_NOTES).document(remoteId).set(noteData(note, ownerId))
        }
    }

    private suspend fun pushNote(note: Note) {
        val ownerId = note.userId ?: FirebaseAuth.getInstance().currentUser?.uid ?: return
        val remoteId = note.remoteId ?: return
        firestore.collection(COLLECTION_NOTES).document(remoteId)
            .set(noteData(note, ownerId))
            .await()
    }

    private fun noteData(note: Note, ownerId: String): Map<String, Any?> = mapOf(
        FIELD_USER_ID to ownerId,
        FIELD_TITLE to note.title,
        FIELD_CONTENT to note.content,
        FIELD_FAVORITE to note.isFavorite,
        FIELD_FOLDER_ID to note.folderId,
        FIELD_COLOR_HEX to note.colorHex,
        FIELD_TIMESTAMP to note.timestamp,
        FIELD_SHARED_WITH to note.sharedWithUids.orEmpty()
    )

    // endregion

    // region Realtime sync

    /**
     * Starts the Firestore snapshot listener for [userId] and uploads any local
     * notes that were created while the user was signed out (legacy rows).
     */
    fun startSync(userId: String) {
        if (syncedUserId == userId && syncJob != null) return
        stopSync()
        syncedUserId = userId

        syncJob = syncScope.launch {
            runCatching {
                noteDao.claimOrphanNotes(userId)
                // Remember what already exists locally so the first server snapshot
                // can remove notes that were deleted on another device while offline.
                val baselineRemoteIds = noteDao.getRemoteIds(userId).toSet()
                uploadUnsyncedNotes(userId)
                attachListener(userId, baselineRemoteIds)
            }
        }
    }

    fun stopSync() {
        listener?.remove()
        listener = null
        syncJob?.cancel()
        syncJob = null
        syncedUserId = null
    }

    private fun attachListener(userId: String, baselineRemoteIds: Set<String>) {
        if (syncedUserId != userId) return

        var handledInitialServerSnapshot = false

        val registration = firestore.collection(COLLECTION_NOTES)
            .where(
                Filter.or(
                    Filter.equalTo(FIELD_USER_ID, userId),
                    Filter.arrayContains(FIELD_SHARED_WITH, userId)
                )
            )
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val remoteNotes = snapshot.documents.mapNotNull { document ->
                    val data = document.data ?: return@mapNotNull null
                    RemoteNote(
                        remoteId = document.id,
                        ownerId = data[FIELD_USER_ID] as? String ?: return@mapNotNull null,
                        title = data[FIELD_TITLE] as? String ?: "",
                        content = data[FIELD_CONTENT] as? String ?: "",
                        isFavorite = data[FIELD_FAVORITE] as? Boolean ?: false,
                        folderId = (data[FIELD_FOLDER_ID] as? Number)?.toLong(),
                        colorHex = data[FIELD_COLOR_HEX] as? String,
                        timestamp = (data[FIELD_TIMESTAMP] as? Number)?.toLong()
                            ?: System.currentTimeMillis(),
                        sharedWithUids = (data[FIELD_SHARED_WITH] as? List<*>)
                            ?.filterIsInstance<String>()
                            ?: emptyList()
                    )
                }
                val removedRemoteIds = snapshot.documentChanges
                    .filter { it.type == DocumentChange.Type.REMOVED }
                    .map { it.document.id }
                val fromServer = !snapshot.metadata.isFromCache
                val shouldPruneBaseline = fromServer && !handledInitialServerSnapshot
                if (fromServer) handledInitialServerSnapshot = true
                val pruneBaseline = if (shouldPruneBaseline) baselineRemoteIds else emptySet<String>()

                syncScope.launch {
                    runCatching {
                        applyRemoteNotes(
                            userId = userId,
                            remoteNotes = remoteNotes,
                            removedRemoteIds = removedRemoteIds,
                            baselineRemoteIds = pruneBaseline
                        )
                    }
                }
            }

        // The user may have signed out while the listener was being attached.
        if (syncedUserId != userId) {
            registration.remove()
        } else {
            listener = registration
        }
    }

    private suspend fun uploadUnsyncedNotes(userId: String) {
        val unsynced = noteDao.getNotesWithoutRemoteId(userId)
        for (note in unsynced) {
            val remoteId = UUID.randomUUID().toString()
            // Link the local row to the cloud document only after the write
            // succeeds, so a failed upload never looks like a deleted remote note.
            val pushed = runCatching { pushNote(note.copy(remoteId = remoteId)) }.isSuccess
            if (pushed) noteDao.setRemoteId(note.id, remoteId)
        }
    }

    private suspend fun applyRemoteNotes(
        userId: String,
        remoteNotes: List<RemoteNote>,
        removedRemoteIds: List<String>,
        baselineRemoteIds: Set<String>
    ) {
        for (remote in remoteNotes) {
            val existing = noteDao.getNoteByRemoteId(remote.remoteId)
            if (existing == null) {
                // A local row may have been just uploaded; adopt it instead of
                // inserting a duplicate when the snapshot beats the local update.
                val unsynced = noteDao.findUnsyncedCopy(
                    userId = userId,
                    title = remote.title,
                    content = remote.content,
                    timestamp = remote.timestamp
                )
                if (unsynced != null) {
                    noteDao.update(remote.toNote().copy(id = unsynced.id))
                } else {
                    noteDao.insert(remote.toNote())
                }
            } else if (
                existing.title != remote.title ||
                existing.content != remote.content ||
                existing.isFavorite != remote.isFavorite ||
                existing.folderId != remote.folderId ||
                existing.colorHex != remote.colorHex ||
                existing.timestamp != remote.timestamp ||
                existing.sharedWithUids.orEmpty() != remote.sharedWithUids
            ) {
                noteDao.update(remote.toNote().copy(id = existing.id))
            }
        }

        for (remoteId in removedRemoteIds) {
            noteDao.getNoteByRemoteId(remoteId)?.let { noteDao.delete(it) }
        }

        if (baselineRemoteIds.isNotEmpty()) {
            val presentRemoteIds = remoteNotes.mapTo(HashSet<String>(remoteNotes.size)) { it.remoteId }
            for (remoteId in baselineRemoteIds) {
                if (remoteId !in presentRemoteIds) {
                    noteDao.getNoteByRemoteId(remoteId)?.let { noteDao.delete(it) }
                }
            }
        }
    }

    // endregion

    private data class RemoteNote(
        val remoteId: String,
        val ownerId: String,
        val title: String,
        val content: String,
        val isFavorite: Boolean,
        val folderId: Long?,
        val colorHex: String?,
        val timestamp: Long,
        val sharedWithUids: List<String>
    ) {
        fun toNote() = Note(
            title = title,
            content = content,
            isFavorite = isFavorite,
            folderId = folderId,
            colorHex = colorHex,
            timestamp = timestamp,
            userId = ownerId,
            remoteId = remoteId,
            sharedWithUids = sharedWithUids
        )
    }

    companion object {
        private const val COLLECTION_NOTES = "notes"
        private const val FIELD_USER_ID = "userId"
        private const val FIELD_TITLE = "title"
        private const val FIELD_CONTENT = "content"
        private const val FIELD_FAVORITE = "isFavorite"
        private const val FIELD_FOLDER_ID = "folderId"
        private const val FIELD_COLOR_HEX = "colorHex"
        private const val FIELD_TIMESTAMP = "timestamp"
        private const val FIELD_SHARED_WITH = "sharedWithUids"

        @Volatile
        private var instance: NotesRepository? = null

        fun getInstance(context: Context): NotesRepository =
            instance ?: synchronized(this) {
                instance ?: NotesRepository(context.applicationContext).also { instance = it }
            }
    }
}
