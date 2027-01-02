package com.hubmoney.app.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.notifications.clearSentBudgetAlertKeys
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.domain.model.UserProfile
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isCheckingSession: Boolean = true,
    val currentUser: UserProfile? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

sealed interface AuthEvent {
    data object Authenticated : AuthEvent
    data object SignedOut : AuthEvent
    data class ShowMessage(val message: String, val isError: Boolean = false) : AuthEvent
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState().collect { user ->
                _uiState.update {
                    it.copy(
                        isCheckingSession = false,
                        currentUser = user
                    )
                }
                if (user != null) {
                    launch { authRepository.ensureUserProfileInitialized(user) }
                    launch { notificationRepository.syncFcmToken(user.uid) }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun loginWithEmail(email: String, password: String) {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(errorMessage = "Masukkan alamat email yang valid.") }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password minimal 6 karakter.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.signInWithEmail(cleanEmail, password)) {
                is AppResult.Success -> {
                    authRepository.ensureUserProfileInitialized(res.data)
                    notificationRepository.syncFcmToken(res.data.uid)
                    _uiState.update { it.copy(isLoading = false, currentUser = res.data) }
                    _events.emit(AuthEvent.Authenticated)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun registerWithEmail(name: String, email: String, password: String, confirmPassword: String) {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            _uiState.update { it.copy(errorMessage = "Nama lengkap minimal 2 karakter.") }
            return
        }
        if (!isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(errorMessage = "Masukkan alamat email yang valid.") }
            return
        }
        if (password.length < MIN_REGISTER_PASSWORD_LENGTH) {
            _uiState.update {
                it.copy(errorMessage = "Password minimal $MIN_REGISTER_PASSWORD_LENGTH karakter.")
            }
            return
        }
        if (password != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Konfirmasi password tidak cocok.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.registerWithEmail(cleanName, cleanEmail, password)) {
                is AppResult.Success -> {
                    authRepository.ensureUserProfileInitialized(res.data)
                    notificationRepository.syncFcmToken(res.data.uid)
                    _uiState.update { it.copy(isLoading = false, currentUser = res.data) }
                    _events.emit(AuthEvent.Authenticated)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun onGoogleSignInResult(idToken: String?, accessToken: String?, error: String?) {
        if (!error.isNullOrBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Google Sign-In gagal: $error") }
            return
        }
        if (idToken.isNullOrBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Token Google tidak ditemukan.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.signInWithGoogleTokens(idToken, accessToken)) {
                is AppResult.Success -> {
                    authRepository.ensureUserProfileInitialized(res.data)
                    notificationRepository.syncFcmToken(res.data.uid)
                    _uiState.update { it.copy(isLoading = false, currentUser = res.data) }
                    _events.emit(AuthEvent.Authenticated)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(errorMessage = "Masukkan alamat email yang valid untuk reset password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.sendPasswordReset(cleanEmail)) {
                is AppResult.Success -> {
                    val msg = "Email reset password telah dikirim ke $cleanEmail."
                    _uiState.update { it.copy(isLoading = false, infoMessage = msg) }
                    _events.emit(AuthEvent.ShowMessage(msg))
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun signOut() {
        val uid = _uiState.value.currentUser?.uid
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            if (uid != null) {
                notificationRepository.clearFcmToken(uid)
            }
            when (val res = authRepository.signOut()) {
                is AppResult.Success -> {
                    clearSentBudgetAlertKeys()
                    _uiState.update { it.copy(isLoading = false, currentUser = null) }
                    _events.emit(AuthEvent.SignedOut)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    private fun isValidEmail(email: String): Boolean =
        email.length in 5..254 && EMAIL_REGEX.matches(email)

    companion object {
        const val MIN_REGISTER_PASSWORD_LENGTH: Int = 8
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
