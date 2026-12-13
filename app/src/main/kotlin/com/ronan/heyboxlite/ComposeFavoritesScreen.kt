package com.ronan.heyboxlite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposeFavoritesScreen(
    state: ComposeSavedPostsState,
    folders: List<ComposeFavoriteFolder>,
    selectedTab: ComposeFavoriteTab,
    foldersLoading: Boolean,
    foldersError: String,
    services: ComposeServices,
    onTabChange: (ComposeFavoriteTab) -> Unit,
    onOpen: (FeedItem) -> Unit,
    onOpenFolder: (ComposeFavoriteFolder) -> Unit,
    onAction: (FeedItem, FeedAction) -> Unit,
    onRetry: () -> Unit,
    onRetryFolders: () -> Unit,
    onBack: () -> Unit,
    listState: LazyListState,
    actionRevision: Int = 0,
) {
    val theme = services.theme
    ObserveSavedRotary(listState, services)
    SavedPage("我的收藏", theme, onBack) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)
            .testTag("favorites-list"),
            contentPadding = PaddingValues(bottom = watchListEndPadding()),
            verticalArrangement = Arrangement.spacedBy(watchDp(7))) {
            item(key = "favorites-tabs", contentType = "tabs") {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // The first scrolling controls fit the upper arc without a fixed toolbar.
                    val top = if (theme.roundScreen) watchHeaderTop(maxWidth / WATCH_CONTENT_RATIO, theme) else 0.dp
                    WatchTabs("帖子", "收藏夹", selectedTab == ComposeFavoriteTab.POSTS,
                        onFirst = { onTabChange(ComposeFavoriteTab.POSTS) },
                        onSecond = { onTabChange(ComposeFavoriteTab.FOLDERS) },
                        modifier = Modifier.padding(top = top)
                            .padding(horizontal = watchLeadingHeadingHorizontal(maxWidth, theme))
                            .testTag("favorites-tabs"))
                }
            }
            val posts = selectedTab == ComposeFavoriteTab.POSTS
            val error = if (posts) state.error else foldersError
            val empty = if (posts) state.items.isEmpty() else folders.isEmpty()
            val loading = if (posts) state.loading else foldersLoading
            val retry = if (posts) onRetry else onRetryFolders
            if (!empty && error.isNotBlank()) item(key = "favorites-error", contentType = "error") {
                SavedLoadError(error, true, retry)
            }
            if (empty) item(key = "favorites-empty", contentType = "empty") {
                Box(Modifier.fillMaxWidth().fillParentMaxHeight(0.55f), Alignment.Center) {
                    when {
                        loading -> FeedLoading(theme)
                        error.isNotBlank() -> WatchErrorState("加载失败", retry)
                        else -> WatchEmptyState(if (posts) "暂无内容" else "暂无收藏夹",
                            icon = R.drawable.il_bookmark)
                    }
                }
            } else if (posts) items(state.items, key = { "post:${it.id}" }, contentType = { "post" }) { item ->
                ComposeFeedCard(item, theme, services.session.noImage(),
                    onOpen, onAction, favorite = item.favorited,
                    gameCardNoImage = services.session.gameCardNoImage(), actionRevision = actionRevision)
            } else items(folders, key = { "folder:${it.id.ifEmpty { it.name }}" }, contentType = { "folder" }) { folder ->
                WatchPanel {
                    WatchRow(folder.name.ifBlank { "默认收藏夹" },
                        value = folder.count.takeIf { it > 0 }?.toString().orEmpty(),
                        icon = R.drawable.il_bookmark, chevron = true) { onOpenFolder(folder) }
                }
            }
        }
    }
}

@Composable
internal fun ComposeFavoriteFolderScreen(
    title: String,
    state: ComposeSavedPostsState,
    services: ComposeServices,
    onOpen: (FeedItem) -> Unit,
    onAction: (FeedItem, FeedAction) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    listState: LazyListState,
    actionRevision: Int = 0,
) {
    ObserveSavedRotary(listState, services)
    SavedPage(title.ifBlank { "收藏夹" }, services.theme, onBack) {
        SavedFavoritePosts(state, services, listState, onOpen, onAction, onRetry, actionRevision)
    }
}

@Composable
private fun ColumnScope.SavedFavoritePosts(
    state: ComposeSavedPostsState,
    services: ComposeServices,
    listState: LazyListState,
    onOpen: (FeedItem) -> Unit,
    onAction: (FeedItem, FeedAction) -> Unit,
    onRetry: () -> Unit,
    actionRevision: Int,
) {
    if (state.items.isNotEmpty() && state.error.isNotBlank()) SavedLoadError(state.error, true, onRetry)
    when {
        state.items.isEmpty() && state.loading -> FeedLoading(services.theme)
        state.items.isEmpty() && state.error.isNotBlank() -> SavedError("加载失败", onRetry)
        state.items.isEmpty() -> SavedEmpty("暂无内容", R.drawable.il_bookmark)
        else -> LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = watchContentTop(), bottom = watchListEndPadding()),
            verticalArrangement = Arrangement.spacedBy(watchDp(7))) {
            items(state.items, key = { it.id }) { item ->
                ComposeFeedCard(item, services.theme, services.session.noImage(),
                    onOpen, onAction, favorite = item.favorited,
                    gameCardNoImage = services.session.gameCardNoImage(), actionRevision = actionRevision)
            }
        }
    }
}
