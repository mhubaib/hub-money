package com.hubmoney.app.domain.model

object DefaultSeedData {
    fun defaultAccounts(nowEpochMs: Long): List<Account> = listOf(
        Account(
            id = "acc_default_cash",
            name = "Tunai",
            type = AccountType.CASH,
            initialBalanceMinor = 0L,
            currentBalanceMinor = 0L,
            iconKey = "payments",
            colorHex = "#2E7D32",
            isActive = true,
            sortOrder = 0,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )
    )

    fun defaultCategories(nowEpochMs: Long): Pair<List<Category>, List<Subcategory>> {
        val categories = mutableListOf<Category>()
        val subcategories = mutableListOf<Subcategory>()

        fun addCategory(
            id: String,
            name: String,
            type: CategoryType,
            iconKey: String,
            colorHex: String,
            sortOrder: Int,
            subs: List<Pair<String, String>> = emptyList()
        ) {
            categories += Category(
                id = id,
                name = name,
                type = type,
                iconKey = iconKey,
                colorHex = colorHex,
                isActive = true,
                sortOrder = sortOrder,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs
            )
            subs.forEachIndexed { idx, (subId, subName) ->
                subcategories += Subcategory(
                    id = subId,
                    categoryId = id,
                    name = subName,
                    isActive = true,
                    sortOrder = idx,
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs
                )
            }
        }

        // Income categories
        addCategory("cat_inc_salary", "Gaji", CategoryType.INCOME, "work", "#2E7D32", 0)
        addCategory("cat_inc_bonus", "Bonus & THR", CategoryType.INCOME, "card_giftcard", "#00897B", 1)
        addCategory("cat_inc_business", "Usaha / Freelance", CategoryType.INCOME, "storefront", "#1565C0", 2)
        addCategory("cat_inc_invest", "Hasil Investasi", CategoryType.INCOME, "trending_up", "#5E35B1", 3)
        addCategory("cat_inc_other", "Pemasukan Lainnya", CategoryType.INCOME, "add_circle", "#546E7A", 4)

        // Expense categories + subcategories
        addCategory(
            id = "cat_exp_food",
            name = "Makanan & Minuman",
            type = CategoryType.EXPENSE,
            iconKey = "restaurant",
            colorHex = "#E65100",
            sortOrder = 0,
            subs = listOf(
                "sub_exp_food_daily" to "Makan Harian",
                "sub_exp_food_coffee" to "Kopi & Jajan",
                "sub_exp_food_groceries" to "Belanja Dapur"
            )
        )
        addCategory(
            id = "cat_exp_transport",
            name = "Transportasi",
            type = CategoryType.EXPENSE,
            iconKey = "directions_car",
            colorHex = "#0277BD",
            sortOrder = 1,
            subs = listOf(
                "sub_exp_tr_fuel" to "BBM",
                "sub_exp_tr_ojol" to "Ojek Online",
                "sub_exp_tr_parking" to "Parkir & Tol"
            )
        )
        addCategory(
            id = "cat_exp_bills",
            name = "Tagihan & Utilitas",
            type = CategoryType.EXPENSE,
            iconKey = "receipt_long",
            colorHex = "#6A1B9A",
            sortOrder = 2,
            subs = listOf(
                "sub_exp_bill_elec" to "Listrik",
                "sub_exp_bill_net" to "Internet & Pulsa",
                "sub_exp_bill_water" to "Air"
            )
        )
        addCategory("cat_exp_shop", "Belanja", CategoryType.EXPENSE, "shopping_bag", "#AD1457", 3)
        addCategory("cat_exp_health", "Kesehatan", CategoryType.EXPENSE, "local_hospital", "#C62828", 4)
        addCategory("cat_exp_fun", "Hiburan", CategoryType.EXPENSE, "movie", "#F9A825", 5)
        addCategory("cat_exp_edu", "Pendidikan", CategoryType.EXPENSE, "school", "#283593", 6)
        addCategory("cat_exp_other", "Pengeluaran Lainnya", CategoryType.EXPENSE, "more_horiz", "#546E7A", 7)

        return categories to subcategories
    }
}
