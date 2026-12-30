package com.losingsanity.serplay

import com.losingsanity.serplay.domain.GoalProgress
import com.losingsanity.serplay.domain.GridGeometry
import com.losingsanity.serplay.domain.LoggedDay
import com.losingsanity.serplay.domain.StatsCalculator
import com.losingsanity.serplay.domain.Templates
import com.losingsanity.serplay.domain.YearGrid
import com.losingsanity.serplay.domain.sliceAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DomainTest {
    private fun cells(year: Int) = (1..12).sumOf { m -> (1..31).count { YearGrid.dateAt(year, m, it) != null } }

    @Test fun gridHasOneCellPerDay() {
        assertEquals(365, cells(2026))
        assertEquals(366, cells(2024))
        assertEquals(365, cells(2100))
        assertNull(YearGrid.dateAt(2026, 2, 29))
        assertEquals(LocalDate.of(2024, 2, 29), YearGrid.dateAt(2024, 2, 29))
        assertNull(YearGrid.dateAt(2026, 4, 31))
    }

    @Test fun everyDrawnCellIsHitAtItsCentre() {
        val g = GridGeometry(width = 700f, labelWidth = 40f, headerHeight = 50f)
        for (m in 1..12) for (d in 1..31) {
            assertEquals(YearGrid.dateAt(2026, m, d), g.dateAt(g.left(m) + g.cell / 2, g.top(d) + g.cell / 2, 2026))
        }
        assertNull(g.dateAt(10f, 100f, 2026))
        assertNull(g.dateAt(100f, 10f, 2026))
        assertNull(g.dateAt(701f, 100f, 2026))
        assertNull(g.dateAt(100f, g.height + 1, 2026))
    }

    @Test fun widgetShowsFiveDaysEndingToday() {
        assertEquals(21..25, YearGrid.widgetDays(LocalDate.of(2026, 11, 25)))
        assertEquals(1..5, YearGrid.widgetDays(LocalDate.of(2026, 11, 2)))
        assertEquals(27..31, YearGrid.widgetDays(LocalDate.of(2026, 12, 31)))
        assertEquals(7..12, YearGrid.widgetMonths(LocalDate.of(2026, 11, 25), 6))
        assertEquals(1..6, YearGrid.widgetMonths(LocalDate.of(2026, 6, 30), 6))
        assertEquals(1..12, YearGrid.widgetMonths(LocalDate.of(2026, 6, 30), 12))
    }

    @Test fun percentagesMatchRunningLogReference() {
        val counts = mapOf(1L to 11, 2L to 5, 3L to 24, 4L to 17, 5L to 18, 6L to 287)
        var day = LocalDate.of(2025, 1, 1)
        val entries = counts.flatMap { (id, n) -> List(n) { LoggedDay(day, id).also { day = day.plusDays(1) } } }
        val stats = StatsCalculator(entries)
        assertEquals(362, stats.total)
        val expected = mapOf(1L to 3.04, 2L to 1.38, 3L to 6.63, 4L to 4.70, 5L to 4.97, 6L to 79.28)
        expected.forEach { (id, percent) -> assertEquals(percent, stats.percent(id), 0.005) }
    }

    @Test fun splitDayCountsForEachCategory() {
        val monday = LocalDate.of(2026, 6, 1)
        val stats = StatsCalculator(listOf(LoggedDay(monday, 1), LoggedDay(monday, 2), LoggedDay(monday.plusDays(1), 1)))
        assertEquals(2, stats.count(1))
        assertEquals(1, stats.countOn(DayOfWeek.MONDAY, 1))
        assertEquals(1, stats.countOn(DayOfWeek.MONDAY, 2))
        assertEquals(listOf(0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0), stats.byMonth(1))
        assertEquals(0.0, StatsCalculator(emptyList()).percent(1), 0.0)
    }

    @Test fun axisTicksCoverTheMaximum() {
        for (max in 0..400) {
            val ticks = StatsCalculator.axisTicks(max)
            assertEquals(0, ticks.first())
            assertTrue(ticks.last() >= max)
            assertTrue(ticks.size in 5..11)
        }
    }

    @Test fun tappedSliceMatchesTheDrawnOne() {
        val values = listOf(1, 1, 2) // quarter, quarter, half, clockwise from the top
        assertEquals(0, sliceAt(5f, -5f, 2f, 10f, values))
        assertEquals(1, sliceAt(5f, 5f, 2f, 10f, values))
        assertEquals(2, sliceAt(-5f, 5f, 2f, 10f, values))
        assertEquals(2, sliceAt(-5f, -5f, 2f, 10f, values))
        assertNull(sliceAt(0f, 1f, 2f, 10f, values))
        assertNull(sliceAt(9f, 9f, 2f, 10f, values))
        assertNull(sliceAt(5f, 5f, 2f, 10f, emptyList()))
    }

    @Test fun goalCountsDaysInItsYearOnly() {
        val entries = listOf(
            LoggedDay(LocalDate.of(2025, 12, 31), 1),
            LoggedDay(LocalDate.of(2026, 1, 1), 1),
            LoggedDay(LocalDate.of(2026, 1, 2), 1),
            LoggedDay(LocalDate.of(2026, 1, 2), 2),
        )
        val progress = GoalProgress.of(entries, categoryId = 1, year = 2026, target = 4)
        assertEquals(2, progress.done)
        assertEquals(0.5f, progress.fraction, 0f)
        assertFalse(progress.reached)
        val over = GoalProgress(done = 23, target = 20)
        assertTrue(over.reached)
        assertEquals(1f, over.fraction, 0f)
    }

    @Test fun templatesAreComplete() {
        assertEquals(11, Templates.all.size)
        assertEquals(11, Templates.all.map { it.id }.toSet().size)
        Templates.all.forEach { t ->
            assertTrue(t.categories.isNotEmpty())
            assertEquals(t.id, t.categories.size, t.categories.map { it.color }.toSet().size)
        }
    }
}
