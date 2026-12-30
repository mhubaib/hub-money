package com.hubmoney.app.core.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

object DateTimeFormatter {
    private val monthNamesShort = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val monthNamesFull = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    val defaultTimeZone: TimeZone
        get() = TimeZone.currentSystemDefault()

    fun toLocalDateTime(epochMs: Long, timeZone: TimeZone = defaultTimeZone): LocalDateTime =
        Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone)

    fun toEpochMs(dateTime: LocalDateTime, timeZone: TimeZone = defaultTimeZone): Long =
        dateTime.toInstant(timeZone).toEpochMilliseconds()

    fun formatDateShort(epochMs: Long, timeZone: TimeZone = defaultTimeZone): String {
        val dt = toLocalDateTime(epochMs, timeZone)
        return "${dt.day} ${monthNamesShort[dt.month.ordinal]} ${dt.year}"
    }

    fun formatDateLong(date: LocalDate): String =
        "${date.day} ${monthNamesFull[date.month.ordinal]} ${date.year}"

    fun formatTime(epochMs: Long, timeZone: TimeZone = defaultTimeZone): String {
        val dt = toLocalDateTime(epochMs, timeZone)
        return "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
    }

    fun formatMonthYear(year: Int, month: Int): String =
        "${monthNamesFull[(month - 1).coerceIn(0, 11)]} $year"

    fun formatIsoDate(epochMs: Long, timeZone: TimeZone = defaultTimeZone): String {
        val dt = toLocalDateTime(epochMs, timeZone)
        val m = (dt.month.ordinal + 1).toString().padStart(2, '0')
        val d = dt.day.toString().padStart(2, '0')
        return "${dt.year}-$m-$d"
    }

    fun formatTimePair(hour: Int, minute: Int): String =
        "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    fun monthRangeEpochMs(year: Int, month: Int, timeZone: TimeZone = defaultTimeZone): Pair<Long, Long> {
        val start = LocalDate(year, month, 1).atStartOfDayIn(timeZone).toEpochMilliseconds()
        val (nextYear, nextMonth) = if (month == 12) (year + 1) to 1 else year to (month + 1)
        val end = LocalDate(nextYear, nextMonth, 1).atStartOfDayIn(timeZone).toEpochMilliseconds()
        return start to end
    }

    fun currentYearMonth(timeZone: TimeZone = defaultTimeZone): Pair<Int, Int> {
        val dt = toLocalDateTime(currentEpochMs(), timeZone)
        return dt.year to (dt.month.ordinal + 1)
    }

    fun formatFileTimestamp(epochMs: Long, timeZone: TimeZone = defaultTimeZone): String {
        val dt = toLocalDateTime(epochMs, timeZone)
        val m = (dt.month.ordinal + 1).toString().padStart(2, '0')
        val d = dt.day.toString().padStart(2, '0')
        val h = dt.hour.toString().padStart(2, '0')
        val min = dt.minute.toString().padStart(2, '0')
        return "${dt.year}$m${d}_$h$min"
    }

    fun previousMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month == 1) (year - 1) to 12 else year to (month - 1)

    fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month == 12) (year + 1) to 1 else year to (month + 1)
}
