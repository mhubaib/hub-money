package com.hubmoney.app.core.navigation

import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable
    data object AuthSetup : Route

    @Serializable
    data object Login : Route

    @Serializable
    data object Register : Route

    @Serializable
    data object Dashboard : Route

    @Serializable
    data object Transactions : Route

    @Serializable
    data object TransactionSearch : Route

    @Serializable
    data class TransactionForm(
        val transactionId: String? = null,
        val initialType: String? = null,
        val bookmarkId: String? = null,
        val initialDateEpochMs: Long? = null
    ) : Route

    @Serializable
    data object Calendar : Route

    @Serializable
    data object Accounts : Route

    @Serializable
    data object Categories : Route

    @Serializable
    data object Budgets : Route

    @Serializable
    data object Statistics : Route

    @Serializable
    data class CategoryStatisticsDetail(
        val categoryId: String,
        val type: String,
        val year: Int,
        val month: Int,
        val accountId: String? = null
    ) : Route

    @Serializable
    data class AssetGrowth(val initialAccountId: String? = null) : Route

    @Serializable
    data object Bookmarks : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object ExportImport : Route

    @Serializable
    data object DeleteData : Route
}
