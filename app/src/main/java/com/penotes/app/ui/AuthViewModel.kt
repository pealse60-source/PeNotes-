package com.penotes.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthException
import com.penotes.app.R
import com.penotes.app.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val userId: String? = null,
    val email: String? = null,
    val isInitialized: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AuthRepository.getInstance()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.authState.collect { user ->
                _uiState.update {
                    it.copy(
                        userId = user?.uid,
                        email = user?.email,
                        isInitialized = true,
                        isSubmitting = false,
                        errorMessage = if (user == null) it.errorMessage else null
                    )
                }
                if (user != null) {
                    // Creates the users/{uid} document for restored sessions too.
                    launch { runCatching { repository.ensureUserProfile(user) } }
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        submit(email, password) { repository.signIn(email.trim(), password) }
    }

    fun signUp(email: String, password: String, name: String) {
        submit(email, password) { repository.signUp(email.trim(), password, name) }
    }

    fun signOut() {
        repository.signOut()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun submit(email: String, password: String, action: suspend () -> Unit) {
        val validationError = validate(email, password)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }
        if (_uiState.value.isSubmitting) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = authErrorMessage(exception))
                }
            }
        }
    }

    private fun validate(email: String, password: String): String? {
        val app = getApplication<Application>()
        return when {
            email.isBlank() -> app.getString(R.string.auth_email_required)
            password.isEmpty() -> app.getString(R.string.auth_password_required)
            password.length < MIN_PASSWORD_LENGTH -> app.getString(R.string.auth_password_too_short)
            else -> null
        }
    }

    private fun authErrorMessage(exception: Exception): String {
        val app = getApplication<Application>()
        return if (exception is FirebaseAuthException) {
            when (exception.errorCode) {
                "ERROR_INVALID_EMAIL" -> app.getString(R.string.auth_error_invalid_email)
                "ERROR_WRONG_PASSWORD",
                "ERROR_INVALID_CREDENTIAL" -> app.getString(R.string.auth_error_wrong_credentials)
                "ERROR_USER_NOT_FOUND" -> app.getString(R.string.auth_error_user_not_found)
                "ERROR_EMAIL_ALREADY_IN_USE" -> app.getString(R.string.auth_error_email_in_use)
                "ERROR_WEAK_PASSWORD" -> app.getString(R.string.auth_error_weak_password)
                "ERROR_NETWORK_REQUEST_FAILED" -> app.getString(R.string.auth_error_network)
                "ERROR_TOO_MANY_REQUESTS" -> app.getString(R.string.auth_error_too_many_requests)
                else -> app.getString(R.string.auth_error_generic)
            }
        } else {
            app.getString(R.string.auth_error_generic)
        }
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 6
    }
}
