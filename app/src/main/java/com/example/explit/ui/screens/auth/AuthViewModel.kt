package com.example.explit.ui.screens.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.explit.data.repository.AuthRepository
import com.example.explit.domain.model.User
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isInitializing: Boolean = true,
    val isLoading: Boolean = false,
    val firebaseUser: FirebaseUser? = null,
    val userProfile: User? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var profileJob: Job? = null

    init {
        observeAuthSession()
    }

    private fun observeAuthSession() {
        viewModelScope.launch {
            authRepository.authStateFlow.collect { firebaseUser ->
                _uiState.update {
                    it.copy(
                        isInitializing = false,
                        firebaseUser = firebaseUser
                    )
                }

                // Subscribe to Firestore profile whenever logged in; cancel when logged out
                profileJob?.cancel()
                if (firebaseUser != null) {
                    profileJob = viewModelScope.launch {
                        authRepository.observeUserProfile(firebaseUser.uid).collect { profile ->
                            _uiState.update { it.copy(userProfile = profile) }
                        }
                    }
                } else {
                    _uiState.update { it.copy(userProfile = null) }
                }
            }
        }
    }

    fun loginWithEmail(email: String, password: String) {
        val validationError = validateLoginInputs(email, password)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError, infoMessage = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = authRepository.loginWithEmail(email, password)
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun registerWithEmail(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        val validationError = validateRegistrationInputs(fullName, email, password, confirmPassword)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError, infoMessage = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = authRepository.registerWithEmail(fullName, email, password)
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun onGoogleIdTokenReceived(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = authRepository.signInWithGoogleIdToken(idToken)
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun onGoogleSignInError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid email address first.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = authRepository.sendPasswordResetEmail(email)
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message,
                    infoMessage = if (result.isSuccess) {
                        "Password reset email sent to ${email.trim()}. Check your inbox."
                    } else null
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun logout() {
        authRepository.logout()
        _uiState.update {
            it.copy(
                errorMessage = null,
                infoMessage = null,
                userProfile = null
            )
        }
    }

    private fun validateLoginInputs(email: String, password: String): String? {
        if (email.isBlank()) return "Email address is required."
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            return "Please enter a valid email address."
        }
        if (password.isBlank()) return "Password is required."
        return null
    }

    private fun validateRegistrationInputs(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): String? {
        if (fullName.trim().length < 2) return "Please enter your full name."
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            return "Please enter a valid email address."
        }
        if (password.length < 6) return "Password must be at least 6 characters long."
        if (password != confirmPassword) return "Passwords do not match."
        return null
    }

    companion object {
        fun provideFactory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AuthViewModel(authRepository) as T
                }
            }
    }
}