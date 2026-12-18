package com.mealplanner.app.ui.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

object DateFormatting {
    private val german = Locale.GERMAN
    private val shortMonthFormatter = DateTimeFormatter.ofPattern("d. MMM", german)
    private val dayNumberFormatter = DateTimeFormatter.ofPattern("d.", german)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, d. MMMM", german)
    private val shortDayNameFormatter = DateTimeFormatter.ofPattern("EE", german)
    private val fullDayNameFormatter = DateTimeFormatter.ofPattern("EEEE", german)

    fun shortWeekday(date: LocalDate): String =
        date.format(shortDayNameFormatter).replace(".", "").take(2)

    fun fullWeekday(date: LocalDate): String =
        date.format(fullDayNameFormatter)

    fun fullDate(date: LocalDate): String =
        date.format(fullDateFormatter)

    fun shortDayWithDate(date: LocalDate): String =
        "${fullWeekday(date)} · ${date.format(shortMonthFormatter)}"

    fun weekNumber(date: LocalDate): Int =
        date.get(WeekFields.ISO.weekOfWeekBasedYear())

    fun weekRangeLabel(weekStart: LocalDate): String {
        val weekEnd = weekStart.plusDays(6)
        val kw = weekNumber(weekStart)
        val startPart = if (weekStart.month == weekEnd.month) {
            weekStart.format(dayNumberFormatter)
        } else {
            weekStart.format(shortMonthFormatter)
        }
        val endPart = weekEnd.format(shortMonthFormatter)
        return "KW $kw · $startPart – $endPart"
    }

    fun relativeLastEaten(lastEatenDate: LocalDate?, today: LocalDate = LocalDate.now()): String {
        if (lastEatenDate == null) return "Noch nie"
        val days = ChronoUnit.DAYS.between(lastEatenDate, today)
        return when {
            days < 0 -> "Geplant"
            days == 0L -> "Heute"
            days == 1L -> "Gestern"
            else -> "Vor $days Tagen"
        }
    }
}
