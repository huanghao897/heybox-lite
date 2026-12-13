package com.ronan.heyboxlite

import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

internal data class ComposeUserSpaceRoute(
    val userId: String,
    val name: String,
    val avatar: String,
)

internal fun composeUserSpaceRoute(route: String): ComposeUserSpaceRoute {
    val query = route.substringAfter('?', "")
    val uri = Uri.parse("heybox://user?$query")
    return ComposeUserSpaceRoute(
        userId = uri.getQueryParameter("user").orEmpty(),
        name = uri.getQueryParameter("name").orEmpty(),
        avatar = uri.getQueryParameter("avatar").orEmpty(),
    )
}

@Composable
internal fun ComposeUserSpaceScreen(
    route: ComposeUserSpaceRoute,
    services: ComposeServices,
    onBack: () -> Unit,
    onOpen: (FeedItem) -> Unit,
    retainedController: ComposeUserSpaceController? = null,
) {
    val theme = LocalHeyboxTheme.current
    val controller = remember(route.userId, retainedController) {
        retainedController ?: ComposeUserSpaceController(services.api, services.cache)
    }
    val state by controller.state
    var articlesOnly by androidx.compose.runtime.remember(route.userId) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    DisposableEffect(controller, retainedController) {
        onDispose { if (retainedController == null) controller.close() }
    }
    LaunchedEffect(controller, route) { if (retainedController == null) controller.load(route) }

    val posts = remember(state.items, articlesOnly) {
        if (articlesOnly) state.items.filter { it.article } else state.items
    }
    val noImage = services.session.noImage()
    val hideCover = services.session.gameCardNoImage()
    WatchList {
        item(key = "identity", contentType = "identity") {
            WatchCard {
                ComposeAccountIdentity(state.name, "ID ${route.userId}", state.signature) {
                    val size = watchDp(42)
                    ComposeRemoteImage(state.avatar, theme, noImage, size, CircleShape,
                        "用户头像", Modifier.size(size), fallback = state.name)
                }
                if (!state.loading && state.error.isBlank()) Row(Modifier.fillMaxWidth().padding(horizontal = watchDp(4), vertical = watchDp(5))) {
                    WatchStat("关注", state.follows, Modifier.weight(1f))
                    WatchStat("粉丝", state.fans, Modifier.weight(1f))
                    WatchStat("获赞", state.likes, Modifier.weight(1f))
                }
            }
        }
        item(key = "tabs", contentType = "tabs") {
            WatchTabs("动态", "投稿", !articlesOnly,
                onFirst = { articlesOnly = false }, onSecond = { articlesOnly = true })
        }
        when {
            state.loading -> item { WatchLoading() }
            state.error.isNotBlank() -> item { WatchErrorState(state.error, { controller.load(route) }) }
            posts.isEmpty() -> item { WatchEmptyState(if (articlesOnly) "暂无投稿" else "暂无动态") }
            else -> itemsIndexed(posts, key = { index, item -> "post:$index:${item.id}" },
                contentType = { _, _ -> "post" }) { _, item ->
                ComposeFeedCard(item, theme, noImage, onOpen, null, showActions = false,
                    gameCardNoImage = hideCover)
            }
        }
    }
}
