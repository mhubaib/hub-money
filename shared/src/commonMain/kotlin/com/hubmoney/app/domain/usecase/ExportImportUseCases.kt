package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.data.codec.CsvTransactionCodec
import com.hubmoney.app.data.codec.JsonBackupCodec
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.AccountType
import com.hubmoney.app.domain.model.BackupPayload
import com.hubmoney.app.domain.model.CURRENT_SCHEMA_VERSION
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.ImportPreview
import com.hubmoney.app.domain.model.ImportResult
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import kotlinx.datetime.TimeZone

class ExportBackupJsonUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: JsonBackupCodec
) {
    suspend operator fun invoke(uid: String, nowEpochMs: Long = currentEpochMs()): AppResult<String> {
        val accounts = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val categories = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val subcategories = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val transactions = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val payload = BackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appName = "Hub Money",
            currency = "IDR",
            exportedAtEpochMs = nowEpochMs,
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = transactions
        )
        return AppResult.Success(codec.encode(payload))
    }
}

class ExportTransactionsCsvUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: CsvTransactionCodec
) {
    suspend operator fun invoke(uid: String): AppResult<String> {
        val accounts = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val categories = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val subcategories = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val transactions = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        return AppResult.Success(codec.encode(transactions, accounts, categories, subcategories))
    }
}

class PreviewBackupImportUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: JsonBackupCodec
) {
    suspend operator fun invoke(uid: String, rawJson: String): AppResult<ImportPreview> {
        val payload = when (val parsed = codec.decodeAndValidate(rawJson)) {
            is AppResult.Success -> parsed.data
            is AppResult.Error -> return parsed
        }
        val existingAccIds = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingCatIds = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingSubIds = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingTxIds = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }

        val warnings = mutableListOf<String>()
        if (payload.transactions.isEmpty()) {
            warnings += "File backup tidak memiliki data transaksi."
        }
        val inactiveCats = payload.categories.count { !it.isActive }
        if (inactiveCats > 0) {
            warnings += "$inactiveCats kategori nonaktif akan tetap dipertahankan statusnya."
        }

        return AppResult.Success(
            ImportPreview(
                payload = payload,
                newAccountsCount = payload.accounts.count { it.id !in existingAccIds },
                skippedAccountsCount = payload.accounts.count { it.id in existingAccIds },
                newCategoriesCount = payload.categories.count { it.id !in existingCatIds },
                skippedCategoriesCount = payload.categories.count { it.id in existingCatIds },
                newSubcategoriesCount = payload.subcategories.count { it.id !in existingSubIds },
                skippedSubcategoriesCount = payload.subcategories.count { it.id in existingSubIds },
                newTransactionsCount = payload.transactions.count { it.id !in existingTxIds },
                skippedTransactionsCount = payload.transactions.count { it.id in existingTxIds },
                warnings = warnings
            )
        )
    }
}

class ExecuteBackupImportUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val recalculateBalances: RecalculateAccountBalancesUseCase
) {
    suspend operator fun invoke(
        uid: String,
        preview: ImportPreview,
        mode: ImportMode
    ): AppResult<ImportResult> {
        val (accountsToWrite, catsToWrite, subsToWrite, txsToWrite, skipped) = when (mode) {
            ImportMode.REPLACE -> {
                val replacePayload = preview.replacePayload
                ImportPlan(
                    replacePayload.accounts,
                    replacePayload.categories,
                    replacePayload.subcategories,
                    replacePayload.transactions,
                    0
                )
            }
            ImportMode.MERGE -> {
                val payload = preview.payload
                val existingAccIds = when (val res = accountRepository.getAccounts(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingCatIds = when (val res = categoryRepository.getCategories(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingSubIds = when (val res = categoryRepository.getSubcategories(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingTxIds = when (val res = transactionRepository.getAllTransactions(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val newAccs = payload.accounts.filter { it.id !in existingAccIds }
                val newCats = payload.categories.filter { it.id !in existingCatIds }
                val newSubs = payload.subcategories.filter { it.id !in existingSubIds }
                val newTxs = payload.transactions.filter { it.id !in existingTxIds }
                val skippedCount = (payload.accounts.size - newAccs.size) +
                    (payload.categories.size - newCats.size) +
                    (payload.subcategories.size - newSubs.size) +
                    (payload.transactions.size - newTxs.size)
                ImportPlan(newAccs, newCats, newSubs, newTxs, skippedCount)
            }
        }

        val writeRes = transactionRepository.batchImportData(
            uid = uid,
            mode = mode,
            accounts = accountsToWrite,
            categories = catsToWrite,
            subcategories = subsToWrite,
            transactions = txsToWrite
        )
        if (writeRes is AppResult.Error) return writeRes

        val recalcRes = recalculateBalances(uid)
        if (recalcRes is AppResult.Error) return recalcRes

        return AppResult.Success(
            ImportResult(
                mode = mode,
                importedAccounts = accountsToWrite.size,
                importedCategories = catsToWrite.size,
                importedSubcategories = subsToWrite.size,
                importedTransactions = txsToWrite.size,
                skippedItems = skipped
            )
        )
    }

    private data class ImportPlan(
        val accounts: List<Account>,
        val categories: List<Category>,
        val subcategories: List<Subcategory>,
        val transactions: List<Transaction>,
        val skipped: Int
    )
}

class PreviewCsvImportUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: CsvTransactionCodec
) {
    suspend operator fun invoke(
        uid: String,
        rawCsv: String,
        nowEpochMs: Long = currentEpochMs(),
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): AppResult<ImportPreview> {
        val decoded = when (val res = codec.decode(rawCsv, timeZone)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }

        val existingAccounts = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val existingCategories = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val existingSubcategories = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val existingTransactions = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }

        // --- MERGE payload: mencocokkan nama akun/kategori/subkategori eksisting ---
        val accountsByName = existingAccounts.associateBy { it.name.trim().lowercase() }.toMutableMap()
        val categoriesByKey = existingCategories.associateBy {
            categoryKey(it.type, it.name)
        }.toMutableMap()
        val subcategoriesByKey = existingSubcategories.associateBy {
            subcategoryKey(it.categoryId, it.name)
        }.toMutableMap()

        val mergeAccounts = existingAccounts.toMutableList()
        val mergeCategories = existingCategories.toMutableList()
        val mergeSubcategories = existingSubcategories.toMutableList()
        val referencedExistingAccIds = mutableSetOf<String>()
        val referencedExistingCatIds = mutableSetOf<String>()
        val referencedExistingSubIds = mutableSetOf<String>()

        val existingTxIdByFingerprint = existingTransactions.associateBy({ txFingerprint(it) }, { it.id })
        val seenNewFingerprints = mutableSetOf<String>()

        var newAccountsCount = 0
        var newCategoriesCount = 0
        var newSubcategoriesCount = 0
        var newTransactionsCount = 0
        var skippedTransactionsCount = 0

        val mergeTransactions = mutableListOf<Transaction>()

        // --- REPLACE payload: 100% murni dari baris CSV dengan ID baru & saldo awal 0 ---
        val replaceAccountsByName = mutableMapOf<String, Account>()
        val replaceCategoriesByKey = mutableMapOf<String, Category>()
        val replaceSubcategoriesByKey = mutableMapOf<String, Subcategory>()
        val replaceAccounts = mutableListOf<Account>()
        val replaceCategories = mutableListOf<Category>()
        val replaceSubcategories = mutableListOf<Subcategory>()
        val replaceTransactions = mutableListOf<Transaction>()

        fun getOrCreateMergeAccount(rawName: String): Account {
            val key = rawName.trim().lowercase()
            accountsByName[key]?.let { existing ->
                if (existingAccounts.any { it.id == existing.id }) {
                    referencedExistingAccIds += existing.id
                }
                return existing
            }
            val created = Account(
                id = generateId(),
                name = rawName.trim(),
                type = AccountType.OTHER,
                initialBalanceMinor = 0L,
                currentBalanceMinor = 0L,
                iconKey = "wallet",
                colorHex = "#546E7A",
                isActive = true,
                sortOrder = mergeAccounts.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            accountsByName[key] = created
            mergeAccounts += created
            newAccountsCount++
            return created
        }

        fun getOrCreateMergeCategory(type: CategoryType, rawName: String): Category {
            val key = categoryKey(type, rawName)
            categoriesByKey[key]?.let { existing ->
                if (existingCategories.any { it.id == existing.id }) {
                    referencedExistingCatIds += existing.id
                }
                return existing
            }
            val created = Category(
                id = generateId(),
                name = rawName.trim(),
                type = type,
                iconKey = "category",
                colorHex = if (type == CategoryType.INCOME) "#059669" else "#546E7A",
                isActive = true,
                sortOrder = mergeCategories.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            categoriesByKey[key] = created
            mergeCategories += created
            newCategoriesCount++
            return created
        }

        fun getOrCreateMergeSubcategory(categoryId: String, rawName: String): Subcategory {
            val key = subcategoryKey(categoryId, rawName)
            subcategoriesByKey[key]?.let { existing ->
                if (existingSubcategories.any { it.id == existing.id }) {
                    referencedExistingSubIds += existing.id
                }
                return existing
            }
            val created = Subcategory(
                id = generateId(),
                categoryId = categoryId,
                name = rawName.trim(),
                isActive = true,
                sortOrder = mergeSubcategories.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            subcategoriesByKey[key] = created
            mergeSubcategories += created
            newSubcategoriesCount++
            return created
        }

        fun getOrCreateReplaceAccount(rawName: String): Account {
            val key = rawName.trim().lowercase()
            replaceAccountsByName[key]?.let { return it }
            val created = Account(
                id = generateId(),
                name = rawName.trim(),
                type = AccountType.OTHER,
                initialBalanceMinor = 0L,
                currentBalanceMinor = 0L,
                iconKey = "wallet",
                colorHex = "#546E7A",
                isActive = true,
                sortOrder = replaceAccounts.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            replaceAccountsByName[key] = created
            replaceAccounts += created
            return created
        }

        fun getOrCreateReplaceCategory(type: CategoryType, rawName: String): Category {
            val key = categoryKey(type, rawName)
            replaceCategoriesByKey[key]?.let { return it }
            val created = Category(
                id = generateId(),
                name = rawName.trim(),
                type = type,
                iconKey = "category",
                colorHex = if (type == CategoryType.INCOME) "#059669" else "#546E7A",
                isActive = true,
                sortOrder = replaceCategories.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            replaceCategoriesByKey[key] = created
            replaceCategories += created
            return created
        }

        fun getOrCreateReplaceSubcategory(categoryId: String, rawName: String): Subcategory {
            val key = subcategoryKey(categoryId, rawName)
            replaceSubcategoriesByKey[key]?.let { return it }
            val created = Subcategory(
                id = generateId(),
                categoryId = categoryId,
                name = rawName.trim(),
                isActive = true,
                sortOrder = replaceSubcategories.size,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            replaceSubcategoriesByKey[key] = created
            replaceSubcategories += created
            return created
        }

        decoded.rows.forEach { row ->
            val fromAcc = getOrCreateMergeAccount(row.accountName)
            val toAcc = row.toAccountName?.let { getOrCreateMergeAccount(it) }
            val cat = if (row.type != TransactionType.TRANSFER && !row.categoryName.isNullOrBlank()) {
                val catType = if (row.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                getOrCreateMergeCategory(catType, row.categoryName)
            } else null
            val sub = if (cat != null && !row.subcategoryName.isNullOrBlank()) {
                getOrCreateMergeSubcategory(cat.id, row.subcategoryName)
            } else null

            val draftTx = Transaction(
                id = "",
                type = row.type,
                amountMinor = row.amountMinor,
                feeMinor = row.feeMinor,
                accountId = fromAcc.id,
                toAccountId = toAcc?.id,
                categoryId = cat?.id,
                subcategoryId = sub?.id,
                note = row.note,
                occurredAtEpochMs = row.occurredAtEpochMs,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            val fingerprint = txFingerprint(draftTx)
            val matchingExistingId = existingTxIdByFingerprint[fingerprint]
            if (matchingExistingId != null) {
                skippedTransactionsCount++
                mergeTransactions += draftTx.copy(id = matchingExistingId)
            } else if (seenNewFingerprints.add(fingerprint)) {
                newTransactionsCount++
                mergeTransactions += draftTx.copy(id = generateId())
            } else {
                skippedTransactionsCount++
            }

            // Replace transaction selalu memakai ID & entitas murni dari CSV
            val rFromAcc = getOrCreateReplaceAccount(row.accountName)
            val rToAcc = row.toAccountName?.let { getOrCreateReplaceAccount(it) }
            val rCat = if (row.type != TransactionType.TRANSFER && !row.categoryName.isNullOrBlank()) {
                val catType = if (row.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                getOrCreateReplaceCategory(catType, row.categoryName)
            } else null
            val rSub = if (rCat != null && !row.subcategoryName.isNullOrBlank()) {
                getOrCreateReplaceSubcategory(rCat.id, row.subcategoryName)
            } else null
            replaceTransactions += Transaction(
                id = generateId(),
                type = row.type,
                amountMinor = row.amountMinor,
                feeMinor = row.feeMinor,
                accountId = rFromAcc.id,
                toAccountId = rToAcc?.id,
                categoryId = rCat?.id,
                subcategoryId = rSub?.id,
                note = row.note,
                occurredAtEpochMs = row.occurredAtEpochMs,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
        }

        val warnings = decoded.warnings.toMutableList()
        if (decoded.rows.isEmpty()) {
            warnings += "Tidak ada baris transaksi valid yang ditemukan di file CSV."
        }
        if (newAccountsCount > 0 || newCategoriesCount > 0 || newSubcategoriesCount > 0) {
            warnings += "Item baru (akun/kategori/subkategori) yang belum ada akan dibuat otomatis."
        }

        val mergePayload = BackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appName = "Hub Money",
            currency = "IDR",
            exportedAtEpochMs = nowEpochMs,
            accounts = mergeAccounts,
            categories = mergeCategories,
            subcategories = mergeSubcategories,
            transactions = mergeTransactions
        )

        val replacePayload = BackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appName = "Hub Money",
            currency = "IDR",
            exportedAtEpochMs = nowEpochMs,
            accounts = replaceAccounts,
            categories = replaceCategories,
            subcategories = replaceSubcategories,
            transactions = replaceTransactions
        )

        return AppResult.Success(
            ImportPreview(
                payload = mergePayload,
                replacePayload = replacePayload,
                newAccountsCount = newAccountsCount,
                skippedAccountsCount = referencedExistingAccIds.size,
                newCategoriesCount = newCategoriesCount,
                skippedCategoriesCount = referencedExistingCatIds.size,
                newSubcategoriesCount = newSubcategoriesCount,
                skippedSubcategoriesCount = referencedExistingSubIds.size,
                newTransactionsCount = newTransactionsCount,
                skippedTransactionsCount = skippedTransactionsCount,
                warnings = warnings
            )
        )
    }

    private fun categoryKey(type: CategoryType, name: String): String =
        "${type.name}|${name.trim().lowercase()}"

    private fun subcategoryKey(categoryId: String, name: String): String =
        "$categoryId|${name.trim().lowercase()}"

    private fun txFingerprint(tx: Transaction): String = listOf(
        tx.occurredAtEpochMs.toString(),
        tx.type.name,
        tx.amountMinor.toString(),
        tx.feeMinor.toString(),
        tx.accountId,
        tx.toAccountId.orEmpty(),
        tx.categoryId.orEmpty(),
        tx.subcategoryId.orEmpty(),
        tx.note.trim()
    ).joinToString("|")
}
