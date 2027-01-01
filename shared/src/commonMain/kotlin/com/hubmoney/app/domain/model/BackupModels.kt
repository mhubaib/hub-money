package com.hubmoney.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appName: String = "Hub Money",
    val currency: String = "IDR",
    val exportedAtEpochMs: Long,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val transactions: List<Transaction> = emptyList()
)

enum class ImportMode(val label: String, val description: String) {
    MERGE(
        label = "Gabung (Merge)",
        description = "Tambahkan data baru dan lewati ID yang sudah ada."
    ),
    REPLACE(
        label = "Timpa Semua (Replace)",
        description = "Hapus semua data saat ini lalu ganti dengan isi file import."
    )
}

data class ImportPreview(
    val payload: BackupPayload,
    val replacePayload: BackupPayload = payload,
    val newAccountsCount: Int,
    val skippedAccountsCount: Int,
    val newCategoriesCount: Int,
    val skippedCategoriesCount: Int,
    val newSubcategoriesCount: Int,
    val skippedSubcategoriesCount: Int,
    val newTransactionsCount: Int,
    val skippedTransactionsCount: Int,
    val warnings: List<String> = emptyList()
)

data class ImportResult(
    val mode: ImportMode,
    val importedAccounts: Int,
    val importedCategories: Int,
    val importedSubcategories: Int,
    val importedTransactions: Int,
    val skippedItems: Int
)

data class DeleteAllDataResult(
    val deletedAccounts: Int,
    val deletedCategories: Int,
    val deletedSubcategories: Int,
    val deletedTransactions: Int,
    val deletedBudgets: Int = 0,
    val deletedBookmarks: Int = 0
)
