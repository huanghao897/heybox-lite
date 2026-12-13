package com.ronan.heyboxlite

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun composeFeedActionRows(widths: List<Float>, availableWidth: Float): List<List<Int>> {
    val rows = mutableListOf<MutableList<Int>>()
    var rowWidth = 0f
    widths.forEachIndexed { index, width ->
        if (rows.isEmpty() || (rowWidth + width > availableWidth && rows.last().isNotEmpty())) {
            rows.add(mutableListOf())
            rowWidth = 0f
        }
        rows.last() += index
        rowWidth += width
    }
    return rows
}

/** Section identity yields a separate row before it can squeeze the action targets. */
@Composable
internal fun ComposeFeedCardActions(
    item: FeedItem,
    state: ComposeFeedActionState,
    favorite: Boolean,
    cached: Boolean,
    theme: ComposeThemeState,
    noImage: Boolean,
    imageLoader: ComposeImageLoader,
    showSecondaryActions: Boolean,
    onAction: ((FeedItem, FeedAction) -> Unit)?,
) {
    val commands = remember(state, item.comments, showSecondaryActions, cached, favorite) {
        buildList {
            add(FeedCardCommand(R.drawable.official_comment_like_filled,
                Format.commentLikeCount(state.likes), if (state.liked) "取消点赞" else "点赞",
                state.liked, FeedAction.LIKE))
            if (showSecondaryActions) {
                add(FeedCardCommand(if (favorite) R.drawable.official_favorite_filled
                    else R.drawable.official_favorite_line, "", if (favorite) "取消收藏" else "收藏",
                    favorite, FeedAction.FAVORITE))
                add(FeedCardCommand(R.drawable.ic_download, "", if (cached) "取消稍后看" else "稍后看",
                    cached, FeedAction.CACHE))
            }
            add(FeedCardCommand(R.drawable.official_detail_comment,
                Format.commentLikeCount(item.comments), "评论", false, FeedAction.COMMENT))
        }
    }
    val scale = theme.uiScale
    val hasTopic = item.topicName.isNotBlank()
    // Measure actual controls once. The topic gets the remaining space, or its own line.
    Layout(
        modifier = Modifier.fillMaxWidth().padding(top = (2 * scale).dp),
        content = {
            if (hasTopic) ComposeSectionChip(item.topicName, item.topicIcon, theme, noImage,
                imageLoader = imageLoader)
            commands.forEach { command ->
                FeedCardAction(command, theme) { onAction?.invoke(item, command.action) }
            }
        },
    ) { children, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val buttons = List(commands.size) { children[it + if (hasTopic) 1 else 0].measure(loose) }
        val rows = composeFeedActionRows(buttons.map { it.width.toFloat() }, constraints.maxWidth.toFloat())
        val remaining = constraints.maxWidth - buttons.sumOf { it.width } - (4 * scale).dp.roundToPx()
        val icon = if (noImage) 0.dp else (12 * scale).dp.coerceIn(10.dp, 14.dp) + (3 * scale).dp
        val inset = maxOf(6 * scale, 3 * theme.textScale * fontScale).dp
        // Two CJK glyphs plus font overhang and independently rounded pill insets.
        val minimum = icon + inset * 2 + (WatchType.CAPTION * theme.textScale).sp.toDp() * 2.5f
        val separate = hasTopic && remaining < minimum.roundToPx()
        val chip = if (hasTopic) children.first().measure(
            if (separate) loose else loose.copy(maxWidth = remaining)
        ) else null
        val top = if (separate) chip?.height ?: 0 else 0
        val heights = rows.map { row ->
            maxOf(row.maxOf { buttons[it].height }, if (separate) 0 else chip?.height ?: 0)
        }
        val height = top + heights.sum()
        layout(constraints.maxWidth, height) {
            if (separate) chip?.placeRelative(0, 0)
            var y = top
            rows.forEachIndexed { index, row ->
                val h = heights[index]
                if (!separate && y == 0 && chip != null) chip.placeRelative(0, (h - chip.height) / 2)
                var x = constraints.maxWidth - row.sumOf { buttons[it].width }
                row.forEach { i ->
                    val button = buttons[i]
                    button.placeRelative(x, y + (h - button.height) / 2)
                    x += button.width
                }
                y += h
            }
        }
    }
}

private data class FeedCardCommand(
    val icon: Int,
    val label: String,
    val description: String,
    val active: Boolean,
    val action: FeedAction,
)

@Composable
private fun FeedCardAction(command: FeedCardCommand, theme: ComposeThemeState, onClick: () -> Unit) {
    val color = if (command.active) theme.accent else theme.muted
    Row(Modifier.heightIn(min = WatchTouchTarget).widthIn(min = WatchTouchTarget)
        .clip(RoundedCornerShape((WatchRadius.MEDIUM * theme.uiScale).dp))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = command.description }
        .padding(horizontal = (4 * theme.uiScale).dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(command.icon), null, tint = color,
            modifier = Modifier.size((WatchIcon.MEDIUM * theme.uiScale).dp))
        if (command.label.isNotEmpty()) Text(command.label, color = color,
            fontSize = (WatchType.CAPTION * theme.textScale).sp,
            lineHeight = (15 * theme.textScale).sp, letterSpacing = 0.sp, maxLines = 1,
            modifier = Modifier.padding(start = (2 * theme.uiScale).dp))
    }
}
