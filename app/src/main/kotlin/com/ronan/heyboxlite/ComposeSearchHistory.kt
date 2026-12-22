package com.ronan.heyboxlite

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

@Composable
internal fun ComposeSearchHistory(
    history: List<String>,
    onSelect: (String) -> Unit,
    onClear: () -> Unit,
    listState: LazyListState,
    modifier: Modifier,
    topPadding: Dp,
) {
    val theme = LocalHeyboxTheme.current
    LazyColumn(state = listState, modifier = modifier,
        contentPadding = PaddingValues(top = topPadding, bottom = watchListEndPadding()),
        verticalArrangement = Arrangement.spacedBy(watchDp(2))) {
        item(key = "search-history-header") {
            Row(Modifier.fillMaxWidth().padding(start = watchDp(6), top = watchDp(3)),
                verticalAlignment = Alignment.CenterVertically) {
                Text("最近搜索", Modifier.weight(1f), color = theme.muted,
                    fontSize = watchSp(WatchType.CAPTION), fontWeight = FontWeight.Medium)
                IconButton(onClick = onClear, modifier = Modifier.size(WatchTouchTarget)) {
                    Icon(painterResource(R.drawable.il_cleanup), "清空搜索历史",
                        tint = theme.muted, modifier = Modifier.size(watchDp(WatchIcon.MEDIUM)))
                }
            }
        }
        items(history.take(4), key = { "search-history-$it" }) { keyword ->
            Row(Modifier.fillMaxWidth().heightIn(min = WatchTouchTarget)
                .clip(RoundedCornerShape(watchDp(WatchRadius.MEDIUM)))
                .clickable(role = Role.Button) { onSelect(keyword) }
                .padding(horizontal = watchDp(6), vertical = watchDp(4)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(watchDp(8))) {
                Icon(painterResource(R.drawable.il_history), null, tint = theme.subtle,
                    modifier = Modifier.size(watchDp(WatchIcon.MEDIUM)))
                Text(keyword, color = theme.text, fontSize = watchSp(WatchType.BODY),
                    lineHeight = watchLineHeight(WatchType.BODY), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
