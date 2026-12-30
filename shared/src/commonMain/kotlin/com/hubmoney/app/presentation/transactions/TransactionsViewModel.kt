package com.hubmoney.app.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.MonthlySummary
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionFilter
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateMonthlySummaryUseCase
import com.hubmoney.app.domain.usecase.DeleteTransactionUseCase
import com.hubmoney.app.domain.usecase.SaveTransactionUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val selectedYear: Int = DateTimeFormatter.currentYearMonth().first,
    val selectedMonth: Int = DateTimeFormatter.currentYearMonth().second,
    val allTransactions: List<Transaction> = emptyList(),
    val filteredTransactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val filter: TransactionFilter = TransactionFilter(),
    val summary: MonthlySummary = MonthlySummary(
        year = DateTimeFormatter.currentYearMonth().first,
        month = DateTimeFormatter.currentYearMonth().second,
        totalIncomeMinor = 0L,
        totalExpenseMinor = 0L,
        totalTransferFeeMinor = 0L,
        netCashflowMinor = 0L,
        topExpenseCategories = emptyList()
    ),
    val isSaving: Boolean = false
)

private data class ReferenceBundle(
    val accounts: List<Account>,
    val categories: List<Category>,
    val subcategories: List<Subcategory>,
    val transactions: List<Transaction>
)

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val saveTransactionUseCase: SaveTransactionUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    private val calculateMonthlySummary: CalculateMonthlySummaryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionsUiState())
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) {
                        flowOf(ReferenceBundle(emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid),
                            categoryRepository.observeCategories(user.uid),
                            categoryRepository.observeSubcategories(user.uid),
                            transactionRepository.observeTransactions(user.uid)
                        ) { accounts, categories, subcategories, transactions ->
                            ReferenceBundle(accounts, categories, subcategories, transactions)
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update { state ->
                        val recalculated = recompute(
                            state.copy(
                                isLoading = false,
                                accounts = bundle.accounts,
                                categories = bundle.categories,
                                subcategories = bundle.subcategories,
                                allTransactions = bundle.transactions
                            )
                        )
                        recalculated
                    }
                }
        }
    }

    fun previousMonth() {
        _uiState.update { state ->
            val (y, m) = DateTimeFormatter.previousMonth(state.selectedYear, state.selectedMonth)
            recompute(state.copy(selectedYear = y, selectedMonth = m))
        }
    }

    fun nextMonth() {
        _uiState.update { state ->
            val (y, m) = DateTimeFormatter.nextMonth(state.selectedYear, state.selectedMonth)
            recompute(state.copy(selectedYear = y, selectedMonth = m))
        }
    }

    fun updateFilter(filter: TransactionFilter) {
        _uiState.update { state ->
            recompute(state.copy(filter = filter))
        }
    }

    fun updateSearchQuery(query: String) {
        updateFilter(_uiState.value.filter.copy(searchQuery = query))
    }

    fun clearFilter() {
        updateFilter(TransactionFilter())
    }

    fun findTransaction(id: String?): Transaction? =
        if (id == null) null else _uiState.value.allTransactions.find { it.id == id }

    fun saveTransaction(
        previous: Transaction?,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        occurredAtEpochMs: Long,
        onSaved: () -> Unit
    ) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = saveTransactionUseCase(
                uid = uid,
                previous = previous,
                type = type,
                amountMinor = amountMinor,
                feeMinor = feeMinor,
                accountId = accountId,
                toAccountId = toAccountId,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                note = note,
                occurredAtEpochMs = occurredAtEpochMs,
                categories = _uiState.value.categories,
                subcategories = _uiState.value.subcategories
            )
            when (result) {
                is AppResult.Success -> {
                    _messages.emit(if (previous == null) "Transaksi disimpan." else "Transaksi diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(result.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun deleteTransaction(transaction: Transaction, onDeleted: () -> Unit) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = deleteTransactionUseCase(uid, transaction)) {
                is AppResult.Success -> {
                    _messages.emit("Transaksi dihapus.")
                    onDeleted()
                }
                is AppResult.Error -> _messages.emit(result.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    private fun recompute(state: TransactionsUiState): TransactionsUiState {
        val (start, end) = DateTimeFormatter.monthRangeEpochMs(state.selectedYear, state.selectedMonth)
        val query = state.filter.searchQuery.trim().lowercase()
        val accountMap = state.accounts.associateBy { it.id }
        val categoryMap = state.categories.associateBy { it.id }
        val subcategoryMap = state.subcategories.associateBy { it.id }

        val monthTxs = state.allTransactions
            .filter { it.occurredAtEpochMs in start until end }
            .sortedByDescending { it.occurredAtEpochMs }

        val filtered = monthTxs.filter { tx ->
            if (state.filter.type != null && tx.type != state.filter.type) return@filter false
            if (state.filter.accountId != null &&
                tx.accountId != state.filter.accountId &&
                tx.toAccountId != state.filter.accountId
            ) return@filter false
            if (state.filter.categoryId != null && tx.categoryId != state.filter.categoryId) return@filter false
            if (query.isNotEmpty()) {
                val haystacks = listOf(
                    tx.note,
                    accountMap[tx.accountId]?.name.orEmpty(),
                    tx.toAccountId?.let { accountMap[it]?.name }.orEmpty(),
                    tx.categoryId?.let { categoryMap[it]?.name }.orEmpty(),
                    tx.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty()
                )
                if (haystacks.none { it.lowercase().contains(query) }) return@filter false
            }
            true
        }

        val summary = calculateMonthlySummary(
            year = state.selectedYear,
            month = state.selectedMonth,
            transactions = state.allTransactions,
            categories = state.categories
        )

        return state.copy(
            filteredTransactions = filtered,
            summary = summary
        )
    }
}
