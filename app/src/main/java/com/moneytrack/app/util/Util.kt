package com.moneytrack.app.util

import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object Dates {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val labelFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

    fun startOfDay(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    fun endOfDay(d: LocalDate): Long = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    fun toDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun toTime(ms: Long): LocalTime = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime()
    fun millis(d: LocalDate, t: LocalTime): Long =
        LocalDateTime.of(d, t).atZone(zone).toInstant().toEpochMilli()

    /** Week = Monday..Sunday. (Make this a setting later if you prefer Sat/Sun start.) */
    fun weekRange(d: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val start = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return startOfDay(start) to endOfDay(start.plusDays(6))
    }

    fun monthRange(ym: YearMonth) = startOfDay(ym.atDay(1)) to endOfDay(ym.atEndOfMonth())
    fun yearRange(y: Int) = startOfDay(LocalDate.of(y, 1, 1)) to endOfDay(LocalDate.of(y, 12, 31))

    fun label(ms: Long): String = labelFmt.format(toDate(ms))
    fun monthTitle(ym: YearMonth): String =
        ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}

object Fmt {
    fun money(v: Double, cur: String): String {
        val s = if (v % 1.0 == 0.0) String.format(Locale.US, "%,.0f", v)
        else String.format(Locale.US, "%,.2f", v)
        return cur + s
    }

    fun compact(v: Double): String = when {
        v >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000)
        v >= 1000 -> String.format(Locale.US, "%.1fk", v / 1000)
        else -> String.format(Locale.US, "%.0f", v)
    }

    /** Accepts "250", "1,250.50" and shorthand like "3k" (=3000). */
    fun parse(input: String): Double? {
        val s = input.replace(",", "").trim().lowercase()
        if (s.isEmpty()) return null
        return if (s.endsWith("k")) s.dropLast(1).toDoubleOrNull()?.times(1000) else s.toDoubleOrNull()
    }
}
