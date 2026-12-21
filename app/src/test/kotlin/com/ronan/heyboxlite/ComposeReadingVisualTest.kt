package com.ronan.heyboxlite

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ComposeReadingVisualTest : ComposeRoundLayoutHarness() {
    @Test @Config(qualifiers = "w192dp-h192dp-round-xhdpi")
    fun round192() = review("round192")

    @Test @Config(qualifiers = "w204dp-h204dp-round-xhdpi")
    fun round204() = review("round204", report = readingFixture(7, 30))

    @Test @Config(qualifiers = "w227dp-h227dp-round-xhdpi")
    fun round227Light() = review("round227", dark = false, report = readingFixture(sunday = true))

    @Test @Config(qualifiers = "w240dp-h240dp-round-xhdpi")
    fun round240Hours() = review("round240", report = readingFixture(minutes = 127, longHistory = true))

    @Test @Config(qualifiers = "w180dp-h180dp-xhdpi")
    fun square180() = review("square180", report = readingFixture(1, 8))

    @Test @Config(qualifiers = "w240dp-h320dp-xhdpi")
    fun portrait() = review("portrait")

    @Test @Config(qualifiers = "w320dp-h240dp-xhdpi")
    fun landscape() = review("landscape", dark = false, report = readingFixture(minutes = 90), accent = 0xff08784b.toInt())

    @Test @Config(qualifiers = "w160dp-h240dp-xhdpi")
    fun narrow() = review("narrow", scale = 1.35f, report = readingFixture(7, 97, longHistory = true))

    @Test @Config(qualifiers = "w192dp-h192dp-round-xhdpi")
    fun roundLarge() = review("roundLarge", scale = 1.25f, systemScale = 1.15f, report = readingFixture(minutes = 85))

    @Test @Config(qualifiers = "w204dp-h204dp-round-xhdpi")
    fun newReader() = review("new", report = readingFixture(0), hasPost = false)

    @Test @Config(qualifiers = "w192dp-h192dp-xhdpi")
    fun zeroWithGoalOff() = review("zero", report = readingFixture(84, goal = 0, zero = true), dark = false, hasPost = false)

    @Test @Config(qualifiers = "w227dp-h227dp-round-xhdpi")
    fun fullMotion() = review("motion", motion = MotionLevel.FULL)

    @Test @Config(qualifiers = "w192dp-h192dp-round-xhdpi")
    fun reducedMotion() = review("reduced", motion = MotionLevel.REDUCED)

    @Test @Config(qualifiers = "w204dp-h204dp-round-xhdpi")
    fun goalIsAdjustableFromContentSettings() {
        val services = layoutServices()
        compose.setContent {
            HeyboxComposeTheme(services.theme) {
                ComposeContentCacheScreen(services, {}, {}, {})
            }
        }
        for ((label, minutes) in listOf("45 分钟" to 45, "关闭" to 0)) {
            circleReach("每日阅读目标").performClick()
            compose.onNode(hasText(label) and hasAnyAncestor(isDialog())).performScrollTo().performClick()
            compose.runOnIdle { assertEquals(minutes, SessionStore(compose.activity).readingGoalMinutes()) }
        }
    }

    private fun review(name: String, dark: Boolean = true, scale: Float = 1f, systemScale: Float = 1f,
                       report: ComposeReadingStatsState = readingFixture(), hasPost: Boolean = true, accent: Int = 0,
                       motion: Int = MotionLevel.OFF) {
        val base = layoutServices()
        val round = base.theme.roundScreen
        val theme = composeThemeState(ThemeTokens.of(dark, 0, accent), if (round) .86f else 1f, scale, round)
            .copy(motionLevel = motion)
        val services = base.copy(theme = theme)
        val title = "从苇名城到仙峰寺，一场只狼的美术之旅" + if (scale > 1) "非常长的文章标题".repeat(12) else ""
        val post = if (hasPost) FeedItem.from(JSONObject().put("title", title).put("linkid", "a")) else null
        val state = readingCenterFixture(post, if (hasPost) 5 else 0, report)
        var page by mutableStateOf("center")
        var offset by mutableStateOf(0)
        var opened = false
        var palette by mutableStateOf(theme)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, systemScale)) {
                HeyboxComposeTheme(palette) {
                    key(page) {
                        when (page) {
                            "center" -> ComposeReadingCenterScreen(state, false, services.copy(theme = palette),
                                { opened = it.id == "a" }, { page = "stats" }, {}, {}, {})
                            "stats" -> ReadingStatsContent(report) { page = "date" }
                            "date" -> ReadingDayScreen(report, offset, { offset = it }, { page = "stats" })
                        }
                    }
                }
            }
        }
        captureScreen(name, "home", round)
        assertPaintedLabelInsideDisplay("阅读中心")
        if (post != null) {
            focus("resume")
            captureScreen(name, "resume", round)
            assertPaintedLabelInsideDisplay("继续阅读")
            compose.onNodeWithTag("reading-resume").performClick()
            assertTrue(opened)
        } else compose.onNodeWithTag("reading-resume").assertDoesNotExist()
        circleReach("历史记录")
        captureScreen(name, "actions", round)
        circleReach("阅读统计").performClick()
        captureScreen(name, "stats", round)
        focus("calendar")
        captureScreen(name, "calendar", round)
        assertControlInsideDisplay(compose.onNodeWithTag("reading-grid", useUnmergedTree = true), "12 weeks")
        compose.onNodeWithTag("reading-calendar").assertHasClickAction().performClick()
        captureScreen(name, "date", round)
        compose.onNodeWithTag("reading-prev").performClick()
        compose.runOnIdle { assertEquals(1, offset) }
        compose.onNodeWithTag("reading-next").performClick()
        compose.runOnIdle { assertEquals(0, offset) }
        circleReach("退出").performClick()
        for (section in listOf("week", "preference", "communities", "records", "insight")) {
            focus(section)
            captureScreen(name, section, round)
        }
        compose.runOnIdle {
            palette = composeThemeState(ThemeTokens.of(!dark, 0, 0), 1.1f, 1.25f, round).copy(motionLevel = MotionLevel.OFF)
            page = "center"
        }
        captureScreen(name, "switched", round)
        compose.onNodeWithTag("reading-overview").assertHasClickAction().performClick()
        compose.onNodeWithTag("reading-totals").assertIsDisplayed()
    }

    private fun focus(section: String) {
        val node = compose.onNodeWithTag("reading-$section").fetchSemanticsNode()
        val height = compose.activity.window.decorView.height
        val offset = node.positionInWindow.y + (node.size.height - height) / 2f
        compose.onNodeWithTag("watch-page-content").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, offset) }
        compose.waitForIdle()
    }

    private fun captureScreen(name: String, section: String, round: Boolean) {
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                if (round) canvas.clipPath(Path().apply {
                    addCircle(view.width / 2f, view.height / 2f, view.width / 2f, Path.Direction.CW)
                })
                view.draw(canvas)
                val file = File("build/outputs/ui-regression/reading/$name-$section.png")
                file.parentFile!!.mkdirs()
                file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
