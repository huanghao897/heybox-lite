package com.ronan.heyboxlite

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview

@Composable
internal fun ComposeSearchScreen(
    query: String,
    items: List<FeedItem>,
    loading: Boolean,
    noMore: Boolean,
    services: ComposeServices,
    onQueryChange: (String) -> Unit,
    onOpen: (FeedItem) -> Unit,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    observeLoadMore: Boolean = true,
    history: List<String> = emptyList(),
    onClearHistory: () -> Unit = {},
    error: String = "",
    onRetry: () -> Unit = onLoadMore,
) {
    HeyboxComposeTheme(services.theme) {
        val rotary = services.theme.rotaryRequest
        LaunchedEffect(rotary?.serial) {
            if (rotary != null) listState.scrollBy(rotary.distance.toFloat())
        }
        val theme = services.theme
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val horizontal = feedHorizontalPadding(maxWidth, theme)
            if (observeLoadMore) {
                ObserveFeedLoadMore(listState, items.size, loading, noMore || error.isNotBlank(), onLoadMore)
            }
            Scaffold(
                modifier = Modifier.testTag("search-page-content"),
                containerColor = theme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Box(Modifier.fillMaxWidth().padding(horizontal = horizontal)) {
                        ComposeLeadingSearchInput(query, WATCH_SEARCH_LABEL, onQueryChange)
                    }
                },
            ) { insets ->
                // Reserve the measured field and round-screen inset in the content, not the viewport.
                val listModifier = Modifier.fillMaxSize().padding(horizontal = horizontal)
                val resultPadding = PaddingValues(
                    top = insets.calculateTopPadding() + watchDp(8),
                    bottom = watchListEndPadding(),
                )
                when {
                    query.isBlank() && history.isNotEmpty() -> ComposeSearchHistory(
                        history, onQueryChange, onClearHistory, listState,
                        modifier = listModifier, topPadding = insets.calculateTopPadding(),
                    )
                    loading && items.isEmpty() -> WatchLoading(Modifier.padding(insets), fill = true)
                    error.isNotBlank() && items.isEmpty() -> LazyColumn(
                        state = listState,
                        modifier = listModifier,
                        verticalArrangement = Arrangement.Center,
                        contentPadding = resultPadding,
                    ) {
                        item { WatchErrorState(error, onRetry) }
                    }
                    items.isEmpty() && query.isNotBlank() && !noMore -> WatchEmptyState(
                        "暂时没找到相关帖子", action = "继续查找", onAction = onLoadMore,
                        modifier = Modifier.padding(insets), fill = true,
                    )
                    items.isEmpty() -> WatchEmptyState(
                        if (query.isBlank()) "输入关键词开始搜索" else "没有找到相关帖子",
                        modifier = Modifier.padding(insets), fill = true,
                    )
                    else -> LazyColumn(
                        state = listState,
                        modifier = listModifier,
                        contentPadding = resultPadding,
                        verticalArrangement = Arrangement.spacedBy(watchDp(7)),
                    ) {
                        itemsIndexed(
                            items = items,
                            key = { index, item -> item.id.ifEmpty { "search-$index" } },
                        ) { _, item ->
                            ComposeFeedCard(
                                item = item,
                                theme = theme,
                                noImage = services.session.noImage(),
                                onOpen = onOpen,
                                onAction = null,
                                showActions = false,
                                gameCardNoImage = services.session.gameCardNoImage(),
                            )
                        }
                        item {
                            if (error.isNotBlank()) WatchErrorState(error, onRetry)
                            else FeedFooter(loading, noMore, theme, onLoadMore)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Search field", showBackground = true, widthDp = 360, heightDp = 120)
@Composable
private fun ComposeSearchFieldPreview() {
    val theme = composePreviewTheme(roundScreen = false)
    HeyboxComposeTheme(theme) {
        ComposeSearchInput("", "搜索帖子、作者或关键词", {})
    }
}
