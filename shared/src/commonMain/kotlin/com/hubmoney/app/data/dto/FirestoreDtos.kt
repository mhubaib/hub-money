package com.hubmoney.app.data.dto

import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.AccountType
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.CURRENT_SCHEMA_VERSION
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.model.UserProfile
import kotlinx.serialization.Serializable

@Serializable
data class UserProfileDto(
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val currency: String = "IDR",
    val seededAtEpochMs: Long? = null,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class AccountDto(
    val name: String = "",
    val type: String = AccountType.CASH.name,
    val initialBalanceMinor: Long = 0L,
    val currentBalanceMinor: Long = 0L,
    val iconKey: String = "wallet",
    val colorHex: String = "#0F766E",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class CategoryDto(
    val name: String = "",
    val type: String = CategoryType.EXPENSE.name,
    val iconKey: String = "category",
    val colorHex: String = "#0F766E",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class SubcategoryDto(
    val categoryId: String = "",
    val name: String = "",
    val iconKey: String? = null,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class TransactionDto(
    val type: String = TransactionType.EXPENSE.name,
    val amountMinor: Long = 0L,
    val feeMinor: Long = 0L,
    val accountId: String = "",
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val note: String = "",
    val occurredAtEpochMs: Long = 0L,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class DeviceTokenDto(
    val fcmToken: String = "",
    val platform: String = "",
    val dailyReminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val updatedAtEpochMs: Long = 0L
)

fun UserProfileDto.toDomain(uid: String) = UserProfile(
    uid = uid,
    displayName = displayName,
    email = email,
    photoUrl = photoUrl,
    currency = currency,
    seededAtEpochMs = seededAtEpochMs,
    schemaVersion = schemaVersion,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun UserProfile.toDto() = UserProfileDto(
    displayName = displayName,
    email = email,
    photoUrl = photoUrl,
    currency = currency,
    seededAtEpochMs = seededAtEpochMs,
    schemaVersion = schemaVersion,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun AccountDto.toDomain(id: String) = Account(
    id = id,
    name = name,
    type = runCatching { AccountType.valueOf(type) }.getOrDefault(AccountType.OTHER),
    initialBalanceMinor = initialBalanceMinor,
    currentBalanceMinor = currentBalanceMinor,
    iconKey = iconKey,
    colorHex = colorHex,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Account.toDto() = AccountDto(
    name = name,
    type = type.name,
    initialBalanceMinor = initialBalanceMinor,
    currentBalanceMinor = currentBalanceMinor,
    iconKey = iconKey,
    colorHex = colorHex,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun CategoryDto.toDomain(id: String) = Category(
    id = id,
    name = name,
    type = runCatching { CategoryType.valueOf(type) }.getOrDefault(CategoryType.EXPENSE),
    iconKey = iconKey,
    colorHex = colorHex,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Category.toDto() = CategoryDto(
    name = name,
    type = type.name,
    iconKey = iconKey,
    colorHex = colorHex,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun SubcategoryDto.toDomain(id: String) = Subcategory(
    id = id,
    categoryId = categoryId,
    name = name,
    iconKey = iconKey,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Subcategory.toDto() = SubcategoryDto(
    categoryId = categoryId,
    name = name,
    iconKey = iconKey,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun TransactionDto.toDomain(id: String) = Transaction(
    id = id,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    amountMinor = amountMinor,
    feeMinor = feeMinor,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    note = note,
    occurredAtEpochMs = occurredAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Transaction.toDto() = TransactionDto(
    type = type.name,
    amountMinor = amountMinor,
    feeMinor = feeMinor,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    note = note,
    occurredAtEpochMs = occurredAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

@Serializable
data class TransactionBookmarkDto(
    val title: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amountMinor: Long = 0L,
    val feeMinor: Long = 0L,
    val accountId: String = "",
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val note: String = "",
    val useCount: Int = 0,
    val lastUsedAtEpochMs: Long = 0L,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

fun TransactionBookmarkDto.toDomain(id: String) = TransactionBookmark(
    id = id,
    title = title,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    amountMinor = amountMinor,
    feeMinor = feeMinor,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    note = note,
    useCount = useCount,
    lastUsedAtEpochMs = lastUsedAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun TransactionBookmark.toDto() = TransactionBookmarkDto(
    title = title,
    type = type.name,
    amountMinor = amountMinor,
    feeMinor = feeMinor,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    subcategoryId = subcategoryId,
    note = note,
    useCount = useCount,
    lastUsedAtEpochMs = lastUsedAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

@Serializable
data class BudgetDto(
    val categoryId: String? = null,
    val limitMinor: Long = 0L,
    val year: Int = 2026,
    val month: Int = 1,
    val isRecurring: Boolean = true,
    val alertThresholdPercent: Int = 80,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

fun BudgetDto.toDomain(id: String) = Budget(
    id = id,
    categoryId = categoryId,
    limitMinor = limitMinor,
    year = year,
    month = month,
    isRecurring = isRecurring,
    alertThresholdPercent = alertThresholdPercent,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun Budget.toDto() = BudgetDto(
    categoryId = categoryId,
    limitMinor = limitMinor,
    year = year,
    month = month,
    isRecurring = isRecurring,
    alertThresholdPercent = alertThresholdPercent,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)
