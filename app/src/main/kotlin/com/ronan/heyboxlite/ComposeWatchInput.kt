package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The full surface accepts focus, including the padding around a short value. */
@Composable
internal fun WatchInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String = "",
    enabled: Boolean = true,
    errorMessage: String = "",
    singleLine: Boolean = true,
    textStyle: TextStyle = TextStyle(fontSize = watchSp(WatchType.BODY)),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    background: Color = LocalHeyboxTheme.current.panelElevated,
) {
    val theme = LocalHeyboxTheme.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(watchDp(WatchRadius.MEDIUM))
    val outline = when {
        !enabled -> Color.Transparent
        errorMessage.isNotBlank() -> theme.danger
        focused -> theme.accent
        else -> theme.hairline
    }
    val style = textStyle.copy(color = if (enabled) theme.text else theme.muted, letterSpacing = 0.sp)
    BasicTextField(
        value = value, onValueChange = onValueChange, enabled = enabled, singleLine = singleLine,
        textStyle = style, keyboardOptions = keyboardOptions, visualTransformation = visualTransformation,
        cursorBrush = SolidColor(theme.accent), interactionSource = interaction,
        modifier = modifier.fillMaxWidth().clip(shape).background(background).border(1.dp, outline, shape)
            .semantics {
                contentDescription = label
                if (errorMessage.isNotBlank()) error(errorMessage)
            },
        decorationBox = { input ->
            // Overlay the hint so typing the first character never moves the cursor vertically.
            Box(Modifier.fillMaxWidth().heightIn(min = watchTouchDp(40))
                .padding(horizontal = watchDp(9), vertical = watchDp(7)),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty() && hint.isNotBlank()) {
                    Text(hint, Modifier.fillMaxWidth(), style = style.copy(color = theme.subtle), maxLines = 3)
                }
                input()
            }
        },
    )
}
