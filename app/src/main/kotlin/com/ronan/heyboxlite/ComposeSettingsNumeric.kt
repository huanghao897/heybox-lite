@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ronan.heyboxlite

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Slider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlin.math.roundToInt

/** Slider bounds and direct-input parsing intentionally mirror NumericSettingDialog. */
internal data class NumericSettingValue(
    val minimum: Int,
    val sliderMaximum: Int,
    val step: Int,
    val allowAboveSliderMaximum: Boolean = false,
) {
    val lowerBound: Int = minOf(minimum, sliderMaximum)
    val upperBound: Int = maxOf(minimum, sliderMaximum)
    val sliderSteps: Int = ((upperBound - lowerBound) / step.coerceAtLeast(1) - 1)
        .coerceAtLeast(0)

    fun normalize(value: Int): Int = if (allowAboveSliderMaximum) {
        maxOf(lowerBound, value)
    } else {
        value.coerceIn(lowerBound, upperBound)
    }

    fun sliderValue(value: Int): Int = normalize(value).coerceIn(lowerBound, upperBound)

    fun snapSliderValue(raw: Float): Int {
        val increment = step.coerceAtLeast(1)
        val clamped = raw.coerceIn(lowerBound.toFloat(), upperBound.toFloat())
        val snapped = ((clamped - lowerBound) / increment).roundToInt() * increment + lowerBound
        return snapped.coerceIn(lowerBound, upperBound)
    }

    fun parse(raw: String): NumericValueParseResult {
        val value = try {
            if (raw.trim().isEmpty()) throw NumberFormatException()
            raw.trim().toLong()
        } catch (_: NumberFormatException) {
            return NumericValueParseResult.Invalid("请输入整数")
        }
        if (value < lowerBound.toLong()) {
            return NumericValueParseResult.Invalid("不能小于 $lowerBound")
        }
        if (!allowAboveSliderMaximum && value > upperBound.toLong()) {
            return NumericValueParseResult.Invalid("不能大于 $upperBound")
        }
        if (value > Int.MAX_VALUE.toLong()) {
            return NumericValueParseResult.Invalid("数值过大")
        }
        return NumericValueParseResult.Valid(value.toInt())
    }

    fun display(value: Int, unit: String): String {
        val suffix = unit.trim()
        return when {
            suffix.isEmpty() -> value.toString()
            suffix == "%" -> "$value%"
            else -> "$value $suffix"
        }
    }
}

internal sealed class NumericValueParseResult {
    data class Valid(val value: Int) : NumericValueParseResult()
    data class Invalid(val message: String) : NumericValueParseResult()
}

/** The material slider owns gestures and accessibility; only the painted track is narrow. */
@Composable
private fun WatchSlider(
    title: String,
    value: Float,
    setting: NumericSettingValue,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val interaction = remember { MutableInteractionSource() }
    val dragged by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val radius by animateFloatAsState(if (dragged || pressed) 0.48f else 0.39f,
        animationSpec = tween(theme.duration(135)), label = "slider-thumb")
    val bounds = setting.lowerBound.toFloat()..setting.upperBound.toFloat()
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Slider(value = value, onValueChange = onValueChange, valueRange = bounds,
            modifier = modifier.fillMaxWidth().height(WatchTouchTarget)
                .semantics { contentDescription = "${title}滑杆" },
            interactionSource = interaction,
            thumb = {
                Canvas(Modifier.size(width = watchDp(20).coerceAtLeast(17.dp), height = WatchTouchTarget)) {
                    drawCircle(theme.accent, radius = size.minDimension * radius)
                    drawCircle(theme.onAccent, radius = size.minDimension * 0.10f)
                }
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                    val fraction = ((value - bounds.start) / (bounds.endInclusive - bounds.start)
                        .coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val start = Offset(if (rtl) size.width else 0f, center.y)
                    val end = Offset(size.width - start.x, center.y)
                    drawLine(theme.switchTrack, start, end, size.height, StrokeCap.Round)
                    drawLine(theme.accent, start, start + (end - start) * fraction, size.height, StrokeCap.Round)
                }
            })
    }
}

