package com.losingsanity.serplay

import com.losingsanity.serplay.reminder.nextOccurrence
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.time.ZonedDateTime

class ReminderTest {
    private fun next(now: String, time: String) =
        nextOccurrence(ZonedDateTime.parse(now), LocalTime.parse(time)).toOffsetDateTime().toString()

    @Test fun laterTodayOrTomorrow() {
        assertEquals("2026-12-30T20:00+01:00", next("2026-12-30T19:59:00+01:00[Europe/Warsaw]", "20:00"))
        assertEquals("2026-12-31T20:00+01:00", next("2026-12-30T20:00:00+01:00[Europe/Warsaw]", "20:00"))
        assertEquals("2027-01-01T00:00+01:00", next("2026-12-31T23:59:00+01:00[Europe/Warsaw]", "00:00"))
    }

    @Test fun keepsLocalTimeAcrossDaylightSaving() {
        assertEquals("2026-03-29T20:00+02:00", next("2026-03-28T21:00:00+01:00[Europe/Warsaw]", "20:00"))
    }
}
