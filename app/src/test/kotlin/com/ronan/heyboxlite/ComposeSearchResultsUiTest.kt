package com.ronan.heyboxlite

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import java.io.File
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
internal class ComposeSearchResultsUiTest : ComposeRoundLayoutHarness() {
    @Test fun rectangleResultsScrollBehindTheField() = verifyResults("rectangle")

    @Test @Config(qualifiers = "w192dp-h192dp-round-mdpi")
    fun roundResultsFillTheUpperArc() = verifyResults("round")

    @Test @Config(qualifiers = "w227dp-h227dp-round-mdpi")
    fun largeLightResultsRespectTheMeasuredField() = verifyResults("light", large = true)

    @Test fun touchScrollAndCrownReturnKeepTheFieldInPlace() {
        val services = layoutServices()
        val current = mutableStateOf(services)
        val state = LazyListState()
        val posts = sampleResults()
        showLayout(services) {
            ComposeSearchScreen("攻略", posts, false, true, current.value, {}, {}, {}, {},
                listState = state, observeLoadMore = false)
        }
        val input = compose.onNodeWithContentDescription(WATCH_SEARCH_LABEL)
        val field = input.fetchSemanticsNode().boundsInRoot
        val first = text("游戏攻略 0").fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(state.canScrollBackward) }
        assertEquals(field, input.fetchSemanticsNode().boundsInRoot)

        compose.runOnIdle {
            current.value = services.copy(theme = services.theme.copy(
                rotaryRequest = ComposeRotaryRequest(1, -10000)))
        }
        compose.waitForIdle()
        assertEquals(first, text("游戏攻略 0").fetchSemanticsNode().boundsInRoot)
        assertEquals(field, input.fetchSemanticsNode().boundsInRoot)
    }

    private fun sampleResults() = List(8) { index ->
        FeedItem.from(JSONObject().put("linkid", "post-$index").put("title", "游戏攻略 $index")
            .put("description", "探索苇名城的隐藏路线").put("user", JSONObject().put("username", "夜航星")))
    }

    private fun verifyResults(name: String, large: Boolean = false) {
        val services = layoutServices().copy(theme = theme(dark = !large, large = large))
        val posts = sampleResults()
        val opened = mutableListOf<String>()
        val query = mutableStateOf("攻略")
        val state = LazyListState()
        show(services.theme, large) {
            ComposeSearchScreen(query.value, posts, false, true, services, { query.value = it },
                { opened.add(it.id) }, {}, {}, listState = state, observeLoadMore = false)
        }
        val input = compose.onNodeWithContentDescription(WATCH_SEARCH_LABEL)
        val field = input.fetchSemanticsNode().boundsInRoot
        val first = text("游戏攻略 0").fetchSemanticsNode().boundsInRoot
        assertTrue("First result starts below the field", first.top >= field.bottom)
        val list = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, first.top + 16f) }
        compose.waitForIdle()

        // Inside the result card, but outside the pill and inside the physical display.
        val side = if (services.theme.roundScreen) Offset(first.left + 8f, field.center.y)
            else Offset(first.left + 3f, 3f)
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                if (services.theme.roundScreen) {
                    val r = view.width / 2f
                    canvas.clipPath(Path().apply { addCircle(r, r, r, Path.Direction.CW) })
                }
                view.draw(canvas)
                val file = File("build/outputs/ui-regression/search/$name.png")
                file.parentFile!!.mkdirs()
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                assertEquals("Only the pill may cover the results", services.theme.panel.toArgb(),
                    bitmap.getPixel(side.x.toInt(), side.y.toInt()))
            } finally {
                bitmap.recycle()
            }
        }
        assertEquals(0f, list.fetchSemanticsNode().boundsInRoot.top, 0.5f)
        assertEquals(field, input.fetchSemanticsNode().boundsInRoot)
        compose.onRoot().performTouchInput { click(side) }
        compose.runOnIdle { assertEquals(listOf("post-0"), opened) }
        input.performTouchInput { click(Offset(14f, center.y)) }
        input.assertIsFocused()
        compose.onNodeWithContentDescription("清除").performTouchInput { click() }
        compose.runOnIdle {
            assertEquals("", query.value)
            assertEquals(listOf("post-0"), opened)
        }
    }
}
