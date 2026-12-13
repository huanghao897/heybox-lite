package com.ronan.heyboxlite

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview

internal @Composable fun ComposeSettingsScreen(
    route: String,
    services: ComposeServices,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onSettingsChanged: () -> Unit,
) {
    when (route.substringBefore('?')) {
        "settings_home" -> ComposeSettingsHomeScreen(services, onNavigate, onBack)
        "display_settings" -> ComposeDisplaySettingsScreen(
            services, onNavigate, onBack, onSettingsChanged,
        )
        "display_preview" -> ComposeDisplayPreviewRoute(services, onBack)
        "startup_settings" -> ComposeStartupSettingsScreen(
            services, onNavigate, onBack, onSettingsChanged,
        )
        "app_settings" -> ComposeContentCacheScreen(
            services, onNavigate, onBack, onSettingsChanged,
        )
        "video_settings" -> ComposeVideoSettingsScreen(
            services, onBack, onSettingsChanged,
        )
        "splash_preview" -> ComposeSplashPreviewScreen(services, onBack)
        "about" -> ComposeAboutScreen(services, onNavigate, onBack)
        "announcement_board" -> ComposeAnnouncementBoardScreen(services, onBack)
        else -> ComposeSettingsHomeScreen(services, onNavigate, onBack)
    }
}

@Composable
private fun ComposeSettingsHomeScreen(
    services: ComposeServices,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
) {
    WatchPage("设置", onBack) {
        WatchCard {
            WatchRow(
                title = "显示",
                value = if (services.session.darkMode()) "深色" else "浅色",
                icon = R.drawable.il_palette,
                chevron = true,
                onClick = { onNavigate("display_settings") },
            )
            WatchRow(
                title = "启动与更新",
                icon = R.drawable.il_refresh,
                chevron = true,
                onClick = { onNavigate("startup_settings") },
            )
            WatchRow(
                title = "内容与缓存",
                icon = R.drawable.il_globe,
                chevron = true,
                onClick = { onNavigate("app_settings") },
            )
            WatchRow(
                title = "视频播放",
                icon = R.drawable.il_gif,
                chevron = true,
                onClick = { onNavigate("video_settings") },
            )
        }
        WatchCard {
            WatchRow(
                title = "使用教程",
                icon = R.drawable.il_reading,
                chevron = true,
                onClick = { onNavigate("tutorials") },
            )
            WatchRow(
                title = "关于",
                value = BuildConfig.VERSION_NAME,
                icon = R.drawable.il_info,
                chevron = true,
                onClick = { onNavigate("about") },
            )
        }
    }
}

@Composable
internal fun ComposeSettingChoice(
    title: String,
    options: List<String>,
    selected: Int,
    icon: Int? = null,
    onSelected: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val index = selected.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    WatchRow(
        title = title,
        value = options.getOrElse(index) { "" },
        icon = icon,
        onClick = { open = true },
    )
    if (open) {
        ComposeChoiceDialog(
            title = title,
            options = options,
            selected = index,
            onDismiss = { open = false },
            onSelected = { value ->
                open = false
                onSelected(value)
            },
        )
    }
}

@Composable
private fun ComposeChoiceDialog(
    title: String,
    options: List<String>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelected: (Int) -> Unit,
) {
    WatchDialog(title, onDismiss) {
        options.forEachIndexed { index, option ->
            WatchRow(
                title = option,
                value = if (index == selected) "当前" else "",
                onClick = { onSelected(index) },
            )
        }
    }
}

@Composable
internal fun ComposeSettingText(
    title: String,
    value: String,
    hint: String,
    icon: Int? = null,
    onValueChange: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    WatchRow(title = title, value = value, icon = icon, onClick = { open = true })
    if (open) {
        ComposeTextDialog(
            title = title,
            initial = value,
            hint = hint,
            onDismiss = { open = false },
            onConfirm = { next ->
                open = false
                onValueChange(next)
            },
        )
    }
}

@Composable
private fun ComposeTextDialog(
    title: String,
    initial: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    WatchDialog(title, onDismiss, actions = {
        WatchActionButton("取消", onDismiss, Modifier.weight(1f))
        WatchActionButton("确定", { onConfirm(text.trim()) }, Modifier.weight(1f), primary = true)
    }) {
        WatchInput(text, { text = it }, title, Modifier.heightIn(min = watchDp(44)), hint = hint)
    }
}

@Composable
internal fun ComposeConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    WatchDialog(title, onDismiss, actions = {
        WatchActionButton("取消", onDismiss, Modifier.weight(1f))
        WatchActionButton("确认", {
            onConfirm()
            onDismiss()
        }, Modifier.weight(1f), primary = true)
    }) {
        Text(message, color = LocalHeyboxTheme.current.muted,
            fontSize = watchSp(WatchType.SECONDARY), lineHeight = watchLineHeight(WatchType.SECONDARY))
    }
}

@Preview(showBackground = true, widthDp = 192, heightDp = 192)
@Composable
private fun ComposeSettingsPreview() {
    val state = composePreviewTheme(roundScreen = true)
    HeyboxComposeTheme(state) {
        WatchPage("设置", null) {
            WatchCard {
                WatchRow("显示", "深色", R.drawable.il_palette)
                WatchRow("内容与缓存", icon = R.drawable.il_globe)
                WatchRow("视频播放", icon = R.drawable.il_gif)
                WatchRow("关于", BuildConfig.VERSION_NAME, R.drawable.il_info)
            }
        }
    }
}
