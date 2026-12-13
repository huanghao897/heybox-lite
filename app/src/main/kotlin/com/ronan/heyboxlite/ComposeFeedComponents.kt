package com.ronan.heyboxlite

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ComposeFeedCard(
    item: FeedItem,
    theme: ComposeThemeState,
    noImage: Boolean,
    onOpen: (FeedItem) -> Unit,
    onAction: ((FeedItem, FeedAction) -> Unit)?,
    modifier: Modifier = Modifier,
    favorite: Boolean = false,
    cached: Boolean = false,
    gameCardNoImage: Boolean = false,
    showActions: Boolean = true,
    showSecondaryActions: Boolean = true,
    presentationCache: ComposeFeedPresentationCache? = null,
    precomputedPresentation: ComposeFeedPresentation? = null,
    imageLoader: ComposeImageLoader = ExistingComposeImageLoader,
    actionRevision: Int = 0,
    dataSaver: Boolean = LocalComposeDataSaver.current,
) {
    val scale = theme.uiScale
    val shape = RoundedCornerShape((WatchRadius.LARGE * scale).dp)
    val content = remember(item, presentationCache, precomputedPresentation) {
        precomputedPresentation ?: presentationCache?.get(item) ?: composeFeedPresentation(item)
    }
    val actions = remember(item, actionRevision, item.likes, item.liked) {
        ComposeFeedActionState.from(item)
    }
    val title = content.title
    val description = content.description
    // Plain posts are the default and carry no label; only the exceptions are tagged.
    val label = composeContentTypeLabel(item.video, item.article, item.pinned)
    val screen = LocalConfiguration.current.screenWidthDp.dp
    val fontScale = theme.textScale * LocalDensity.current.fontScale
    val compact = theme.roundScreen || screen < 210.dp * fontScale
    val cover = !noImage && item.image.isNotBlank()
    val coverWidth = (if (compact) 62 else 76).dp * scale
    val stacked = compact && cover
    Column(
        modifier = modifier.fillMaxWidth().clip(shape).background(theme.panel)
            .clickable { onOpen(item) }
            .padding(start = (if (compact) 10 else 12).dp * scale,
                end = (if (compact) 10 else 12).dp * scale,
                top = (if (compact) 8 else 10).dp * scale,
                bottom = (if (showActions) 2 else 9).dp * scale),
    ) {
        FeedByline(item, label, theme, noImage, imageLoader)
        val titleBlock: @Composable () -> Unit = {
            ComposeFeedText(
                source = title, rich = content.richTitle, theme = theme, color = theme.text,
                fontSize = (WatchType.SUBTITLE * theme.textScale).sp,
                lineHeight = (WatchType.lineHeight(WatchType.SUBTITLE) * theme.textScale).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (compact && fontScale > 1.1f) 3 else 2,
            )
        }
        Spacer(Modifier.size(6.dp * scale))
        if (stacked) titleBlock()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!stacked) titleBlock()
                if (description.isNotEmpty()) ComposeFeedText(
                    source = description, rich = content.richDescription,
                    theme = theme, color = theme.muted,
                    fontSize = (WatchType.SECONDARY * theme.textScale).sp,
                    lineHeight = (WatchType.lineHeight(WatchType.SECONDARY) * theme.textScale).sp,
                    maxLines = if (theme.roundScreen && !cover) 1 else 2,
                    modifier = Modifier.padding(top = 3.dp * scale),
                )
            }
            if (cover) {
                val fullWidth = stacked && description.isEmpty()
                ComposeRemoteImage(
                    url = item.image, theme = theme, noImage = false,
                    targetDp = if (fullWidth) screen else coverWidth,
                    shape = RoundedCornerShape((WatchRadius.SMALL * scale).dp),
                    contentDescription = "内容图片",
                    modifier = Modifier.padding(start = if (fullWidth) 0.dp else 7.dp * scale,
                        top = if (stacked) 5.dp * scale else 0.dp).then(
                            if (fullWidth) Modifier.fillMaxWidth().height(66.dp * scale)
                            else Modifier.size(coverWidth, (if (compact) 46 else 57).dp * scale)),
                    loader = imageLoader, dataSaver = dataSaver, onClick = { onOpen(item) },
                )
            }
        }
        ComposeGameCard(content.game, theme, noImage || gameCardNoImage, imageLoader, dataSaver) { onOpen(item) }
        if (showActions) {
            ComposeFeedCardActions(item, actions, favorite, cached, theme, noImage, imageLoader,
                showSecondaryActions, onAction)
        }
    }
}

