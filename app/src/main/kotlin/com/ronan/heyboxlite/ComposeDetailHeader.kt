package com.ronan.heyboxlite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

internal data class ComposeDetailHeaderPresentation(
    val title: String,
    val section: String,
    val sectionIcon: String,
    val tags: List<String>,
    val level: Int,
) {
    companion object {
        fun from(item: FeedItem, link: JSONObject? = null): ComposeDetailHeaderPresentation {
            val source = link ?: item.contentPreload
            val metadata = FeedMetadata.section(source)
            val section = metadata.name.ifBlank { item.topicName }
            return ComposeDetailHeaderPresentation(
                composeFeedText(link?.optString("title").orEmpty().ifBlank { item.title })
                    .ifBlank { "\u5e16\u5b50" }, section,
                metadata.icon.ifBlank { if (section == item.topicName) item.topicIcon else "" },
                FeedMetadata.tags(source).filter { it != section },
                CommentData.userLevel(source?.optJSONObject("user")),
            )
        }
    }
}

@Composable
internal fun ComposeDetailHeader(
    item: FeedItem,
    media: ComposeMediaSettings,
    onOpenUser: (String, String, String) -> Unit = { _, _, _ -> },
    link: JSONObject? = null,
    onFollow: () -> Unit = {},
    showFollow: Boolean = false,
    actionRevision: Int = 0,
) {
    val theme = LocalHeyboxTheme.current
    val content = remember(item, link) { ComposeDetailHeaderPresentation.from(item, link) }
    val user = link?.optJSONObject("user")
    val author = Json.first(user?.optString("username"), user?.optString("nickname"),
        user?.optString("name"), item.author)
    val authorId = Json.first(link?.optString("userid"), link?.optString("user_id"),
        link?.optString("heybox_id"), link?.optString("heyboxid"), link?.optString("uid"),
        link?.optString("account_id"), composeCommentUserId(user), item.authorId)
    val avatar = Json.first(user?.optString("avatar"), user?.optString("avartar"), item.authorAvatar)
    val createdAt = if (link == null) item.createdAt else link.optLong("create_at",
        link.optLong("create_time", link.optLong("createtime", item.createdAt)))
    // Only the post's own time sits under the name; the author's signature belongs to their page.
    val meta = if (createdAt > 0L) Format.relativeTime(createdAt) else ""
    Column(verticalArrangement = Arrangement.spacedBy(8.dp * theme.uiScale)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth / WATCH_CONTENT_RATIO
            val top = watchHeaderTop(width, theme) + watchDp(8)
            val inset = if (theme.roundScreen)
                (watchChordInset(width, top) + 2.dp - watchPageHorizontal(width, theme)).coerceAtLeast(0.dp)
                else 0.dp
            ComposeInlineText(content.title, theme.dark, theme.text, theme.link,
                modifier = Modifier.fillMaxWidth().padding(horizontal = inset),
                textAlign = if (theme.roundScreen) TextAlign.Center else TextAlign.Start,
                fontSize = WatchType.TITLE.sp * theme.textScale, lineHeight = watchLineHeight(WatchType.TITLE),
                fontWeight = FontWeight.SemiBold)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val followVisible = showFollow && authorId.isNotBlank()
            val wrapFollow = followVisible &&
                maxWidth < 180.dp * theme.textScale * LocalDensity.current.fontScale
            Column(verticalArrangement = Arrangement.spacedBy(4.dp * theme.uiScale)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ComposeUserAvatar(avatar, author, media, 30.dp * theme.uiScale,
                        if (authorId.isNotBlank()) { { onOpenUser(authorId, author, avatar) } } else null)
                    Spacer(Modifier.width(7.dp * theme.uiScale))
                    Column(Modifier.weight(1f)) {
                        ComposeCommentName(author, postAuthor = false, level = content.level)
                        if (meta.isNotBlank()) Text(meta,
                            fontSize = WatchType.CAPTION.sp * theme.textScale, color = theme.muted)
                    }
                    if (followVisible && !wrapFollow) {
                        Spacer(Modifier.width(6.dp * theme.uiScale))
                        ComposeDetailFollowButton(item.following, item.followPending, onFollow)
                    }
                }
                if (wrapFollow) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    ComposeDetailFollowButton(item.following, item.followPending, onFollow)
                }
            }
        }
        if (content.section.isNotBlank() || content.tags.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp * theme.uiScale)) {
                if (content.section.isNotBlank()) {
                    ComposeSectionChip(content.section, content.sectionIcon, theme, !media.enabled,
                        Modifier.weight(1f, fill = false))
                }
                if (content.tags.isNotEmpty()) Text(content.tags.joinToString("  ") {
                    if (it.startsWith("#")) it else "#$it"
                }, Modifier.weight(1f).testTag("detail-tags"), fontSize = WatchType.CAPTION.sp * theme.textScale,
                    lineHeight = 15.sp * theme.textScale, color = theme.muted)
            }
        }
    }
}
