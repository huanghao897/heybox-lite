package com.ronan.heyboxlite

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import java.util.Calendar
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ReadingLedgerTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = context.getSharedPreferences("heybox_reading_time", Context.MODE_PRIVATE)
    private val session = SessionStore(context)
    private fun stamp(offset: Int) = ReadingCalendar.stamp(Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, offset)
    })

    @Test fun oldLedgerIsNotReplayedAndPositiveDaysAreRetainedPast84Days() {
        prefs.edit().putString("day", stamp(-1)).putLong("day_ms_" + stamp(-4), 20_000L)
            .putLong("day_ms_" + stamp(-1), 120_000L).putLong("total_article_ms", 3_600_000L)
            .putLong("topic_ms_只狼", 30_000L).apply()
        val tracker = ReadingTimeTracker(context, session)
        val first = ComposeReadingStatsMapper.map(tracker.stats(), 30)
        assertEquals(5, first.knownDays)
        assertEquals(1, first.streak)
        assertEquals(3_600_000L, tracker.totalMs())
        repeat(3) { assertEquals(first, ComposeReadingStatsMapper.map(tracker.stats(), 30)) }
        tracker.start(true, "current")
        tracker.tagTopic("只狼")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        assertEquals(120_000L, tracker.stats().todayMs())
        tracker.pause()
        tracker.pause()
        prefs.edit().putLong("day_ms_" + stamp(-100), 420_000L).apply()
        val reopened = ReadingTimeTracker(context, session).stats()
        assertEquals(3_720_000L, reopened.totalMs())
        assertEquals(150_000L, reopened.topics.single().ms)
        assertEquals("current", reopened.lastLink)
        assertEquals(420_000L, reopened.days.getValue(stamp(-100)))
        assertEquals(420_000L, ComposeReadingStatsMapper.map(reopened, 30).bestMs)
    }

    @Test fun liveAndSavedTimeCrossMidnightOnceAndAgreeWithTheCalendar() {
        val date = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 40)
            set(Calendar.MILLISECOND, 0)
        }
        val origin = android.os.SystemClock.elapsedRealtime()
        val wall = ReadingTimeTracker.WallClock {
            date.timeInMillis + (android.os.SystemClock.elapsedRealtime() - origin)
        }
        val tracker = ReadingTimeTracker(context, session, wall)
        tracker.start(false, "midnight")
        tracker.tagTopic("跨日")
        ShadowSystemClock.advanceBy(Duration.ofSeconds(70))
        val live = tracker.stats()
        assertEquals(50_000L, live.todayMs())
        assertEquals(20_000L, live.weekMs[5])
        tracker.pause()
        val saved = ReadingTimeTracker(context, session, wall).stats()
        assertArrayEquals(live.weekMs, saved.weekMs)
        assertEquals(70_000L, saved.totalPostMs)
        assertEquals(70_000L, saved.topics.single().ms)
    }

    @Test fun switchingWhileActiveKeepsReadingTimeAndLastLinkWithTheOriginalIdentity() {
        fun login(id: String) = session.saveLogin(JSONObject().put("heyboxid", id))
        login("123")
        val tracker = ReadingTimeTracker(context, session)
        tracker.start(true, "first")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        login("456")
        tracker.start(false, "second")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        tracker.pause()
        assertEquals(120_000L, tracker.totalMs())
        assertEquals("second", tracker.stats().lastLink)
        session.clearSession()
        assertEquals(0L, tracker.totalMs())
        assertTrue(tracker.stats().lastLink.isEmpty())
        login("123")
        assertEquals("first", tracker.stats().lastLink)
        assertEquals(60_000L, tracker.stats().totalArticleMs)
        assertEquals(0L, tracker.stats().totalPostMs)
    }

    @Test fun goalCanBeChangedAndDisabledWithoutChangingTheStreak() {
        assertEquals(30, session.readingGoalMinutes())
        session.setReadingGoalMinutes(45)
        assertEquals(45, SessionStore(context).readingGoalMinutes())
        session.setReadingGoalMinutes(0)
        assertEquals(0, SessionStore(context).readingGoalMinutes())
    }
}
