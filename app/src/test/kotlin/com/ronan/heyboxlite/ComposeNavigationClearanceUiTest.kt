package com.ronan.heyboxlite

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w240dp-h320dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ComposeNavigationClearanceUiTest : ComposeRoundLayoutHarness() {
    @Test fun squareFeedFooterCanScrollAboveTheEnlargedIsland() = verifyClearance(profile = false)
    @Test fun squareProfileSettingsCanScrollAboveTheEnlargedIsland() = verifyClearance(profile = true)

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun round192FeedFooterStaysReachable() = verifyClearance(profile = false)

    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun round227ProfileSettingsStaysReachable() = verifyClearance(profile = true)

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun roundMinimumUiFeedStillClearsTheIsland() = verifyClearance(profile = false, uiPercent = 50)

    @Test fun squareMinimumUiProfileStillClearsTheIsland() = verifyClearance(profile = true, uiPercent = 50)

    @Test fun rectangleDockOnlyCoversItsOwnSurface() = verifyFloatingDock()

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun roundDockOnlyCoversItsOwnSurface() = verifyFloatingDock()

    private fun verifyFloatingDock() {
        val services = layoutServices()
        val tokens = ThemeTokens.of(true, 0, 0)
        var taps = 0
        val ink = Color(0xFF7C5462)
        showLayout(services) {
            WatchPage("", null, withBottomNavigation = true) {
                Box(Modifier.fillMaxWidth().height(450.dp).background(ink).clickable { taps++ })
            }
        }
        val activity = compose.activity
        val dock = compose.runOnIdle {
            val parent = activity.findViewById<FrameLayout>(android.R.id.content)
            BottomNavigationController(activity, services.session, tokens,
                services.theme.roundScreen, parent).apply {
                addItem("首页", "feed", R.drawable.ic_nav_home) {}
                addItem("我的", "profile", R.drawable.ic_nav_profile) {}
                select("profile")
                setVisible(true, false, false)
            }.view
        }
        compose.waitForIdle()
        compose.runOnIdle {
            val window = activity.window.decorView
            val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
            try {
                window.draw(Canvas(bitmap))
                val location = IntArray(2).also(dock::getLocationInWindow)
                val y = location[1] + dock.height / 2
                assertEquals("The content must not bleed through the inactive tab", tokens.dockSurface(),
                    bitmap.getPixel(location[0] + 4, y))
                for (x in listOf(location[0] - 5, location[0] + dock.width + 5)) {
                    assertEquals("No full-width dock scrim or reserved strip", ink.toArgb(), bitmap.getPixel(x, y))
                    val now = SystemClock.uptimeMillis()
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val event = MotionEvent.obtain(now, now, action, x.toFloat(), y.toFloat(), 0)
                        try { activity.dispatchTouchEvent(event) } finally { event.recycle() }
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
        compose.runOnIdle { assertEquals("Both sides of the dock must pass taps to the page", 2, taps) }
    }

    private fun verifyClearance(profile: Boolean, uiPercent: Int = 100) {
        var services = layoutServices()
        services.session.setUiScale(uiPercent)
        services = services.copy(theme = services.theme.copy(uiScale = services.session.uiScale() / 100f))
        var actions = 0
        val posts = (0..15).map { index ->
            FeedItem.from(JSONObject().put("linkid", "$index").put("title", "Post $index"))
        }
        val listState = LazyListState()
        showLayout(services) {
            if (profile) {
                ComposeProfileScreen(services, ComposeProfileState()) { actions++ }
            } else {
                ComposeFeedScreen(posts, false, false, false, services, {}, {}, { actions++ }, {},
                    { _, _ -> }, listState, observeLoadMore = false)
            }
        }
        lateinit var island: View
        compose.runOnIdle {
            val parent = compose.activity.findViewById<FrameLayout>(android.R.id.content)
            val dock = BottomNavigationController(compose.activity, services.session, ThemeTokens.of(true, 0, 0),
                services.theme.roundScreen, parent)
            dock.addItem("主页", "feed", R.drawable.ic_nav_home) {}
            dock.addItem("我的", "profile", R.drawable.ic_nav_profile) {}
            dock.select(if (profile) "profile" else "feed")
            dock.setVisible(true, false, false)
            island = parent.getChildAt(parent.childCount - 1)
        }
        val viewport = compose.onNode(hasScrollAction())
        assertEquals("Scrolling viewport must extend behind the dock",
            compose.activity.window.decorView.height.toFloat(), viewport.fetchSemanticsNode().boundsInRoot.bottom, 1f)
        viewport.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        val label = if (profile) "设置" else "上滑加载更多"
        val target = compose.onNodeWithText(label)
        compose.runOnIdle {
            val node = target.fetchSemanticsNode()
            val bottom = node.positionInWindow.y + node.size.height
            val location = IntArray(2).also(island::getLocationInWindow)
            assertTrue("$label must end above the actual native navigation island: $bottom / ${location[1]}",
                bottom < location[1])
            captureMembershipUi(compose.activity, "dock-clearance-${if (profile) "profile" else "feed"}-$uiPercent")
        }
        assertTouchable(target, label)
        target.performClick()
        compose.runOnIdle { assertEquals(1, actions) }
    }
}
