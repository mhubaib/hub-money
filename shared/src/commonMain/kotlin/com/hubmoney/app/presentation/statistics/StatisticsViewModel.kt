package com.hubmoney.app.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateCategoryDetailStatisticsUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlyStatisticsUseCase
import com.hubmoney.app.domain.usecase.CategoryDetailResult
import com.hubmoney.app.domain.usecase.MonthlyStatisticsResult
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

data class StatisticsUiState(
    val isLoading: Boolean = true,
    val selectedYear: Int = DateTimeFormatter.currentYearMonth().first,
    val selectedMonth: Int = DateTimeFormatter.currentYearMonth().second,
    val selectedType: CategoryType = CategoryType.EXPENSE,
    val selectedAccountId: String? = null,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val monthlyResult: MonthlyStatisticsResult = MonthlyStatisticsResult()
)

private data class StatisticsBundle(
    val accounts: List<Account>,
    val categories: List<Category>,
    val subcategories: List<Subcategory>,
    val transactions: List<Transaction>
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val calculateMonthlyStatistics: CalculateMonthlyStatisticsUseCase,
    private val calculateCategoryDetail: CalculateCategoryDetailStatisticsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    if (user == null) {
                        flowOf(StatisticsBundle(emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid).catch { emit(emptyList()) },
                            categoryRepository.observeCategories(user.uid).catch { emit(emptyList()) },
                            categoryRepository.observeSubcategories(user.uid).catch { emit(emptyList()) },
                            transactionRepository.observeTransactions(user.uid).catch { emit(emptyList()) }
                        ) { accounts, categories, subcategories, transactions ->
                            StatisticsBundle(accounts, categories, subcategories, transactions)
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update { state ->
                        recompute(
                            state.copy(
                                isLoading = false,
                                accounts = bundle.accounts,
                                categories = bundle.categories,
                                subcategories = bundle.subcategories,
                                transactions = bundle.transactions
                            )
                        )
                    }
                }
        }
    }

    fun selectType(type: CategoryType) {
        _uiState.update { recompute(it.copy(selectedType = type)) }
    }

    fun selectAccount(accountId: String?) {
        _uiState.update { recompute(it.copy(selectedAccountId = accountId)) }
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

    fun computeCategoryDetail(
        categoryId: String,
        type: CategoryType,
        year: Int,
        month: Int,
        accountId: String?
    ): CategoryDetailResult {
        val state = _uiState.value
        return calculateCategoryDetail(
            categoryId = categoryId,
            type = type,
            year = year,
            month = month,
            transactions = state.transactions,
            categories = state.categories,
            subcategories = state.subcategories,
            accountId = accountId
        )
    }

    private fun recompute(state: StatisticsUiState): StatisticsUiState {
        val result = calculateMonthlyStatistics(
            year = state.selectedYear,
            month = state.selectedMonth,
            type = state.selectedType,
            transactions = state.transactions,
            categories = state.categories,
            accountId = state.selectedAccountId
        )
        return state.copy(monthlyResult = result)
    }
}
