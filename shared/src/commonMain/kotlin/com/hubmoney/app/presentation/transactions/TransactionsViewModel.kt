package com.hubmoney.app.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.notifications.loadBudgetAlertsEnabled
import com.hubmoney.app.core.notifications.loadSentBudgetAlertKeys
import com.hubmoney.app.core.notifications.markBudgetAlertSent
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.MonthlySummary
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionFilter
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.BudgetRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateBudgetProgressUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlySummaryUseCase
import com.hubmoney.app.domain.usecase.DeleteTransactionUseCase
import com.hubmoney.app.domain.usecase.SaveTransactionUseCase
import com.hubmoney.app.domain.usecase.evaluateBudgetAlerts
import com.mmk.kmpnotifier.KMPNotifier
import com.mmk.kmpnotifier.local.localNotifier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransactionSearchSummary(
    val totalIncomeMinor: Long = 0L,
    val totalExpenseMinor: Long = 0L,
    val totalTransferMinor: Long = 0L
)

data class TransactionSearchResult(
    val transactions: List<Transaction> = emptyList(),
    val summary: TransactionSearchSummary = TransactionSearchSummary()
)

fun searchTransactions(
    query: String,
    allTransactions: List<Transaction>,
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory>
): TransactionSearchResult {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return TransactionSearchResult()

    val accountMap = accounts.associateBy { it.id }
    val categoryMap = categories.associateBy { it.id }
    val subcategoryMap = subcategories.associateBy { it.id }

    val matched = allTransactions
        .filter { tx ->
            val haystacks = listOf(
                tx.note,
                accountMap[tx.accountId]?.name.orEmpty(),
                tx.toAccountId?.let { accountMap[it]?.name }.orEmpty(),
                tx.categoryId?.let { categoryMap[it]?.name }.orEmpty(),
                tx.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty()
            )
            haystacks.any { it.lowercase().contains(trimmed) }
        }
        .sortedByDescending { it.occurredAtEpochMs }

    var income = 0L
    var expense = 0L
    var transfer = 0L
    for (tx in matched) {
        when (tx.type) {
            TransactionType.INCOME -> income += tx.amountMinor
            TransactionType.EXPENSE -> expense += tx.amountMinor
            TransactionType.TRANSFER -> {
                transfer += tx.amountMinor
                // Biaya admin transfer selalu dihitung sebagai pengeluaran.
                expense += tx.feeMinor
            }
        }
    }

    return TransactionSearchResult(
        transactions = matched,
        summary = TransactionSearchSummary(
            totalIncomeMinor = income,
            totalExpenseMinor = expense,
            totalTransferMinor = transfer
        )
    )
}

fun filterMonthTransactions(
    monthTransactions: List<Transaction>,
    filter: TransactionFilter
): List<Transaction> = monthTransactions.filter { tx ->
    if (filter.type != null && tx.type != filter.type) return@filter false
    if (filter.accountId != null &&
        tx.accountId != filter.accountId &&
        tx.toAccountId != filter.accountId
    ) return@filter false
    if (filter.categoryId != null && tx.categoryId != filter.categoryId) return@filter false
    if (filter.subcategoryId != null && tx.subcategoryId != filter.subcategoryId) return@filter false
    true
}

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val selectedYear: Int = DateTimeFormatter.currentYearMonth().first,
    val selectedMonth: Int = DateTimeFormatter.currentYearMonth().second,
    val allTransactions: List<Transaction> = emptyList(),
    val monthTransactions: List<Transaction> = emptyList(),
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
    val searchQuery: String = "",
    val searchResults: List<Transaction> = emptyList(),
    val searchSummary: TransactionSearchSummary = TransactionSearchSummary(),
    val isSaving: Boolean = false
)

