package com.ronan.heyboxlite

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun ComposeCheckinAccountCard(
    status: CheckinCenterClient.Status,
    stage: ComposeCheckinStage,
    onLogin: () -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val account = status.account
    val connected = account.state.equals("connected", true)
    val statusText = checkinAccountStatusText(status, stage, connected)
    val statusColor = checkinAccountStatusColor(status, stage, connected)

    WatchPanel(Modifier.testTag("checkin-account-card")) {
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "登录小黑盒", onClick = onLogin)
            .padding(horizontal = watchDp(12), vertical = watchDp(9)),
            verticalArrangement = Arrangement.spacedBy(watchDp(4))) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(watchDp(5))) {
                Icon(painterResource(R.drawable.il_calendar), null, tint = statusColor,
                    modifier = Modifier.size(watchDp(WatchIcon.LARGE)))
                Text(statusText, Modifier.weight(1f), color = statusColor,
                    fontSize = watchSp(WatchType.SECONDARY), fontWeight = FontWeight.SemiBold,
                    lineHeight = watchLineHeight(WatchType.SECONDARY))
                Icon(painterResource(R.drawable.il_chevron), null, tint = theme.muted,
                    modifier = Modifier.size(watchDp(WatchIcon.SMALL)))
            }
            WatchLabelValue(Modifier.fillMaxWidth(), title = {
                Text(account.displayName.ifEmpty { "小黑盒账号" }, color = theme.text,
                    fontSize = watchSp(WatchType.BODY), fontWeight = FontWeight.Medium,
                    lineHeight = watchLineHeight(WatchType.BODY), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }, value = {
                Text(account.externalIdMasked.ifEmpty { "尚未连接" }, color = theme.muted,
                    fontSize = watchSp(WatchType.CAPTION), lineHeight = watchLineHeight(WatchType.CAPTION))
            })
        }
        if (connected) {
            CheckinDivider()
            WatchLabelValue(Modifier.fillMaxWidth().padding(horizontal = watchDp(12), vertical = watchDp(9)),
                title = {
                    CheckinScheduleField("下次签到时段", checkinWindow(status.task).ifEmpty { "未设置" },
                        WatchType.BODY)
                }, value = {
                    CheckinScheduleField("预计执行", CheckinTaskSettingsView.scheduleLabel(status.task),
                        WatchType.TITLE)
                })
        }
    }
}

@Composable
private fun CheckinScheduleField(label: String, value: String, size: Float) {
    val theme = LocalHeyboxTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(watchDp(2))) {
        Text(label, color = theme.muted, fontSize = watchSp(WatchType.CAPTION),
            lineHeight = watchLineHeight(WatchType.CAPTION))
        Text(value, color = theme.text, fontSize = watchSp(size), lineHeight = watchLineHeight(size),
            fontWeight = FontWeight.SemiBold)
    }
}

private fun checkinAccountStatusText(
    status: CheckinCenterClient.Status,
    stage: ComposeCheckinStage,
    connected: Boolean,
): String = when {
    !connected -> "等待手机号登录"
    stage == ComposeCheckinStage.RUNNING -> "签到执行中"
    status.membership.required && !status.membership.entitled -> "等待开通会员"
    status.task.platformBlocked || status.task.signBlocked -> "自动签到已暂停"
    status.task.active() -> "自动签到已开启"
    else -> "自动签到未开启"
}

@Composable
private fun checkinAccountStatusColor(
    status: CheckinCenterClient.Status,
    stage: ComposeCheckinStage,
    connected: Boolean,
): Color {
    val theme = LocalHeyboxTheme.current
    return if (connected && stage != ComposeCheckinStage.RUNNING &&
        status.task.active() && (!status.membership.required || status.membership.entitled)
    ) theme.accent else theme.muted
}
