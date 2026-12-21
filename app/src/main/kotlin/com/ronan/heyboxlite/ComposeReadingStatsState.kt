package com.ronan.heyboxlite

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

internal const val READING_MINUTE = 60_000L

internal fun compactReadingTime(ms: Long): String {
    val minutes = ms / READING_MINUTE
    if (minutes == 0L) return if (ms > 0L) "<1 分" else "0 分"
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0L -> "$rest 分"
        rest == 0L -> "$hours 小时"
        else -> "$hours 时 $rest 分"
    }
}

internal data class ReadingStatsTopicInput(val name: String, val milliseconds: Long)

internal data class ReadingStatsDayState(
    val dateStamp: String,
    val label: String,
    val milliseconds: Long,
    val fraction: Float,
    val isToday: Boolean,
    val recorded: Boolean,
    val future: Boolean,
) {
    val level = when {
        future -> -2
        !recorded -> -1
        milliseconds == 0L -> 0
        milliseconds < 5 * READING_MINUTE -> 1
        milliseconds < 15 * READING_MINUTE -> 2
        milliseconds < 30 * READING_MINUTE -> 3
        else -> 4
    }
    val date = readingDate(dateStamp)
    val description = when {
        future -> "未来日期"
        !recorded -> "尚未记录"
        milliseconds == 0L -> "未阅读"
        else -> Format.readingDuration(milliseconds)
    }
}

internal fun readingDate(stamp: String) =
    "${stamp.substring(4, 6).toInt()} 月 ${stamp.substring(6, 8).toInt()} 日"

internal data class ReadingStatsPartState(val milliseconds: Long, val fraction: Float, val percent: Int)
internal data class ReadingStatsTopicState(val name: String, val milliseconds: Long, val fraction: Float)

internal data class ComposeReadingStatsState(
    val todayDateLabel: String,
    val todayMs: Long,
    val todayCount: Int,
    val totalMs: Long,
    val totalCount: Int,
    val weekTotalMs: Long,
    val weekAverageMs: Long,
    val weekDays: List<ReadingStatsDayState>,
    val article: ReadingStatsPartState,
    val post: ReadingStatsPartState,
    val topics: List<ReadingStatsTopicState>,
    val calendar: List<ReadingStatsDayState>,
    val todayIndex: Int,
    val readingDays: Int,
    val streak: Int,
    val longestStreak: Int,
    val bestStamp: String?,
    val bestMs: Long,
    val goalMinutes: Int,
    val insight: String,
    val since: String,
) {
    val calendarDays = calendar.count { it.milliseconds > 0 }
    val knownDays = calendar.count { it.recorded }
    val weekKnownDays = weekDays.count { it.recorded }
    val goalFraction = if (goalMinutes > 0) (todayMs.toDouble() / (goalMinutes * READING_MINUTE))
        .coerceIn(0.0, 1.0).toFloat() else 0f
}

internal object ComposeReadingStatsMapper {
    private val weekdays = listOf("日", "一", "二", "三", "四", "五", "六")

    fun map(stats: ReadingTimeTracker.Stats, goalMinutes: Int) = map(
        stats.todayMs(), stats.todayCount, stats.totalArticleMs, stats.totalPostMs, stats.totalCount,
        stats.weekMs, stats.topics.take(3).map { ReadingStatsTopicInput(it.name, it.ms) },
        stats.now, stats.zone, stats.days, stats.since, goalMinutes,
    )

