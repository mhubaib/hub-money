package com.hubmoney.app.data.codec

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

data class CsvTransactionRow(
    val lineNumber: Int,
    val occurredAtEpochMs: Long,
    val type: TransactionType,
    val amountMinor: Long,
    val feeMinor: Long,
    val accountName: String,
    val toAccountName: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val note: String
)

data class CsvDecodeResult(
    val rows: List<CsvTransactionRow>,
    val warnings: List<String>
)

/**
 * Encoder & decoder CSV sesuai RFC 4180 untuk export/import laporan transaksi Hub Money.
 */
class CsvTransactionCodec {
    fun encode(
        transactions: List<Transaction>,
        accounts: List<Account>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): String {
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val subcategoryMap = subcategories.associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("Date,Time,Type,AmountIDR,FeeIDR,Account,ToAccount,Category,Subcategory,Note")

        transactions
            .sortedByDescending { it.occurredAtEpochMs }
            .forEach { tx ->
                val fields = listOf(
                    DateTimeFormatter.formatIsoDate(tx.occurredAtEpochMs, timeZone),
                    DateTimeFormatter.formatTime(tx.occurredAtEpochMs, timeZone),
                    tx.type.name,
                    tx.amountMinor.toString(),
                    tx.feeMinor.toString(),
                    accountMap[tx.accountId]?.name.orEmpty(),
                    tx.toAccountId?.let { accountMap[it]?.name }.orEmpty(),
                    tx.categoryId?.let { categoryMap[it]?.name }.orEmpty(),
                    tx.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty(),
                    tx.note
                )
                sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
            }

        return sb.toString()
    }

    fun decode(
        rawCsv: String,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): AppResult<CsvDecodeResult> {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return AppResult.Error("File CSV kosong.")
        }
        if (cleaned.length > MAX_CSV_CHARS) {
            return AppResult.Error("Ukuran file CSV terlalu besar (maksimal 5 MB).")
        }

        val records = parseRfc4180(cleaned)
        if (records.isEmpty()) {
            return AppResult.Error("File CSV tidak memiliki baris data.")
        }
        if (records.size - 1 > MAX_IMPORT_ROWS) {
            return AppResult.Error("Jumlah baris CSV melebihi batas maksimal ($MAX_IMPORT_ROWS baris).")
        }

        val headerIndex = records.first().fields
            .mapIndexed { idx, name -> name.trim().lowercase() to idx }
            .toMap()

        val requiredColumns = listOf("date", "time", "type", "amountidr", "account")
        val missing = requiredColumns.filter { it !in headerIndex }
        if (missing.isNotEmpty()) {
            return AppResult.Error(
                "Header CSV tidak sesuai format Hub Money (kolom hilang: ${missing.joinToString(", ")})."
            )
        }

        val rows = mutableListOf<CsvTransactionRow>()
        val warnings = mutableListOf<String>()

        records.drop(1).forEach { record ->
            if (record.fields.all { it.isBlank() }) return@forEach

            fun field(key: String): String {
                val idx = headerIndex[key] ?: return ""
                return record.fields.getOrNull(idx).orEmpty().trim()
            }

            val dateStr = field("date")
            val timeStr = field("time").ifBlank { "00:00" }
            val typeStr = field("type").uppercase()
            val amountStr = field("amountidr")
            val feeStr = field("feeidr")
            val accountName = stripFormulaPrefix(field("account"))
            val toAccountName = stripFormulaPrefix(field("toaccount")).takeIf { it.isNotBlank() }
            val categoryName = stripFormulaPrefix(field("category")).takeIf { it.isNotBlank() }
            val subcategoryName = stripFormulaPrefix(field("subcategory")).takeIf { it.isNotBlank() }
            val note = stripFormulaPrefix(field("note"))

            val epochMs = parseDateTime(dateStr, timeStr, timeZone)
            if (epochMs == null) {
                warnings += "Baris ${record.startLine}: tanggal/jam '$dateStr $timeStr' tidak valid, dilewati."
                return@forEach
            }

            val type = TransactionType.entries.firstOrNull { it.name == typeStr }
            if (type == null) {
                warnings += "Baris ${record.startLine}: tipe '$typeStr' tidak dikenal, dilewati."
                return@forEach
            }

            val amountMinor = amountStr.replace(".", "").replace(",", "").toLongOrNull()
            if (amountMinor == null || amountMinor <= 0L || amountMinor > MAX_AMOUNT_MINOR) {
                warnings += "Baris ${record.startLine}: nominal '$amountStr' tidak valid atau melebihi batas, dilewati."
                return@forEach
            }

            val feeMinor = if (feeStr.isBlank()) {
                0L
            } else {
                val parsedFee = feeStr.replace(".", "").replace(",", "").toLongOrNull()
                if (parsedFee == null || parsedFee < 0L || parsedFee > MAX_AMOUNT_MINOR) {
                    warnings += "Baris ${record.startLine}: biaya admin '$feeStr' tidak valid, dianggap 0."
                    0L
                } else {
                    parsedFee
                }
            }

            if (type == TransactionType.TRANSFER && amountMinor > MAX_AMOUNT_MINOR - feeMinor) {
                warnings += "Baris ${record.startLine}: total nominal dan biaya admin melebihi batas, dilewati."
                return@forEach
            }

            if (accountName.isBlank()) {
                warnings += "Baris ${record.startLine}: nama akun kosong, dilewati."
                return@forEach
            }
            if (accountName.length > MAX_NAME_LENGTH ||
                (toAccountName != null && toAccountName.length > MAX_NAME_LENGTH) ||
                (categoryName != null && categoryName.length > MAX_NAME_LENGTH) ||
                (subcategoryName != null && subcategoryName.length > MAX_NAME_LENGTH)
            ) {
                warnings += "Baris ${record.startLine}: nama akun/kategori melebihi $MAX_NAME_LENGTH karakter, dilewati."
                return@forEach
            }
            val safeNote = if (note.length > MAX_NOTE_LENGTH) {
                warnings += "Baris ${record.startLine}: catatan dipotong hingga $MAX_NOTE_LENGTH karakter."
                note.take(MAX_NOTE_LENGTH)
            } else {
                note
            }

            if (type == TransactionType.TRANSFER && toAccountName.isNullOrBlank()) {
                warnings += "Baris ${record.startLine}: akun tujuan transfer kosong, dilewati."
                return@forEach
            }

            if (type == TransactionType.TRANSFER && toAccountName.equals(accountName, ignoreCase = true)) {
                warnings += "Baris ${record.startLine}: akun asal & tujuan transfer sama ('$accountName'), dilewati."
                return@forEach
            }

            rows += CsvTransactionRow(
                lineNumber = record.startLine,
                occurredAtEpochMs = epochMs,
                type = type,
                amountMinor = amountMinor,
                feeMinor = if (type == TransactionType.TRANSFER) feeMinor else 0L,
                accountName = accountName,
                toAccountName = if (type == TransactionType.TRANSFER) toAccountName else null,
                categoryName = if (type == TransactionType.TRANSFER) null else categoryName,
                subcategoryName = if (type == TransactionType.TRANSFER) null else subcategoryName,
                note = safeNote
            )
        }

