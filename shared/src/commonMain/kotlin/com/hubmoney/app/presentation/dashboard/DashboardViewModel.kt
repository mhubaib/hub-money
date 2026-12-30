package com.hubmoney.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.MonthlySummary
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.UserProfile
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateMonthlySummaryUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isLoading: Boolean = true,
    val user: UserProfile? = null,
    val totalActiveBalanceMinor: Long = 0L,
    val activeAccounts: List<Account> = emptyList(),
    val allAccounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList(),
    val monthlySummary: MonthlySummary = MonthlySummary(
        year = DateTimeFormatter.currentYearMonth().first,
        month = DateTimeFormatter.currentYearMonth().second,
        totalIncomeMinor = 0L,
        totalExpenseMinor = 0L,
        totalTransferFeeMinor = 0L,
        netCashflowMinor = 0L,
        topExpenseCategories = emptyList()
    )
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val calculateMonthlySummary: CalculateMonthlySummaryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    if (user == null) {
                        flowOf(DashboardUiState(isLoading = false, user = null))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid),
                            categoryRepository.observeCategories(user.uid),
                            categoryRepository.observeSubcategories(user.uid),
                            transactionRepository.observeTransactions(user.uid)
                        ) { accounts, categories, subcategories, transactions ->
                            val activeAccounts = accounts
                                .filter { it.isActive }
                                .sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.name.lowercase() })
                            val (year, month) = DateTimeFormatter.currentYearMonth()
                            val summary = calculateMonthlySummary(
                                year = year,
                                month = month,
                                transactions = transactions,
                                categories = categories
                            )
                            DashboardUiState(
                                isLoading = false,
                                user = user,
                                totalActiveBalanceMinor = activeAccounts.sumOf { it.currentBalanceMinor },
                                activeAccounts = activeAccounts,
                                allAccounts = accounts,
                                categories = categories,
                                subcategories = subcategories,
                                recentTransactions = transactions
                                    .sortedByDescending { it.occurredAtEpochMs }
                                    .take(5),
                                monthlySummary = summary
                            )
                        }
                    }
                }
                .collect { state -> _uiState.value = state }
        }
    }
}
