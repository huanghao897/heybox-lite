package com.ronan.heyboxlite

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle

@Composable
internal fun ComposeCommentEditor(state: ComposeCommentEditorState, actions: ComposeCommentActions) {
    val theme = LocalHeyboxTheme.current
    WatchDialog(if (state.replyId.isBlank()) "发表评论" else "回复评论", actions::dismiss,
        actions = {
            WatchActionButton("取消", actions::dismiss, Modifier.weight(1f))
            WatchActionButton(if (state.sending) "发送中" else "发送", actions::send,
                Modifier.weight(1f), enabled = !state.sending && state.text.isNotBlank(),
                primary = true)
        }) {
        if (state.recipient.isNotBlank()) Text("回复 ${state.recipient}", color = theme.muted,
            fontSize = watchSp(WatchType.CAPTION))
        WatchInput(state.text, actions::changeText, if (state.replyId.isBlank()) "评论内容" else "回复内容",
            modifier = Modifier.heightIn(min = watchDp(80)).testTag("comment-editor-text"),
            hint = "友好交流，理性讨论", errorMessage = state.error, enabled = !state.sending, singleLine = false,
            textStyle = TextStyle(fontSize = watchSp(WatchType.BODY), lineHeight = watchLineHeight(WatchType.BODY)))
        if (state.error.isNotBlank()) Text(state.error, color = theme.danger, fontSize = watchSp(WatchType.CAPTION))
    }
}
