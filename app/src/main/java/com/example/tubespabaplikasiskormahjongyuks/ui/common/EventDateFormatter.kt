package com.example.tubespabaplikasiskormahjongyuks.ui.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Utilitas standarisasi tanggal pertandingan Mahjongyuks dalam format Indonesia ("dd MMM yyyy",
 * contoh: "10 Jan 2027"). Kompatibel langsung dengan MaterialDatePicker yang memakai milidetik UTC.
 */
object EventDateFormatter {

    private val MONTHS_SHORT_ID = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des",
    )

    private val MONTHS_FULL_ID = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

    fun formatUtcMillis(utcMillis: Long): String {
        val localDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return formatLocalDate(localDate)
    }

    fun formatLocalDate(date: LocalDate): String {
        val day = date.dayOfMonth.toString().padStart(2, '0')
        val month = MONTHS_SHORT_ID[date.monthValue - 1]
        return "$day $month ${date.year}"
    }

    fun parseToUtcMillisOrNull(raw: String): Long? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null

        // Dukungan format ISO yyyy-MM-dd jika ada data lama
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleaned)) {
            return runCatching {
                LocalDate.parse(cleaned)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }

        // Dukungan format standar "dd MMM yyyy" atau "d MMMM yyyy"
        val parts = cleaned.split(Regex("\\s+"))
        if (parts.size != 3) return null

        val day = parts[0].toIntOrNull() ?: return null
        val monthToken = parts[1].trimEnd('.', ',')
        val shortIdx = MONTHS_SHORT_ID.indexOfFirst { it.equals(monthToken, ignoreCase = true) }
        val fullIdx = MONTHS_FULL_ID.indexOfFirst { it.equals(monthToken, ignoreCase = true) }
        val monthNumber = when {
            shortIdx >= 0 -> shortIdx + 1
            fullIdx >= 0 -> fullIdx + 1
            else -> return null
        }
        val year = parts[2].toIntOrNull() ?: return null
        if (year !in 2000..2100) return null

        return runCatching {
            LocalDate.of(year, monthNumber, day)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }

    fun normalizeOrNull(raw: String): String? {
        val millis = parseToUtcMillisOrNull(raw) ?: return null
        return formatUtcMillis(millis)
    }

    private val TIME_24H_REGEX = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

    fun formatTime24h(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23).toString().padStart(2, '0')
        val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
        return "$h:$m"
    }

    fun parseTimeMinutesOrNull(raw: String): Int? {
        val match = TIME_24H_REGEX.matchEntire(raw.trim()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return hour * 60 + minute
    }

    fun parseHourMinuteOrDefault(
        raw: String,
        defaultHour: Int,
        defaultMinute: Int,
    ): Pair<Int, Int> {
        val match = TIME_24H_REGEX.matchEntire(raw.trim())
            ?: return defaultHour to defaultMinute
        return match.groupValues[1].toInt() to match.groupValues[2].toInt()
    }

    fun isValidTimeRange(startTime: String, endTime: String): Boolean {
        val start = parseTimeMinutesOrNull(startTime) ?: return false
        val end = parseTimeMinutesOrNull(endTime) ?: return false
        return end > start
    }
}
