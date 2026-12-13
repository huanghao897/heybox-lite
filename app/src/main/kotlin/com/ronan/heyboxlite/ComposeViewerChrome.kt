package com.ronan.heyboxlite

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ComposeViewerChrome(
    round: Boolean,
    current: Int,
    count: Int,
    originalEnabled: Boolean,
    originalLoaded: Boolean,
    loading: Boolean,
    onOriginal: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    imageAvailable: Boolean = true,
) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag("viewer-chrome")) {
        val shortSide = minOf(maxWidth, maxHeight)
        val counter = if (count > 1) "${current + 1}/$count" else null
        val showOriginal = imageAvailable && originalEnabled && !originalLoaded
        if (round) {
            val target = (shortSide * .16f).coerceIn(WatchTouchTarget, 44.dp)
            val side = shortSide * .12f
            val edge = shortSide * .24f
            ViewerIcon(R.drawable.ic_close, "关闭图片", target, true, onClose,
                Modifier.align(Alignment.TopStart).padding(start = side, top = edge))
            if (imageAvailable) {
                ViewerIcon(R.drawable.ic_download, "下载图片", target, true, onSave,
                    Modifier.align(Alignment.BottomStart).padding(start = side, bottom = edge))
            }
            if (counter != null) {
                ViewerCounter(counter, Modifier.align(Alignment.TopCenter)
                    .padding(top = shortSide * .07f).widthIn(max = shortSide * .48f))
            }
            if (showOriginal) {
                ViewerRoundOriginal(target, loading, onOriginal,
                    Modifier.align(Alignment.CenterEnd).padding(end = side))
            }
        } else {
            val target = (shortSide * .18f).coerceIn(48.dp, 56.dp)
            val inset = (shortSide * .10f).coerceIn(16.dp, 32.dp)
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(start = inset, end = inset, top = inset),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                ViewerIcon(R.drawable.ic_close, "关闭图片", target, false, onClose)
                if (counter != null) ViewerCounter(counter, Modifier.padding(start = 8.dp))
            }
            if (imageAvailable) {
                val sidePadding = 8.dp
                val gap = 4.dp
                val originalWidth = maxWidth - target - sidePadding * 2 - gap
                Row(Modifier.align(Alignment.BottomCenter)
                    .padding(start = sidePadding, end = sidePadding, bottom = inset),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically) {
                    ViewerIcon(R.drawable.ic_download, "下载图片", target, false, onSave)
                    if (showOriginal) ViewerOriginal(target, originalWidth, loading, onOriginal)
                }
            }
        }
    }
}

@Composable
private fun ViewerCounter(value: String, modifier: Modifier) {
    Text(value, color = Color.White, fontSize = watchSp(WatchType.CAPTION),
        letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.background(Color.Black.copy(alpha = .54f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp).testTag("viewer-counter"))
}

@Composable
private fun ViewerIcon(icon: Int, name: String, target: Dp, round: Boolean,
                       action: () -> Unit, modifier: Modifier = Modifier) {
    ViewerAction(modifier.size(target), Modifier.size(target - if (round) 8.dp else 12.dp),
        action, label = name) {
        Icon(painterResource(icon), name,
            Modifier.size((if (round) WatchIcon.LARGE else WatchIcon.XLARGE).dp), tint = Color.White)
    }
}

@Composable
private fun ViewerRoundOriginal(target: Dp, loading: Boolean, action: () -> Unit, modifier: Modifier) {
    ViewerAction(modifier.size(target).testTag("viewer-original")
        .semantics { contentDescription = "查看原图" }, Modifier.size(target - 8.dp),
        action, enabled = !loading, opacity = .54f) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(WatchIcon.SMALL.dp), color = Color.White,
                strokeWidth = 1.5.dp, trackColor = Color.Transparent)
        } else {
            val labelSize = watchSp(WatchType.BODY)
            val fontSize = with(LocalDensity.current) {
                labelSize.toDp().coerceAtMost(WatchIcon.LARGE.dp).toSp()
            }
            Text("原", color = Color.White, fontSize = fontSize, lineHeight = fontSize,
                fontWeight = FontWeight.Medium, letterSpacing = 0.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ViewerOriginal(target: Dp, availableWidth: Dp, loading: Boolean, action: () -> Unit,
                           modifier: Modifier = Modifier) {
    val fontSize = watchSp(WatchType.SECONDARY)
    val glyphWidth = with(LocalDensity.current) { fontSize.toDp() }
    val compact = glyphWidth * 4 + 20.dp > availableWidth
    val width = maxOf(76.dp, glyphWidth * (if (compact) 2 else 4) + 20.dp)
        .coerceAtMost(availableWidth.coerceAtLeast(0.dp))
    val label = if (compact) {
        if (loading) "稍候" else "原图"
    } else {
        if (loading) "正在加载" else "查看原图"
    }
    ViewerAction(modifier.width(width).heightIn(min = target).testTag("viewer-original"),
        Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = maxOf(28.dp, target - 12.dp)),
        action, enabled = !loading, label = "查看原图", opacity = .54f) {
        Text(label, color = Color.White, fontSize = fontSize,
            lineHeight = watchLineHeight(WatchType.SECONDARY), fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
private fun ViewerAction(modifier: Modifier, surface: Modifier, action: () -> Unit,
                         enabled: Boolean = true, label: String? = null, opacity: Float = .42f,
                         content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val theme = LocalHeyboxTheme.current
    val scale by animateFloatAsState(if (pressed && theme.motionLevel != MotionLevel.OFF) .93f else 1f,
        tween(theme.duration(if (pressed) 70 else 130)), label = "viewer-action-press")
    // Only paint the inner surface; the surrounding space still accepts taps.
    Box(modifier.clickable(interactionSource = interaction, indication = null, enabled = enabled,
        role = Role.Button, onClickLabel = label, onClick = action),
        contentAlignment = Alignment.Center) {
        Box(surface.graphicsLayer { scaleX = scale; scaleY = scale }
            .background(Color.Black.copy(alpha = opacity + if (pressed) .14f else 0f), CircleShape)
            .border(Dp.Hairline, Color.White.copy(alpha = if (pressed) .38f else .20f), CircleShape),
            contentAlignment = Alignment.Center) { content() }
    }
}
