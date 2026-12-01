package com.example.vocards.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Pure, DST-safe study-streak logic (compares calendar days, not 24h windows). */
object StreakCalculator {

    fun calculate(
        lastStudyMillis: Long,
        currentStreak: Int,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone)
    ): Int {
        if (lastStudyMillis <= 0L) return 1
        val lastDay = Instant.ofEpochMilli(lastStudyMillis).atZone(zone).toLocalDate()
        val daysBetween = ChronoUnit.DAYS.between(lastDay, today)
        return when {
            daysBetween <= 0L -> maxOf(currentStreak, 1) // same day (or clock moved back)
            daysBetween == 1L -> currentStreak + 1
            else -> 1
        }
    }
}
