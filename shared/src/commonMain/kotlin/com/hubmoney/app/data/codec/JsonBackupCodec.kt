package com.hubmoney.app.data.codec

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.domain.model.BackupPayload
import com.hubmoney.app.domain.model.CURRENT_SCHEMA_VERSION
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class JsonBackupCodec(
    private val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
) {
    fun encode(payload: BackupPayload): String = json.encodeToString(payload)

    fun decodeAndValidate(rawJson: String): AppResult<BackupPayload> {
        val payload = try {
            json.decodeFromString<BackupPayload>(rawJson)
        } catch (e: Exception) {
            return AppResult.Error("Format file JSON tidak valid: ${e.message ?: "tidak dapat dibaca"}", e)
        }

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return AppResult.Error(
                "Versi skema backup (${payload.schemaVersion}) tidak didukung. Maksimal versi $CURRENT_SCHEMA_VERSION."
            )
        }

        if (payload.currency.uppercase() != "IDR") {
            return AppResult.Error(
                "Mata uang '${payload.currency}' belum didukung. Saat ini Hub Money hanya mendukung IDR."
            )
        }

        val accountIds = payload.accounts.map { it.id }.toSet()
        val categoryIds = payload.categories.map { it.id }.toSet()
        val subcategoryMap = payload.subcategories.associateBy { it.id }

        if (accountIds.size != payload.accounts.size) {
            return AppResult.Error("File backup memiliki ID akun duplikat.")
        }
        if (categoryIds.size != payload.categories.size) {
            return AppResult.Error("File backup memiliki ID kategori duplikat.")
        }
        if (subcategoryMap.size != payload.subcategories.size) {
            return AppResult.Error("File backup memiliki ID subkategori duplikat.")
        }
        val txIds = payload.transactions.map { it.id }.toSet()
        if (txIds.size != payload.transactions.size) {
            return AppResult.Error("File backup memiliki ID transaksi duplikat.")
        }

        for (sub in payload.subcategories) {
            if (sub.categoryId !in categoryIds) {
                return AppResult.Error("Subkategori '${sub.name}' merujuk ke kategori yang tidak ada (${sub.categoryId}).")
            }
        }

        for (tx in payload.transactions) {
            if (tx.amountMinor <= 0L) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki nominal <= 0.")
            }
            if (tx.feeMinor < 0L) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki biaya admin negatif.")
            }
            if (tx.accountId !in accountIds) {
                return AppResult.Error("Transaksi '${tx.id}' merujuk ke akun yang tidak ada (${tx.accountId}).")
            }
            when (tx.type) {
                TransactionType.TRANSFER -> {
                    if (tx.toAccountId == null || tx.toAccountId !in accountIds) {
                        return AppResult.Error("Transaksi transfer '${tx.id}' merujuk ke akun tujuan yang tidak valid.")
                    }
                    if (tx.toAccountId == tx.accountId) {
                        return AppResult.Error("Transaksi transfer '${tx.id}' tidak boleh memiliki akun asal dan tujuan yang sama.")
                    }
                }
                TransactionType.INCOME, TransactionType.EXPENSE -> {
                    if (tx.categoryId != null && tx.categoryId !in categoryIds) {
                        return AppResult.Error("Transaksi '${tx.id}' merujuk ke kategori yang tidak ada (${tx.categoryId}).")
                    }
                    if (tx.subcategoryId != null) {
                        val sub = subcategoryMap[tx.subcategoryId]
                            ?: return AppResult.Error("Transaksi '${tx.id}' merujuk ke subkategori yang tidak ada.")
                        if (tx.categoryId != null && sub.categoryId != tx.categoryId) {
                            return AppResult.Error("Transaksi '${tx.id}' memiliki subkategori yang tidak sesuai dengan kategorinya.")
                        }
                    }
                }
            }
        }

        return AppResult.Success(payload)
    }
}
