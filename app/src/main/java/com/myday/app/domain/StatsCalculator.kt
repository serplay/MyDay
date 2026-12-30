package com.myday.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class LoggedDay(val date: LocalDate, val categoryId: Long)

/** All statistics for one tracker and year. A day with two categories counts once for each. */
class StatsCalculator(private val entries: List<LoggedDay>) {
    val total: Int get() = entries.size

    fun count(categoryId: Long): Int = entries.count { it.categoryId == categoryId }

    /** Share of all logged entries (not of all days in the year), 0..100. */
    fun percent(categoryId: Long): Double =
        if (entries.isEmpty()) 0.0 else count(categoryId) * 100.0 / entries.size

    fun countOn(day: DayOfWeek, categoryId: Long): Int =
        entries.count { it.categoryId == categoryId && it.date.dayOfWeek == day }

    /** Twelve values, January first. */
    fun byMonth(categoryId: Long): List<Int> {
        val counts = IntArray(YearGrid.MONTHS)
        entries.forEach { if (it.categoryId == categoryId) counts[it.date.monthValue - 1]++ }
        return counts.toList()
    }

    companion object {
        /** Whole-number axis ticks from 0 up to at least [max], at most about ten steps. */
        fun axisTicks(max: Int): List<Int> {
            val step = generateSequence(1) { it * 10 }
                .flatMap { sequenceOf(it, it * 2, it * 5) }
                .first { it * 10 >= max }
            val steps = maxOf(4, (max + step - 1) / step)
            return (0..steps).map { it * step }
        }
    }
}
