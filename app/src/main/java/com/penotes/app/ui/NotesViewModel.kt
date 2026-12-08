package com.penotes.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.penotes.app.data.AuthRepository
import com.penotes.app.data.Note
import com.penotes.app.data.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NotesRepository.getInstance(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val userId: StateFlow<String?> = AuthRepository.getInstance().authState
        .map { it?.uid }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AuthRepository.getInstance().currentUserId
        )

    val notes: StateFlow<List<Note>> = combine(userId, _searchQuery) { uid, query ->
        uid to query.trim()
    }
        .flatMapLatest { (uid, query) ->
            when {
                uid == null -> flowOf(emptyList())
                query.isEmpty() -> repository.allNotes(uid)
                else -> repository.searchNotes(uid, query)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val favoriteNotes: StateFlow<List<Note>> = userId
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList()) else repository.favoriteNotes(uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun clearSearch() {
        _searchQuery.value = ""
    }
}
