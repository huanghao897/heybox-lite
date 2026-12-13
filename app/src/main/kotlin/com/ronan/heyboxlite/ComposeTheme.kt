package com.ronan.heyboxlite

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class ComposeRotaryRequest(val serial: Int, val distance: Int)

internal data class ComposeThemeState(
    val dark: Boolean,
    val background: Color,
    val panel: Color,
    val panelElevated: Color,
    val text: Color,
    val muted: Color,
    val subtle: Color,
    val hairline: Color,
    val accent: Color,
    val link: Color,
    val onAccent: Color,
    val uiScale: Float,
    val textScale: Float,
    val roundScreen: Boolean,
    val rotaryRequest: ComposeRotaryRequest? = null,
    val motionLevel: Int = MotionLevel.REDUCED,
    val reading: ComposeReadingSettings = ComposeReadingSettings(),
) {
    // Derived colours must follow dark even when a preview or host copies the state.
    val accentSurface: Color get() = androidx.compose.ui.graphics.lerp(panel, accent, if (dark) 0.14f else 0.08f)

    fun duration(fullMs: Int): Int = watchMotionDuration(motionLevel, fullMs)

    val danger: Color get() = if (dark) Color(0xFFFF9591) else Color(0xFFAA2E24)
    val onDanger: Color get() = if (dark) Color.Black else Color.White
    val success: Color get() = if (dark) Color(0xFF58C482) else Color(0xFF11682D)
    val onSuccess: Color get() = if (dark) Color.Black else Color.White
    val switchTrack: Color get() = if (dark) Color(0xFF3A3A3E) else Color(0xFFD1D1D6)
    val switchThumb: Color get() = if (dark) Color(0xFFF5F5F7) else Color.White
}

internal fun watchMotionDuration(level: Int, fullMs: Int): Int = when (level) {
    MotionLevel.OFF -> 0
    MotionLevel.REDUCED -> fullMs * 2 / 3
    else -> fullMs
}

internal val LocalHeyboxTheme = staticCompositionLocalOf<ComposeThemeState> {
    error("Heybox Compose theme is not installed")
}

internal val LocalHeyboxRotaryRequest = compositionLocalOf<ComposeRotaryRequest?> { null }

internal fun composeThemeState(
    tokens: ThemeTokens,
    uiScale: Float,
    textScale: Float,
    roundScreen: Boolean,
): ComposeThemeState = ComposeThemeState(
    dark = tokens.dark,
    background = tokens.background.asComposeColor(),
    panel = tokens.panel.asComposeColor(),
    panelElevated = tokens.panelElevated.asComposeColor(),
    text = tokens.text.asComposeColor(),
    muted = tokens.muted.asComposeColor(),
    subtle = tokens.subtle.asComposeColor(),
    hairline = tokens.hairline.asComposeColor(),
    accent = tokens.accent.asComposeColor(),
    link = tokens.link.asComposeColor(),
    onAccent = tokens.onAccent.asComposeColor(),
    uiScale = uiScale,
    textScale = textScale,
    roundScreen = roundScreen,
    motionLevel = Motions.level(),
)

@Composable
internal fun HeyboxComposeTheme(
    state: ComposeThemeState,
    content: @Composable () -> Unit,
) {
    // Scroll input changes much more often than the palette. Do not invalidate
    // every themed image and text view on each crown event.
    val visualState = if (state.rotaryRequest == null) state else state.copy(rotaryRequest = null)
    val colors: ColorScheme = remember(visualState) {
        val base = if (visualState.dark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = visualState.accent,
            onPrimary = visualState.onAccent,
            background = visualState.background,
            onBackground = visualState.text,
            surface = visualState.panel,
            onSurface = visualState.text,
            surfaceVariant = visualState.panelElevated,
            onSurfaceVariant = visualState.muted,
            outline = visualState.hairline,
            primaryContainer = visualState.accentSurface,
            onPrimaryContainer = visualState.text,
            error = visualState.danger,
            onError = visualState.onDanger,
        )
    }
    val typography = remember(state.textScale) { watchTypography(state.textScale) }
    CompositionLocalProvider(
        LocalHeyboxTheme provides visualState,
        LocalHeyboxRotaryRequest provides state.rotaryRequest,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = MaterialTheme.shapes.copy(
                small = RoundedCornerShape(WatchRadius.SMALL.dp),
                medium = RoundedCornerShape(WatchRadius.MEDIUM.dp),
                large = RoundedCornerShape(WatchRadius.LARGE.dp),
            ),
            content = content,
        )
    }
}

// A phone bodyLarge line box otherwise adds 24sp to every single-line watch label.
private fun watchTypography(scale: Float): Typography {
    fun role(size: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontSize = (size * scale).sp, lineHeight = (WatchType.lineHeight(size) * scale).sp,
        fontWeight = weight, letterSpacing = 0.sp,
    )
    return Typography(
        titleLarge = role(WatchType.TITLE, FontWeight.SemiBold),
        titleMedium = role(WatchType.SUBTITLE, FontWeight.SemiBold),
        titleSmall = role(WatchType.BODY, FontWeight.Medium),
        bodyLarge = role(WatchType.BODY),
        bodyMedium = role(WatchType.SECONDARY),
        bodySmall = role(WatchType.CAPTION),
        labelLarge = role(WatchType.SECONDARY, FontWeight.Medium),
        labelMedium = role(WatchType.CAPTION, FontWeight.Medium),
        labelSmall = role(WatchType.CAPTION),
    )
}

internal fun composePreviewTheme(roundScreen: Boolean) = composeThemeState(
    ThemeTokens.of(true, 0, 0), if (roundScreen) 0.82f else 1f, 1f, roundScreen,
)

internal fun Int.asComposeColor(): Color = Color(this)