private data class ReferenceBundle(
    val accounts: List<Account>,
    val categories: List<Category>,
    val subcategories: List<Subcategory>,
    val transactions: List<Transaction>,
    val budgets: List<Budget>
)

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val saveTransactionUseCase: SaveTransactionUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    private val calculateMonthlySummary: CalculateMonthlySummaryUseCase,
    private val calculateBudgetProgress: CalculateBudgetProgressUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionsUiState())
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null
    private var latestBudgets: List<Budget> = emptyList()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) {
                        flowOf(ReferenceBundle(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid),
                            categoryRepository.observeCategories(user.uid),
                            categoryRepository.observeSubcategories(user.uid),
                            transactionRepository.observeTransactions(user.uid),
                            budgetRepository.observeBudgets(user.uid).catch { emit(emptyList()) }
                        ) { accounts, categories, subcategories, transactions, budgets ->
                            ReferenceBundle(accounts, categories, subcategories, transactions, budgets)
                        }
                    }
                }
                .collect { bundle ->
                    latestBudgets = bundle.budgets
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
        _uiState.update { state ->
            recomputeSearch(state.copy(searchQuery = query))
        }
    }

    fun clearSearch() {
        _uiState.update { state ->
            state.copy(
                searchQuery = "",
                searchResults = emptyList(),
                searchSummary = TransactionSearchSummary()
            )
        }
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
                    checkAndNotifyBudgetAlerts(result.data, previous)
                    _messages.emit(if (previous == null) "Transaksi disimpan." else "Transaksi diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(result.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    private fun checkAndNotifyBudgetAlerts(savedTx: Transaction, previous: Transaction?) {
        if (!loadBudgetAlertsEnabled()) return
        if (latestBudgets.isEmpty()) return
        val affectsOutflow = savedTx.type == TransactionType.EXPENSE ||
            (savedTx.type == TransactionType.TRANSFER && savedTx.feeMinor > 0L)
        if (!affectsOutflow) return

        val state = _uiState.value
        val updatedTxs = if (previous == null) {
            state.allTransactions.filterNot { it.id == savedTx.id } + savedTx
        } else {
            state.allTransactions.map { if (it.id == savedTx.id) savedTx else it }
        }
        val dt = DateTimeFormatter.toLocalDateTime(savedTx.occurredAtEpochMs)
        val targetYear = dt.year
        val targetMonth = dt.month.ordinal + 1

        val overview = calculateBudgetProgress(
            year = targetYear,
            month = targetMonth,
            budgets = latestBudgets,
            transactions = updatedTxs,
            categories = state.categories
        )
        val sentKeys = loadSentBudgetAlertKeys()
        val newAlerts = evaluateBudgetAlerts(
            overview = overview,
            year = targetYear,
            month = targetMonth,
            affectedCategoryId = if (savedTx.type == TransactionType.EXPENSE) savedTx.categoryId else null,
            alreadySentKeys = sentKeys
        )
        for (alert in newAlerts) {
            markBudgetAlertSent(alert.key)
            runCatching {
                KMPNotifier.localNotifier.notify(
                    id = alert.notificationId,
                    title = alert.title,
                    body = alert.body
                )
            }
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

        val monthTxs = state.allTransactions
            .filter { it.occurredAtEpochMs in start until end }
            .sortedByDescending { it.occurredAtEpochMs }

        val filtered = filterMonthTransactions(monthTxs, state.filter)

        val summary = calculateMonthlySummary(
            year = state.selectedYear,
            month = state.selectedMonth,
            transactions = state.allTransactions,
            categories = state.categories
        )

        return recomputeSearch(
            state.copy(
                monthTransactions = monthTxs,
                filteredTransactions = filtered,
                summary = summary
            )
        )
    }

    private fun recomputeSearch(state: TransactionsUiState): TransactionsUiState {
        val result = searchTransactions(
            query = state.searchQuery,
            allTransactions = state.allTransactions,
            accounts = state.accounts,
            categories = state.categories,
            subcategories = state.subcategories
        )
        return state.copy(
            searchResults = result.transactions,
            searchSummary = result.summary
        )
    }
}
