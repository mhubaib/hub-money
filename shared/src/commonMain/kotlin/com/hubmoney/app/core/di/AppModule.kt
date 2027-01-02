package com.hubmoney.app.core.di

import com.hubmoney.app.data.codec.CsvTransactionCodec
import com.hubmoney.app.data.codec.JsonBackupCodec
import com.hubmoney.app.data.repository.FirebaseAuthRepository
import com.hubmoney.app.data.repository.FirestoreAccountRepository
import com.hubmoney.app.data.repository.FirestoreBookmarkRepository
import com.hubmoney.app.data.repository.FirestoreBudgetRepository
import com.hubmoney.app.data.repository.FirestoreCategoryRepository
import com.hubmoney.app.data.repository.FirestoreTransactionRepository
import com.hubmoney.app.data.repository.KmpNotifierNotificationRepository
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.BookmarkRepository
import com.hubmoney.app.domain.repository.BudgetRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.NotificationRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CalculateAssetHistoryUseCase
import com.hubmoney.app.domain.usecase.CalculateBudgetProgressUseCase
import com.hubmoney.app.domain.usecase.CalculateCategoryDetailStatisticsUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthCalendarUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlyStatisticsUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlySummaryUseCase
import com.hubmoney.app.domain.usecase.ClearAllDataUseCase
import com.hubmoney.app.domain.usecase.ClearAllTransactionsUseCase
import com.hubmoney.app.domain.usecase.DeleteAccountUseCase
import com.hubmoney.app.domain.usecase.DeleteTransactionUseCase
import com.hubmoney.app.domain.usecase.ExecuteBackupImportUseCase
import com.hubmoney.app.domain.usecase.ExportBackupJsonUseCase
import com.hubmoney.app.domain.usecase.ExportTransactionsCsvUseCase
import com.hubmoney.app.domain.usecase.PreviewBackupImportUseCase
import com.hubmoney.app.domain.usecase.PreviewCsvImportUseCase
import com.hubmoney.app.domain.usecase.RecalculateAccountBalancesUseCase
import com.hubmoney.app.domain.usecase.SaveTransactionUseCase
import com.hubmoney.app.presentation.accounts.AccountsViewModel
import com.hubmoney.app.presentation.assets.AssetGrowthViewModel
import com.hubmoney.app.presentation.auth.AuthViewModel
import com.hubmoney.app.presentation.bookmarks.BookmarksViewModel
import com.hubmoney.app.presentation.budgets.BudgetsViewModel
import com.hubmoney.app.presentation.calendar.CalendarViewModel
import com.hubmoney.app.presentation.categories.CategoriesViewModel
import com.hubmoney.app.presentation.dashboard.DashboardViewModel
import com.hubmoney.app.presentation.settings.SettingsViewModel
import com.hubmoney.app.presentation.statistics.StatisticsViewModel
import com.hubmoney.app.presentation.transactions.TransactionsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    // Codecs
    single { JsonBackupCodec() }
    single { CsvTransactionCodec() }

    // Repositories
    single<AuthRepository> { FirebaseAuthRepository() }
    single<AccountRepository> { FirestoreAccountRepository() }
    single<CategoryRepository> { FirestoreCategoryRepository() }
    single<TransactionRepository> { FirestoreTransactionRepository() }
    single<BookmarkRepository> { FirestoreBookmarkRepository() }
    single<BudgetRepository> { FirestoreBudgetRepository() }
    single<NotificationRepository> { KmpNotifierNotificationRepository() }

    // UseCases
    factory { SaveTransactionUseCase(get()) }
    factory { DeleteTransactionUseCase(get()) }
    factory { RecalculateAccountBalancesUseCase(get(), get()) }
    factory { CalculateMonthlySummaryUseCase() }
    factory { CalculateBudgetProgressUseCase() }
    factory { CalculateMonthlyStatisticsUseCase() }
    factory { CalculateCategoryDetailStatisticsUseCase() }
    factory { CalculateAssetHistoryUseCase() }
    factory { CalculateMonthCalendarUseCase() }
    factory { ExportBackupJsonUseCase(get(), get(), get(), get()) }
    factory { ExportTransactionsCsvUseCase(get(), get(), get(), get()) }
    factory { PreviewBackupImportUseCase(get(), get(), get(), get()) }
    factory { PreviewCsvImportUseCase(get(), get(), get(), get()) }
    factory { ExecuteBackupImportUseCase(get(), get(), get(), get()) }
    factory { ClearAllTransactionsUseCase(get(), get()) }
    factory { ClearAllDataUseCase(get()) }
    factory { DeleteAccountUseCase(get(), get(), get()) }

    // ViewModels
    viewModelOf(::AuthViewModel)
    viewModelOf(::DashboardViewModel)
    viewModelOf(::TransactionsViewModel)
    viewModelOf(::AccountsViewModel)
    viewModelOf(::CategoriesViewModel)
    viewModelOf(::BookmarksViewModel)
    viewModelOf(::BudgetsViewModel)
    viewModelOf(::StatisticsViewModel)
    viewModelOf(::AssetGrowthViewModel)
    viewModelOf(::CalendarViewModel)
    viewModelOf(::SettingsViewModel)
}