@Composable
private fun FeedByline(
    item: FeedItem,
    label: String,
    theme: ComposeThemeState,
    noImage: Boolean,
    imageLoader: ComposeImageLoader,
) {
    val scale = theme.uiScale
    val avatar = (22 * scale).dp.coerceAtLeast(16.dp)
    val author = item.author.ifBlank { "小黑盒社区" }
    val time = if (item.createdAt > 0L) Format.relativeTime(item.createdAt) else ""
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ComposeRemoteImage(item.authorAvatar, theme, noImage, avatar, CircleShape, "作者头像",
            modifier = Modifier.size(avatar), loader = imageLoader, fallback = author)
        val minimumAuthor = watchSp(WatchType.SECONDARY)
        Layout(modifier = Modifier.weight(1f).padding(horizontal = 6.dp * scale), content = {
            Text(author, color = theme.muted,
                fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY),
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (time.isNotEmpty()) Text(time,
                color = theme.subtle, fontSize = watchSp(WatchType.CAPTION),
                lineHeight = watchLineHeight(WatchType.CAPTION), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }) { children, bounds ->
            val loose = bounds.copy(minWidth = 0, minHeight = 0)
            val timeLabel = children.getOrNull(1)?.measure(loose)
            val gap = (5 * scale).dp.roundToPx()
            val space = bounds.maxWidth - (timeLabel?.width ?: 0) - gap
            val stack = timeLabel != null && space < minimumAuthor.roundToPx() * 4
            val name = children.first().measure(if (stack || timeLabel == null) loose else loose.copy(maxWidth = space))
            val h = if (stack) name.height + (timeLabel?.height ?: 0) else maxOf(name.height, timeLabel?.height ?: 0)
            layout(bounds.maxWidth, h) {
                name.placeRelative(0, if (stack) 0 else (h - name.height) / 2)
                if (timeLabel != null) timeLabel.placeRelative(if (stack) 0 else name.width + gap,
                    if (stack) name.height else (h - timeLabel.height) / 2)
            }
        }
        if (label.isNotEmpty()) ComposePill(label, theme, accent = true)
    }
}

/** "视频"/"文章" and the pinned mark; plain posts are the default and stay unlabeled. */
internal fun composeContentTypeLabel(video: Boolean, article: Boolean, pinned: Boolean): String {
    val type = when {
        video -> "视频"
        article -> "文章"
        else -> ""
    }
    return when {
        pinned && type.isNotEmpty() -> "置顶 · $type"
        pinned -> "置顶"
        else -> type
    }
}

@Composable
internal fun ComposeRemoteImage(
    url: String,
    theme: ComposeThemeState,
    noImage: Boolean,
    targetDp: Dp,
    shape: Shape,
    contentDescription: String?,
    // targetDp is also the safe fallback layout size; callers can override it
    // for thumbnails or full-width media with an explicit modifier.
    modifier: Modifier = Modifier.size(targetDp),
    loader: ComposeImageLoader = ExistingComposeImageLoader,
    dataSaver: Boolean = false,
    fallback: String = "",
    onClick: (() -> Unit)? = null,
) {
    val targetPx = with(LocalDensity.current) { targetDp.toPx().toInt().coerceAtLeast(1) }
    val gate = rememberComposeContentImageGate(url, !noImage, dataSaver)
    val canLoad = gate.canLoad
    val bitmap = remember(url, targetPx, canLoad, loader) {
        mutableStateOf(if (canLoad) loader.cached(url, targetPx) else null)
    }
    DisposableEffect(url, targetPx, canLoad, loader) {
        var active = true
        val cancel = if (canLoad && bitmap.value == null) {
            loader.loadCancellable(url, targetPx) { if (active) bitmap.value = it }
        } else null
        onDispose {
            active = false
            cancel?.invoke()
        }
    }
    val image = remember(bitmap.value) { bitmap.value?.asImageBitmap() }
    val clickModifier = if (gate.waiting || onClick != null) {
        Modifier.clickable { gate.tap(onClick) }
    } else Modifier
    Box(
        modifier = modifier.clip(shape)
            .background(theme.panelElevated).then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (gate.waiting) {
            ComposeContentImageLoadIcon(theme)
        } else if (image != null) {
            Image(image, contentDescription, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
        } else if (fallback.isNotBlank()) {
            Text(fallback.substring(0, fallback.offsetByCodePoints(0, 1)), color = theme.muted,
                fontSize = (WatchType.CAPTION * theme.textScale).sp, maxLines = 1)
        }
    }
}

@Composable
internal fun ComposePill(text: String, theme: ComposeThemeState, accent: Boolean = false) {
    Text(text = text, color = if (accent) theme.accent else theme.muted,
        fontSize = (WatchType.CAPTION * theme.textScale).sp, lineHeight = (15 * theme.textScale).sp,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (accent) theme.accentSurface else theme.panelElevated)
            .padding(horizontal = (6 * theme.uiScale).dp, vertical = (1 * theme.uiScale).dp))
}