        return AppResult.Success(CsvDecodeResult(rows = rows, warnings = warnings))
    }

    internal fun escapeCsv(value: String): String {
        val safeValue = neutralizeFormula(value)
        val needsQuoting = safeValue.contains(',') ||
            safeValue.contains('"') ||
            safeValue.contains('\n') ||
            safeValue.contains('\r')
        return if (needsQuoting) {
            "\"${safeValue.replace("\"", "\"\"")}\""
        } else {
            safeValue
        }
    }

    private fun neutralizeFormula(value: String): String {
        if (value.isEmpty()) return value
        val first = value.first()
        return if (isFormulaTrigger(first)) {
            "'$value"
        } else {
            value
        }
    }

    private fun stripFormulaPrefix(value: String): String =
        if (value.length >= 2 && value[0] == '\'' && isFormulaTrigger(value[1])) {
            value.substring(1)
        } else {
            value
        }

    private fun isFormulaTrigger(c: Char): Boolean =
        c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r'

    private data class CsvRecord(val startLine: Int, val fields: List<String>)

    private fun parseRfc4180(input: String): List<CsvRecord> {
        val records = mutableListOf<CsvRecord>()
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var line = 1
        var recordStartLine = 1
        var i = 0

        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    if (c == '\n') line++
                    current.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        fields += current.toString()
                        current.clear()
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        fields += current.toString()
                        current.clear()
                        records += CsvRecord(recordStartLine, fields.toList())
                        fields.clear()
                        line++
                        recordStartLine = line
                    }
                    '\n' -> {
                        fields += current.toString()
                        current.clear()
                        records += CsvRecord(recordStartLine, fields.toList())
                        fields.clear()
                        line++
                        recordStartLine = line
                    }
                    else -> current.append(c)
                }
            }
            i++
        }

        if (current.isNotEmpty() || fields.isNotEmpty()) {
            fields += current.toString()
            records += CsvRecord(recordStartLine, fields.toList())
        }

        return records
    }

    private fun parseDateTime(dateStr: String, timeStr: String, timeZone: TimeZone): Long? {
        val dateParts = dateStr.split("-")
        if (dateParts.size != 3) return null
        val year = dateParts[0].toIntOrNull() ?: return null
        val month = dateParts[1].toIntOrNull() ?: return null
        val day = dateParts[2].toIntOrNull() ?: return null

        val timeParts = timeStr.split(":")
        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: return null
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: return null

        return runCatching {
            DateTimeFormatter.toEpochMs(
                LocalDateTime(year, month, day, hour, minute),
                timeZone
            )
        }.getOrNull()
    }

    companion object {
        const val MAX_CSV_CHARS: Int = 5_000_000
        const val MAX_IMPORT_ROWS: Int = 20_000
        const val MAX_AMOUNT_MINOR: Long = 1_000_000_000_000_000L
        const val MAX_NAME_LENGTH: Int = 100
        const val MAX_NOTE_LENGTH: Int = 500
    }
}
