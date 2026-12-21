package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposeReadingStatsScreen(
    controller: ComposeReadingCenterController,
    browsing: Boolean,
    onBrowse: () -> Unit,
    onBack: () -> Unit,
) {
    val state = controller.state.value?.report
    when {
        state == null -> ReadingPage("阅读统计") {
            if (controller.loading.value) FeedLoading(LocalHeyboxTheme.current)
            else WatchErrorState("暂时无法读取统计", controller::open)
        }
        browsing -> ReadingDayScreen(state, controller.daysAgo, controller::browse, onBack)
        else -> ReadingStatsContent(state, onBrowse)
    }
}

@Composable
internal fun ReadingStatsContent(state: ComposeReadingStatsState, onBrowse: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    ReadingPage("阅读统计") {
        Column(Modifier.fillMaxWidth().testTag("reading-totals"), horizontalAlignment = Alignment.CenterHorizontally) {
            ReadingLabel("今日 · ${state.todayDateLabel}", color = theme.accent, weight = FontWeight.Medium)
            ReadingDuration(state.todayMs, if (state.todayMs >= 3_600_000L) 28f else 34f, animate = true)
            ReadingLabel("累计 ${compactReadingTime(state.totalMs)}", Modifier.padding(top = watchDp(3)),
                color = theme.text, size = WatchType.BODY, weight = FontWeight.Medium, center = true)
            val days = if (readingFontScale() > 1.2f)
                "连续${state.streak}天 · 共${state.readingDays}天" else "连续 ${state.streak} 天 · 共读 ${state.readingDays} 天"
            ReadingLabel(days,
                Modifier.padding(top = watchDp(3)), center = true)
        }
        ReadingCalendarPanel(state, onBrowse)
        ReadingHeading("近 7 天")
        WeeklyReadingChart(state)
        ReadingHeading("阅读偏好")
        ReadingPreferenceBar(state)
        ReadingHeading("常逛社区")
        ReadingCommunityRanking(state.topics)
        ReadingHeading("个人纪录")
        val compact = theme.roundScreen && readingFontScale() > 1.15f
        ReadingPanel(Modifier.testTag("reading-records")) {
            Metric("最长连续", "${state.longestStreak} 天")
            Metric("累计阅读", "${state.readingDays} 天")
            if (state.bestStamp != null) {
                val duration = compactReadingTime(state.bestMs)
                Metric(if (compact) "最佳日" else "单日最长", if (compact) duration.replace(" ", "") else duration)
                val best = state.bestStamp
                Metric(if (compact) "日期" else "最活跃", "${best.take(4)}-${best.substring(4, 6)}-${best.takeLast(2)}")
            }
        }
        ReadingLabel("自 ${state.since.take(4)} 年 ${readingDate(state.since)} 起统计天数，每天满 1 分钟计入连续阅读。",
            Modifier.padding(horizontal = watchDp(7)), color = theme.subtle, center = theme.roundScreen)
        ReadingHeading("阅读洞察")
        ReadingPanel(Modifier.testTag("reading-insight"), color = theme.accentSurface) {
            ReadingLabel(state.insight, color = theme.text, size = WatchType.BODY, weight = FontWeight.Medium)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, marker: Color? = null) {
    val theme = LocalHeyboxTheme.current
    WatchLabelValue(Modifier.fillMaxWidth(), title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (marker != null) Box(Modifier.size(7.dp).background(marker, CircleShape))
            ReadingLabel(label)
        }
    }, value = {
        ReadingLabel(value, color = theme.text, size = WatchType.BODY, weight = FontWeight.Medium)
    })
}

@Composable
private fun ReadingPreferenceBar(state: ComposeReadingStatsState) {
    val theme = LocalHeyboxTheme.current
    val secondary = theme.accent.copy(alpha = .46f).compositeOver(theme.panel)
    ReadingPanel(Modifier.testTag("reading-preference")) {
        if (state.totalMs == 0L) {
            ReadingLabel("阅读后会显示文章和帖子的时长占比。")
            return@ReadingPanel
        }
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (state.article.fraction > 0) {
                Box(Modifier.weight(state.article.fraction).fillMaxHeight().background(theme.accent))
            }
            if (state.post.fraction > 0) {
                Box(Modifier.weight(state.post.fraction).fillMaxHeight().background(secondary))
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val short = maxWidth < 131.dp * readingFontScale()
            Column(verticalArrangement = Arrangement.spacedBy(watchDp(6))) {
                for ((index, part) in listOf(state.article, state.post).withIndex()) {
                    val name = if (index == 0) "文章" else "帖子"
                    val ink = if (index == 0) theme.accent else secondary
                    val time = compactReadingTime(part.milliseconds)
                    if (short) Metric("$name ${part.percent}%", time, ink)
                    else Metric(name, "${part.percent}% · $time", ink)
                }
            }
        }
        if (state.totalCount > 0) ReadingLabel("今天 ${state.todayCount} 篇 · 累计 ${state.totalCount} 篇",
            Modifier.fillMaxWidth(), center = true)
    }
}

@Composable
private fun ReadingCommunityRanking(topics: List<ReadingStatsTopicState>) {
    val theme = LocalHeyboxTheme.current
    val compact = theme.roundScreen && readingFontScale() > 1.15f
    Column(Modifier.fillMaxWidth().testTag("reading-communities").padding(horizontal = watchDp(10)),
        verticalArrangement = Arrangement.spacedBy(watchDp(if (compact) 8 else 10))) {
        if (topics.isEmpty()) ReadingLabel("还没有带社区的阅读记录。", Modifier.fillMaxWidth(), center = true)
        topics.forEachIndexed { index, topic ->
            Column(verticalArrangement = Arrangement.spacedBy(watchDp(4))) {
                val full = compactReadingTime(topic.milliseconds)
                val duration = if (compact) full.replace(" ", "") else full
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val minWidth = if (compact) 54 + duration.length * 7 else 62 + duration.length * 9
                    val stacked = maxWidth < minWidth.dp * readingFontScale()
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(watchDp(6))) {
                            ReadingLabel("${index + 1}", color = theme.accent, weight = FontWeight.SemiBold)
                            Text(topic.name, Modifier.weight(1f), theme.text,
                                fontSize = watchSp(WatchType.BODY), fontWeight = FontWeight.Medium,
                                lineHeight = watchLineHeight(WatchType.BODY), maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            if (!stacked) ReadingLabel(duration)
                        }
                        if (stacked) ReadingLabel(duration)
                    }
                }
                ReadingBar(topic.fraction)
            }
        }
    }
}