@Composable
private fun ComposeGameCard(content: ComposeGameCardPresentation?, theme: ComposeThemeState,
                            noImage: Boolean, imageLoader: ComposeImageLoader, dataSaver: Boolean,
                            onOpen: () -> Unit) {
    if (content == null) return
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(top = (7 * theme.uiScale).dp)
            .padding(vertical = (3 * theme.uiScale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!noImage && content.coverUrl.isNotEmpty()) {
            ComposeRemoteImage(content.coverUrl, theme, noImage, (42 * theme.uiScale).dp,
                RoundedCornerShape((WatchRadius.SMALL * theme.uiScale).dp), "游戏封面",
                Modifier.size((42 * theme.uiScale).dp), loader = imageLoader,
                dataSaver = dataSaver, onClick = onOpen)
            Spacer(modifier = Modifier.width((8 * theme.uiScale).dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = content.name.ifEmpty { "游戏内容" }, color = theme.text,
                fontSize = (WatchType.BODY * theme.textScale).sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = content.metadata.ifEmpty { "游戏卡片 · ${content.count} 个" }, color = theme.muted,
                fontSize = (WatchType.CAPTION * theme.textScale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = (2 * theme.uiScale).dp))
        }
    }
}

@Composable
internal fun FeedLoading(theme: ComposeThemeState) {
    WatchLoading(fill = true, theme = theme)
}

@Composable
internal fun FeedEmpty(message: String, action: String, theme: ComposeThemeState,
                        onAction: () -> Unit) {
    WatchEmptyState(message, action = action, onAction = onAction, fill = true, theme = theme)
}

@Composable
internal fun FeedFooter(
    loading: Boolean,
    noMore: Boolean,
    theme: ComposeThemeState,
    onLoadMore: () -> Unit,
) {
    WatchActionButton(
        text = when {
            loading -> "正在加载更多…"
            noMore -> "没有更多内容"
            else -> "上滑加载更多"
        },
        onClick = onLoadMore, enabled = !loading && !noMore,
        modifier = Modifier.fillMaxWidth().padding(top = (2 * theme.uiScale).dp),
        theme = theme,
    )
}

@Composable
internal fun ObserveFeedLoadMore(
    listState: LazyListState,
    itemCount: Int,
    loading: Boolean,
    noMore: Boolean,
    onLoadMore: () -> Unit,
) {
    val latest = rememberUpdatedState(onLoadMore)
    val currentCount = rememberUpdatedState(itemCount)
    val currentLoading = rememberUpdatedState(loading)
    val currentNoMore = rememberUpdatedState(noMore)
    LaunchedEffect(listState) {
        var requestedCount = -1
        snapshotFlow {
            val count = currentCount.value
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            when {
                count <= 0 || last < count - 3 -> 0
                currentLoading.value || currentNoMore.value -> -1
                else -> count
            }
        }.collect { count ->
            // A busy/declined request must not loop while the same page stays visible.
            if (count == 0) requestedCount = -1
            else if (count > 0 && count != requestedCount) {
                requestedCount = count
                latest.value()
            }
        }
    }
}

internal fun feedHorizontalPadding(maxWidth: Dp, theme: ComposeThemeState): Dp =
    if (!theme.roundScreen) (12 * theme.uiScale).dp
    else watchPageHorizontal(maxWidth, theme)
