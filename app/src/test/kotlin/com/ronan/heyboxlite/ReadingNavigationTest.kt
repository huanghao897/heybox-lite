package com.ronan.heyboxlite

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.test.*
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Use the app's real route stack, swipe container, rotary dispatch, position store and IO controller. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w204dp-h204dp-round-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ReadingNavigationTest : ComposeRoundLayoutHarness() {
    private lateinit var host: ComposeAppHost
    private val previousMotion = Motions.level()

    @Before fun setup() {
        val services = layoutServices()
        val activity = services.activity
        TutorialTopic.entries.forEach(TutorialStore(activity)::complete)
        val session = services.session
        session.setRememberDetailScroll(true)
        session.setShellBackSwipe(true)
        val item = FeedItem.from(JSONObject().put("linkid", "saved").put("title", "返回正文"))
        services.cache.rememberRecent(item)
        services.reading.start(true, item.id)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(12))
        services.reading.pause()
        ComposeDetailPosition.save(activity, session.userId(), item.id, ComposeDetailPosition(4, 3, 3, 14))
        compose.runOnUiThread {
            Motions.setLevel(MotionLevel.OFF)
            val parent = FrameLayout(activity)
            val callbacks = object : ComposeAppCallbacks by ComposeCommentActionsTestFixtures.RecordingCallbacks() {
                override fun backTo(route: String) = host.setRoute(route)
                override fun openDetail(item: FeedItem) {
                    host.showDetailLoading(item)
                    host.navigation.detail.value = host.navigation.detail.value!!.copy(
                        content = (1..14).map { RichContent.Block.text("正文段落 $it · 阅读位置应当保存") },
                        body = JSONObject(), loading = false, refreshPending = false,
                    )
                }
            }
            host = ComposeAppHost(compose.activity, parent, session, services.api, services.cache,
                Handler(Looper.getMainLooper()), services.reading, null, ThemeTokens.of(true, 0, 0),
                true, .9f, 1f, callbacks, ComposeToast {})
            host.setRoute("reading_center")
            activity.setContentView(parent)
            compose.activity.onBackPressedDispatcher.addCallback(compose.activity, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() { host.handleBack() }
            })
        }
        compose.waitUntil(10_000) { host.readingCenter.state.value != null }
        compose.waitForIdle()
    }

    @After fun dispose() {
        if (::host.isInitialized) compose.runOnUiThread { host.close() }
        Motions.setLevel(previousMotion)
    }

    @Test fun resumeReadsTheSavedBodyAnchorThenReturnsToTheSameCenterPosition() {
        repeat(2) { attempt ->
            val card = compose.onNodeWithTag("reading-resume").performScrollTo()
            val before = card.fetchSemanticsNode().positionInRoot.y
            card.performClick()
            compose.onNodeWithTag("compose-detail-list").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals("saved", host.currentDetailItem()?.id)
                assertEquals(if (attempt == 0) 4 else 7, host.listState("detail").firstVisibleItemIndex)
            }
            compose.onNodeWithTag("compose-detail-list").performScrollToIndex(7)
            pressHostBack()
            compose.waitUntil(10_000) { !host.readingCenter.loading.value }
            compose.runOnIdle {
                assertEquals("reading_center", host.currentRoute())
                val progress = host.readingCenter.state.value!!.position
                assertEquals(7, progress.index)
                assertEquals(6, progress.passed)
                assertEquals(14, progress.rows)
            }
            assertEquals(before, compose.onNodeWithTag("reading-resume").fetchSemanticsNode().positionInRoot.y, 1f)
        }
    }

    @Test fun crownOnlySelectsDatesInsideCalendarAndSwipeRestoresTheStatsOffset() {
        compose.onNodeWithTag("reading-overview").performClick()
        val card = compose.onNodeWithTag("reading-calendar")
        val original = card.fetchSemanticsNode().positionInRoot.y
        compose.runOnIdle { assertTrue(host.scrollRotary(96)) }
        compose.waitForIdle()
        val scrolled = card.fetchSemanticsNode().positionInRoot.y
        assertTrue(scrolled < original)
        card.performClick()
        compose.runOnIdle {
            assertEquals("reading_day", host.currentRoute())
            host.scrollRotary(20)
            host.scrollRotary(20)
            assertEquals(2, host.readingCenter.daysAgo)
            host.scrollRotary(-30)
            assertEquals(1, host.readingCenter.daysAgo)
        }
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals("reading_stats", host.currentRoute()) }
        assertEquals(scrolled, card.fetchSemanticsNode().positionInRoot.y, 1f)
        compose.runOnIdle { host.scrollRotary(60) }
        assertTrue(card.fetchSemanticsNode().positionInRoot.y < scrolled)
        card.performClick()
        compose.runOnIdle { assertEquals(0, host.readingCenter.daysAgo) }
        pressHostBack()
        pressHostBack()
        compose.onNodeWithTag("reading-overview").assertIsDisplayed()
    }
}
