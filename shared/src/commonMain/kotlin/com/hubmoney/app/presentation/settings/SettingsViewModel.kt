package com.hubmoney.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.data.repository.cancelPlatformDailyReminder
import com.hubmoney.app.data.repository.schedulePlatformDailyReminder
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.ImportPreview
import com.hubmoney.app.domain.model.ImportResult
import com.hubmoney.app.domain.model.NotificationPreferences
import com.hubmoney.app.domain.model.UserProfile
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.NotificationRepository
import com.hubmoney.app.domain.usecase.ClearAllDataUseCase
import com.hubmoney.app.domain.usecase.ClearAllTransactionsUseCase
import com.hubmoney.app.domain.usecase.DeleteAccountUseCase
import com.hubmoney.app.domain.usecase.ExecuteBackupImportUseCase
import com.hubmoney.app.domain.usecase.ExportBackupJsonUseCase
import com.hubmoney.app.domain.usecase.ExportTransactionsCsvUseCase
import com.hubmoney.app.domain.usecase.PreviewBackupImportUseCase
import com.hubmoney.app.domain.usecase.PreviewCsvImportUseCase
import com.hubmoney.app.domain.usecase.RecalculateAccountBalancesUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val user: UserProfile? = null,
    val usesPasswordProvider: Boolean = false,
    val isBusy: Boolean = false,
    val fcmTokenPreview: String? = null,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val pendingImportPreview: ImportPreview? = null,
    val lastImportResult: ImportResult? = null
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val exportBackupJson: ExportBackupJsonUseCase,
    private val exportTransactionsCsv: ExportTransactionsCsvUseCase,
    private val previewBackupImport: PreviewBackupImportUseCase,
    private val previewCsvImport: PreviewCsvImportUseCase,
    private val executeBackupImport: ExecuteBackupImportUseCase,
    private val recalculateBalances: RecalculateAccountBalancesUseCase,
    private val clearAllTransactionsUseCase: ClearAllTransactionsUseCase,
    private val clearAllDataUseCase: ClearAllDataUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 3)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState().collect { user ->
                _uiState.update {
                    it.copy(
                        user = user,
                        usesPasswordProvider = user != null && authRepository.usesPasswordProvider()
                    )
                }
                if (user != null) {
                    val prefs = notificationRepository.getDailyReminderPreferences(user.uid)
                    _uiState.update { it.copy(notificationPreferences = prefs) }
                    if (prefs.dailyReminderEnabled) {
                        schedulePlatformDailyReminder(prefs.reminderHour, prefs.reminderMinute)
                    } else {
                        cancelPlatformDailyReminder()
                    }
                }
            }
        }
    }

    fun recalculateAllBalances() {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = recalculateBalances(uid)) {
                is AppResult.Success -> _messages.emit("Saldo ${res.data.size} akun berhasil dihitung ulang.")
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun syncFcmToken() {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = notificationRepository.syncFcmToken(uid)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(fcmTokenPreview = res.data) }
                    _messages.emit(
                        if (res.data != null) "Token FCM berhasil disinkronkan."
                        else "Token FCM belum tersedia (pastikan Firebase & izin notifikasi aktif)."
                    )
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        val uid = _uiState.value.user?.uid ?: return
        val prefs = NotificationPreferences(
            dailyReminderEnabled = enabled,
            reminderHour = hour.coerceIn(0, 23),
            reminderMinute = minute.coerceIn(0, 59)
        )
        viewModelScope.launch {
            when (val res = notificationRepository.setDailyReminder(uid, prefs)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(notificationPreferences = prefs) }
                    val timeLabel = DateTimeFormatter.formatTimePair(prefs.reminderHour, prefs.reminderMinute)
                    _messages.emit(
                        if (enabled) "Pengingat harian aktif pukul $timeLabel."
                        else "Pengingat harian dinonaktifkan."
                    )
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    fun prepareJsonExport(onReady: (fileName: String, content: String) -> Unit) {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = exportBackupJson(uid)) {
                is AppResult.Success -> {
                    val baseName = "hub_money_backup_${DateTimeFormatter.formatFileTimestamp(currentEpochMs())}"
                    onReady(baseName, res.data)
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun prepareCsvExport(onReady: (fileName: String, content: String) -> Unit) {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = exportTransactionsCsv(uid)) {
                is AppResult.Success -> {
                    val baseName = "hub_money_transaksi_${DateTimeFormatter.formatFileTimestamp(currentEpochMs())}"
                    onReady(baseName, res.data)
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun onJsonFilePicked(rawJson: String) {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, lastImportResult = null) }
            when (val res = previewBackupImport(uid, rawJson)) {
                is AppResult.Success -> _uiState.update { it.copy(pendingImportPreview = res.data) }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun onCsvFilePicked(rawCsv: String) {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, lastImportResult = null) }
            when (val res = previewCsvImport(uid, rawCsv)) {
                is AppResult.Success -> _uiState.update { it.copy(pendingImportPreview = res.data) }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun clearAllTransactions() {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, lastImportResult = null) }
            when (val res = clearAllTransactionsUseCase(uid)) {
                is AppResult.Success -> {
                    val count = res.data
                    _messages.emit(
                        if (count > 0) "$count transaksi dihapus. Saldo akun direset ke saldo awal."
                        else "Tidak ada transaksi untuk dihapus. Saldo akun telah disinkronkan."
                    )
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun clearAllData() {
        val uid = _uiState.value.user?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, lastImportResult = null) }
            when (val res = clearAllDataUseCase(uid)) {
                is AppResult.Success -> {
                    val r = res.data
                    _messages.emit(
                        "Semua data dihapus (${r.deletedAccounts} akun, ${r.deletedCategories} kategori, ${r.deletedTransactions} transaksi)."
                    )
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun deleteAccount(
        password: String? = null,
        googleIdToken: String? = null,
        googleAccessToken: String? = null,
        onDeleted: () -> Unit = {}
    ) {
        val uid = _uiState.value.user?.uid ?: return
        if (_uiState.value.usesPasswordProvider && password.isNullOrBlank()) {
            viewModelScope.launch { _messages.emit("Masukkan password Anda untuk mengonfirmasi penghapusan akun.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, lastImportResult = null) }
            when (
                val res = deleteAccountUseCase(
                    uid = uid,
                    password = password,
                    googleIdToken = googleIdToken,
                    googleAccessToken = googleAccessToken
                )
            ) {
                is AppResult.Success -> {
                    _messages.emit("Akun dan seluruh data berhasil dihapus permanen.")
                    onDeleted()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(pendingImportPreview = null) }
    }

    fun confirmImport(mode: ImportMode) {
        val uid = _uiState.value.user?.uid ?: return
        val preview = _uiState.value.pendingImportPreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, pendingImportPreview = null) }
            when (val res = executeBackupImport(uid, preview, mode)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(lastImportResult = res.data) }
                    _messages.emit("Import selesai! Saldo seluruh akun telah dihitung ulang.")
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }
}
