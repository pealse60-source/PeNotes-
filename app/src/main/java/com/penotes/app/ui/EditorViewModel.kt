package com.penotes.app.ui

import android.app.Application
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.penotes.app.data.AuthRepository
import com.penotes.app.data.Note
import com.penotes.app.data.NotesRepository
import com.penotes.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditorUiState(
    val title: String = "",
    val content: TextFieldValue = TextFieldValue(""),
    val isFavorite: Boolean = false,
    val colorHex: String? = null,
    val isNew: Boolean = true,
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val sharedWithUids: List<String> = emptyList()
)

data class ShareUiState(
    val isSharing: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class EditorViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private var noteId: Long = savedStateHandle.get<Long>("noteId") ?: 0L
    private val repository = NotesRepository.getInstance(application)
    private val userId: String?
        get() = AuthRepository.getInstance().currentUserId

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _shareState = MutableStateFlow(ShareUiState())
    val shareState: StateFlow<ShareUiState> = _shareState.asStateFlow()

    private var originalNote: Note? = null
    private var lastSavedTitle = ""
    private var lastSavedContent = ""
    private var lastSavedFavorite = false
    private var lastSavedColorHex: String? = null
    private var isDeleted = false
    private var isClosing = false
    private val saveMutex = Mutex()

    init {
        viewModelScope.launch {
            val uid = userId
            if (noteId == 0L) {
                _uiState.update { it.copy(isLoading = false) }
            } else {
                val note = uid?.let { repository.getNote(noteId, it) }
                if (note == null) {
                    _uiState.update {
                        it.copy(isLoading = false, isNew = false, isMissing = true)
                    }
                } else {
                    originalNote = note
                    lastSavedTitle = note.title
                    lastSavedContent = note.content
                    lastSavedFavorite = note.isFavorite
                    lastSavedColorHex = note.colorHex
                    _uiState.update {
                        EditorUiState(
                            title = note.title,
                            content = TextFieldValue(note.content),
                            isFavorite = note.isFavorite,
                            colorHex = note.colorHex,
                            isNew = false,
                            isLoading = false,
                            sharedWithUids = note.sharedWithUids.orEmpty()
                        )
                    }
                }
            }
        }
    }

    fun onTitleChange(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun onContentChange(content: TextFieldValue) {
        _uiState.update { it.copy(content = content) }
    }

    fun applyBold() {
        _uiState.update { it.copy(content = it.content.wrapWithMarkup("**")) }
    }

    fun applyItalic() {
        _uiState.update { it.copy(content = it.content.wrapWithMarkup("*")) }
    }

    fun applyHeading() {
        _uiState.update { it.copy(content = it.content.withLinePrefix("# ")) }
    }

    fun applyList() {
        _uiState.update { it.copy(content = it.content.withLinePrefix("- ")) }
    }

    fun applyChecklist() {
        _uiState.update { it.copy(content = it.content.withLinePrefix("[ ] ")) }
    }

    fun onFavoriteChange(isFavorite: Boolean) {
        _uiState.update { it.copy(isFavorite = isFavorite) }
        viewModelScope.launch { persistDraft() }
    }

    fun onColorChange(colorHex: String?) {
        _uiState.update { it.copy(colorHex = colorHex) }
        viewModelScope.launch { persistDraft() }
    }

    fun saveDraft() {
        viewModelScope.launch { persistDraft() }
    }

    fun saveAndClose(onClosed: () -> Unit) {
        if (isClosing) return
        isClosing = true
        viewModelScope.launch {
            persistDraft()
            onClosed()
        }
    }

    fun clearShareState() {
        _shareState.value = ShareUiState()
    }

    /**
     * Looks up the user by email and grants them access to the current note.
     * The change is written to Firestore and Room through [NotesRepository].
     */
    fun shareNoteWith(email: String) {
        if (_shareState.value.isSharing) return

        val trimmed = email.trim()
        if (trimmed.isEmpty()) {
            _shareState.value = ShareUiState(errorMessage = string(R.string.share_error_empty_email))
            return
        }

        _shareState.value = ShareUiState(isSharing = true)

        viewModelScope.launch {
            try {
                persistDraft()

                val currentUid = userId
                if (currentUid == null || noteId == 0L) {
                    _shareState.value = ShareUiState(
                        errorMessage = string(R.string.share_error_not_saved)
                    )
                    return@launch
                }

                val targetUid = AuthRepository.getInstance().findUserUidByEmail(trimmed)
                if (targetUid == null) {
                    _shareState.value = ShareUiState(
                        errorMessage = string(R.string.share_error_user_not_found)
                    )
                    return@launch
                }
                if (targetUid == currentUid) {
                    _shareState.value = ShareUiState(
                        errorMessage = string(R.string.share_error_self)
                    )
                    return@launch
                }

                saveMutex.withLock {
                    val note = repository.getNote(noteId, currentUid)
                    if (note == null) {
                        _shareState.value = ShareUiState(
                            errorMessage = string(R.string.share_error_generic)
                        )
                        return@withLock
                    }

                    val sharedUids = note.sharedWithUids.orEmpty()
                    if (targetUid in sharedUids) {
                        _shareState.value = ShareUiState(
                            successMessage = string(R.string.share_already_shared)
                        )
                        return@withLock
                    }

                    val updated = note.copy(sharedWithUids = sharedUids + targetUid)
                    repository.saveNote(updated)
                    originalNote = updated
                    _uiState.update {
                        it.copy(sharedWithUids = updated.sharedWithUids.orEmpty())
                    }
                    _shareState.value = ShareUiState(
                        successMessage = string(R.string.share_success)
                    )
                }
            } catch (exception: Exception) {
                _shareState.value = ShareUiState(
                    errorMessage = string(R.string.share_error_generic)
                )
            }
        }
    }

    private fun string(resId: Int): String = getApplication<Application>().getString(resId)

    fun delete(onDeleted: () -> Unit) {
        if (isClosing) return
        isClosing = true
        viewModelScope.launch {
            saveMutex.withLock {
                if (isDeleted) return@withLock
                isDeleted = true
                val uid = userId
                val note = originalNote
                    ?: noteId.takeIf { it != 0L }?.let { id ->
                        uid?.let { repository.getNote(id, it) }
                    }
                if (note != null) {
                    repository.deleteNote(note)
                }
            }
            onDeleted()
        }
    }

    private suspend fun persistDraft() {
        saveMutex.withLock {
            if (isDeleted) return
            val uid = userId ?: return
            val state = _uiState.value
            if (state.isLoading || state.isMissing) return

            val title = state.title.trim()
            val content = state.content.text
            val favorite = state.isFavorite
            val colorHex = state.colorHex

            if (noteId == 0L) {
                if (title.isBlank() && content.isBlank()) return

                val newNote = Note(
                    title = title,
                    content = content,
                    isFavorite = favorite,
                    colorHex = colorHex,
                    timestamp = System.currentTimeMillis(),
                    userId = uid
                )
                val saved = repository.saveNote(newNote)
                noteId = saved.id
                originalNote = saved
                _uiState.update { it.copy(isNew = false) }
            } else {
                if (
                    title == lastSavedTitle &&
                    content == lastSavedContent &&
                    favorite == lastSavedFavorite &&
                    colorHex == lastSavedColorHex
                ) {
                    return
                }

                val existing = repository.getNote(noteId, uid) ?: return
                val updated = existing.copy(
                    title = title,
                    content = content,
                    isFavorite = favorite,
                    colorHex = colorHex,
                    timestamp = System.currentTimeMillis()
                )
                val saved = repository.saveNote(updated)
                originalNote = saved
            }

            lastSavedTitle = title
            lastSavedContent = content
            lastSavedFavorite = favorite
            lastSavedColorHex = colorHex
        }
    }
}
