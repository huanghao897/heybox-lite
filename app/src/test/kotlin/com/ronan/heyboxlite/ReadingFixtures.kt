package com.ronan.heyboxlite

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** No sample values are shipped with the app. Wednesday leaves the future portion of the last week empty. */
internal fun readingFixture(
    days: Int = 84,
    minutes: Int = 18,
    goal: Int = 30,
    zero: Boolean = false,
    longHistory: Boolean = false,
    sunday: Boolean = false,
): ComposeReadingStatsState {
    val zone = TimeZone.getTimeZone("Asia/Shanghai")
    val cursor = GregorianCalendar(zone).apply {
        clear()
        set(2026, Calendar.DECEMBER, if (sunday) 20 else 16, 19, 30)
    }
    val now = cursor.timeInMillis
    val values = listOf(minutes, 23, 7, 39, 3, 0, 14, 42, 1, 7, 0, 0, 17, 2, 34, 18, 4, 16, 10, 26, 0, 3)
    val dates = linkedMapOf<String, Long>()
    repeat(days.coerceAtLeast(1)) { i ->
        dates[ReadingCalendar.stamp(cursor)] = if (zero || days == 0) 0L else values[i % values.size] * READING_MINUTE
        cursor.add(Calendar.DAY_OF_MONTH, -1)
    }
    val total = dates.values.sum() + if (longHistory) 104L * 3_600_000 else 0L
    val article = total * 7 / 10
    val topics = if (total == 0L) emptyList() else listOf(
        ReadingStatsTopicInput("单机游戏", total / 3),
        ReadingStatsTopicInput("独立游戏爱好者的超长社区名称与游戏推荐分享", total / 4),
        ReadingStatsTopicInput("只狼", total / 9),
    )
    return ComposeReadingStatsMapper.map(dates.values.first(), 0, article, total - article, 0,
        LongArray(7) { dates.values.elementAtOrNull(6 - it) ?: 0L }, topics,
        now, zone, dates, dates.keys.last(), goal)
}

internal fun readingCenterFixture(post: FeedItem?, count: Int = 5, report: ComposeReadingStatsState = readingFixture()) =
    ComposeReadingCenterState(post, count, report, ComposeDetailPosition(9, 40, 8, 13), "12 分钟前")
