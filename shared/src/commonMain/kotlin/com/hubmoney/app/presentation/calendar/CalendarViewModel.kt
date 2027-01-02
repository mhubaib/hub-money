package com.hubmoney.app.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateMonthCalendarUseCase
import com.hubmoney.app.domain.usecase.MonthCalendarSummary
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
import kotlinx.datetime.LocalDate

data class CalendarUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = DateTimeFormatter.toLocalDateTime(currentEpochMs()).date,
    val selectedYear: Int = DateTimeFormatter.currentYearMonth().first,
    val selectedMonth: Int = DateTimeFormatter.currentYearMonth().second,
    val selectedDate: LocalDate = DateTimeFormatter.toLocalDateTime(currentEpochMs()).date,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val summary: MonthCalendarSummary = MonthCalendarSummary()
)

private data class CalendarBundle(
    val accounts: List<Account>,
    val categories: List<Category>,
    val subcategories: List<Subcategory>,
    val transactions: List<Transaction>
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val calculateMonthCalendar: CalculateMonthCalendarUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    if (user == null) {
                        flowOf(CalendarBundle(emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid).catch { emit(emptyList()) },
                            categoryRepository.observeCategories(user.uid).catch { emit(emptyList()) },
                            categoryRepository.observeSubcategories(user.uid).catch { emit(emptyList()) },
                            transactionRepository.observeTransactions(user.uid).catch { emit(emptyList()) }
                        ) { accounts, categories, subcategories, transactions ->
                            CalendarBundle(accounts, categories, subcategories, transactions)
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

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun jumpToToday() {
        val today = DateTimeFormatter.toLocalDateTime(currentEpochMs()).date
        _uiState.update { state ->
            recompute(
                state.copy(
                    today = today,
                    selectedYear = today.year,
                    selectedMonth = today.month.ordinal + 1,
                    selectedDate = today
                )
            )
        }
    }

    private fun recompute(state: CalendarUiState): CalendarUiState {
        val summary = calculateMonthCalendar(
            year = state.selectedYear,
            month = state.selectedMonth,
            transactions = state.transactions
        )
        return state.copy(summary = summary)
    }
}
