package com.hubmoney.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class UserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String? = null,
    val currency: String = "IDR",
    val seededAtEpochMs: Long? = null,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
enum class AccountType(val label: String) {
    CASH("Tunai"),
    BANK("Bank"),
    EWALLET("E-Wallet"),
    INVESTMENT("Investasi"),
    OTHER("Lainnya")
}

@Serializable
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val initialBalanceMinor: Long = 0L,
    val currentBalanceMinor: Long = 0L,
    val iconKey: String = "wallet",
    val colorHex: String = "#1565C0",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
enum class CategoryType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran")
}

@Serializable
data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String = "category",
    val colorHex: String = "#2E7D32",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class Subcategory(
    val id: String,
    val categoryId: String,
    val name: String,
    val iconKey: String? = null,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
enum class TransactionType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer")
}

@Serializable
data class Transaction(
    val id: String,
    val type: TransactionType,
    val amountMinor: Long,
    val feeMinor: Long = 0L,
    val accountId: String,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val note: String = "",
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

data class CategoryWithSubcategories(
    val category: Category,
    val subcategories: List<Subcategory>
)

data class CategorySpending(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val iconKey: String,
    val totalMinor: Long,
    val percentage: Float
)

data class MonthlySummary(
    val year: Int,
    val month: Int,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val totalTransferFeeMinor: Long,
    val netCashflowMinor: Long,
    val topExpenseCategories: List<CategorySpending>
)

data class TransactionFilter(
    val type: TransactionType? = null,
    val accountId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null
)

data class NotificationPreferences(
    val dailyReminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0
)

@Serializable
data class TransactionBookmark(
    val id: String,
    val title: String,
    val type: TransactionType,
    val amountMinor: Long,
    val feeMinor: Long = 0L,
    val accountId: String,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val note: String = "",
    val useCount: Int = 0,
    val lastUsedAtEpochMs: Long = 0L,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class Budget(
    val id: String,
    /** null = Total Anggaran Bulanan; non-null = kategori EXPENSE tertentu */
    val categoryId: String? = null,
    val limitMinor: Long,
    val year: Int,
    val month: Int,
    val isRecurring: Boolean = true,
    val alertThresholdPercent: Int = 80,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

enum class BudgetStatus(val label: String) {
    SAFE("Aman"),
    WARNING("Hampir habis"),
    EXCEEDED("Melebihi")
}

data class BudgetProgress(
    val budget: Budget,
    val category: Category? = null,
    val spentMinor: Long,
    val remainingMinor: Long,
    val ratio: Float,
    val status: BudgetStatus
)

const val CURRENT_SCHEMA_VERSION = 1
