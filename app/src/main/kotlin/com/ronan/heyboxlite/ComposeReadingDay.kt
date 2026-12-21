package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A dedicated route keeps the list's crown owner and the system back gesture independent. */
@Composable
internal fun ReadingDayScreen(
    state: ComposeReadingStatsState,
    daysAgo: Int,
    browse: (Int) -> Unit,
    exit: () -> Unit,
) {
    val day = state.calendar[state.todayIndex - daysAgo.coerceIn(0, state.todayIndex)]
    val theme = LocalHeyboxTheme.current
    val compact = theme.roundScreen && readingFontScale() > 1.1f
    CompositionLocalProvider(LocalHeyboxRotaryRequest provides null) {
        ReadingPage("逐日浏览") {
            Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally) {
                val label = if (day.isToday) "今天" else "周${day.label}"
                ReadingLabel("${day.date} · $label", color = theme.accent, weight = FontWeight.Medium)
                if (day.recorded) ReadingDuration(day.milliseconds, if (compact) 25f else if (day.milliseconds >= 3_600_000L) 27f else 30f)
                else ReadingLabel("尚未开始记录", Modifier.padding(vertical = watchDp(7)), theme.text, WatchType.SUBTITLE)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val arrowSize = if (maxWidth >= 152.dp) 48 else 40
                val stacked = maxWidth < 88.dp + maxOf(40.dp, 28.dp * readingFontScale())
                val exitWidth = if (stacked) maxWidth else maxWidth - (arrowSize * 2 + 8).dp
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                        DateArrow(true, daysAgo < state.todayIndex, arrowSize) { browse(daysAgo + 1) }
                        if (!stacked) ExitBrowsing(Modifier.widthIn(max = exitWidth), exit)
                        DateArrow(false, daysAgo > 0, arrowSize) { browse(daysAgo - 1) }
                    }
                    if (stacked) ExitBrowsing(Modifier.fillMaxWidth(), exit)
                }
            }
            ReadingLabel(if (compact) "表冠换日" else "转动表冠切换日期", center = true)
        }
    }
}

@Composable
private fun ExitBrowsing(modifier: Modifier, exit: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    Box(modifier.heightIn(min = 48.dp).widthIn(min = 40.dp).clip(CircleShape)
        .readingPress(exit).background(theme.accentSurface).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center) {
        ReadingLabel("退出", color = theme.accent, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun DateArrow(previous: Boolean, enabled: Boolean, width: Int, action: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    val click = if (enabled) Modifier.readingPress(action) else Modifier
    Box(Modifier.size(width.dp, 48.dp).testTag(if (previous) "reading-prev" else "reading-next")
        .clip(CircleShape).then(click).background(theme.panel), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.il_chevron), if (previous) "前一天" else "后一天",
            Modifier.size(19.dp).rotate(if (previous) 180f else 0f),
            tint = if (enabled) theme.text else theme.hairline)
    }
}
