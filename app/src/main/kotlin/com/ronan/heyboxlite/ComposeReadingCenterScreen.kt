package com.ronan.heyboxlite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun ComposeReadingCenterScreen(
    state: ComposeReadingCenterState?,
    loading: Boolean,
    services: ComposeServices,
    onOpen: (FeedItem) -> Unit,
    onReadingStats: () -> Unit,
    onWatchLater: () -> Unit,
    onHistory: () -> Unit,
    onBack: () -> Unit,
) {
    val theme = services.theme
    WatchPage("阅读中心", onBack) {
        if (state != null) {
            state.recent?.let { recent ->
                val title = remember(recent.title) { RichContent.commentText(recent.title).ifBlank { "无标题内容" } }
                WatchCard(onClick = { onOpen(recent) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = watchDp(8), vertical = watchDp(4)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(watchDp(5))) {
                        Icon(painterResource(R.drawable.il_reading), null, tint = theme.accent,
                            modifier = Modifier.size(watchDp(WatchIcon.MEDIUM)))
                        Text("继续阅读", Modifier.weight(1f), color = theme.accent,
                            fontSize = watchSp(WatchType.SECONDARY), fontWeight = FontWeight.Medium,
                            lineHeight = watchLineHeight(WatchType.SECONDARY))
                        composeContentTypeLabel(recent.video, recent.article, pinned = false)
                            .takeIf { it.isNotEmpty() }?.let { ComposePill(it, theme) }
                    }
                    ComposeFeedText(
                        source = title, rich = feedTextNeedsSpans(title), theme = theme, color = theme.text,
                        fontSize = watchSp(WatchType.SUBTITLE), lineHeight = watchLineHeight(WatchType.SUBTITLE),
                        maxLines = 3, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = watchDp(8), vertical = watchDp(3)),
                    )
                    if (state.hasSavedPosition) {
                        Text("已记录上次阅读位置", color = theme.subtle,
                            fontSize = watchSp(WatchType.CAPTION), lineHeight = watchLineHeight(WatchType.CAPTION),
                            modifier = Modifier.padding(horizontal = watchDp(8), vertical = watchDp(4)))
                    }
                }
            }
            WatchCard {
                WatchRow("阅读时长", state.readingSummary, R.drawable.il_clock, onClick = onReadingStats)
                WatchRow("稍后看", state.watchLaterCount.toString(), R.drawable.il_bookmark, onClick = onWatchLater)
                WatchRow("历史记录", icon = R.drawable.il_history, onClick = onHistory)
            }
        } else if (loading) {
            FeedLoading(theme)
        } else {
            WatchEmptyState("阅读数据读取失败")
        }
    }
}
