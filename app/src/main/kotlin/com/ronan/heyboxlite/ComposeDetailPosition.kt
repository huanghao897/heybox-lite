package com.ronan.heyboxlite

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState

/** Only body rows count towards progress. The list also contains a header, actions and comments. */
internal data class ComposeDetailPosition(
    val index: Int = 0,
    val offset: Int = 0,
    val passed: Int = 0,
    val rows: Int = 0,
) {
    val hasProgress: Boolean get() = index > 0 || offset > 0
    val fraction: Float? get() = if (rows > 0 && passed in 0..rows) passed.toFloat() / rows else null

    companion object {
        fun from(state: LazyListState, detail: ComposeDetailState? = null): ComposeDetailPosition {
            val index = state.firstVisibleItemIndex
            val offset = state.firstVisibleItemScrollOffset
            if (detail == null || detail.content.isEmpty() || detail.loading || detail.error.isNotEmpty() ||
                state.layoutInfo.visibleItemsInfo.isEmpty()) return ComposeDetailPosition(index, offset)
            val firstBody = if (detail.body?.optString("_fallback_notice").isNullOrBlank()) 1 else 2
            val rows = if (detail.useImagePager) composeDetailBodyRows(detail.content, true).size else detail.content.size
            // Fully passed rows at the saved anchor, not a guessed percentage of variable-height text.
            return ComposeDetailPosition(index, offset, (index - firstBody).coerceIn(0, rows), rows)
        }

        fun save(context: Context, account: String, postId: String, value: ComposeDetailPosition) {
            val key = "$account:$postId"
            context.getSharedPreferences("compose-reading-position", Context.MODE_PRIVATE).edit()
                .putInt("$key:index", value.index).putInt("$key:offset", value.offset)
                .putInt("$key:passed", value.passed).putInt("$key:rows", value.rows).apply()
        }

        fun restore(context: Context, account: String, postId: String): ComposeDetailPosition {
            val prefs = context.getSharedPreferences("compose-reading-position", Context.MODE_PRIVATE)
            val key = "$account:$postId"
            return ComposeDetailPosition(prefs.getInt("$key:index", 0).coerceAtLeast(0),
                prefs.getInt("$key:offset", 0).coerceAtLeast(0),
                prefs.getInt("$key:passed", 0), prefs.getInt("$key:rows", 0))
        }
    }
}
