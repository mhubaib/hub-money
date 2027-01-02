package com.hubmoney.app.domain.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.DeleteAllDataResult
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.NotificationPreferences
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeAuthState(): Flow<UserProfile?>
    suspend fun currentUser(): UserProfile?
    suspend fun signInWithEmail(email: String, password: String): AppResult<UserProfile>
    suspend fun registerWithEmail(name: String, email: String, password: String): AppResult<UserProfile>
    suspend fun signInWithGoogleTokens(idToken: String, accessToken: String?): AppResult<UserProfile>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun ensureUserProfileInitialized(user: UserProfile): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>
    fun usesPasswordProvider(): Boolean
    suspend fun reauthenticateWithPassword(password: String): AppResult<Unit>
    suspend fun reauthenticateWithGoogleTokens(idToken: String, accessToken: String?): AppResult<Unit>
    suspend fun deleteCurrentUserAccount(): AppResult<Unit>
}

interface AccountRepository {
    fun observeAccounts(uid: String): Flow<List<Account>>
    suspend fun getAccounts(uid: String): AppResult<List<Account>>
    suspend fun upsertAccount(uid: String, account: Account): AppResult<Unit>
    suspend fun setAccountActive(uid: String, accountId: String, isActive: Boolean): AppResult<Unit>
    suspend fun deleteAccount(uid: String, accountId: String): AppResult<Unit>
    suspend fun updateAccountBalances(uid: String, balancesById: Map<String, Long>): AppResult<Unit>
}

interface CategoryRepository {
    fun observeCategories(uid: String): Flow<List<Category>>
    fun observeSubcategories(uid: String): Flow<List<Subcategory>>
    suspend fun getCategories(uid: String): AppResult<List<Category>>
    suspend fun getSubcategories(uid: String): AppResult<List<Subcategory>>
    suspend fun upsertCategory(uid: String, category: Category): AppResult<Unit>
    suspend fun setCategoryActive(uid: String, categoryId: String, isActive: Boolean): AppResult<Unit>
    suspend fun deleteCategory(uid: String, categoryId: String): AppResult<Unit>
    suspend fun upsertSubcategory(uid: String, subcategory: Subcategory): AppResult<Unit>
    suspend fun setSubcategoryActive(uid: String, subcategoryId: String, isActive: Boolean): AppResult<Unit>
    suspend fun deleteSubcategory(uid: String, subcategoryId: String): AppResult<Unit>
}

interface TransactionRepository {
    fun observeTransactions(uid: String): Flow<List<Transaction>>
    fun observeTransactionsInRange(uid: String, startEpochMs: Long, endEpochMs: Long): Flow<List<Transaction>>
    suspend fun getAllTransactions(uid: String): AppResult<List<Transaction>>
    suspend fun hasTransactionsForAccount(uid: String, accountId: String): AppResult<Boolean>
    suspend fun hasTransactionsForCategory(uid: String, categoryId: String): AppResult<Boolean>
    suspend fun hasTransactionsForSubcategory(uid: String, subcategoryId: String): AppResult<Boolean>
    suspend fun saveTransactionWithBalanceDelta(
        uid: String,
        transaction: Transaction,
        balanceDeltas: Map<String, Long>
    ): AppResult<Unit>
    suspend fun deleteTransactionWithBalanceDelta(
        uid: String,
        transactionId: String,
        balanceDeltas: Map<String, Long>
    ): AppResult<Unit>
    suspend fun batchImportData(
        uid: String,
        mode: ImportMode,
        accounts: List<Account>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        transactions: List<Transaction>
    ): AppResult<Unit>
    suspend fun deleteAllTransactions(uid: String): AppResult<Int>
    suspend fun deleteAllUserData(uid: String): AppResult<DeleteAllDataResult>
    suspend fun deleteUserAccountData(uid: String): AppResult<Unit>
}

interface NotificationRepository {
    suspend fun syncFcmToken(uid: String): AppResult<String?>
    suspend fun clearFcmToken(uid: String): AppResult<Unit>
    suspend fun setDailyReminder(uid: String, preferences: NotificationPreferences): AppResult<Unit>
    suspend fun getDailyReminderPreferences(uid: String): NotificationPreferences
    fun cancelLocalReminder()
}

interface BookmarkRepository {
    fun observeBookmarks(uid: String): Flow<List<TransactionBookmark>>
    suspend fun upsertBookmark(uid: String, bookmark: TransactionBookmark): AppResult<Unit>
    suspend fun incrementUsage(uid: String, bookmarkId: String, usedAtEpochMs: Long): AppResult<Unit>
    suspend fun deleteBookmark(uid: String, bookmarkId: String): AppResult<Unit>
}

interface BudgetRepository {
    fun observeBudgets(uid: String): Flow<List<Budget>>
    suspend fun upsertBudget(uid: String, budget: Budget): AppResult<Unit>
    suspend fun deleteBudget(uid: String, budgetId: String): AppResult<Unit>
}
