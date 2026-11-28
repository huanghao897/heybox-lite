package com.ronan.heyboxlite

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w227dp-h227dp-round-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageViewerRoundOriginalTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun roundDoesNotForceOriginalAndManualControlsRemainReachable() {
        val requests = ViewerTestImages()
        val selection = ComposeViewerSelection()
        var saved = ""
        var finished = false
        compose.setContent {
            HeyboxComposeTheme(composePreviewTheme(true)) {
                ComposeImageViewer(listOf("https://viewer.invalid/one.jpg"), 0, viewerBitmap(),
                    true, true, false, true, MotionLevel.OFF, selection,
                    { saved = it }, { finished = true }, requests = requests)
            }
        }
        compose.onNodeWithContentDescription("下载图片").assertIsDisplayed()
        compose.onNodeWithContentDescription("关闭图片").assertIsDisplayed()
        assertInCircle("下载图片")
        assertInCircle("关闭图片")
        compose.runOnIdle {
            assertTrue(requests.images.isNotEmpty())
            assertTrue(requests.images.none { it.original })
            requests.images.last().complete(viewerBitmap(400, 400))
        }
        val originalButton = compose.onNodeWithContentDescription("查看原图").assertIsDisplayed()
        tapCorner(originalButton)
        originalButton.assertIsNotEnabled()
        compose.runOnIdle { assertTrue(requests.images.last().original) }
        compose.onNodeWithContentDescription("下载图片").performClick()
        compose.runOnIdle { assertEquals("https://viewer.invalid/one.jpg", saved) }
        compose.onNodeWithContentDescription("关闭图片").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(finished) }
    }

    @Test @Config(qualifiers = "w240dp-h320dp-notround-mdpi")
    fun rectangularViewerInsetsAndCentersControls() = verifySquareControls("rect240x320")

    @Test @Config(qualifiers = "w160dp-h160dp-notround-mdpi", fontScale = 1.5f)
    fun smallSquareViewerKeepsTargetsReachableWithLargeText() =
        verifySquareControls("square160", textScale = 1.8f)

    private fun verifySquareControls(name: String, textScale: Float = 1f) {
        var original = 0
        var saves = 0
        var closes = 0
        val loading = mutableStateOf(false)
        val originalLoaded = mutableStateOf(false)
        compose.setContent {
            HeyboxComposeTheme(composePreviewTheme(false).copy(textScale = textScale)) {
                Box(Modifier.fillMaxSize().background(Color(0xFFE2E8F0))) {
                    ComposeViewerChrome(false, 1, 3, true, originalLoaded.value, loading.value,
                        { original++; loading.value = true }, { saves++ }, { closes++ })
                }
            }
        }
        val frame = bounds(compose.onNodeWithTag("viewer-chrome"))
        val counter = bounds(compose.onNodeWithText("2/3").assertIsDisplayed())
        val close = compose.onNodeWithContentDescription("关闭图片").assertIsDisplayed()
        val download = compose.onNodeWithContentDescription("下载图片").assertIsDisplayed()
        val originalButton = compose.onNodeWithTag("viewer-original").assertIsDisplayed()
        val closeBounds = bounds(close)
        val downloadBounds = bounds(download)
        val originalBounds = bounds(originalButton)

        assertTrue(closeBounds.left - frame.left >= 16f)
        assertTrue(closeBounds.top - frame.top >= 16f)
        assertTrue(frame.bottom - downloadBounds.bottom >= 16f)
        assertTrue(closeBounds.right <= counter.left)
        assertTrue(downloadBounds.right < originalBounds.left)
        assertTrue("The original action must not overlap the header",
            maxOf(closeBounds.bottom, counter.bottom) <= originalBounds.top)
        assertEquals(frame.center.x, (downloadBounds.left + originalBounds.right) / 2, 1f)
        for (target in listOf(closeBounds, downloadBounds, originalBounds)) {
            assertTrue(target.width >= 48f && target.height >= 48f)
            assertTrue(target.left >= frame.left && target.right <= frame.right)
            assertTrue(target.top >= frame.top && target.bottom <= frame.bottom)
        }
        compose.runOnIdle { captureMembershipUi(compose.activity, "compose-viewer-$name") }

        tapCorner(originalButton)
        originalButton.assertIsNotEnabled()
        assertEquals(originalBounds, bounds(originalButton))
        assertEquals(downloadBounds, bounds(download))
        tapCorner(originalButton)
        tapCorner(download)
        tapCorner(close)
        compose.runOnIdle {
            assertEquals("Original can only be requested once while loading", 1, original)
            assertEquals("Download responds at the edge of its target", 1, saves)
            assertEquals("Close responds at the edge of its target", 1, closes)
            originalLoaded.value = true
        }
        originalButton.assertDoesNotExist()
        assertEquals(frame.center.x, bounds(download).center.x, 1f)
    }

    @Test fun roundChromeScreenshotHasNoClippedControls() {
        compose.setContent {
            HeyboxComposeTheme(composePreviewTheme(true)) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    ComposeViewerChrome(true, 0, 3, true, false, false, {}, {}, {})
                }
            }
        }
        assertInCircle("下载图片")
        assertInCircle("关闭图片")
        compose.onNodeWithText("原").assertIsDisplayed()
        val original = bounds(compose.onNodeWithTag("viewer-original").assertIsDisplayed())
        assertInCircle("查看原图", original)
        assertEquals(bounds(compose.onNodeWithContentDescription("关闭图片")).width, original.width, 0.5f)
        assertEquals(original.width, original.height, 0.5f)
        compose.runOnIdle { captureMembershipUi(compose.activity, "compose-viewer-round227") }
    }

    private fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun tapCorner(node: SemanticsNodeInteraction) {
        node.performTouchInput { click(Offset(right - 1f, bottom - 1f)) }
    }

    private fun assertInCircle(name: String, bounds: Rect = bounds(compose.onNodeWithContentDescription(name))) {
        val radius = 227f / 2
        for ((x, y) in listOf(bounds.left to bounds.top, bounds.right to bounds.top,
            bounds.left to bounds.bottom, bounds.right to bounds.bottom)) {
            assertTrue("$name must stay in the round screen",
                (x - radius).pow(2) + (y - radius).pow(2) <= radius.pow(2) + 1)
        }
    }
}