@Composable
internal fun ComposeSettingRange(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    unit: String,
    icon: Int? = null,
    allowAboveSliderMaximum: Boolean = false,
    onValueChange: (Int) -> Unit,
) {
    val setting = remember(min, max, step, allowAboveSliderMaximum) {
        NumericSettingValue(min, max, step, allowAboveSliderMaximum)
    }
    var committed by remember(value, setting) {
        mutableStateOf(setting.normalize(value))
    }
    var slider by remember(value, setting) {
        mutableStateOf(setting.sliderValue(value).toFloat())
    }
    var dialogOpen by remember { mutableStateOf(false) }
    val display = setting.display(committed, unit)

    Column(modifier = Modifier.fillMaxWidth()) {
        WatchRow(
            title = title,
            value = display,
            icon = icon,
            onClick = { dialogOpen = true },
        )
        WatchSlider(title, slider, setting, Modifier.padding(horizontal = watchDp(9))) { raw ->
            val bounded = setting.snapSliderValue(raw)
            slider = bounded.toFloat()
            committed = bounded
            onValueChange(bounded)
        }
    }

    if (dialogOpen) {
        ComposeNumericSettingDialog(
            title = title,
            unit = unit,
            setting = setting,
            current = committed,
            onDismiss = { dialogOpen = false },
            onValueChange = { next ->
                committed = setting.normalize(next)
                slider = setting.sliderValue(next).toFloat()
                onValueChange(next)
            },
        )
    }
}

@Composable
private fun ComposeNumericSettingDialog(
    title: String,
    unit: String,
    setting: NumericSettingValue,
    current: Int,
    onDismiss: () -> Unit,
    onValueChange: (Int) -> Unit,
) {
    var input by remember(setting, current) { mutableStateOf(current.toString()) }
    var slider by remember(setting, current) {
        mutableStateOf(setting.sliderValue(current).toFloat())
    }
    var error by remember { mutableStateOf<String?>(null) }
    val state = LocalHeyboxTheme.current

    WatchDialog(title, onDismiss, actions = {
        WatchActionButton("取消", onDismiss, Modifier.weight(1f))
        WatchActionButton("确定", {
            when (val parsed = setting.parse(input)) {
                is NumericValueParseResult.Valid -> {
                    onValueChange(parsed.value)
                    onDismiss()
                }
                is NumericValueParseResult.Invalid -> error = parsed.message
            }
        }, Modifier.weight(1f), primary = true)
    }) {
        Text(
            text = if (setting.allowAboveSliderMaximum) {
                "滑杆显示常用范围，可直接输入更高数值"
            } else {
                "拖动调整，或点击数值直接输入"
            },
            color = state.muted,
            fontSize = watchSp(WatchType.CAPTION),
        )
        WatchInput(input, {
            input = it.filter(Char::isDigit)
            error = null
        }, title, Modifier.heightIn(min = watchDp(44)), errorMessage = error.orEmpty(),
            textStyle = TextStyle(fontSize = watchSp(WatchType.TITLE), fontWeight = FontWeight.Bold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (error != null) {
            Text(error.orEmpty(), color = state.danger, fontSize = watchSp(WatchType.CAPTION))
        }
        WatchSlider(title, slider, setting) { raw ->
            val bounded = setting.snapSliderValue(raw)
            slider = bounded.toFloat()
            input = bounded.toString()
            error = null
            onValueChange(bounded)
        }
        Row(Modifier.fillMaxWidth()) {
            Text(setting.display(setting.lowerBound, unit),
                color = state.muted, fontSize = watchSp(WatchType.CAPTION))
            Spacer(Modifier.weight(1f))
            Text(setting.display(setting.upperBound, unit) +
                if (setting.allowAboveSliderMaximum) "+" else "",
                color = state.muted, fontSize = watchSp(WatchType.CAPTION))
        }
    }
}