    fun map(
        todayMs: Long,
        todayCount: Int,
        totalArticleMs: Long,
        totalPostMs: Long,
        totalCount: Int,
        weekMs: LongArray,
        topics: List<ReadingStatsTopicInput>,
        nowMillis: Long,
        timeZone: TimeZone,
        daily: Map<String, Long> = emptyMap(),
        recordingSince: String? = null,
        goalMinutes: Int = 30,
    ): ComposeReadingStatsState {
        val today = ReadingCalendar.local(nowMillis, timeZone)
        val todayStamp = ReadingCalendar.stamp(today)
        // Eleven complete Monday-Sunday columns followed by the current week.
        val todayIndex = 77 + (today.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val day = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12)
            add(Calendar.DAY_OF_MONTH, -todayIndex)
        }
        val durations = weekMs.map { it.coerceAtLeast(0L) }
        val weekMax = (durations.maxOrNull() ?: 0L).coerceAtLeast(1L).toDouble()
        val dates = daily.toMutableMap()
        val since = recordingSince ?: (today.clone() as Calendar).let {
            it.add(Calendar.DAY_OF_MONTH, -6)
            ReadingCalendar.stamp(it)
        }
        val calendar = List(84) { i ->
            val stamp = ReadingCalendar.stamp(day)
            val isToday = i == todayIndex
            val future = i > todayIndex
            val known = !future && stamp >= since
            val weekValue = durations.getOrNull(i - todayIndex + 6)
            val ms = if (known) (weekValue ?: dates[stamp] ?: 0L).coerceAtLeast(0) else 0L
            if (weekValue != null && known) dates[stamp] = ms
            val label = if (isToday) "今天" else weekdays[day.get(Calendar.DAY_OF_WEEK) - 1]
            day.add(Calendar.DAY_OF_MONTH, 1)
            ReadingStatsDayState(stamp, label, ms, fraction(ms, weekMax), isToday, known, future)
        }
        val week = calendar.subList(todayIndex - 6, todayIndex + 1)
        val weekTotal = sumDurations(week.map { it.milliseconds })
        val articleMs = totalArticleMs.coerceAtLeast(0L)
        val postMs = totalPostMs.coerceAtLeast(0L)
        val total = articleMs.toDouble() + postMs.toDouble()
        val article = part(articleMs, total)
        val post = part(postMs, total)
        val topicMax = (topics.maxOfOrNull { it.milliseconds } ?: 0L).coerceAtLeast(1L).toDouble()
        val read = dates.filter { (key, ms) -> key in since..todayStamp && ms > 0 }.toSortedMap()
        val best = read.maxByOrNull { it.value }
        val yesterday = calendar[todayIndex - 1].dateStamp
        var longest = 0
        var streak = 0
        var expected = ""
        var last = ""
        // Walk sparse saved days, without truncating a streak at the left edge of the chart.
        read.forEach { (stamp, ms) ->
            if (ms >= READING_MINUTE) {
                streak = if (stamp == expected) streak + 1 else 1
                longest = maxOf(longest, streak)
                last = stamp
                day.set(stamp.take(4).toInt(), stamp.substring(4, 6).toInt() - 1, stamp.takeLast(2).toInt())
                day.add(Calendar.DAY_OF_MONTH, 1)
                expected = ReadingCalendar.stamp(day)
            }
        }
        if (last != yesterday && last != todayStamp) streak = 0
        val goal = goalMinutes.coerceAtLeast(0)
        // Compare complete Monday-Sunday periods only, never today against a full day.
        val previous = calendar.subList(70, 77)
        val earlier = calendar.subList(63, 70)
        val difference = if (earlier.first().recorded) {
            sumDurations(previous.map { it.milliseconds }) - sumDurations(earlier.map { it.milliseconds })
        } else 0L
        val insight = when {
            difference >= READING_MINUTE -> "上周比前一周多读了 ${Format.readingDuration(difference)}。"
            streak >= 2 -> "你已连续阅读 $streak 天" + if (last == yesterday) "，今天读满 1 分钟就能延续。" else "。"
            goal > 0 && todayMs >= goal * READING_MINUTE -> "今天已完成 $goal 分钟的阅读目标。"
            weekTotal > 0 -> "最近 7 天里，你有 ${week.count { it.milliseconds > 0 }} 天在阅读，共读了 ${Format.readingDuration(weekTotal)}。"
            best != null -> "你读得最久的一天是${readingDate(best.key)}，读了 ${Format.readingDuration(best.value)}。"
            else -> "读满 1 分钟，就能开启连续阅读记录。"
        }
        return ComposeReadingStatsState(
            readingDate(todayStamp), todayMs.coerceAtLeast(0L), todayCount, sumDurations(listOf(articleMs, postMs)),
            totalCount, weekTotal, weekTotal / week.count { it.recorded }.coerceAtLeast(1), week,
            article, if (total > 0) post.copy(percent = 100 - article.percent) else post,
            topics.take(3).map {
                val ms = it.milliseconds.coerceAtLeast(0L)
                ReadingStatsTopicState(it.name, ms, fraction(ms, topicMax))
            },
            calendar, todayIndex, read.size, streak, longest, best?.key, best?.value ?: 0L, goal, insight, since,
        )
    }

    private fun fraction(ms: Long, total: Double): Float =
        if (total <= 0.0) 0f else (ms.toDouble() / total).coerceIn(0.0, 1.0).toFloat()

    private fun part(ms: Long, total: Double): ReadingStatsPartState {
        val ratio = fraction(ms, total)
        return ReadingStatsPartState(ms, ratio, (ratio * 100).roundToInt())
    }

    private fun sumDurations(values: List<Long>) =
        values.fold(0L) { total, value -> total + value.coerceAtMost(Long.MAX_VALUE - total) }
}
