package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The functional input fits the round upper arc; no title or return row is reserved. */
@Composable
internal fun ComposeLeadingSearchInput(query: String, placeholder: String, onQueryChange: (String) -> Unit) {
    val theme = LocalHeyboxTheme.current
    val width = LocalConfiguration.current.screenWidthDp.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val horizontal = if (theme.roundScreen) {
            ((maxWidth - width + watchHeaderHorizontal(width, theme) * 2) / 2).coerceAtLeast(0.dp)
        } else 0.dp
        val top = if (theme.roundScreen) watchHeaderTop(width, theme) else 0.dp
        Box(Modifier.fillMaxWidth().padding(horizontal = horizontal).padding(top = top)) {
            ComposeSearchInput(query, placeholder, onQueryChange)
        }
    }
}

internal const val WATCH_SEARCH_LABEL = "搜索帖子、作者或关键词"
private val SearchShape = RoundedCornerShape(50)

@Composable
internal fun FeedToolbar(theme: ComposeThemeState, onSearch: () -> Unit) {
    WatchSearchBar(theme, focused = false, onClick = onSearch) { compact ->
        SearchHint(WATCH_SEARCH_LABEL, compact, theme)
    }
}

@Composable
internal fun ComposeSearchInput(query: String, placeholder: String, onQueryChange: (String) -> Unit) {
    val theme = LocalHeyboxTheme.current
    var focused by remember { mutableStateOf(false) }
    // The whole pill takes focus, including its icon. Only taps outside it reach the list.
    BasicTextField(
        value = query, onValueChange = onQueryChange, singleLine = true,
        textStyle = TextStyle(color = theme.text, fontSize = watchSp(WatchType.BODY)),
        cursorBrush = SolidColor(theme.accent),
        modifier = Modifier.fillMaxWidth().clip(SearchShape).onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = placeholder },
        decorationBox = { field ->
            WatchSearchBar(theme, focused) { compact ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) SearchHint(placeholder, compact, theme)
                    field()
                }
                if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") },
                    modifier = Modifier.size(WatchTouchTarget)) {
                    Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), "清除",
                        tint = theme.muted, modifier = Modifier.size(watchDp(WatchIcon.SMALL)))
                }
            }
        },
    )
}

@Composable
private fun WatchSearchBar(
    theme: ComposeThemeState,
    focused: Boolean,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.(Boolean) -> Unit,
) {
    val action = if (onClick == null) Modifier else
        Modifier.clip(SearchShape).clickable(role = Role.Button, onClick = onClick)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 176.dp * (theme.textScale * LocalDensity.current.fontScale)
        Row(Modifier.fillMaxWidth().heightIn(min = watchTouchDp(36))
            .background(theme.panel, SearchShape).border(1.dp, if (focused) theme.accent else theme.hairline, SearchShape)
            .then(action).padding(start = watchDp(11), end = watchDp(7)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (onClick != null && theme.roundScreen) Arrangement.Center else Arrangement.Start) {
            Icon(androidx.compose.ui.res.painterResource(R.drawable.il_search),
                if (onClick == null) null else "搜索", tint = if (focused) theme.accent else theme.muted,
                modifier = Modifier.size(watchDp(WatchIcon.LARGE)))
            Spacer(Modifier.width(watchDp(6)))
            content(compact)
        }
    }
}

@Composable
private fun SearchHint(label: String, compact: Boolean, theme: ComposeThemeState) {
    Text(if (compact && label == WATCH_SEARCH_LABEL) "搜索帖子或作者" else label,
        color = theme.muted, fontSize = watchSp(WatchType.SECONDARY),
        lineHeight = watchLineHeight(WatchType.SECONDARY), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
