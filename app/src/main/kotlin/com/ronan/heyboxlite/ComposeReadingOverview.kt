package com.ronan.heyboxlite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun ReadingOverview(state: ComposeReadingStatsState, onClick: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    val scale = readingFontScale()
    val goal = state.goalMinutes
    val percent = (state.todayMs.toDouble() / (goal.coerceAtLeast(1) * READING_MINUTE) * 100).toInt()
    val wideTime = state.todayMs >= 60 * READING_MINUTE
    val summary = remember(state) {
        "今日阅读 ${Format.readingDuration(state.todayMs)}，连续 ${state.streak} 天。" +
            (if (goal > 0) "目标 $goal 分钟，完成 $percent%。" else "") +
            "近七天，" + state.weekDays.joinToString("，") { "${it.date} ${it.description}" } + "。查看阅读统计"
    }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("reading-overview")
        .clip(RoundedCornerShape(watchDp(10))).readingPress(onClick)
        .clearAndSetSemantics { contentDescription = summary }) {
        val width = maxWidth
        val diameter = minOf(width * .80f, 154.dp)
        val compact = theme.roundScreen && scale > 1.1f
        val large = compact || diameter < 119.dp
        val side = !theme.roundScreen && width >= (if (wideTime) 209.dp else 152.dp) * scale
        val arc = theme.roundScreen && !large && goal > 0
        val align = if (side) Alignment.Start else Alignment.CenterHorizontally
        Column(Modifier.fillMaxWidth().padding(bottom = 3.dp), horizontalAlignment = align,
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else watchDp(8))) {
            if (arc) {
                Box(Modifier.size(diameter, diameter * .77f), contentAlignment = Alignment.TopCenter) {
                    ReadingGoalRing(state.goalFraction, Modifier.fillMaxSize(), arc = true)
                    Column(Modifier.padding(top = diameter * .135f),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        ReadingLabel("今日阅读", weight = FontWeight.Medium)
                        ReadingDuration(state.todayMs, if (wideTime) 28f else if (diameter >= 142.dp) 36f else 32f, animate = true)
                        val caption = when {
                            percent >= 100 -> "已达标 · $goal 分"
                            goal >= 100 || scale > 1.05f -> "$percent% · $goal 分"
                            else -> "目标 $goal 分 · $percent%"
                        }
                        ReadingLabel(caption, color = theme.accent, weight = FontWeight.Medium)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = align) {
                        ReadingLabel("今日阅读", weight = FontWeight.Medium)
                        ReadingDuration(state.todayMs, if (compact || wideTime || width < 154.dp) 28f else 34f, animate = true)
                        if (side && goal > 0) ReadingLabel("目标 $goal 分钟")
                    }
                    if (side && goal > 0) {
                        Box(Modifier.size(60.dp * scale.coerceAtMost(1.2f)), contentAlignment = Alignment.Center) {
                            ReadingGoalRing(state.goalFraction, Modifier.fillMaxSize())
                            ReadingLabel(if (percent > 100) "达标" else "$percent%", color = theme.accent,
                                size = WatchType.BODY, weight = FontWeight.SemiBold)
                        }
                    }
                }
                if (!side && goal > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReadingGoalRing(state.goalFraction, Modifier.size(if (compact) 21.dp else 26.dp))
                        val caption = if (percent >= 100) "已达标 · $goal 分" else "$percent% · $goal 分"
                        ReadingLabel(caption, color = theme.accent, center = true)
                    }
                }
            }
            val compactRound = compact && state.streak < 100
            val row = side || width >= 160.dp * scale || arc || compactRound
            val strip = minOf(width * when {
                compactRound -> .35f
                row -> .42f
                else -> .60f
            }, 96.dp)
            val streak = if (compactRound) "连续${state.streak}天" else "连续 ${state.streak} 天"
            if (row && width - strip > (40 + state.streak.toString().length * 7).dp * scale) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (side) Arrangement.SpaceBetween
                        else Arrangement.spacedBy(watchDp(9), Alignment.CenterHorizontally)) {
                    ReadingHeatmap(state.weekDays, "近 7 天", Modifier.width(strip), mini = true)
                    ReadingLabel(streak, color = theme.text, weight = FontWeight.Medium)
                }
            } else {
                ReadingHeatmap(state.weekDays, "近 7 天", Modifier.width(strip), mini = true)
                ReadingLabel(streak, color = theme.text, weight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ReadingGoalRing(fraction: Float, modifier: Modifier, arc: Boolean = false) {
    val theme = LocalHeyboxTheme.current
    val progress = readingAnimation(fraction, 400)
    Canvas(modifier) {
        val stroke = (size.width * if (arc) .047f else .11f).coerceIn(3.dp.toPx(), 8.dp.toPx())
        val d = size.width - stroke
        val start = if (arc) 152f else -90f
        val sweep = if (arc) 236f else 360f
        val origin = Offset(stroke / 2, stroke / 2)
        val style = Stroke(stroke, cap = StrokeCap.Round)
        drawArc(theme.panelElevated, start, sweep, false, origin, Size(d, d), style = style)
        if (progress.value > 0f) {
            drawArc(theme.accent, start, sweep * progress.value, false, origin, Size(d, d), style = style)
        }
    }
}
