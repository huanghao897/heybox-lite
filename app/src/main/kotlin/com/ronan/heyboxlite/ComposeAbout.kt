package com.ronan.heyboxlite

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun ComposeAboutScreen(
    services: ComposeServices,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
) {
    var checking by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateChecker.Result?>(null) }
    var showFeedbackGroup by rememberSaveable { mutableStateOf(false) }
    var live by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        live = true
        onDispose { live = false }
    }
    WatchPage("关于", onBack) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.mipmap.about_app_mark),
                contentDescription = "heybox Lite",
                colorFilter = ColorFilter.tint(LocalHeyboxTheme.current.text),
                modifier = Modifier.size(watchDp(58)),
            )
            Spacer(modifier = Modifier.height(watchDp(7)))
            Text(
                text = "heybox Lite",
                color = LocalHeyboxTheme.current.text,
                fontSize = watchSp(WatchType.TITLE),
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}",
                color = LocalHeyboxTheme.current.muted,
                fontSize = watchSp(WatchType.CAPTION),
                modifier = Modifier.padding(top = watchDp(3)),
            )
            Text(
                text = "开发者：Ronan",
                color = LocalHeyboxTheme.current.text,
                fontSize = watchSp(WatchType.BODY),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = watchDp(5)),
            )
        }

        WatchSectionTitle("信息")
        WatchCard {
            WatchRow(
                title = "公告列表",
                icon = R.drawable.il_info,
                onClick = { onNavigate("announcement_board") },
            )
            WatchRow(
                title = "交流群",
                icon = R.drawable.il_qr,
                onClick = { showFeedbackGroup = true },
            )
            WatchRow(
                title = "检查更新",
                value = if (checking) "检查中" else "",
                icon = R.drawable.il_update,
                enabled = !checking,
                onClick = {
                    if (!checking) {
                        checking = true
                        services.toast.show("正在检查更新")
                        UpdateChecker.check(
                            BuildConfig.VERSION_NAME,
                            services.session,
                            services.session.testReleaseId(),
                            object : UpdateChecker.Callback {
                                override fun onResult(result: UpdateChecker.Result) {
                                    if (!live || services.activity.isFinishing) return
                                    checking = false
                                    if (result.updateAvailable) update = result
                                    val message = result.checkMessage()
                                    if (message.isNotEmpty()) services.toast.show(message)
                                }

                                override fun onError(message: String) {
                                    if (!live || services.activity.isFinishing) return
                                    checking = false
                                    services.toast.show("检查更新失败：$message")
                                }
                            },
                        )
                    }
                },
            )
            WatchRow(
                title = "GitHub 项目",
                icon = R.drawable.il_globe,
                onClick = { onNavigate("open_url?url=https%3A%2F%2Fgithub.com%2Fhuanghao897%2Fheybox-lite") },
            )
        }

        WatchSectionTitle("说明")
        WatchCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = watchDp(14), vertical = watchDp(12)),
            ) {
                Text(
                    text = "支持 Android 7.0 及以上系统",
                    color = LocalHeyboxTheme.current.text,
                    fontSize = watchSp(WatchType.SECONDARY),
                    lineHeight = watchLineHeight(WatchType.SECONDARY),
                )
                Text(
                    text = "基于 HeyWear 进行二次开发与方屏适配，非官方应用。",
                    color = LocalHeyboxTheme.current.muted,
                    fontSize = watchSp(WatchType.SECONDARY),
                    lineHeight = watchLineHeight(WatchType.SECONDARY),
                    modifier = Modifier.padding(top = watchDp(7)),
                )
            }
        }
    }
    ComposeAboutDialogs(showFeedbackGroup, update,
        onFeedbackDismiss = { showFeedbackGroup = false },
        onUpdateDismiss = { update = null },
        onDownload = { result ->
            update = null
            val url = result.downloadUrl.ifEmpty { result.releaseUrl }
            onNavigate("update_download?url=${android.net.Uri.encode(url)}")
        },
    )
}

@Composable
internal fun ComposeAboutDialogs(
    feedbackVisible: Boolean,
    update: UpdateChecker.Result?,
    onFeedbackDismiss: () -> Unit,
    onUpdateDismiss: () -> Unit,
    onDownload: (UpdateChecker.Result) -> Unit,
) {
    if (feedbackVisible) ComposeFeedbackGroupDialog(onFeedbackDismiss)
    else update?.let { result ->
        ComposeUpdateDialog(result, onUpdateDismiss) { onDownload(result) }
    }
}

