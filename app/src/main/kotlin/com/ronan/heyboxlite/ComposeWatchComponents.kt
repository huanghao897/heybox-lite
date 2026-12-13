@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ronan.heyboxlite

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Modifier.watchHorizontalPadding(): Modifier {
    val state = LocalHeyboxTheme.current
    return padding(horizontal = watchPageHorizontal(LocalConfiguration.current.screenWidthDp.dp, state))
}

@Composable
internal fun watchDp(value: Int): Dp =
    (value * LocalHeyboxTheme.current.uiScale).dp

@Composable
internal fun watchSp(value: Float): androidx.compose.ui.unit.TextUnit =
    (value * LocalHeyboxTheme.current.textScale).sp

@Composable
internal fun watchContentTop(): Dp {
    val theme = LocalHeyboxTheme.current
    return if (theme.roundScreen) watchHeaderTop(LocalConfiguration.current.screenWidthDp.dp, theme) + watchDp(8)
        else watchDp(7)
}

@Composable
internal fun WatchPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    withBottomNavigation: Boolean = false,
    showPrimaryHeader: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalHeyboxTheme.current
    val scrollState = rememberScrollState()
    val rotary = LocalHeyboxRotaryRequest.current
    LaunchedEffect(rotary?.serial) {
        if (rotary != null) scrollState.scrollBy(rotary.distance.toFloat())
    }
    if (state.roundScreen) {
        // Round safety space belongs to the scrolling content, never to a fixed toolbar.
        val contentTop = if (showPrimaryHeader) 0.dp else watchContentTop()
        Column(modifier.fillMaxSize().background(state.background).testTag("watch-page-content")
            .verticalScroll(scrollState)) {
            if (showPrimaryHeader) ComposePageHeader(title, onBack)
            Column(Modifier.fillMaxWidth().watchHorizontalPadding()
                .padding(top = contentTop, bottom = watchListEndPadding(withBottomNavigation)),
                verticalArrangement = Arrangement.spacedBy(watchDp(7)),
                horizontalAlignment = if (showPrimaryHeader) Alignment.Start else Alignment.CenterHorizontally,
                content = content)
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(state.background),
    ) {
        if (showPrimaryHeader) ComposePageHeader(title, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("watch-page-content")
                .verticalScroll(scrollState)
                .watchHorizontalPadding()
                .padding(bottom = watchListEndPadding(withBottomNavigation)),
            verticalArrangement = Arrangement.spacedBy(watchDp(7)),
            content = content,
        )
    }
}

@Composable
internal fun WatchCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    WatchPanel(modifier, highlighted, onClick) {
        Column(Modifier.padding(horizontal = watchDp(5), vertical = watchDp(4)), content = content)
    }
}

@Composable
internal fun WatchPanel(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalHeyboxTheme.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(watchDp(WatchRadius.LARGE)))
        .background(if (highlighted) state.panelElevated else state.panel)
        .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)),
        content = content)
}

@Composable
internal fun WatchSectionTitle(text: String) {
    Text(
        text = text,
        color = LocalHeyboxTheme.current.muted,
        fontSize = watchSp(WatchType.SECONDARY),
        lineHeight = watchLineHeight(WatchType.SECONDARY),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = watchDp(3), top = watchDp(2)),
    )
}

/**
 * The only list row: settings, profile and the check-in pages share it, so heights,
 * insets and type match everywhere. [danger] tints a destructive entry.
 */
@Composable
internal fun WatchRow(
    title: String,
    value: String = "",
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    subtitle: String = "",
    danger: Boolean = false,
    chevron: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val state = LocalHeyboxTheme.current
    val tone = if (!enabled) state.subtle else if (danger) state.danger else state.text
    val click = if (onClick == null) Modifier else
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    WatchRowFrame(modifier, click, icon, if (danger && enabled) state.danger else state.muted) {
        WatchLabelValue(Modifier.weight(1f), title = {
            Text(title, color = tone, fontSize = watchSp(WatchType.BODY),
                lineHeight = watchLineHeight(WatchType.BODY), fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, color = state.muted,
                fontSize = watchSp(WatchType.CAPTION), lineHeight = watchLineHeight(WatchType.CAPTION),
                modifier = Modifier.padding(top = watchDp(2)))
        }, value = {
            if (value.isNotEmpty()) Text(value, color = state.muted,
                fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY))
        })
        if (chevron) {
            Spacer(Modifier.width(watchDp(4)))
            Icon(painterResource(R.drawable.il_chevron), null, tint = state.subtle,
                modifier = Modifier.size(watchDp(WatchIcon.SMALL)))
        }
    }
}

