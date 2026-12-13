package com.ronan.heyboxlite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.core.graphics.ColorUtils

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ComposeThemeStateTest {
    @Test fun playbackKeepsDarkControlsOnLightScreensWithoutChangingTheAppTheme() {
        val app = composeThemeState(ThemeTokens.of(false, 0, 0), .8f, 1.3f, true)
            .copy(motionLevel = MotionLevel.OFF)
        val media = app.videoOverlay()
        assertTrue(!app.dark && media.dark)
        assertEquals(ThemeTokens.brandAccent(true), media.accent.toArgb())
        assertEquals(app.uiScale, media.uiScale)
        assertEquals(app.textScale, media.textScale)
        assertEquals(app.roundScreen, media.roundScreen)
        assertEquals(app.motionLevel, media.motionLevel)
        val custom = app.copy(accent = Color(0xFF16482C)).videoOverlay()
        assertNotEquals(media.accent, custom.accent)
        assertTrue(ColorUtils.calculateContrast(custom.accent.toArgb(), custom.panel.toArgb()) >= 4.5)
    }

    @Test fun settlingRespectsMotionPreferenceAndOnlyTravelsTheRemainingDistance() {
        fun duration(distance: Float, motion: Int = MotionLevel.FULL) =
            ComposeSwipePresentation.settleDuration(distance, 384f, motion)
        assertEquals(0, duration(384f, MotionLevel.OFF))
        assertEquals(0, duration(0f))
        assertEquals(duration(-96f), duration(96f))
        assertTrue(duration(96f) < duration(288f))
        assertTrue(duration(288f, MotionLevel.REDUCED) < duration(288f))
        assertEquals(duration(384f), duration(400f))
    }

    @Test fun smallTextAndActionInkRemainReadableForEverySavedPalette() {
        for (dark in listOf(false, true)) {
            for (i in -1 until ThemePalette.count()) {
                val t = if (i < 0) ThemeTokens.of(dark, 0, 0)
                    else ThemeTokens.of(dark, ThemePalette.primary(i), ThemePalette.secondary(i))
                val background = if (dark) android.graphics.Color.BLACK else t.background
                org.junit.Assert.assertEquals(background, t.background)
                for (surface in listOf(t.background, t.panel, t.panelElevated)) {
                    for (ink in listOf(t.text, t.muted, t.subtle, t.accent, t.link)) {
                        val ratio = ColorUtils.calculateContrast(ink, surface)
                        assertTrue("dark=$dark palette=$i ink=$ink surface=$surface ratio=$ratio", ratio >= 4.5)
                    }
                }
                assertTrue(ColorUtils.calculateContrast(t.onAccent, t.accent) >= 4.5)
            }
        }
    }

    @Test fun copiedThemeRecalculatesStatusAndSwitchColoursInBothDirections() {
        val dark = composePreviewTheme(false)
        val light = dark.copy(dark = false)
        assertNotEquals(dark.danger, light.danger)
        assertNotEquals(dark.success, light.success)
        assertNotEquals(dark.switchTrack, light.switchTrack)
        assertEquals(Color.White, light.onDanger)
        assertEquals(Color.White, light.onSuccess)
        assertEquals(Color.White, light.switchThumb)
        val restored = light.copy(dark = true)
        assertEquals(dark.danger, restored.danger)
        assertEquals(dark.success, restored.success)
        assertEquals(dark.onDanger, restored.onDanger)
        assertEquals(dark.onSuccess, restored.onSuccess)
        assertEquals(dark.switchTrack, restored.switchTrack)
        assertEquals(dark.switchThumb, restored.switchThumb)
    }
}