@Composable
private fun ComposeUpdateDialog(
    result: UpdateChecker.Result,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    WatchDialog("发现新版本 ${result.version}", onDismiss, actions = {
        WatchActionButton("稍后", onDismiss, Modifier.weight(1f))
        WatchActionButton("下载", onDownload, Modifier.weight(1f), primary = true)
    }) {
        Text(
            text = "当前版本：${BuildConfig.VERSION_NAME}\n最新版本：${result.version}" +
                    (if (result.title.isNotBlank()) "\n发布标题：${result.title.trim()}" else "") +
                    "\n\n更新内容：\n" + result.notes.ifBlank { "暂无更新内容说明" }.take(1800),
            color = LocalHeyboxTheme.current.muted,
            fontSize = watchSp(WatchType.SECONDARY),
            lineHeight = watchLineHeight(WatchType.SECONDARY),
        )
    }
}

@Composable
internal fun ComposeAnnouncementBoardScreen(services: ComposeServices, onBack: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableStateOf(0) }
    var live by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf(listOf(composeWelcomeAnnouncement())) }
    var selected by remember { mutableStateOf<AnnouncementChecker.Item?>(null) }
    val policy = remember { AnnouncementPolicy(services.activity) }

    DisposableEffect(Unit) {
        live = true
        onDispose { live = false }
    }
    LaunchedEffect(refresh) {
        loading = true
        AnnouncementChecker.load(object : AnnouncementChecker.Callback {
            override fun onResult(value: MutableList<AnnouncementChecker.Item>) {
                if (!live || services.activity.isFinishing) return
                items = listOf(composeWelcomeAnnouncement()) +
                        value.filter { it.id != COMPOSE_WELCOME_ID }
                loading = false
            }

            override fun onError(message: String) {
                if (!live || services.activity.isFinishing) return
                items = listOf(composeWelcomeAnnouncement())
                loading = false
                services.toast.show("公告加载失败，已显示本地欢迎公告")
            }
        })
    }

    WatchPage("公告", onBack) {
        WatchRow(
            title = if (loading) "加载中" else "刷新公告",
            icon = R.drawable.il_refresh,
            enabled = !loading,
            onClick = { refresh += 1 },
        )
        items.forEach { item ->
            WatchCard(onClick = { selected = item }) {
                if (item.title.isNotBlank() || item.updatedAt.isNotBlank()) {
                    WatchRow(
                        title = item.title.ifBlank { item.updatedAt },
                        value = if (item.title.isNotBlank()) item.updatedAt else "",
                        chevron = true,
                    )
                }
                Text(
                    text = item.content.take(200),
                    color = LocalHeyboxTheme.current.text,
                    fontSize = watchSp(WatchType.SECONDARY),
                    lineHeight = watchLineHeight(WatchType.SECONDARY),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = watchDp(11), vertical = watchDp(5)),
                )
            }
        }
    }

    selected?.let { item ->
        ComposeAnnouncementDialog(
            item = item,
            onDismiss = { selected = null },
            onAcknowledge = {
                if (item.id == COMPOSE_WELCOME_ID) services.session.markAnnouncementSeen(item.id)
                selected = null
            },
            onSuppress = {
                policy.suppress(item.id)
                if (item.id == COMPOSE_WELCOME_ID) services.session.markAnnouncementSeen(item.id)
                selected = null
            },
        )
    }
}

@Composable
internal fun ComposeAnnouncementDialog(
    item: AnnouncementChecker.Item,
    onDismiss: () -> Unit,
    onAcknowledge: () -> Unit,
    onSuppress: () -> Unit,
) {
    WatchDialog(item.title, onDismiss, actions = {
        WatchActionButton("不再提醒", onSuppress, Modifier.weight(1f))
        WatchActionButton("知道了", onAcknowledge, Modifier.weight(1f), primary = true)
    }) {
        Text(item.content, color = LocalHeyboxTheme.current.muted,
            fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY))
    }
}

private const val COMPOSE_WELCOME_ID = "welcome-heybox-lite-1.77"

private fun composeWelcomeAnnouncement(): AnnouncementChecker.Item = AnnouncementChecker.Item(
    COMPOSE_WELCOME_ID,
    "欢迎使用 heybox Lite",
    "欢迎使用 heybox Lite。这里会放版本公告和重要提醒。\n\n" +
            "遇到 bug 或有建议，可以加入交流群：781941517。\n\n" +
            "本项目仅用于学习、研究与个人使用，请在遵守平台规则的前提下使用",
    "normal",
    BuildConfig.VERSION_NAME,
    true,
    true,
)