@Composable
internal fun WatchLabelValue(
    modifier: Modifier,
    stackValue: Boolean = false,
    title: @Composable ColumnScope.() -> Unit,
    value: @Composable () -> Unit,
) {
    val gap = watchDp(6)
    Layout(modifier = modifier, content = {
        Column(content = title)
        value()
    }) { children, constraints ->
        // Measure each label once at full width; a long value wraps below, never stealing the title.
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val label = children[0].measure(loose)
        val detail = children.getOrNull(1)?.measure(loose)
        val stacked = detail != null && (stackValue || label.width + gap.roundToPx() + detail.width > constraints.maxWidth)
        val valueHeight = detail?.height ?: 0
        val height = if (stacked) label.height + valueHeight + gap.roundToPx() / 2 else maxOf(label.height, valueHeight)
        layout(constraints.maxWidth, height) {
            label.placeRelative(0, if (stacked) 0 else (height - label.height) / 2)
            if (detail != null) {
                if (stacked) detail.placeRelative(0, height - valueHeight)
                else detail.placeRelative(constraints.maxWidth - detail.width, (height - detail.height) / 2)
            }
        }
    }
}

@Composable
internal fun WatchSwitchRow(
    title: String,
    checked: Boolean,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val state = LocalHeyboxTheme.current
    val toggle = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch,
        onValueChange = onCheckedChange)
    WatchRowFrame(Modifier, toggle, icon, state.muted) {
        Text(title, Modifier.weight(1f).padding(end = watchDp(5)),
            color = if (enabled) state.text else state.subtle, fontSize = watchSp(WatchType.BODY),
            lineHeight = watchLineHeight(WatchType.BODY), fontWeight = FontWeight.Medium)
        WatchSwitch(checked, enabled)
    }
}

@Composable
private fun WatchRowFrame(
    modifier: Modifier,
    action: Modifier,
    @DrawableRes icon: Int?,
    tint: androidx.compose.ui.graphics.Color,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val screen = LocalConfiguration.current.screenWidthDp.dp
    val available = screen - watchPageHorizontal(screen, theme) * 2
    val narrow = available < 140.dp * (theme.textScale * LocalDensity.current.fontScale)
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(watchDp(WatchRadius.MEDIUM)))
        .then(action).heightIn(min = watchTouchDp(40))
        .padding(horizontal = watchDp(if (narrow) 6 else 9), vertical = watchDp(6)),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && !narrow) {
            Icon(painterResource(icon), null, tint = tint,
                modifier = Modifier.size(watchDp(WatchIcon.LARGE)))
            Spacer(Modifier.width(watchDp(7)))
        }
        content()
    }
}

/** The only switch drawing. Rows own the toggle semantics and the touch target. */
@Composable
internal fun WatchSwitch(checked: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val state = LocalHeyboxTheme.current
    val thumbPosition by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(state.duration(165)),
        label = "setting-switch",
    )
    Canvas(modifier = modifier.size(width = watchDp(36).coerceAtLeast(26.dp),
        height = watchDp(22).coerceAtLeast(16.dp))) {
        val inset = size.height / 2f
        val opacity = if (enabled) 1f else 0.45f
        drawRoundRect(lerp(state.switchTrack, state.accent, thumbPosition),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(inset), alpha = opacity)
        drawCircle(
            color = lerp(state.switchThumb, state.onAccent, thumbPosition), alpha = opacity,
            radius = size.height * 0.39f,
            center = Offset(inset + (size.width - 2f * inset) * thumbPosition, inset),
        )
    }
}

@Composable
internal fun WatchValueCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val state = LocalHeyboxTheme.current
    Card(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(watchDp(WatchRadius.MEDIUM)),
        colors = CardDefaults.cardColors(containerColor = state.panelElevated),
    ) {
        Column(modifier = Modifier.padding(watchDp(11))) {
            Text(label, color = state.muted, fontSize = watchSp(WatchType.CAPTION), maxLines = 1)
            Spacer(modifier = Modifier.height(watchDp(3)))
            Text(value, color = state.text, fontSize = watchSp(WatchType.SUBTITLE),
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A labelled count such as followers, laid out in rows of three on account cards. */
@Composable
internal fun WatchStat(label: String, value: Int, modifier: Modifier = Modifier) {
    val state = LocalHeyboxTheme.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(Format.commentLikeCount(value.coerceAtLeast(0)), color = state.text,
            fontSize = watchSp(WatchType.SUBTITLE), lineHeight = watchLineHeight(WatchType.SUBTITLE),
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(label, color = state.muted, fontSize = watchSp(WatchType.CAPTION),
            lineHeight = watchLineHeight(WatchType.CAPTION), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = watchDp(1)))
    }
}

@Composable
internal fun WatchActionText(text: String, onClick: () -> Unit) {
    WatchActionButton(text, onClick)
}
