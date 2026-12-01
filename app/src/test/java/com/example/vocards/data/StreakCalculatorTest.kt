package com.example.vocards.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StreakCalculatorTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2025, 3, 30) // DST starts this day in Europe/Berlin

    private fun millisAt(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun calc(last: Long, streak: Int) = StreakCalculator.calculate(last, streak, zone, today)

    @Test
    fun neverStudied_startsAtOne() {
        assertEquals(1, calc(0L, 0))
    }

    @Test
    fun sameDay_keepsStreak() {
        assertEquals(5, calc(millisAt(today, 8), 5))
    }

    @Test
    fun sameDay_withZeroStreak_isAtLeastOne() {
        assertEquals(1, calc(millisAt(today, 8), 0))
    }

    @Test
    fun yesterday_incrementsStreak() {
        assertEquals(6, calc(millisAt(today.minusDays(1)), 5))
    }

    @Test
    fun yesterdayLateNight_acrossDst_incrementsStreak() {
        // 23:30 the day before a 23-hour DST day: +24h would have skipped past "today"
        val lastMillis = today.minusDays(1).atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(4, calc(lastMillis, 3))
    }

    @Test
    fun twoDaysAgo_resetsToOne() {
        assertEquals(1, calc(millisAt(today.minusDays(2)), 9))
    }

    @Test
    fun longGap_resetsToOne() {
        assertEquals(1, calc(millisAt(today.minusDays(60)), 20))
    }

    @Test
    fun lastStudyInFuture_keepsStreak() {
        assertEquals(4, calc(millisAt(today.plusDays(1)), 4))
    }
}
