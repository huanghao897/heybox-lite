package com.ronan.heyboxlite

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

internal data class ComposeCheckinLeaderboardState(
    val loading: Boolean = false,
    val errorMessage: String = "",
    val data: CheckinLeaderboard.Data? = null,
)

internal class ComposeCheckinLeaderboardController(
    private val coordinator: CheckinCenterCoordinator,
) {
    var uiState by mutableStateOf(ComposeCheckinLeaderboardState())
        private set

    private var closed = false
    private var started = false
    private var generation = 0

    fun start() {
        if (closed || started) return
        started = true
        refresh()
    }

    fun close() {
        closed = true
        generation++
    }

    fun refresh() {
        if (closed || uiState.loading) return
        val request = ++generation
        uiState = uiState.copy(loading = true, errorMessage = "")
        coordinator.getLeaderboard(object : CheckinCenterClient.Callback<CheckinLeaderboard.Data> {
            override fun onSuccess(value: CheckinLeaderboard.Data) {
                if (closed || request != generation) return
                uiState = uiState.copy(loading = false, errorMessage = "", data = value)
            }

            override fun onError(error: CheckinCenterClient.ApiError) {
                if (closed || request != generation) return
                uiState = uiState.copy(
                    loading = false,
                    errorMessage = error?.message?.takeIf { it.isNotEmpty() } ?: "排行榜加载失败",
                )
            }
        })
    }
}

@Composable
internal fun ComposeCheckinLeaderboardScreen(
    services: ComposeServices,
    onBack: () -> Unit,
) {
    HeyboxComposeTheme(services.theme) {
        val coordinator = services.checkin
        if (coordinator == null) {
            WatchPage("排行榜", onBack) { WatchEmptyState("排行榜服务暂不可用") }
            return@HeyboxComposeTheme
        }
        val controller = remember(coordinator) {
            ComposeCheckinLeaderboardController(coordinator)
        }
        DisposableEffect(controller) {
            controller.start()
            onDispose { controller.close() }
        }
        ComposeCheckinLeaderboardContent(controller.uiState, onBack, controller::refresh,
            noImage = services.session.noImage())
    }
}

@Composable
internal fun ComposeCheckinLeaderboardContent(
    state: ComposeCheckinLeaderboardState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    noImage: Boolean = false,
    imageLoader: ComposeImageLoader = ExistingComposeImageLoader,
) {
    val entries = state.data?.checkin.orEmpty()
    val theme = LocalHeyboxTheme.current
    val width = LocalConfiguration.current.screenWidthDp.dp
    val stacked = width - watchPageHorizontal(width, theme) * 2 < 145.dp * theme.textScale * LocalDensity.current.fontScale
    when {
        state.loading -> WatchLoading(Modifier.testTag("watch-page-content"), label = "正在读取排行榜", fill = true)
        state.errorMessage.isNotEmpty() -> WatchErrorState(state.errorMessage, onRetry, Modifier.testTag("watch-page-content"),
            retryLabel = "重新加载", fill = true)
        else -> WatchList(spacing = watchDp(2)) {
            item(key = "leaderboard-title", contentType = "heading") {
                val inset = maxOf(watchDp(6), watchLeadingHeadingHorizontal(width * WATCH_CONTENT_RATIO, theme))
                WatchLabelValue(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = watchDp(3)), title = {
                    Text("连续签到", color = theme.text, fontSize = watchSp(WatchType.SUBTITLE),
                        lineHeight = watchLineHeight(WatchType.SUBTITLE), fontWeight = FontWeight.SemiBold)
                }, value = {
                    Text("${entries.size} 人", color = theme.muted, fontSize = watchSp(WatchType.CAPTION))
                })
            }
            if (entries.isEmpty()) item { WatchEmptyState("暂无数据", icon = R.drawable.il_leaderboard) }
            items(entries.size, contentType = { "ranking" }) { index ->
                ComposeCheckinLeaderboardRow(entries[index], noImage, imageLoader, stacked)
            }
        }
    }
}

@Composable
private fun ComposeCheckinLeaderboardRow(
    entry: CheckinLeaderboard.Entry,
    noImage: Boolean,
    imageLoader: ComposeImageLoader,
    stacked: Boolean,
) {
    val theme = LocalHeyboxTheme.current
    val avatarSize = watchDp(28)
    Row(Modifier.fillMaxWidth().padding(vertical = watchDp(5)), verticalAlignment = Alignment.CenterVertically) {
        Text(entry.rank.toString(), color = if (entry.rank <= 3) theme.accent else theme.muted,
            fontSize = watchSp(WatchType.SECONDARY), fontWeight = FontWeight.SemiBold,
            lineHeight = watchLineHeight(WatchType.SECONDARY),
            modifier = Modifier.widthIn(min = watchDp(22)).padding(end = watchDp(3)))
        ComposeRemoteImage(entry.avatarUrl, theme, noImage, avatarSize, CircleShape,
            "${entry.displayName}头像", loader = imageLoader, fallback = entry.initial)
        WatchLabelValue(Modifier.weight(1f).padding(horizontal = watchDp(6)), stackValue = stacked, title = {
            Text(entry.displayName, color = theme.text, fontSize = watchSp(WatchType.BODY),
                lineHeight = watchLineHeight(WatchType.BODY), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }, value = {
            Text(entry.valueLabel, color = if (entry.rank <= 3) theme.accent else theme.muted,
                fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY),
                fontWeight = FontWeight.SemiBold)
        })
    }
}

@Preview(name = "Leaderboard square", showBackground = true, widthDp = 320, heightDp = 420)
@Composable
private fun ComposeCheckinLeaderboardPreview() {
    val data = CheckinLeaderboard.Data(
        listOf(
            CheckinLeaderboard.Entry(1, "夜航星", 32, "32 天", "夜"),
            CheckinLeaderboard.Entry(2, "小盒子", 28, "28 天", "小"),
            CheckinLeaderboard.Entry(3, "观测员", 21, "21 天", "观"),
        ),
        emptyList(),
    )
    HeyboxComposeTheme(composePreviewTheme(roundScreen = false)) {
        ComposeCheckinLeaderboardContent(
            ComposeCheckinLeaderboardState(data = data),
            onBack = {},
            onRetry = {},
        )
    }
}
