package com.hubmoney.app.presentation.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.AccountType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountsUiState(
    val isLoading: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val showInactive: Boolean = true,
    val totalActiveBalanceMinor: Long = 0L,
    val isSaving: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountsUiState())
    val uiState: StateFlow<AccountsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) flowOf(emptyList())
                    else accountRepository.observeAccounts(user.uid)
                }
                .collect { list ->
                    val sorted = list.sortedWith(compareBy<Account> { !it.isActive }.thenBy { it.sortOrder }.thenBy { it.name.lowercase() })
                    val totalActive = sorted.filter { it.isActive }.sumOf { it.currentBalanceMinor }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            accounts = sorted,
                            totalActiveBalanceMinor = totalActive
                        )
                    }
                }
        }
    }

    fun toggleShowInactive() {
        _uiState.update { it.copy(showInactive = !it.showInactive) }
    }

    fun saveAccount(
        existing: Account?,
        name: String,
        type: AccountType,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) {
        val uid = currentUid ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            viewModelScope.launch { _messages.emit("Nama akun tidak boleh kosong.") }
            return
        }
        val now = currentEpochMs()
        val deltaInitial = if (existing != null) initialBalanceMinor - existing.initialBalanceMinor else 0L
        val account = Account(
            id = existing?.id ?: "acc_${generateId()}",
            name = cleanName,
            type = type,
            initialBalanceMinor = initialBalanceMinor,
            currentBalanceMinor = existing?.let { it.currentBalanceMinor + deltaInitial } ?: initialBalanceMinor,
            iconKey = iconKey,
            colorHex = colorHex,
            isActive = isActive,
            sortOrder = existing?.sortOrder ?: _uiState.value.accounts.size,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = accountRepository.upsertAccount(uid, account)) {
                is AppResult.Success -> {
                    _messages.emit(if (existing == null) "Akun ditambahkan." else "Akun diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun toggleAccountActive(account: Account) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            when (val res = accountRepository.setAccountActive(uid, account.id, !account.isActive)) {
                is AppResult.Success -> _messages.emit(
                    if (!account.isActive) "Akun '${account.name}' diaktifkan."
                    else "Akun '${account.name}' dinonaktifkan."
                )
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    fun deleteAccount(account: Account) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            when (val hasTx = transactionRepository.hasTransactionsForAccount(uid, account.id)) {
                is AppResult.Success -> {
                    if (hasTx.data) {
                        _messages.emit("Akun sudah memiliki transaksi. Nonaktifkan saja agar riwayat tetap aman.")
                        return@launch
                    }
                }
                is AppResult.Error -> {
                    _messages.emit(hasTx.message)
                    return@launch
                }
            }
            when (val res = accountRepository.deleteAccount(uid, account.id)) {
                is AppResult.Success -> _messages.emit("Akun '${account.name}' dihapus.")
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }
}
