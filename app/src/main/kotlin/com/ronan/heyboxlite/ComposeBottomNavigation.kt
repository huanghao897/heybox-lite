package com.ronan.heyboxlite

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

internal class ComposeBottomNavItem(
    val label: String,
    val key: String,
    @DrawableRes val icon: Int,
    val click: Runnable,
)

/** Snapshot state shared between the Java facade and the Compose capsule. */
internal class ComposeBottomNavState(
    theme: ComposeThemeState,
    surface: Color,
    selectionSurface: Color,
    dimensions: ResponsiveDock.Dimensions,
) {
    val items = mutableStateListOf<ComposeBottomNavItem>()
    var theme by mutableStateOf(theme)
    var surface by mutableStateOf(surface)
    var selectionSurface by mutableStateOf(selectionSurface)
    var dimensions by mutableStateOf(dimensions)
    val selection = mutableStateOf<String?>(null)

    fun apply(tokens: ThemeTokens, round: Boolean, uiScale: Float, textScale: Float) {
        theme = composeThemeState(tokens, uiScale, textScale, round)
        surface = tokens.dockSurface().asComposeColor()
        selectionSurface = tokens.navSelection().asComposeColor()
    }
}

@Composable
internal fun ComposeBottomNavigation(
    state: ComposeBottomNavState,
    motion: Boolean,
) {
    val theme = state.theme
    val dimensions = state.dimensions
    val density = LocalDensity.current
    val iconSize = with(density) { dimensions.iconSize.toDp() }
    val selected = state.selection.value
    val count = state.items.size
    val index = state.items.indexOfFirst { it.key == selected }
    val position by animateFloatAsState(
        targetValue = index.coerceAtLeast(0).toFloat(),
        animationSpec = tween(if (motion) theme.duration(180) else 0),
        label = "dockSelection",
    )
    // Draw once behind both targets. Offsets are already in physical pixels.
    Row(Modifier.fillMaxSize().selectableGroup().drawBehind {
        val inset = dimensions.paddingHorizontal.toFloat()
        val top = dimensions.paddingVertical.toFloat()
        val faceTop = (top - inset).coerceAtLeast(0f)
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(state.surface, Offset(0f, faceTop),
            Size(size.width, size.height - faceTop * 2), radius)
        if (index >= 0) {
            val slot = size.width / count
            val tab = if (layoutDirection == LayoutDirection.Rtl) count - 1 - position else position
            drawRoundRect(state.selectionSurface, Offset(slot * tab + inset, top),
                Size(slot - 2 * inset, size.height - 2 * top), radius)
        }
    }) {
        state.items.forEach { item ->
            key(item.key) {
                DockItem(item, item.key == selected, iconSize, theme, motion)
            }
        }
    }
}

@Composable
private fun RowScope.DockItem(
    item: ComposeBottomNavItem,
    active: Boolean,
    iconSize: Dp,
    theme: ComposeThemeState,
    motion: Boolean,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (motion && pressed) 0.91f else 1f,
        animationSpec = tween(if (motion) theme.duration(if (pressed) 90 else 160) else 0),
        label = "dockPress",
    )
    Box(
        Modifier.weight(1f).fillMaxHeight()
            .testTag("bottom-nav-${item.key}")
            .semantics { contentDescription = item.label }
            .selectable(selected = active, interactionSource = interaction,
                indication = null, role = Role.Tab, onClick = { item.click.run() }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(item.icon), contentDescription = null,
            tint = if (active) theme.text else theme.subtle,
            modifier = Modifier.size(iconSize).graphicsLayer {
                scaleX = scale
                scaleY = scale
            })
    }
}
