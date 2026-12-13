package com.ronan.heyboxlite

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

/** Two equally reachable choices. Taller labels expand both targets, not just the chosen one. */
@Composable
internal fun WatchTabs(
    first: String,
    second: String,
    firstSelected: Boolean,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val theme = LocalHeyboxTheme.current
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()
        .background(theme.panel, RoundedCornerShape(watchDp(WatchRadius.MEDIUM)))
        .padding(watchDp(3)), horizontalArrangement = Arrangement.spacedBy(watchDp(2))) {
        WatchTab(first, firstSelected, enabled, onFirst)
        WatchTab(second, !firstSelected, enabled, onSecond)
    }
}

@Composable
private fun RowScope.WatchTab(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    val surface by animateColorAsState(
        if (selected) theme.panelElevated else theme.panel,
        tween(theme.duration(145)), label = "tab-selection",
    )
    Box(Modifier.weight(1f).heightIn(min = WatchTouchTarget).fillMaxHeight()
        .clip(RoundedCornerShape(watchDp(WatchRadius.SMALL)))
        .background(surface).selectable(selected, enabled, Role.Tab, onClick)
        .padding(horizontal = watchDp(2), vertical = watchDp(3)),
        contentAlignment = Alignment.Center) {
        Text(text, color = when {
            !enabled -> theme.subtle
            selected -> theme.accent
            else -> theme.muted
        }, fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, textAlign = TextAlign.Center)
    }
}
