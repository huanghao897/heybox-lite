package com.ronan.heyboxlite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Equal thresholds on every theme. Mix against the surface in sRGB to preserve low-intensity detail. */
@Composable
private fun readingColors(): List<Color> {
    val theme = LocalHeyboxTheme.current
    return remember(theme) {
        listOf(theme.panelElevated) + listOf(.30f, .53f, .76f, 1f).map {
            theme.accent.copy(alpha = it).compositeOver(theme.panel)
        }
    }
}

/** Off-screen charts wait for their first visible frame. Drop the position observer afterwards. */
@Composable
private fun chartEntrance(duration: Int, stagger: Boolean = false): Pair<Modifier, State<Float>> {
    val level = LocalHeyboxTheme.current.motionLevel
    var visible by rememberSaveable { mutableStateOf(false) }
    val immediate = level == MotionLevel.OFF || (stagger && level != MotionLevel.FULL)
    val observe = if (visible || immediate) Modifier else Modifier.onGloballyPositioned {
        if (it.boundsInWindow().height > it.size.height * .2f) visible = true
    }
    return observe to readingAnimation(if (visible || immediate) 1f else 0f, duration, stagger)
}

@Composable
internal fun ReadingHeatmap(
    days: List<ReadingStatsDayState>,
    summary: String,
    modifier: Modifier = Modifier,
    mini: Boolean = false,
) {
    val rows = if (mini) 1 else 7
    val cols = days.size / rows
    val theme = LocalHeyboxTheme.current
    val colors = readingColors()
    val (entrance, progress) = chartEntrance(420, stagger = true)
    // Keep one animation clock and one drawing layer for the entire calendar.
    Box(modifier.then(entrance).aspectRatio(cols.toFloat() / rows).clearAndSetSemantics { contentDescription = summary }
        .drawWithCache {
            val stride = minOf(size.width / cols, size.height / rows)
            val edge = stride * .77f
            val pad = (stride - edge) / 2f
            val cell = Size(edge, edge)
            val corner = CornerRadius(edge * .23f)
            val outline = Stroke(.8.dp.toPx())
            val today = Stroke(1.dp.toPx())
            val gap = stride * .065f
            val border = Size(edge + gap * 2, edge + gap * 2)
            val ring = CornerRadius(corner.x + gap)
            val origin = (size.width - stride * cols) / 2f
            onDrawBehind {
                val time = progress.value
                for (col in 0 until cols) {
                    val alpha = (time * 1.65f - .65f * col / (cols - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                    val x = origin + col * stride + pad
                    for (row in 0 until rows) {
                        val day = days[col * rows + row]
                        if (day.future) continue
                        val y = row * stride + pad
                        if (!day.recorded) {
                            drawRoundRect(theme.hairline, Offset(x, y), cell, corner, outline, alpha)
                        } else {
                            drawRoundRect(colors[day.level], Offset(x, y), cell, corner, alpha = alpha)
                        }
                        if (day.isToday) {
                            drawRoundRect(theme.text, Offset(x - gap, y - gap), border, ring, today, alpha)
                        }
                    }
                }
            }
        })
}

@Composable
internal fun ReadingCalendarPanel(state: ComposeReadingStatsState, onBrowse: () -> Unit) {
    val theme = LocalHeyboxTheme.current
    val colors = readingColors()
    val summary = remember(state) {
        "最近 12 个自然周，已记录 ${state.knownDays} 天，阅读 ${state.calendarDays} 天。" +
            "每列从周一到周日，空心表示尚未记录，实心灰色表示未读，今天有描边。点击逐日查看。"
    }
    ReadingPanel(Modifier.testTag("reading-calendar"), onClick = onBrowse) {
        val compact = readingFontScale() > 1.18f
        val caption = if (compact) "12 周 · ${state.calendarDays} 天" else "近 12 周 · 阅读 ${state.calendarDays} 天"
        ReadingLabel(caption, Modifier.fillMaxWidth(), theme.text, WatchType.BODY, FontWeight.SemiBold, center = true)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ReadingHeatmap(state.calendar, summary, Modifier.testTag("reading-grid").widthIn(max = 256.dp).fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            ReadingLabel("少")
            colors.forEach { color ->
                Box(Modifier.padding(start = 3.dp).size(8.dp).background(color, RoundedCornerShape(2.dp)))
            }
            ReadingLabel("多", Modifier.padding(start = 3.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            ReadingLabel("逐日查看", color = theme.accent, weight = FontWeight.Medium)
            Icon(painterResource(R.drawable.il_chevron), null, tint = theme.accent, modifier = Modifier.size(14.dp))
        }
    }
    if (state.knownDays <= state.todayIndex) {
        ReadingLabel("空心格尚未记录", Modifier.fillMaxWidth(), center = true)
    }
}

@Composable
internal fun WeeklyReadingChart(state: ComposeReadingStatsState) {
    val theme = LocalHeyboxTheme.current
    val (entrance, progress) = chartEntrance(360)
    val other = readingColors()[2]
    val summary = remember(state) {
        state.weekDays.joinToString("，") { "${it.date} ${it.description}" }
    }
    ReadingPanel(Modifier.testTag("reading-week")) {
        if (state.weekTotalMs == 0L) {
            ReadingLabel("暂无阅读时长", Modifier.fillMaxWidth().padding(vertical = watchDp(7))
                .clearAndSetSemantics { contentDescription = summary }, center = true)
        } else Canvas(entrance.fillMaxWidth().height(watchDp(60)).clearAndSetSemantics { contentDescription = summary }) {
            val column = size.width / 7
            val width = minOf(column * .53f, 18.dp.toPx())
            val corner = CornerRadius(width / 2)
            val scale = progress.value
            for (i in 0..6) {
                val day = state.weekDays[i]
                if (day.milliseconds == 0L) continue
                val height = (size.height * day.fraction).coerceAtLeast(2.dp.toPx()) * scale
                drawRoundRect(if (day.isToday) theme.accent else other,
                    Offset(column * (i + .5f) - width / 2, size.height - height), Size(width, height), corner)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            state.weekDays.forEach { day ->
                ReadingLabel(if (!day.recorded) "–" else if (day.isToday) "今" else day.label,
                    Modifier.weight(1f), if (day.isToday) theme.accent else theme.muted, center = true)
            }
        }
        val total = compactReadingTime(state.weekTotalMs)
        val details = if (state.weekKnownDays == 7) "日均 ${compactReadingTime(state.weekAverageMs)}"
            else "已记录 ${state.weekKnownDays} 天"
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val split = maxWidth < 176.dp * readingFontScale()
            val separator = if (split) "\n" else " · "
            ReadingLabel("合计 $total$separator$details", Modifier.fillMaxWidth(), center = true)
        }
    }
}
