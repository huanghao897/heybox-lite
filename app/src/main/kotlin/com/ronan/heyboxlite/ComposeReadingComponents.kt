package com.ronan.heyboxlite

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The title travels with the content. The route's SaveableStateHolder restores the scroll offset. */
@Composable
internal fun ReadingPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalHeyboxTheme.current
    val scroll = rememberScrollState()
    val rotary = LocalHeyboxRotaryRequest.current
    LaunchedEffect(rotary?.serial) {
        if (rotary != null) scroll.scrollBy(rotary.distance.toFloat())
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(theme.background)) {
        val inset = watchReadingHorizontal(maxWidth, theme).coerceAtMost(maxWidth * .16f)
        val compact = theme.roundScreen && readingFontScale() > 1.1f
        val top = if (theme.roundScreen) maxWidth * (if (compact) .06f else .075f) else watchDp(9)
        Column(Modifier.fillMaxSize().testTag("watch-page-content").verticalScroll(scroll)
            .padding(horizontal = inset).padding(top = top, bottom = watchListEndPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else watchDp(8))) {
            Text(title, Modifier.fillMaxWidth().semantics { heading() }, color = theme.text,
                fontSize = watchSp(if (theme.roundScreen) 16f else WatchType.TITLE),
                lineHeight = watchLineHeight(WatchType.TITLE), fontWeight = FontWeight.SemiBold,
                textAlign = if (theme.roundScreen) TextAlign.Center else TextAlign.Start)
            content()
        }
    }
}

@Composable
internal fun Modifier.readingPress(onClick: () -> Unit): Modifier {
    val theme = LocalHeyboxTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && theme.motionLevel == MotionLevel.FULL) .975f else 1f,
        tween(theme.duration(if (pressed) 80 else 140)), label = "reading press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = LocalIndication.current,
            role = Role.Button, onClick = onClick)
}

@Composable
internal fun ReadingPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = LocalHeyboxTheme.current.panel,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(watchDp(20))
    val press = if (onClick == null) Modifier else Modifier.readingPress(onClick)
    val compact = LocalHeyboxTheme.current.roundScreen && readingFontScale() > 1.15f && onClick != null
    Column(modifier.fillMaxWidth().clip(shape).then(press).background(color, shape)
        .heightIn(min = 48.dp).padding(horizontal = watchDp(if (compact) 10 else 12), vertical = watchDp(11)),
        verticalArrangement = Arrangement.spacedBy(watchDp(if (compact) 4 else 6)), content = content)
}

@Composable
internal fun ReadingLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalHeyboxTheme.current.muted,
    size: Float = WatchType.SECONDARY,
    weight: FontWeight = FontWeight.Normal,
    center: Boolean = false,
) {
    Text(text, modifier, color, fontSize = watchSp(size), lineHeight = watchLineHeight(size),
        fontWeight = weight, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
internal fun ReadingHeading(text: String) {
    val theme = LocalHeyboxTheme.current
    ReadingLabel(text, Modifier.fillMaxWidth().padding(top = watchDp(5)).semantics { heading() },
        theme.text, WatchType.SUBTITLE, FontWeight.SemiBold, theme.roundScreen)
}

@Composable
internal fun readingAnimation(target: Float, millis: Int, stagger: Boolean = false): State<Float> {
    val theme = LocalHeyboxTheme.current
    val animate = theme.motionLevel == MotionLevel.FULL || (!stagger && theme.motionLevel == MotionLevel.REDUCED)
    if (!animate) return rememberUpdatedState(target)
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    return animateFloatAsState(if (shown) target else 0f, tween(theme.duration(millis)), label = "reading value")
}

/** A single line of mixed-size spans shares a baseline. Keep the value accessible while animating. */
@Composable
internal fun ReadingDuration(ms: Long, size: Float, modifier: Modifier = Modifier, animate: Boolean = false) {
    val theme = LocalHeyboxTheme.current
    val value = if (animate && ms < 86_400_000L && theme.motionLevel == MotionLevel.FULL) {
        val progress by readingAnimation(ms.toFloat(), 380)
        progress.toLong().coerceAtMost(ms)
    } else ms
    val minutes = value / READING_MINUTE
    val unit = SpanStyle(fontSize = watchSp(WatchType.BODY), color = theme.muted, fontWeight = FontWeight.Medium)
    val text = buildAnnotatedString {
        if (minutes >= 60) {
            append((minutes / 60).toString())
            withStyle(unit) { append(if (minutes % 60 == 0L) " 小时" else " 时 ") }
        }
        if (minutes < 60 || minutes % 60 != 0L) {
            append(if (minutes == 0L && value > 0L) "<1" else (minutes % 60).toString())
            withStyle(unit) { append(if (minutes >= 60) " 分" else " 分钟") }
        }
    }
    Text(text, modifier.clearAndSetSemantics { contentDescription = Format.readingDuration(ms) },
        fontSize = watchSp(size), fontWeight = FontWeight.SemiBold, color = theme.text,
        lineHeight = watchSp(size * 1.16f), letterSpacing = 0.sp, textAlign = TextAlign.Center)
}

@Composable
internal fun ReadingBar(fraction: Float, color: Color = LocalHeyboxTheme.current.accent) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(LocalHeyboxTheme.current.hairline)) {
        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction.coerceAtMost(1f))
            .fillMaxHeight().background(color, CircleShape))
    }
}

@Composable
internal fun readingFontScale() = LocalDensity.current.fontScale * LocalHeyboxTheme.current.textScale
