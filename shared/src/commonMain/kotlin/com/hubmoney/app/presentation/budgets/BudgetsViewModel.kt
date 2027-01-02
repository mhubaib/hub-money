package com.hubmoney.app.presentation.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.BudgetRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateBudgetProgressUseCase
import com.hubmoney.app.domain.usecase.MonthlyBudgetOverview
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

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val selectedYear: Int = DateTimeFormatter.currentYearMonth().first,
    val selectedMonth: Int = DateTimeFormatter.currentYearMonth().second,
    val budgets: List<Budget> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val overview: MonthlyBudgetOverview = MonthlyBudgetOverview(),
    val isSaving: Boolean = false
)

private data class BudgetBundle(
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val budgets: List<Budget>
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(
    private val authRepository: AuthRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val calculateBudgetProgress: CalculateBudgetProgressUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BudgetsUiState())
    val uiState: StateFlow<BudgetsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) {
                        flowOf(BudgetBundle(emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            categoryRepository.observeCategories(user.uid),
                            transactionRepository.observeTransactions(user.uid),
                            budgetRepository.observeBudgets(user.uid)
                                .catch { err ->
                                    _messages.tryEmit(
                                        err.message ?: "Anggaran belum dapat dimuat. Periksa aturan akses Firestore."
                                    )
                                    emit(emptyList())
                                }
                        ) { categories, transactions, budgets ->
                            BudgetBundle(categories, transactions, budgets)
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update { state ->
                        recompute(
                            state.copy(
                                isLoading = false,
                                categories = bundle.categories,
                                transactions = bundle.transactions,
                                budgets = bundle.budgets
                            )
                        )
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

    fun saveBudget(
        existing: Budget?,
        categoryId: String?,
        limitMinor: Long,
        isRecurring: Boolean,
        alertThresholdPercent: Int,
        onSaved: () -> Unit = {}
    ) {
        val uid = currentUid ?: return
        if (limitMinor <= 0L) {
            viewModelScope.launch { _messages.emit("Nominal anggaran harus lebih dari Rp 0.") }
            return
        }

        val state = _uiState.value
        // If creating a budget for the same scope in the same month, update that existing record instead of duplicating
        val matchedExisting = existing ?: state.budgets.firstOrNull {
            it.categoryId == categoryId &&
                it.year == state.selectedYear &&
                it.month == state.selectedMonth
        }
        val now = currentEpochMs()
        val budget = Budget(
            id = matchedExisting?.id ?: "bud_${generateId()}",
            categoryId = categoryId,
            limitMinor = limitMinor,
            year = matchedExisting?.year ?: state.selectedYear,
            month = matchedExisting?.month ?: state.selectedMonth,
            isRecurring = isRecurring,
            alertThresholdPercent = alertThresholdPercent.coerceIn(50, 100),
            createdAtEpochMs = matchedExisting?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = budgetRepository.upsertBudget(uid, budget)) {
                is AppResult.Success -> {
                    _messages.emit(if (matchedExisting == null) "Anggaran disimpan." else "Anggaran diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun deleteBudget(budget: Budget) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            when (val res = budgetRepository.deleteBudget(uid, budget.id)) {
                is AppResult.Success -> _messages.emit("Anggaran dihapus.")
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    private fun recompute(state: BudgetsUiState): BudgetsUiState {
        val overview = calculateBudgetProgress(
            year = state.selectedYear,
            month = state.selectedMonth,
            budgets = state.budgets,
            transactions = state.transactions,
            categories = state.categories
        )
        return state.copy(overview = overview)
    }
}
