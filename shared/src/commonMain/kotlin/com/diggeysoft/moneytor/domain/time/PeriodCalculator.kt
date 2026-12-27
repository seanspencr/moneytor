package com.diggeysoft.moneytor.domain.time

import com.diggeysoft.moneytor.domain.model.TrackingInterval
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToLong
import kotlin.time.Instant

data class PeriodWindow(
    val interval: TrackingInterval,
    val periodKey: String,
    val label: String,
    val shortLabel: String,
    val startEpochMs: Long,
    val endExclusiveEpochMs: Long,
    val startDate: LocalDate,
    val endInclusiveDate: LocalDate,
) {
    fun contains(epochMs: Long): Boolean =
        epochMs >= startEpochMs && epochMs < endExclusiveEpochMs
}

object PeriodCalculator {
    private val monthShortNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des",
    )

    private val monthFullNames = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

    fun periodForEpoch(
        interval: TrackingInterval,
        epochMs: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): PeriodWindow {
        val date = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone).date
        return periodForDate(interval, date, timeZone)
    }

    fun periodForDate(
        interval: TrackingInterval,
        date: LocalDate,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): PeriodWindow = when (interval) {
        TrackingInterval.WEEKLY -> {
            val daysFromMonday = date.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
            val start = date.minus(DatePeriod(days = daysFromMonday))
            val endExclusiveDate = start.plus(DatePeriod(days = 7))
            val endInclusive = start.plus(DatePeriod(days = 6))
            val (isoYear, isoWeek) = isoWeekYearAndNumber(start)
            val key = "$isoYear-W${isoWeek.toString().padStart(2, '0')}"
            val label = formatWeekRange(start, endInclusive)
            val shortLabel = "${start.day} ${monthShortNames[start.month.number - 1]}"
            PeriodWindow(
                interval = TrackingInterval.WEEKLY,
                periodKey = key,
                label = label,
                shortLabel = shortLabel,
                startEpochMs = start.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                endExclusiveEpochMs = endExclusiveDate.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                startDate = start,
                endInclusiveDate = endInclusive,
            )
        }

        TrackingInterval.MONTHLY -> {
            val start = LocalDate(date.year, date.month, 1)
            val endExclusiveDate = start.plus(DatePeriod(months = 1))
            val endInclusive = endExclusiveDate.minus(DatePeriod(days = 1))
            val monthNum = start.month.number
            val key = "${start.year}-${monthNum.toString().padStart(2, '0')}"
            val label = "${monthFullNames[monthNum - 1]} ${start.year}"
            val shortLabel = monthShortNames[monthNum - 1]
            PeriodWindow(
                interval = TrackingInterval.MONTHLY,
                periodKey = key,
                label = label,
                shortLabel = shortLabel,
                startEpochMs = start.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                endExclusiveEpochMs = endExclusiveDate.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                startDate = start,
                endInclusiveDate = endInclusive,
            )
        }

        TrackingInterval.YEARLY -> {
            val start = LocalDate(date.year, 1, 1)
            val endExclusiveDate = LocalDate(date.year + 1, 1, 1)
            val endInclusive = LocalDate(date.year, 12, 31)
            val key = "${start.year}"
            PeriodWindow(
                interval = TrackingInterval.YEARLY,
                periodKey = key,
                label = "Tahun ${start.year}",
                shortLabel = "${start.year}",
                startEpochMs = start.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                endExclusiveEpochMs = endExclusiveDate.atStartOfDayIn(timeZone).toEpochMilliseconds(),
                startDate = start,
                endInclusiveDate = endInclusive,
            )
        }
    }

    fun shift(
        window: PeriodWindow,
        delta: Int,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): PeriodWindow {
        if (delta == 0) return window
        val targetDate = when (window.interval) {
            TrackingInterval.WEEKLY -> window.startDate.plus(DatePeriod(days = delta * 7))
            TrackingInterval.MONTHLY -> window.startDate.plus(DatePeriod(months = delta))
            TrackingInterval.YEARLY -> window.startDate.plus(DatePeriod(years = delta))
        }
        return periodForDate(window.interval, targetDate, timeZone)
    }

    fun recentPeriods(
        anchor: PeriodWindow,
        count: Int = defaultTrendCount(anchor.interval),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<PeriodWindow> {
        val safeCount = count.coerceAtLeast(1)
        return (-(safeCount - 1)..0).map { offset -> shift(anchor, offset, timeZone) }
    }

    fun defaultTrendCount(interval: TrackingInterval): Int = when (interval) {
        TrackingInterval.WEEKLY -> 6
        TrackingInterval.MONTHLY -> 6
        TrackingInterval.YEARLY -> 4
    }

    /**
     * Suggests a prorated budget amount when switching between tracking intervals.
     */
    fun prorateBudget(
        amountMinor: Long,
        from: TrackingInterval,
        to: TrackingInterval,
    ): Long {
        if (amountMinor <= 0L || from == to) return amountMinor
        val annualEquivalent = when (from) {
            TrackingInterval.WEEKLY -> amountMinor * 52.0
            TrackingInterval.MONTHLY -> amountMinor * 12.0
            TrackingInterval.YEARLY -> amountMinor.toDouble()
        }
        val converted = when (to) {
            TrackingInterval.WEEKLY -> annualEquivalent / 52.0
            TrackingInterval.MONTHLY -> annualEquivalent / 12.0
            TrackingInterval.YEARLY -> annualEquivalent
        }
        return converted.roundToLong().coerceAtLeast(0L)
    }

    fun formatDateLabel(
        epochMs: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val date = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone).date
        return "${date.day} ${monthShortNames[date.month.number - 1]} ${date.year}"
    }

    fun formatTimeLabel(
        epochMs: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone)
        val hh = dt.hour.toString().padStart(2, '0')
        val mm = dt.minute.toString().padStart(2, '0')
        return "$hh:$mm"
    }

    fun formatIsoDate(
        epochMs: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val d = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone).date
        return "${d.year}-${d.month.number.toString().padStart(2, '0')}-${d.day.toString().padStart(2, '0')}"
    }

    private fun formatWeekRange(start: LocalDate, end: LocalDate): String {
        val startMonth = monthShortNames[start.month.number - 1]
        val endMonth = monthShortNames[end.month.number - 1]
        return if (start.year == end.year && start.month == end.month) {
            "${start.day} – ${end.day} $endMonth ${end.year}"
        } else if (start.year == end.year) {
            "${start.day} $startMonth – ${end.day} $endMonth ${end.year}"
        } else {
            "${start.day} $startMonth ${start.year} – ${end.day} $endMonth ${end.year}"
        }
    }

    /**
     * Computes ISO-8601 week-based year and week number (1..53).
     * The Thursday of the week determines the ISO week-year.
     */
    private fun isoWeekYearAndNumber(mondayOfWeek: LocalDate): Pair<Int, Int> {
        val thursday = mondayOfWeek.plus(DatePeriod(days = 3))
        val isoYear = thursday.year
        val jan4 = LocalDate(isoYear, 1, 4)
        val jan4Offset = jan4.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
        val firstMondayOfIsoYear = jan4.minus(DatePeriod(days = jan4Offset))
        val daysBetween = (mondayOfWeek.toEpochDays() - firstMondayOfIsoYear.toEpochDays()).toInt()
        val weekNumber = (daysBetween / 7) + 1
        return isoYear to weekNumber
    }
}
