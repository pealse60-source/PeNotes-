package com.penotes.app.ui

import android.app.Application
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.penotes.app.data.AuthRepository
import com.penotes.app.data.Note
import com.penotes.app.data.NotesRepository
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
    val isMissing: Boolean = false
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
                            isLoading = false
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
