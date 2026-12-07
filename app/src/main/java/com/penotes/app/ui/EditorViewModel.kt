package com.penotes.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.penotes.app.data.AppDatabase
import com.penotes.app.data.Note
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val title: String = "",
    val content: String = "",
    val isFavorite: Boolean = false,
    val isNew: Boolean = true,
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val isSaving: Boolean = false
)

class EditorViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val noteId: Long = savedStateHandle.get<Long>("noteId") ?: 0L
    private val noteDao = AppDatabase.getInstance(application).noteDao()

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var originalNote: Note? = null

    init {
        viewModelScope.launch {
            if (noteId == 0L) {
                _uiState.update { it.copy(isLoading = false) }
            } else {
                val note = noteDao.getNoteById(noteId)
                if (note == null) {
                    _uiState.update {
                        it.copy(isLoading = false, isNew = false, isMissing = true)
                    }
                } else {
                    originalNote = note
                    _uiState.update {
                        EditorUiState(
                            title = note.title,
                            content = note.content,
                            isFavorite = note.isFavorite,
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

    fun onContentChange(content: String) {
        _uiState.update { it.copy(content = content) }
    }

    fun onFavoriteChange(isFavorite: Boolean) {
        _uiState.update { it.copy(isFavorite = isFavorite) }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.isSaving) return
        if (state.isLoading || state.isMissing) {
            onSaved()
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            if (noteId == 0L) {
                if (state.title.isNotBlank() || state.content.isNotBlank()) {
                    noteDao.insert(
                        Note(
                            title = state.title.trim(),
                            content = state.content,
                            isFavorite = state.isFavorite,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            } else {
                originalNote?.let { note ->
                    noteDao.update(
                        note.copy(
                            title = state.title.trim(),
                            content = state.content,
                            isFavorite = state.isFavorite,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val note = originalNote ?: return
        if (_uiState.value.isSaving) return

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            noteDao.delete(note)
            onDeleted()
        }
    }
}
