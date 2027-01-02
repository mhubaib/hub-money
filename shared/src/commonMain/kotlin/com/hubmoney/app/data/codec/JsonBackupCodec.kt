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
        if (rawJson.isBlank()) {
            return AppResult.Error("File backup JSON kosong.")
        }
        if (rawJson.length > MAX_JSON_CHARS) {
            return AppResult.Error("Ukuran file backup JSON terlalu besar (maksimal 10 MB).")
        }

        val payload = try {
            json.decodeFromString<BackupPayload>(rawJson)
        } catch (e: Exception) {
            return AppResult.Error("Format file JSON tidak valid atau rusak.", e)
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

        val totalRecords = payload.accounts.size +
            payload.categories.size +
            payload.subcategories.size +
            payload.transactions.size
        if (totalRecords > MAX_TOTAL_RECORDS) {
            return AppResult.Error("Jumlah data pada file backup melebihi batas maksimal ($MAX_TOTAL_RECORDS item).")
        }

        for (account in payload.accounts) {
            if (!isValidDocumentId(account.id)) {
                return AppResult.Error("File backup mengandung ID akun yang tidak valid.")
            }
            if (account.name.isBlank() || account.name.length > MAX_NAME_LENGTH) {
                return AppResult.Error("Nama akun pada file backup tidak valid atau terlalu panjang.")
            }
            if (account.initialBalanceMinor !in -MAX_AMOUNT_MINOR..MAX_AMOUNT_MINOR ||
                account.currentBalanceMinor !in -MAX_AMOUNT_MINOR..MAX_AMOUNT_MINOR
            ) {
                return AppResult.Error("Saldo akun '${account.name}' melebihi batas yang didukung.")
            }
        }

        for (category in payload.categories) {
            if (!isValidDocumentId(category.id)) {
                return AppResult.Error("File backup mengandung ID kategori yang tidak valid.")
            }
            if (category.name.isBlank() || category.name.length > MAX_NAME_LENGTH) {
                return AppResult.Error("Nama kategori pada file backup tidak valid atau terlalu panjang.")
            }
        }

        for (sub in payload.subcategories) {
            if (!isValidDocumentId(sub.id) || !isValidDocumentId(sub.categoryId)) {
                return AppResult.Error("File backup mengandung ID subkategori yang tidak valid.")
            }
            if (sub.name.isBlank() || sub.name.length > MAX_NAME_LENGTH) {
                return AppResult.Error("Nama subkategori pada file backup tidak valid atau terlalu panjang.")
            }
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
            if (!isValidDocumentId(tx.id)) {
                return AppResult.Error("File backup mengandung ID transaksi yang tidak valid.")
            }
            if (tx.amountMinor <= 0L || tx.amountMinor > MAX_AMOUNT_MINOR) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki nominal tidak valid atau melebihi batas.")
            }
            if (tx.feeMinor < 0L || tx.feeMinor > MAX_AMOUNT_MINOR) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki biaya admin tidak valid.")
            }
            if (tx.amountMinor > MAX_AMOUNT_MINOR - tx.feeMinor) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki total nominal dan biaya admin melebihi batas.")
            }
            if (tx.note.length > MAX_NOTE_LENGTH) {
                return AppResult.Error("Transaksi '${tx.id}' memiliki catatan melebihi $MAX_NOTE_LENGTH karakter.")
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

    internal fun isValidDocumentId(id: String): Boolean {
        if (id.isBlank() || id.length > MAX_DOC_ID_LENGTH) return false
        if (id.contains('/')) return false
        if (id == "." || id == "..") return false
        if (id.startsWith("__") && id.endsWith("__") && id.length >= 4) return false
        return true
    }

    companion object {
        const val MAX_JSON_CHARS: Int = 10_000_000
        const val MAX_TOTAL_RECORDS: Int = 30_000
        const val MAX_DOC_ID_LENGTH: Int = 128
        const val MAX_NAME_LENGTH: Int = 100
        const val MAX_NOTE_LENGTH: Int = 500
        const val MAX_AMOUNT_MINOR: Long = 1_000_000_000_000_000L
    }
}
