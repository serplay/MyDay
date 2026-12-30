package com.losingsanity.serplay.domain

import java.time.LocalDate
import java.time.YearMonth

/** The "year in pixels" layout: 12 month columns by 31 day rows. */
object YearGrid {
    const val MONTHS = 12
    const val DAYS = 31

    /** Date in the given cell, or null where the month is too short (e.g. 30 February). */
    fun dateAt(year: Int, month: Int, day: Int): LocalDate? {
        if (month !in 1..MONTHS || day < 1) return null
        return if (day <= YearMonth.of(year, month).lengthOfMonth()) LocalDate.of(year, month, day) else null
    }

    /** Day rows shown by a widget: [count] rows ending today, or the first rows early in a month. */
    fun widgetDays(today: LocalDate, count: Int = 5): IntRange {
        val last = maxOf(today.dayOfMonth, count)
        return (last - count + 1)..last
    }

    /** Month columns shown by a widget: the whole year, or the half of the year containing today. */
    fun widgetMonths(today: LocalDate, count: Int): IntRange = when {
        count >= MONTHS -> 1..MONTHS
        today.monthValue <= 6 -> 1..6
        else -> 7..12
    }
}

/** Pixel geometry shared by drawing and hit testing, so the two can never disagree. */
data class GridGeometry(val width: Float, val labelWidth: Float, val headerHeight: Float) {
    val pitch: Float = (width - labelWidth) / YearGrid.MONTHS
    val cell: Float = pitch * 0.82f
    val height: Float = headerHeight + pitch * YearGrid.DAYS

    fun left(month: Int): Float = labelWidth + (month - 1) * pitch + (pitch - cell) / 2
    fun top(day: Int): Float = headerHeight + (day - 1) * pitch + (pitch - cell) / 2

    fun dateAt(x: Float, y: Float, year: Int): LocalDate? {
        if (x < labelWidth || y < headerHeight || pitch <= 0f) return null
        val month = ((x - labelWidth) / pitch).toInt() + 1
        val day = ((y - headerHeight) / pitch).toInt() + 1
        return YearGrid.dateAt(year, month, day)
    }
}
