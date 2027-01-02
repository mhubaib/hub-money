package com.hubmoney.app.presentation.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.AssetHistoryResult
import com.hubmoney.app.domain.usecase.AssetRange
import com.hubmoney.app.domain.usecase.CalculateAssetHistoryUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssetGrowthUiState(
    val isLoading: Boolean = true,
    val selectedRange: AssetRange = AssetRange.SIX_MONTHS,
    val selectedAccountId: String? = null,
    val accounts: List<Account> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val result: AssetHistoryResult = AssetHistoryResult()
)

@OptIn(ExperimentalCoroutinesApi::class)
class AssetGrowthViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val calculateAssetHistory: CalculateAssetHistoryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssetGrowthUiState())
    val uiState: StateFlow<AssetGrowthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    if (user == null) {
                        flowOf(emptyList<Account>() to emptyList<Transaction>())
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid).catch { emit(emptyList()) },
                            transactionRepository.observeTransactions(user.uid).catch { emit(emptyList()) }
                        ) { accounts, transactions ->
                            accounts to transactions
                        }
                    }
                }
                .collect { (accounts, transactions) ->
                    _uiState.update { state ->
                        recompute(
                            state.copy(
                                isLoading = false,
                                accounts = accounts,
                                transactions = transactions
                            )
                        )
                    }
                }
        }
    }

    fun selectRange(range: AssetRange) {
        _uiState.update { recompute(it.copy(selectedRange = range)) }
    }

    fun selectAccount(accountId: String?) {
        _uiState.update { recompute(it.copy(selectedAccountId = accountId)) }
    }

    private fun recompute(state: AssetGrowthUiState): AssetGrowthUiState {
        val result = calculateAssetHistory(
            accounts = state.accounts,
            transactions = state.transactions,
            range = state.selectedRange,
            selectedAccountId = state.selectedAccountId
        )
        return state.copy(result = result)
    }
}
