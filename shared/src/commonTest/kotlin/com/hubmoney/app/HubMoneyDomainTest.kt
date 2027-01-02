package com.hubmoney.app

import com.hubmoney.app.core.security.BiometricLockGuard
import com.hubmoney.app.core.security.shouldMarkPendingRelockOnStop
import com.hubmoney.app.core.security.shouldRelockAfterSuppressedStop
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.data.codec.CsvTransactionCodec
import com.hubmoney.app.data.codec.JsonBackupCodec
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.AccountType
import com.hubmoney.app.domain.model.BackupPayload
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.BudgetStatus
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.DeleteAllDataResult
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.presentation.bookmarks.sortBookmarks
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.AssetRange
import com.hubmoney.app.domain.usecase.BalanceCalculator
import com.hubmoney.app.domain.usecase.CalculateAssetHistoryUseCase
import com.hubmoney.app.domain.usecase.CalculateBudgetProgressUseCase
import com.hubmoney.app.domain.usecase.CalculateCategoryDetailStatisticsUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthCalendarUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlyStatisticsUseCase
import com.hubmoney.app.domain.usecase.CalculateMonthlySummaryUseCase
import com.hubmoney.app.domain.usecase.TRANSFER_FEE_CATEGORY_ID
import com.hubmoney.app.domain.usecase.buildCalendarCells
import com.hubmoney.app.domain.usecase.evaluateBudgetAlerts
import com.hubmoney.app.domain.usecase.CategoryFilterHelper
import com.hubmoney.app.domain.usecase.ClearAllDataUseCase
import com.hubmoney.app.domain.usecase.ClearAllTransactionsUseCase
import com.hubmoney.app.domain.usecase.ExecuteBackupImportUseCase
import com.hubmoney.app.domain.usecase.PreviewBackupImportUseCase
import com.hubmoney.app.domain.usecase.PreviewCsvImportUseCase
import com.hubmoney.app.domain.usecase.RecalculateAccountBalancesUseCase
import com.hubmoney.app.domain.model.TransactionFilter
import com.hubmoney.app.domain.usecase.SaveTransactionUseCase
import com.hubmoney.app.presentation.transactions.filterMonthTransactions
import com.hubmoney.app.presentation.transactions.searchTransactions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HubMoneyDomainTest {

    private val cash = Account("acc_cash", "Tunai", AccountType.CASH, initialBalanceMinor = 500_000L, currentBalanceMinor = 500_000L)
    private val bank = Account("acc_bank", "BCA", AccountType.BANK, initialBalanceMinor = 1_000_000L, currentBalanceMinor = 1_000_000L)
    private val salaryCat = Category("cat_salary", "Gaji", CategoryType.INCOME)
    private val foodCat = Category("cat_food", "Makanan", CategoryType.EXPENSE)
    private val coffeeSub = Subcategory("sub_coffee", "cat_food", "Kopi")
    private val inactiveFoodCat = Category("cat_old", "Lama", CategoryType.EXPENSE, isActive = false)
    private val activeChildOfInactiveParent = Subcategory("sub_old_active", "cat_old", "Sub Aktif")

    @Test
    fun idrFormatter_formatsAndParsesIntegersAccurately() {
        assertEquals("Rp 0", IdrFormatter.format(0L))
        assertEquals("Rp 150.000", IdrFormatter.format(150_000L))
        assertEquals("-Rp 50.000", IdrFormatter.format(-50_000L))
        assertEquals("+Rp 2.500.000", IdrFormatter.format(2_500_000L, showSign = true))
        assertEquals("150.000", IdrFormatter.formatInput("150000"))
        assertEquals(150_000L, IdrFormatter.parse("Rp 150.000"))
        assertEquals(null, IdrFormatter.parse(""))
    }

    @Test
    fun balanceCalculator_handlesIncomeExpenseTransferAndFee() {
        val txs = listOf(
            Transaction("t1", TransactionType.INCOME, 3_000_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = 1L),
            Transaction("t2", TransactionType.EXPENSE, 75_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = 2L),
            Transaction("t3", TransactionType.TRANSFER, 200_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = 3L)
        )
        val recalculated = BalanceCalculator.recalculateAll(listOf(cash, bank), txs)
        assertEquals(500_000L - 75_000L + 200_000L, recalculated[cash.id])
        assertEquals(1_000_000L + 3_000_000L - 202_500L, recalculated[bank.id])
    }

    @Test
    fun balanceCalculator_combinedDeltas_forEditAndDelete() {
        val oldTx = Transaction("t1", TransactionType.TRANSFER, 100_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = 1L)
        val newTx = oldTx.copy(amountMinor = 150_000L, feeMinor = 0L)
        val editDelta = BalanceCalculator.combinedDeltas(oldTx, newTx)
        assertEquals(-47_500L, editDelta[bank.id]) // -150k + 102.5k
        assertEquals(50_000L, editDelta[cash.id])

        val deleteDelta = BalanceCalculator.combinedDeltas(oldTx, null)
        assertEquals(102_500L, deleteDelta[bank.id])
        assertEquals(-100_000L, deleteDelta[cash.id])
    }

    @Test
    fun categoryFilterHelper_hidesChildrenWhenParentInactiveWithoutMutatingChildFlag() {
        val cats = listOf(foodCat, inactiveFoodCat)
        val subs = listOf(coffeeSub, activeChildOfInactiveParent)

        // New transaction picker hides inactive parent and its children
        val newCats = CategoryFilterHelper.pickerCategories(cats, CategoryType.EXPENSE)
        assertEquals(listOf("cat_food"), newCats.map { it.id })
        val hiddenSubs = CategoryFilterHelper.pickerSubcategories(cats, subs, inactiveFoodCat.id)
        assertTrue(hiddenSubs.isEmpty())
        assertTrue(activeChildOfInactiveParent.isActive)

        // Editing an old transaction keeps its selected inactive category & subcategory visible
        val editCats = CategoryFilterHelper.pickerCategories(cats, CategoryType.EXPENSE, inactiveFoodCat.id)
        assertTrue(editCats.any { it.id == inactiveFoodCat.id })
        val editSubs = CategoryFilterHelper.pickerSubcategories(cats, subs, inactiveFoodCat.id, activeChildOfInactiveParent.id)
        assertEquals(listOf(activeChildOfInactiveParent.id), editSubs.map { it.id })
    }

    @Test
    fun monthlySummary_excludesTransferFromIncomeAndExpense_tracksFeeSeparately() {
        val tz = TimeZone.UTC
        val dec10 = LocalDateTime(2026, 12, 10, 10, 0).toInstant(tz).toEpochMilliseconds()
        val nov10 = LocalDateTime(2026, 11, 10, 10, 0).toInstant(tz).toEpochMilliseconds()

        val txs = listOf(
            Transaction("t1", TransactionType.INCOME, 5_000_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = dec10),
            Transaction("t2", TransactionType.EXPENSE, 120_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = dec10),
            Transaction("t3", TransactionType.TRANSFER, 500_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = dec10),
            Transaction("t4", TransactionType.EXPENSE, 999_000L, accountId = bank.id, categoryId = foodCat.id, occurredAtEpochMs = nov10)
        )
        val summary = CalculateMonthlySummaryUseCase()(2026, 12, txs, listOf(salaryCat, foodCat), tz)
        assertEquals(5_000_000L, summary.totalIncomeMinor)
        assertEquals(120_000L, summary.totalExpenseMinor)
        assertEquals(2_500L, summary.totalTransferFeeMinor)
        assertEquals(5_000_000L - 120_000L - 2_500L, summary.netCashflowMinor)
        assertEquals(1, summary.topExpenseCategories.size)
        assertEquals("Makanan", summary.topExpenseCategories.first().categoryName)
    }

    @Test
    fun jsonBackupCodec_roundTripAndValidation() {
        val codec = JsonBackupCodec()
        val payload = BackupPayload(
            exportedAtEpochMs = 1700000000000L,
            accounts = listOf(cash, bank),
            categories = listOf(salaryCat, foodCat, inactiveFoodCat),
            subcategories = listOf(coffeeSub),
            transactions = listOf(
                Transaction("tx1", TransactionType.TRANSFER, 100_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, note = "Top up \"tunai\", harian", occurredAtEpochMs = 100L)
            )
        )
        val encoded = codec.encode(payload)
        val decoded = codec.decodeAndValidate(encoded)
        assertIs<AppResult.Success<BackupPayload>>(decoded)
        assertEquals(payload, decoded.data)

        val badSchema = encoded.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertIs<AppResult.Error>(codec.decodeAndValidate(badSchema))

        val badTransfer = payload.copy(
            transactions = listOf(
                Transaction("tx_bad", TransactionType.TRANSFER, 10_000L, accountId = cash.id, toAccountId = cash.id, occurredAtEpochMs = 100L)
            )
        )
        assertIs<AppResult.Error>(codec.decodeAndValidate(codec.encode(badTransfer)))
    }

    @Test
    fun csvCodec_escapesCommasQuotesAndNewlines() {
        val codec = CsvTransactionCodec()
        val tz = TimeZone.UTC
        val ts = LocalDateTime(2026, 12, 30, 14, 30).toInstant(tz).toEpochMilliseconds()
        val tx = Transaction(
            id = "t1",
            type = TransactionType.EXPENSE,
            amountMinor = 45_000L,
            accountId = cash.id,
            categoryId = foodCat.id,
            subcategoryId = coffeeSub.id,
            note = "Kopi \"susu\", gula aren\npagi",
            occurredAtEpochMs = ts
        )
        val csv = codec.encode(listOf(tx), listOf(cash), listOf(foodCat), listOf(coffeeSub), tz)
        assertTrue(csv.startsWith("Date,Time,Type,AmountIDR,FeeIDR,Account,ToAccount,Category,Subcategory,Note"))
        assertTrue(csv.contains("\"Kopi \"\"susu\"\", gula aren\npagi\""))
    }

    @Test
    fun saveTransactionUseCase_validatesTransferAndFee() = runTest {
        val fakeRepo = FakeTransactionRepository()
        val useCase = SaveTransactionUseCase(fakeRepo)

        val sameAccountRes = useCase(
            uid = "u1",
            previous = null,
            type = TransactionType.TRANSFER,
            amountMinor = 100_000L,
            feeMinor = 2_500L,
            accountId = bank.id,
            toAccountId = bank.id,
            categoryId = null,
            subcategoryId = null,
            note = "",
            occurredAtEpochMs = 100L,
            categories = listOf(foodCat, salaryCat),
            subcategories = listOf(coffeeSub)
        )
        assertIs<AppResult.Error>(sameAccountRes)

        val validTransferRes = useCase(
            uid = "u1",
            previous = null,
            type = TransactionType.TRANSFER,
            amountMinor = 100_000L,
            feeMinor = 2_500L,
            accountId = bank.id,
            toAccountId = cash.id,
            categoryId = null,
            subcategoryId = null,
            note = "Tarik tunai",
            occurredAtEpochMs = 100L,
            categories = listOf(foodCat, salaryCat),
            subcategories = listOf(coffeeSub)
        )
        assertIs<AppResult.Success<Transaction>>(validTransferRes)
        assertEquals(-102_500L, fakeRepo.lastDeltas[bank.id])
        assertEquals(100_000L, fakeRepo.lastDeltas[cash.id])
    }

    @Test
    fun importBackup_mergeSkipsDuplicatesAndRecalculatesBalances() = runTest {
        val accRepo = FakeAccountRepository(mutableListOf(cash.copy(initialBalanceMinor = 0L, currentBalanceMinor = 0L)))
        val catRepo = FakeCategoryRepository(mutableListOf(foodCat), mutableListOf(coffeeSub))
        val txRepo = FakeTransactionRepository(accRepo)
        val codec = JsonBackupCodec()
        val recalc = RecalculateAccountBalancesUseCase(accRepo, txRepo)
        val previewUc = PreviewBackupImportUseCase(accRepo, catRepo, txRepo, codec)
        val executeUc = ExecuteBackupImportUseCase(accRepo, catRepo, txRepo, recalc)

        val backup = BackupPayload(
            exportedAtEpochMs = 1000L,
            accounts = listOf(cash.copy(initialBalanceMinor = 100_000L), bank.copy(initialBalanceMinor = 500_000L)),
            categories = listOf(foodCat, salaryCat),
            subcategories = listOf(coffeeSub),
            transactions = listOf(
                Transaction("tx_a", TransactionType.EXPENSE, 50_000L, accountId = bank.id, categoryId = foodCat.id, occurredAtEpochMs = 100L)
            )
        )
        val previewRes = previewUc("u1", codec.encode(backup))
        assertIs<AppResult.Success<*>>(previewRes)
        val preview = (previewRes as AppResult.Success).data
        assertEquals(1, preview.newAccountsCount)
        assertEquals(1, preview.skippedAccountsCount)

        val execRes = executeUc("u1", preview, ImportMode.MERGE)
        assertIs<AppResult.Success<*>>(execRes)
        val result = (execRes as AppResult.Success).data
        assertEquals(1, result.importedAccounts)
        assertEquals(1, result.importedTransactions)
        assertEquals(450_000L, accRepo.accounts.first { it.id == bank.id }.currentBalanceMinor)
    }

    @Test
    fun csvCodec_roundTripsQuotedNotesAndBomAndReportsInvalidRows() {
        val codec = CsvTransactionCodec()
        val tz = TimeZone.UTC
        val epoch = LocalDateTime(2026, 12, 31, 14, 30).toInstant(tz).toEpochMilliseconds()
        val txs = listOf(
            Transaction("t1", TransactionType.EXPENSE, 45_000L, accountId = cash.id, categoryId = foodCat.id, subcategoryId = coffeeSub.id, note = "Kopi, \"Aren\"\nPanas", occurredAtEpochMs = epoch),
            Transaction("t2", TransactionType.TRANSFER, 200_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, note = "Top up", occurredAtEpochMs = epoch - 60_000L)
        )
        val csv = "\uFEFF" + codec.encode(txs, listOf(cash, bank), listOf(foodCat), listOf(coffeeSub), tz) +
            "bad-date,10:00,EXPENSE,1000,0,Tunai,,,\n"

        val decodedRes = codec.decode(csv, tz)
        assertIs<AppResult.Success<*>>(decodedRes)
        val decoded = (decodedRes as AppResult.Success).data
        assertEquals(2, decoded.rows.size)
        assertEquals(1, decoded.warnings.size)
        assertEquals("Kopi, \"Aren\"\nPanas", decoded.rows[0].note)
        assertEquals("Kopi", decoded.rows[0].subcategoryName)
        assertEquals(TransactionType.TRANSFER, decoded.rows[1].type)
        assertEquals(2_500L, decoded.rows[1].feeMinor)
        assertEquals("Tunai", decoded.rows[1].toAccountName)
    }

    @Test
    fun previewCsvImport_detectsDuplicatesAndAutoCreatesMissingEntities() = runTest {
        val tz = TimeZone.UTC
        val epoch = LocalDateTime(2026, 12, 31, 9, 0).toInstant(tz).toEpochMilliseconds()
        val accRepo = FakeAccountRepository(mutableListOf(cash))
        val catRepo = FakeCategoryRepository(mutableListOf(foodCat), mutableListOf(coffeeSub))
        val txRepo = FakeTransactionRepository(accRepo)
        txRepo.txs += Transaction("tx_existing", TransactionType.EXPENSE, 25_000L, accountId = cash.id, categoryId = foodCat.id, subcategoryId = coffeeSub.id, note = "Kopi pagi", occurredAtEpochMs = epoch)

        val codec = CsvTransactionCodec()
        val csv = """
            Date,Time,Type,AmountIDR,FeeIDR,Account,ToAccount,Category,Subcategory,Note
            2026-12-31,09:00,EXPENSE,25000,0,Tunai,,Makanan,Kopi,Kopi pagi
            2026-12-31,12:00,INCOME,500000,0,Mandiri,,Bonus,THR,Bonus akhir tahun
        """.trimIndent()

        val previewUc = PreviewCsvImportUseCase(accRepo, catRepo, txRepo, codec)
        val previewRes = previewUc("u1", csv, timeZone = tz)
        assertIs<AppResult.Success<*>>(previewRes)
        val preview = (previewRes as AppResult.Success).data
        assertEquals(1, preview.newTransactionsCount)
        assertEquals(1, preview.skippedTransactionsCount)
        assertEquals(1, preview.newAccountsCount) // Mandiri
        assertEquals(1, preview.newCategoriesCount) // Bonus
        assertEquals(1, preview.newSubcategoriesCount) // THR
    }

    @Test
    fun clearAllTransactions_deletesAllAndResetsBalancesToInitial() = runTest {
        val accRepo = FakeAccountRepository(mutableListOf(cash.copy(currentBalanceMinor = 425_000L), bank.copy(currentBalanceMinor = 800_000L)))
        val txRepo = FakeTransactionRepository(accRepo)
        txRepo.txs += Transaction("t1", TransactionType.EXPENSE, 75_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = 1L)
        txRepo.txs += Transaction("t2", TransactionType.EXPENSE, 200_000L, accountId = bank.id, categoryId = foodCat.id, occurredAtEpochMs = 2L)

        val recalc = RecalculateAccountBalancesUseCase(accRepo, txRepo)
        val clearUc = ClearAllTransactionsUseCase(txRepo, recalc)
        val res = clearUc("u1")
        assertIs<AppResult.Success<*>>(res)
        assertEquals(2, (res as AppResult.Success).data)
        assertTrue(txRepo.txs.isEmpty())
        assertEquals(500_000L, accRepo.accounts.first { it.id == cash.id }.currentBalanceMinor)
        assertEquals(1_000_000L, accRepo.accounts.first { it.id == bank.id }.currentBalanceMinor)
    }

    @Test
    fun csvImportReplace_completelyReplacesAccountsCategoriesSubcategoriesAndBalances() = runTest {
        val tz = TimeZone.UTC
        val accRepo = FakeAccountRepository(mutableListOf(cash.copy(initialBalanceMinor = 500_000L, currentBalanceMinor = 450_000L)))
        val catRepo = FakeCategoryRepository(mutableListOf(inactiveFoodCat), mutableListOf(activeChildOfInactiveParent))
        val txRepo = FakeTransactionRepository(accRepo, catRepo)
        txRepo.txs += Transaction("tx_old", TransactionType.EXPENSE, 50_000L, accountId = cash.id, categoryId = inactiveFoodCat.id, occurredAtEpochMs = 1L)

        val codec = CsvTransactionCodec()
        val csv = """
            Date,Time,Type,AmountIDR,FeeIDR,Account,ToAccount,Category,Subcategory,Note
            2026-12-31,10:00,INCOME,200000,0,Dana,,Gaji,,Uang masuk
            2026-12-31,11:00,EXPENSE,25000,0,Dana,,Food,Kopi,Kopi susu
        """.trimIndent()

        val previewUc = PreviewCsvImportUseCase(accRepo, catRepo, txRepo, codec)
        val recalc = RecalculateAccountBalancesUseCase(accRepo, txRepo)
        val executeUc = ExecuteBackupImportUseCase(accRepo, catRepo, txRepo, recalc)

        val preview = (previewUc("u1", csv, timeZone = tz) as AppResult.Success).data
        assertEquals(2, preview.replacePayload.transactions.size)
        assertEquals(listOf("Dana"), preview.replacePayload.accounts.map { it.name })
        assertEquals(0, preview.skippedAccountsCount) // Tunai tidak dipakai di CSV

        val res = executeUc("u1", preview, ImportMode.REPLACE)
        assertIs<AppResult.Success<*>>(res)
        assertEquals(listOf("Dana"), accRepo.accounts.map { it.name })
        assertEquals(0L, accRepo.accounts.first().initialBalanceMinor)
        assertEquals(175_000L, accRepo.accounts.first().currentBalanceMinor)
        assertEquals(setOf("Gaji", "Food"), catRepo.categories.map { it.name }.toSet())
        assertEquals(listOf("Kopi"), catRepo.subcategories.map { it.name })
        assertEquals(2, txRepo.txs.size)
        assertTrue(txRepo.txs.none { it.id == "tx_old" })
    }

    @Test
    fun clearAllData_deletesAllFinancialCollections() = runTest {
        val accRepo = FakeAccountRepository(mutableListOf(cash, bank))
        val catRepo = FakeCategoryRepository(mutableListOf(foodCat, salaryCat), mutableListOf(coffeeSub))
        val txRepo = FakeTransactionRepository(accRepo, catRepo)
        txRepo.txs += Transaction("t1", TransactionType.EXPENSE, 10_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = 1L)

        val clearAllUc = ClearAllDataUseCase(txRepo)
        val res = clearAllUc("u1")
        assertIs<AppResult.Success<*>>(res)
        val deleted = (res as AppResult.Success).data
        assertEquals(2, deleted.deletedAccounts)
        assertEquals(2, deleted.deletedCategories)
        assertEquals(1, deleted.deletedSubcategories)
        assertEquals(1, deleted.deletedTransactions)
        assertTrue(accRepo.accounts.isEmpty())
        assertTrue(catRepo.categories.isEmpty())
        assertTrue(catRepo.subcategories.isEmpty())
        assertTrue(txRepo.txs.isEmpty())
    }

    @Test
    fun searchTransactions_searchesAllMonthsAndCountsTransferFeeAsExpense() {
        val tz = TimeZone.UTC
        val nov = LocalDateTime(2026, 11, 5, 8, 0).toInstant(tz).toEpochMilliseconds()
        val dec = LocalDateTime(2026, 12, 20, 14, 0).toInstant(tz).toEpochMilliseconds()
        val jan = LocalDateTime(2027, 1, 1, 9, 0).toInstant(tz).toEpochMilliseconds()

        val txs = listOf(
            Transaction("t1", TransactionType.EXPENSE, 35_000L, accountId = cash.id, categoryId = foodCat.id, subcategoryId = coffeeSub.id, note = "Kopi susu", occurredAtEpochMs = nov),
            Transaction("t2", TransactionType.INCOME, 500_000L, accountId = bank.id, categoryId = salaryCat.id, note = "Refund BCA", occurredAtEpochMs = dec),
            Transaction("t3", TransactionType.TRANSFER, 200_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, note = "Top up dompet", occurredAtEpochMs = jan),
            Transaction("t4", TransactionType.EXPENSE, 15_000L, accountId = cash.id, categoryId = foodCat.id, note = "Parkir", occurredAtEpochMs = dec)
        )

        // Blank / whitespace query must return empty results and zero summary
        val blankRes = searchTransactions("   ", txs, listOf(cash, bank), listOf(salaryCat, foodCat), listOf(coffeeSub))
        assertTrue(blankRes.transactions.isEmpty())
        assertEquals(0L, blankRes.summary.totalIncomeMinor)
        assertEquals(0L, blankRes.summary.totalExpenseMinor)
        assertEquals(0L, blankRes.summary.totalTransferMinor)

        // Searching "bca" spans Dec & Jan (account & toAccount/account), ordered newest first
        val bcaRes = searchTransactions("BCA", txs, listOf(cash, bank), listOf(salaryCat, foodCat), listOf(coffeeSub))
        assertEquals(listOf("t3", "t2"), bcaRes.transactions.map { it.id })
        assertEquals(500_000L, bcaRes.summary.totalIncomeMinor)
        assertEquals(2_500L, bcaRes.summary.totalExpenseMinor) // biaya admin transfer masuk ke Keluar
        assertEquals(200_000L, bcaRes.summary.totalTransferMinor) // nominal transfer saja

        // Searching "kopi" matches subcategory/note across months
        val coffeeRes = searchTransactions("kopi", txs, listOf(cash, bank), listOf(salaryCat, foodCat), listOf(coffeeSub))
        assertEquals(listOf("t1"), coffeeRes.transactions.map { it.id })
        assertEquals(0L, coffeeRes.summary.totalIncomeMinor)
        assertEquals(35_000L, coffeeRes.summary.totalExpenseMinor)
        assertEquals(0L, coffeeRes.summary.totalTransferMinor)
    }

    @Test
    fun filterMonthTransactions_filtersByTypeAccountCategoryAndSubcategory() {
        val snackSub = Subcategory("sub_snack", "cat_food", "Snack")
        val txs = listOf(
            Transaction("t1", TransactionType.EXPENSE, 30_000L, accountId = cash.id, categoryId = foodCat.id, subcategoryId = coffeeSub.id, occurredAtEpochMs = 1L),
            Transaction("t2", TransactionType.EXPENSE, 20_000L, accountId = bank.id, categoryId = foodCat.id, subcategoryId = snackSub.id, occurredAtEpochMs = 2L),
            Transaction("t3", TransactionType.INCOME, 5_000_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = 3L),
            Transaction("t4", TransactionType.TRANSFER, 100_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = 4L)
        )

        assertEquals(4, filterMonthTransactions(txs, TransactionFilter()).size)
        assertEquals(listOf("t3"), filterMonthTransactions(txs, TransactionFilter(type = TransactionType.INCOME)).map { it.id })
        assertEquals(listOf("t3"), filterMonthTransactions(txs, TransactionFilter(categoryId = salaryCat.id)).map { it.id })
        assertEquals(listOf("t1", "t2"), filterMonthTransactions(txs, TransactionFilter(categoryId = foodCat.id)).map { it.id })
        assertEquals(listOf("t1"), filterMonthTransactions(txs, TransactionFilter(categoryId = foodCat.id, subcategoryId = coffeeSub.id)).map { it.id })
        // Akun filter mencocokkan akun asal maupun tujuan transfer
        assertEquals(listOf("t1", "t4"), filterMonthTransactions(txs, TransactionFilter(accountId = cash.id)).map { it.id })
        assertEquals(listOf("t4"), filterMonthTransactions(txs, TransactionFilter(type = TransactionType.TRANSFER, accountId = cash.id)).map { it.id })
    }

    @Test
    fun biometricLockGuard_andPendingRelockConditions() {
        BiometricLockGuard.reset()
        // Normal background stop while enabled, logged in, and unlocked -> relock pending
        assertTrue(
            shouldMarkPendingRelockOnStop(
                biometricEnabled = true,
                isLoggedIn = true,
                isUnlocked = true,
                isPromptInProgress = false,
                wasSuppressed = false
            )
        )
        // Must NOT relock when disabled, logged out, already locked, prompt active, or suppressed
        assertTrue(!shouldMarkPendingRelockOnStop(false, true, true, false, false))
        assertTrue(!shouldMarkPendingRelockOnStop(true, false, true, false, false))
        assertTrue(!shouldMarkPendingRelockOnStop(true, true, false, false, false))
        assertTrue(!shouldMarkPendingRelockOnStop(true, true, true, true, false))
        assertTrue(!shouldMarkPendingRelockOnStop(true, true, true, false, true))

        // Suppress flag is consumed exactly once
        BiometricLockGuard.suppressNextRelock()
        assertTrue(BiometricLockGuard.consumeSuppressOnStop())
        assertTrue(!BiometricLockGuard.consumeSuppressOnStop())

        // Suppressed stop relocks only when elapsed time exceeds grace window
        assertTrue(!shouldRelockAfterSuppressedStop(true, true, suppressedAtEpochMs = 1_000L, nowEpochMs = 30_000L, maxGraceMs = 60_000L))
        assertTrue(shouldRelockAfterSuppressedStop(true, true, suppressedAtEpochMs = 1_000L, nowEpochMs = 70_000L, maxGraceMs = 60_000L))
        assertTrue(!shouldRelockAfterSuppressedStop(false, true, suppressedAtEpochMs = 1_000L, nowEpochMs = 70_000L, maxGraceMs = 60_000L))
        assertTrue(!shouldRelockAfterSuppressedStop(true, true, suppressedAtEpochMs = null, nowEpochMs = 70_000L, maxGraceMs = 60_000L))
    }

    @Test
    fun csvCodec_neutralizesFormulaInjectionAndRoundTripsSafely() {
        val codec = CsvTransactionCodec()
        val tz = TimeZone.UTC
        val ts = LocalDateTime(2027, 1, 2, 10, 30).toInstant(tz).toEpochMilliseconds()
        val riskyNote = "=SUM(A1:A2)"
        val tx = Transaction(
            id = "tx_formula",
            type = TransactionType.EXPENSE,
            amountMinor = 25_000L,
            accountId = cash.id,
            categoryId = foodCat.id,
            note = riskyNote,
            occurredAtEpochMs = ts
        )
        val csv = codec.encode(listOf(tx), listOf(cash), listOf(foodCat), emptyList(), tz)
        assertTrue(csv.contains("'=SUM(A1:A2)"))
        assertEquals("'+cmd", codec.escapeCsv("+cmd"))
        assertEquals("'-100", codec.escapeCsv("-100"))
        assertEquals("'@user", codec.escapeCsv("@user"))

        val decoded = codec.decode(csv, tz)
        assertTrue(decoded is AppResult.Success)
        assertEquals(riskyNote, decoded.data.rows.single().note)
    }

    @Test
    fun jsonCodec_rejectsInvalidDocumentIdsAndAmountOverflow() {
        val codec = JsonBackupCodec()
        val badAccount = cash.copy(id = "bad/id")
        val badPayload = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1_000L,
            accounts = listOf(badAccount)
        )
        assertTrue(codec.decodeAndValidate(codec.encode(badPayload)) is AppResult.Error)

        val dotDotPayload = badPayload.copy(accounts = listOf(cash.copy(id = "..")))
        assertTrue(codec.decodeAndValidate(codec.encode(dotDotPayload)) is AppResult.Error)

        val reservedPayload = badPayload.copy(accounts = listOf(cash.copy(id = "__name__")))
        assertTrue(codec.decodeAndValidate(codec.encode(reservedPayload)) is AppResult.Error)

        val overflowTx = Transaction(
            id = "tx_overflow",
            type = TransactionType.TRANSFER,
            amountMinor = JsonBackupCodec.MAX_AMOUNT_MINOR,
            feeMinor = 1L,
            accountId = cash.id,
            toAccountId = bank.id,
            occurredAtEpochMs = 1_000L
        )
        val overflowPayload = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1_000L,
            accounts = listOf(cash, bank),
            transactions = listOf(overflowTx)
        )
        assertTrue(codec.decodeAndValidate(codec.encode(overflowPayload)) is AppResult.Error)
    }

    @Test
    fun saveTransactionUseCase_enforcesAmountAndNoteBounds() = runTest {
        val txRepo = FakeTransactionRepository()
        val useCase = SaveTransactionUseCase(txRepo)

        val overAmount = useCase(
            uid = "u1",
            previous = null,
            type = TransactionType.EXPENSE,
            amountMinor = SaveTransactionUseCase.MAX_AMOUNT_MINOR + 1L,
            feeMinor = 0L,
            accountId = cash.id,
            toAccountId = null,
            categoryId = foodCat.id,
            subcategoryId = null,
            note = "ok",
            occurredAtEpochMs = 1_000L,
            categories = listOf(foodCat),
            subcategories = emptyList()
        )
        assertTrue(overAmount is AppResult.Error)

        val overNote = useCase(
            uid = "u1",
            previous = null,
            type = TransactionType.EXPENSE,
            amountMinor = 10_000L,
            feeMinor = 0L,
            accountId = cash.id,
            toAccountId = null,
            categoryId = foodCat.id,
            subcategoryId = null,
            note = "a".repeat(SaveTransactionUseCase.MAX_NOTE_LENGTH + 1),
            occurredAtEpochMs = 1_000L,
            categories = listOf(foodCat),
            subcategories = emptyList()
        )
        assertTrue(overNote is AppResult.Error)
    }

    @Test
    fun sortBookmarks_ordersByUseCountRecencyThenTitle() {
        val list = listOf(
            TransactionBookmark("b1", "Zakat", TransactionType.EXPENSE, 100_000L, accountId = bank.id, useCount = 0, updatedAtEpochMs = 10L),
            TransactionBookmark("b2", "Kopi Pagi", TransactionType.EXPENSE, 25_000L, accountId = cash.id, useCount = 5, lastUsedAtEpochMs = 50L),
            TransactionBookmark("b3", "WiFi", TransactionType.EXPENSE, 350_000L, accountId = bank.id, useCount = 5, lastUsedAtEpochMs = 100L),
            TransactionBookmark("b4", "Alpha", TransactionType.INCOME, 500_000L, accountId = bank.id, useCount = 0, updatedAtEpochMs = 10L)
        )
        assertEquals(listOf("b3", "b2", "b4", "b1"), sortBookmarks(list).map { it.id })
    }

    @Test
    fun calculateBudgetProgress_handlesRecurringOverrideStatusesAndTransferFee() {
        val tz = TimeZone.UTC
        val dec10 = LocalDateTime(2026, 12, 10, 12, 0).toInstant(tz).toEpochMilliseconds()
        val jan5 = LocalDateTime(2027, 1, 5, 9, 0).toInstant(tz).toEpochMilliseconds()

        val budgets = listOf(
            // Recurring overall budget created in Dec 2026
            Budget("b_overall_rec", categoryId = null, limitMinor = 1_000_000L, year = 2026, month = 12, isRecurring = true, alertThresholdPercent = 80),
            // Recurring food budget created in Dec 2026
            Budget("b_food_rec", categoryId = foodCat.id, limitMinor = 500_000L, year = 2026, month = 12, isRecurring = true, alertThresholdPercent = 80),
            // Specific override for food in Jan 2027
            Budget("b_food_jan", categoryId = foodCat.id, limitMinor = 300_000L, year = 2027, month = 1, isRecurring = false, alertThresholdPercent = 80)
        )
        val txs = listOf(
            Transaction("t1", TransactionType.EXPENSE, 350_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = jan5),
            Transaction("t2", TransactionType.TRANSFER, 200_000L, feeMinor = 50_000L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = jan5),
            Transaction("t3", TransactionType.EXPENSE, 900_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = dec10)
        )

        val overview = CalculateBudgetProgressUseCase()(2027, 1, budgets, txs, listOf(foodCat), tz)
        // Overall budget inherits from Dec 2026 and counts transfer fee as outflow (350k + 50k = 400k)
        assertEquals(400_000L, overview.overallBudget?.spentMinor)
        assertEquals(600_000L, overview.overallBudget?.remainingMinor)
        assertEquals(BudgetStatus.SAFE, overview.overallBudget?.status)

        // Category budget uses Jan 2027 override (300k limit vs 350k spent -> EXCEEDED)
        assertEquals(1, overview.categoryBudgets.size)
        val foodProgress = overview.categoryBudgets.first()
        assertEquals("b_food_jan", foodProgress.budget.id)
        assertEquals(350_000L, foodProgress.spentMinor)
        assertEquals(-50_000L, foodProgress.remainingMinor)
        assertEquals(BudgetStatus.EXCEEDED, foodProgress.status)
    }

    @Test
    fun calculateStatistics_computesMonthlyDeltaTop5OthersAndSixMonthDetail() {
        val tz = TimeZone.UTC
        val dec = LocalDateTime(2026, 12, 10, 10, 0).toInstant(tz).toEpochMilliseconds()
        val jan = LocalDateTime(2027, 1, 10, 10, 0).toInstant(tz).toEpochMilliseconds()
        val teaSub = Subcategory("sub_tea", foodCat.id, "Teh")

        val extraCats = (1..6).map { i -> Category("cat_e$i", "Kat $i", CategoryType.EXPENSE) }
        val allCats = listOf(foodCat, salaryCat) + extraCats
        val txs = buildList {
            add(Transaction("t_dec_food", TransactionType.EXPENSE, 100_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = dec))
            add(Transaction("t_jan_coffee", TransactionType.EXPENSE, 120_000L, accountId = cash.id, categoryId = foodCat.id, subcategoryId = coffeeSub.id, occurredAtEpochMs = jan))
            add(Transaction("t_jan_tea", TransactionType.EXPENSE, 80_000L, accountId = bank.id, categoryId = foodCat.id, subcategoryId = teaSub.id, occurredAtEpochMs = jan))
            add(Transaction("t_jan_fee", TransactionType.TRANSFER, 500_000L, feeMinor = 10_000L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = jan))
            add(Transaction("t_jan_inc", TransactionType.INCOME, 2_000_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = jan))
            extraCats.forEachIndexed { idx, cat ->
                add(Transaction("t_ex_$idx", TransactionType.EXPENSE, (idx + 1) * 5_000L, accountId = cash.id, categoryId = cat.id, occurredAtEpochMs = jan))
            }
        }

        val monthly = CalculateMonthlyStatisticsUseCase()(2027, 1, CategoryType.EXPENSE, txs, allCats, timeZone = tz)
        // 200k food + 10k fee + (5+10+15+20+25+30)k = 315k
        assertEquals(315_000L, monthly.totalMinor)
        // Previous month (Dec) had 100k -> +215%
        assertEquals(100_000L, monthly.delta.previousMinor)
        assertTrue(monthly.categories.any { it.categoryId == TRANSFER_FEE_CATEGORY_ID && it.totalMinor == 10_000L })
        // Donut caps to Top 5 + "Lainnya" (6 items)
        assertEquals(6, monthly.donutItems.size)
        assertEquals("Lainnya", monthly.donutItems.last().categoryName)

        // Filter by bank account captures bank food (80k) + bank transfer fee (10k) = 90k
        val bankOnly = CalculateMonthlyStatisticsUseCase()(2027, 1, CategoryType.EXPENSE, txs, allCats, accountId = bank.id, timeZone = tz)
        assertEquals(90_000L, bankOnly.totalMinor)

        // Category detail for foodCat: 2 subcategories, 6-month trend ending Jan 2027
        val detail = CalculateCategoryDetailStatisticsUseCase()(
            categoryId = foodCat.id,
            type = CategoryType.EXPENSE,
            year = 2027,
            month = 1,
            transactions = txs,
            categories = allCats,
            subcategories = listOf(coffeeSub, teaSub),
            timeZone = tz
        )
        assertEquals(200_000L, detail.totalMinor)
        assertEquals(2, detail.subcategories.size)
        assertEquals("Kopi", detail.subcategories.first().name)
        assertEquals(6, detail.sixMonthTrend.size)
        assertEquals(100_000L, detail.sixMonthTrend[4].amountMinor) // Dec 2026
        assertEquals(200_000L, detail.sixMonthTrend[5].amountMinor) // Jan 2027
        assertEquals(2, detail.transactions.size)

        // Transfer fee detail lists transfer txs with fee > 0
        val feeDetail = CalculateCategoryDetailStatisticsUseCase()(
            categoryId = TRANSFER_FEE_CATEGORY_ID,
            type = CategoryType.EXPENSE,
            year = 2027,
            month = 1,
            transactions = txs,
            categories = allCats,
            subcategories = listOf(coffeeSub, teaSub),
            timeZone = tz
        )
        assertEquals(10_000L, feeDetail.totalMinor)
        assertEquals(listOf("t_jan_fee"), feeDetail.transactions.map { it.id })
    }

    @Test
    fun calculateAssetHistory_matchesRecalculatedBalancesAndTracksTransferFee() {
        val tz = TimeZone.UTC
        val oct = LocalDateTime(2026, 10, 15, 10, 0).toInstant(tz).toEpochMilliseconds()
        val dec = LocalDateTime(2026, 12, 10, 10, 0).toInstant(tz).toEpochMilliseconds()
        val jan = LocalDateTime(2027, 1, 1, 9, 0).toInstant(tz).toEpochMilliseconds()
        val inactiveAcc = Account("acc_old", "Lama", AccountType.BANK, initialBalanceMinor = 999_000L, currentBalanceMinor = 999_000L, isActive = false)

        val txs = listOf(
            Transaction("t1", TransactionType.INCOME, 2_000_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = oct),
            Transaction("t2", TransactionType.TRANSFER, 300_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = dec),
            Transaction("t3", TransactionType.EXPENSE, 50_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = jan)
        )

        val accounts = listOf(cash, bank, inactiveAcc)
        val recalc = BalanceCalculator.recalculateAll(accounts, txs)
        val expectedActiveTotal = (recalc[cash.id] ?: 0L) + (recalc[bank.id] ?: 0L)

        // All active accounts mode excludes inactiveAcc
        val totalHistory = CalculateAssetHistoryUseCase()(
            accounts = accounts,
            transactions = txs,
            range = AssetRange.SIX_MONTHS,
            selectedAccountId = null,
            nowEpochMs = jan,
            timeZone = tz
        )
        assertEquals(6, totalHistory.points.size)
        assertEquals(expectedActiveTotal, totalHistory.endBalanceMinor)
        assertEquals(2, totalHistory.accountSummaries.size)
        // Net change from start (Aug 2026: initial 1.5M) to Jan 2027: +2M - 2.5k - 50k = +1.947.500
        assertEquals(1_500_000L, totalHistory.startBalanceMinor)
        assertEquals(1_947_500L, totalHistory.changeMinor)

        // Single account mode (bank)
        val bankHistory = CalculateAssetHistoryUseCase()(
            accounts = accounts,
            transactions = txs,
            range = AssetRange.SIX_MONTHS,
            selectedAccountId = bank.id,
            nowEpochMs = jan,
            timeZone = tz
        )
        assertEquals(recalc[bank.id], bankHistory.endBalanceMinor)
        assertEquals(1_000_000L, bankHistory.startBalanceMinor)
        assertEquals(2_000_000L - 302_500L, bankHistory.changeMinor)
    }

    @Test
    fun calendarUseCases_alignsWeekdayPaddingAndAggregatesDailyTotals() {
        // Jan 1, 2027 is Friday (ordinal 4 in Mon=0..Sun=6)
        val monFirst = buildCalendarCells(2027, 1, startOnMonday = true)
        assertEquals(0, monFirst.size % 7)
        assertEquals(4, monFirst.indexOfFirst { it != null })
        assertEquals(31, monFirst.count { it != null })

        val tz = TimeZone.UTC
        val d10 = LocalDateTime(2027, 1, 10, 9, 0).toInstant(tz).toEpochMilliseconds()
        val d12 = LocalDateTime(2027, 1, 12, 15, 0).toInstant(tz).toEpochMilliseconds()

        val txs = listOf(
            Transaction("t1", TransactionType.INCOME, 500_000L, accountId = bank.id, categoryId = salaryCat.id, occurredAtEpochMs = d10),
            Transaction("t2", TransactionType.EXPENSE, 75_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = d10),
            Transaction("t3", TransactionType.TRANSFER, 200_000L, feeMinor = 2_500L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = d10),
            Transaction("t4", TransactionType.TRANSFER, 100_000L, feeMinor = 0L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = d12)
        )

        val summary = CalculateMonthCalendarUseCase()(2027, 1, txs, tz)
        assertEquals(500_000L, summary.totalIncomeMinor)
        assertEquals(77_500L, summary.totalExpenseMinor) // 75k expense + 2.5k transfer fee
        assertEquals(422_500L, summary.netMinor)

        val day10 = summary.days[kotlinx.datetime.LocalDate(2027, 1, 10)]!!
        assertEquals(500_000L, day10.incomeMinor)
        assertEquals(77_500L, day10.expenseMinor)
        assertEquals(3, day10.transactions.size)

        val day12 = summary.days[kotlinx.datetime.LocalDate(2027, 1, 12)]!!
        assertTrue(day12.hasTransferOnly)
        assertEquals(0L, day12.incomeMinor)
        assertEquals(0L, day12.expenseMinor)
    }

    @Test
    fun budgetAccumulationAndAlerts_computeTotalsAndDeduplicate() {
        val tz = TimeZone.UTC
        val jan = LocalDateTime(2027, 1, 10, 12, 0).toInstant(tz).toEpochMilliseconds()
        val transportCat = Category("cat_trans", "Transport", CategoryType.EXPENSE)

        val budgets = listOf(
            Budget("b_food", categoryId = foodCat.id, limitMinor = 500_000L, year = 2027, month = 1, isRecurring = true, alertThresholdPercent = 80),
            Budget("b_trans", categoryId = transportCat.id, limitMinor = 300_000L, year = 2027, month = 1, isRecurring = true, alertThresholdPercent = 80)
        )
        val txs = listOf(
            Transaction("t1", TransactionType.EXPENSE, 420_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = jan), // 84% WARNING
            Transaction("t2", TransactionType.EXPENSE, 100_000L, accountId = cash.id, categoryId = transportCat.id, occurredAtEpochMs = jan), // 33% SAFE
            Transaction("t3", TransactionType.TRANSFER, 200_000L, feeMinor = 5_000L, accountId = bank.id, toAccountId = cash.id, occurredAtEpochMs = jan)
        )

        val overview = CalculateBudgetProgressUseCase()(2027, 1, budgets, txs, listOf(foodCat, transportCat), tz)
        // Overall not set -> accumulated across 2 category budgets
        assertEquals(800_000L, overview.accumulatedLimitMinor)
        assertEquals(520_000L, overview.accumulatedSpentMinor)
        assertEquals(280_000L, overview.accumulatedRemainingMinor)
        assertEquals(525_000L, overview.totalOutflowMinor) // includes 5k transfer fee
        assertEquals(BudgetStatus.SAFE, overview.accumulatedStatus)

        // First trigger emits WARNING for b_food
        val firstAlerts = evaluateBudgetAlerts(overview, 2027, 1, foodCat.id, emptySet())
        assertEquals(1, firstAlerts.size)
        assertTrue(firstAlerts.first().title.contains("hampir habis"))

        // Subsequent trigger with same key is skipped (no spam)
        val secondAlerts = evaluateBudgetAlerts(overview, 2027, 1, foodCat.id, setOf(firstAlerts.first().key))
        assertTrue(secondAlerts.isEmpty())

        // Crossing 100% triggers new EXCEEDED alert
        val exceededTxs = txs + Transaction("t4", TransactionType.EXPENSE, 100_000L, accountId = cash.id, categoryId = foodCat.id, occurredAtEpochMs = jan)
        val exceededOverview = CalculateBudgetProgressUseCase()(2027, 1, budgets, exceededTxs, listOf(foodCat, transportCat), tz)
        val exceededAlerts = evaluateBudgetAlerts(exceededOverview, 2027, 1, foodCat.id, setOf(firstAlerts.first().key))
        assertEquals(1, exceededAlerts.size)
        assertTrue(exceededAlerts.first().title.contains("terlewati"))
    }

    private class FakeAccountRepository(val accounts: MutableList<Account>) : AccountRepository {
        override fun observeAccounts(uid: String): Flow<List<Account>> = flowOf(accounts.toList())
        override suspend fun getAccounts(uid: String): AppResult<List<Account>> = AppResult.Success(accounts.toList())
        override suspend fun upsertAccount(uid: String, account: Account): AppResult<Unit> {
            accounts.removeAll { it.id == account.id }; accounts += account; return AppResult.Success(Unit)
        }
        override suspend fun setAccountActive(uid: String, accountId: String, isActive: Boolean) = AppResult.Success(Unit)
        override suspend fun deleteAccount(uid: String, accountId: String) = AppResult.Success(Unit)
        override suspend fun updateAccountBalances(uid: String, balancesById: Map<String, Long>): AppResult<Unit> {
            balancesById.forEach { (id, bal) ->
                val idx = accounts.indexOfFirst { it.id == id }
                if (idx >= 0) accounts[idx] = accounts[idx].copy(currentBalanceMinor = bal)
            }
            return AppResult.Success(Unit)
        }
    }

    private class FakeCategoryRepository(
        val categories: MutableList<Category>,
        val subcategories: MutableList<Subcategory>
    ) : CategoryRepository {
        override fun observeCategories(uid: String): Flow<List<Category>> = flowOf(categories.toList())
        override fun observeSubcategories(uid: String): Flow<List<Subcategory>> = flowOf(subcategories.toList())
        override suspend fun getCategories(uid: String) = AppResult.Success(categories.toList())
        override suspend fun getSubcategories(uid: String) = AppResult.Success(subcategories.toList())
        override suspend fun upsertCategory(uid: String, category: Category) = AppResult.Success(Unit)
        override suspend fun setCategoryActive(uid: String, categoryId: String, isActive: Boolean) = AppResult.Success(Unit)
        override suspend fun deleteCategory(uid: String, categoryId: String) = AppResult.Success(Unit)
        override suspend fun upsertSubcategory(uid: String, subcategory: Subcategory) = AppResult.Success(Unit)
        override suspend fun setSubcategoryActive(uid: String, subcategoryId: String, isActive: Boolean) = AppResult.Success(Unit)
        override suspend fun deleteSubcategory(uid: String, subcategoryId: String) = AppResult.Success(Unit)
    }

    private class FakeTransactionRepository(
        private val accountRepo: FakeAccountRepository? = null,
        private val categoryRepo: FakeCategoryRepository? = null
    ) : TransactionRepository {
        val txs = mutableListOf<Transaction>()
        var lastDeltas: Map<String, Long> = emptyMap()
        override fun observeTransactions(uid: String): Flow<List<Transaction>> = flowOf(txs.toList())
        override fun observeTransactionsInRange(uid: String, startEpochMs: Long, endEpochMs: Long) = flowOf(txs.toList())
        override suspend fun getAllTransactions(uid: String) = AppResult.Success(txs.toList())
        override suspend fun hasTransactionsForAccount(uid: String, accountId: String) = AppResult.Success(false)
        override suspend fun hasTransactionsForCategory(uid: String, categoryId: String) = AppResult.Success(false)
        override suspend fun hasTransactionsForSubcategory(uid: String, subcategoryId: String) = AppResult.Success(false)
        override suspend fun saveTransactionWithBalanceDelta(uid: String, transaction: Transaction, balanceDeltas: Map<String, Long>): AppResult<Unit> {
            txs.removeAll { it.id == transaction.id }; txs += transaction; lastDeltas = balanceDeltas; return AppResult.Success(Unit)
        }
        override suspend fun deleteTransactionWithBalanceDelta(uid: String, transactionId: String, balanceDeltas: Map<String, Long>): AppResult<Unit> {
            txs.removeAll { it.id == transactionId }; lastDeltas = balanceDeltas; return AppResult.Success(Unit)
        }
        override suspend fun batchImportData(
            uid: String,
            mode: ImportMode,
            accounts: List<Account>,
            categories: List<Category>,
            subcategories: List<Subcategory>,
            transactions: List<Transaction>
        ): AppResult<Unit> {
            if (mode == ImportMode.REPLACE) {
                txs.clear()
                accountRepo?.accounts?.clear()
                categoryRepo?.categories?.clear()
                categoryRepo?.subcategories?.clear()
            }
            accountRepo?.let { repo ->
                accounts.forEach { acc ->
                    repo.accounts.removeAll { it.id == acc.id }
                    repo.accounts += acc
                }
            }
            categoryRepo?.let { repo ->
                categories.forEach { cat ->
                    repo.categories.removeAll { it.id == cat.id }
                    repo.categories += cat
                }
                subcategories.forEach { sub ->
                    repo.subcategories.removeAll { it.id == sub.id }
                    repo.subcategories += sub
                }
            }
            txs.addAll(transactions)
            return AppResult.Success(Unit)
        }
        override suspend fun deleteAllTransactions(uid: String): AppResult<Int> {
            val count = txs.size
            txs.clear()
            return AppResult.Success(count)
        }
        override suspend fun deleteAllUserData(uid: String): AppResult<DeleteAllDataResult> {
            val res = DeleteAllDataResult(
                deletedAccounts = accountRepo?.accounts?.size ?: 0,
                deletedCategories = categoryRepo?.categories?.size ?: 0,
                deletedSubcategories = categoryRepo?.subcategories?.size ?: 0,
                deletedTransactions = txs.size
            )
            txs.clear()
            accountRepo?.accounts?.clear()
            categoryRepo?.categories?.clear()
            categoryRepo?.subcategories?.clear()
            return AppResult.Success(res)
        }
        override suspend fun deleteUserAccountData(uid: String): AppResult<Unit> {
            deleteAllUserData(uid)
            return AppResult.Success(Unit)
        }
    }
}
