package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposeReadingCenterScreen(
    state: ComposeReadingCenterState?,
    loading: Boolean,
    services: ComposeServices,
    onOpen: (FeedItem) -> Unit,
    onReadingStats: () -> Unit,
    onWatchLater: () -> Unit,
    onHistory: () -> Unit,
    onRetry: () -> Unit,
) {
    ReadingPage("阅读中心") {
        if (state != null) {
            ReadingOverview(state.report, onReadingStats)
            state.recent?.let { post -> ContinueReadingCard(post, state) { onOpen(post) } }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val twoColumns = !services.theme.roundScreen && maxWidth >= 212.dp * readingFontScale()
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(watchDp(7))) {
                        ReadingAction("稍后看", R.drawable.il_bookmark, Modifier.weight(1f),
                            state.watchLaterCount.toString(), onClick = onWatchLater)
                        ReadingAction("历史记录", R.drawable.il_history, Modifier.weight(1f), onClick = onHistory)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(watchDp(7))) {
                        ReadingAction("稍后看", R.drawable.il_bookmark, value = state.watchLaterCount.toString(),
                            onClick = onWatchLater)
                        ReadingAction("历史记录", R.drawable.il_history, onClick = onHistory)
                    }
                }
            }
            ReadingAction("阅读统计", R.drawable.il_clock, highlighted = true, onClick = onReadingStats)
        } else if (loading) {
            FeedLoading(services.theme)
        } else {
            WatchErrorState("阅读数据读取失败", onRetry)
        }
    }
}

@Composable
private fun ContinueReadingCard(post: FeedItem, state: ComposeReadingCenterState, onOpen: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    val title = remember(post.title) { RichContent.commentText(post.title).ifBlank { "无标题内容" } }
    val position = state.position
    val compact = theme.roundScreen && readingFontScale() > 1.15f
    ReadingPanel(Modifier.testTag("reading-resume"), onClick = onOpen) {
        // In large type the two-line header sits near the narrow top of the round display.
        val edge = if (compact) 20.dp else 0.dp
        WatchLabelValue(Modifier.fillMaxWidth().padding(horizontal = edge), title = {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(watchDp(5))) {
                if (!compact) Icon(painterResource(R.drawable.il_reading), null, tint = theme.accent,
                    modifier = Modifier.size(watchDp(WatchIcon.MEDIUM)))
                ReadingLabel("继续阅读", color = theme.accent, weight = FontWeight.Medium)
            }
        }, value = {
            if (state.lastRead.isNotBlank()) ReadingLabel(state.lastRead, color = theme.subtle)
        })
        Text(title, Modifier.fillMaxWidth(), theme.text, fontSize = watchSp(WatchType.SUBTITLE),
            lineHeight = watchLineHeight(WatchType.SUBTITLE), fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (position.hasProgress) {
            val fraction = position.fraction
            if (fraction != null) {
                ReadingLabel("已读 ${position.passed}/${position.rows} 段")
                Box(Modifier.fillMaxWidth().padding(horizontal = edge)) { ReadingBar(fraction) }
            } else ReadingLabel("已保存阅读位置")
        }
    }
}

@Composable
private fun ReadingAction(
    title: String,
    icon: Int,
    modifier: Modifier = Modifier,
    value: String = "",
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val tone = if (highlighted) theme.accent else theme.text
    val showArrow = highlighted && readingFontScale() <= 1.2f
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).readingPress(onClick)
        .background(if (highlighted) theme.accentSurface else theme.panel, CircleShape)
        .padding(horizontal = watchDp(13), vertical = watchDp(7)),
        horizontalArrangement = Arrangement.spacedBy(watchDp(6)), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = if (highlighted) theme.accent else theme.muted,
            modifier = Modifier.size(watchDp(WatchIcon.LARGE)))
        WatchLabelValue(Modifier.weight(1f), title = {
            ReadingLabel(title, color = tone, size = WatchType.BODY, weight = FontWeight.Medium)
        }, value = {
            if (value.isNotBlank()) ReadingLabel(value)
            if (showArrow) Icon(painterResource(R.drawable.il_chevron), null, tint = tone,
                modifier = Modifier.size(watchDp(WatchIcon.MEDIUM)))
        })
    }
}
