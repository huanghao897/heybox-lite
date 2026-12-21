package com.ronan.heyboxlite

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class ReadingCalendarTest {
    @Test fun actualElapsedTimeIsPartitionedAtLocalMidnightAndDst() {
        val zone = TimeZone.getTimeZone("America/New_York")
        fun at(month: Int, day: Int) = GregorianCalendar(zone).apply {
            clear()
            set(2026, month, day, 23, 59, 30)
        }.timeInMillis
        assertEquals(mapOf("20261231" to 30_000L, "20270101" to 60_000L),
            ReadingCalendar.split(at(Calendar.DECEMBER, 31), 90_000L, zone))
        for ((month, day, hours) in listOf(Triple(Calendar.MARCH, 7, 23), Triple(Calendar.OCTOBER, 31, 25))) {
            val elapsed = hours * 3_600_000L + 40_000L
            val parts = ReadingCalendar.split(at(month, day), elapsed, zone)
            assertEquals(listOf(30_000L, hours * 3_600_000L, 10_000L), parts.values.toList())
            assertEquals(elapsed, parts.values.sum())
        }
    }

    @Test fun weekColumnsAlwaysBeginOnMondayWithUnknownAndFutureKeptSeparate() {
        val state = readingFixture(7)
        assertEquals(84, state.calendar.size)
        assertEquals(4, state.calendar.count { it.future })
        assertEquals(7, state.knownDays)
        assertEquals(73, state.calendar.count { it.level == -1 })
        assertEquals(1, state.calendar.count { it.level == 0 })
        assertTrue(state.calendar.chunked(7).all { it.first().label == "一" })
        assertEquals(state.weekDays, state.calendar.filter { it.recorded })
        assertEquals(84, readingFixture(sunday = true).knownDays)
        assertEquals(1, readingFixture(1).knownDays)
        assertEquals(0, readingFixture(0).readingDays)
        assertTrue(readingFixture(zero = true).weekDays.all { it.fraction == 0f })
    }

    @Test fun levelsRespectMillisecondsAndZeroIsNotUnknown() {
        val series = longArrayOf(0, 1, 299_999, 300_000, 899_999, 900_000, 1_799_999, 1_800_000)
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3, 4), series.map {
            ReadingStatsDayState("20261216", "周三", it, 0f, false, true, false).level
        })
    }

    @Test fun streakSurvivesUntilYesterdayButNotAnEarlierGapAndIsIndependentOfGoal() {
        val data = (0..110).associate { n ->
            val date = GregorianCalendar(2026, Calendar.DECEMBER, 20)
            date.add(Calendar.DAY_OF_MONTH, -n)
            ReadingCalendar.stamp(date) to 60_000L
        }
        fun state(today: Long, yesterday: Long, goal: Int = 30) = ComposeReadingStatsMapper.map(
            today, 0, 0, 0, 0, longArrayOf(60_000, 60_000, 60_000, 60_000, 60_000, yesterday, today),
            emptyList(), GregorianCalendar(2026, Calendar.DECEMBER, 20).timeInMillis, TimeZone.getDefault(),
            data, data.keys.last(), goal)
        val beforeMinute = state(59_999, 60_000)
        assertEquals(110, beforeMinute.streak)
        assertEquals(111, beforeMinute.readingDays)
        assertEquals(111, state(60_000, 60_000, 0).longestStreak)
        assertEquals(0, state(0, 59_999).streak)
        assertEquals(1, state(60_000, 59_999).streak)
        assertEquals(1f, state(120 * READING_MINUTE, 0).goalFraction, 0f)
        assertEquals(0f, state(600_000, 0, 0).goalFraction, 0f)
        assertEquals(109, state(0, 0).longestStreak)
    }
}
