@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ronan.heyboxlite

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.airbnb.lottie.RenderMode
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

/** The gesture is Material's nested-scroll implementation; the header uses the official asset. */
@Composable
internal fun OfficialPullRefreshBox(
    refreshing: Boolean,
    enabled: Boolean,
    active: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val state = remember { OfficialPullRefreshState() }
    var requestPending by remember { mutableStateOf(false) }
    var releaseConfirmed by remember { mutableStateOf(false) }
    val showingRefresh = refreshing || requestPending
    state.transitionMs = theme.duration(240)
    LaunchedEffect(requestPending) {
        if (requestPending) {
            // Material must observe a refresh cycle even when the request finishes synchronously
            // or is declined because a page is already loading.
            withFrameNanos { }
            requestPending = false
        }
    }
    LaunchedEffect(theme.motionLevel) {
        if (theme.motionLevel == MotionLevel.OFF) state.snapTo(if (showingRefresh) 1f else 0f)
    }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val headerHeight = minOf(watchDp(70), maxHeight * 0.28f)
        val headerPx = with(LocalDensity.current) { headerHeight.toPx() }
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            // Normal up travels parent-first, but cancellation reaches children first.
            // Keep refresh blocked until this observer confirms an unconsumed up;
            // a child's cancel-triggered release can run before our synthetic up.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                releaseConfirmed = false
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.none { it.pressed }) {
                        releaseConfirmed = event.changes.any { it.previousPressed } &&
                            event.changes.none { it.isConsumed }
                    }
                } while (event.changes.any { it.pressed })
            }
        }.pullToRefresh(
            isRefreshing = showingRefresh,
            state = state,
            enabled = enabled,
            threshold = headerHeight,
            onRefresh = {
                requestPending = true
                if (enabled && active && releaseConfirmed) onRefresh()
            },
        )) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationY = state.distanceFraction * headerPx
            }, content = content)
            OfficialRefreshHeader(
                state = state,
                refreshing = showingRefresh,
                active = active,
                animationSize = headerHeight * (5f / 7f),
                modifier = Modifier.fillMaxWidth().height(headerHeight).graphicsLayer {
                    translationY = (state.distanceFraction - 1f) * headerPx
                },
            )
        }
    }
}

@Stable
internal class OfficialPullRefreshState : PullToRefreshState {
    private val position = Animatable(0f)
    var transitionMs = 240
    override val distanceFraction: Float get() = position.value
    override val isAnimating: Boolean get() = position.isRunning

    override suspend fun animateToThreshold() = settle(1f)
    override suspend fun animateToHidden() = settle(0f)
    override suspend fun snapTo(targetValue: Float) { position.snapTo(targetValue) }

    private suspend fun settle(target: Float) {
        // Material awaits this before every child fling, even when no header was pulled.
        if (position.value == target && !position.isRunning) return
        if (transitionMs > 0) {
            position.animateTo(target, tween(transitionMs, easing = LinearOutSlowInEasing))
        } else {
            // Even tween(0) waits for a frame before returning control to the list.
            position.snapTo(target)
        }
    }
}

@Composable
private fun OfficialRefreshHeader(
    state: PullToRefreshState,
    refreshing: Boolean,
    active: Boolean,
    animationSize: Dp,
    modifier: Modifier,
) {
    val theme = LocalHeyboxTheme.current
    val result = rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.official_pull_refresh))
    // Refresh is live status feedback, not a decorative page transition. Low-RAM
    // watches default to motion OFF and may also set the system animator scale to 0.
    val pulled by remember(state) { derivedStateOf { state.distanceFraction > 0.4f } }
    val playing = active && (refreshing || pulled)
    val animatedProgress by animateLottieCompositionAsState(
        composition = result.value,
        isPlaying = playing,
        iterations = LottieConstants.IterateForever,
        restartOnPlay = true,
        ignoreSystemAnimatorScale = true,
    )
    Box(modifier.semantics {
        if (refreshing || state.distanceFraction > 0f) {
            contentDescription = "下拉刷新"
            stateDescription = when {
                refreshing -> "正在刷新"
                state.distanceFraction >= 1f -> "松开刷新"
                else -> "下拉刷新"
            }
            progressBarRangeInfo = if (refreshing) ProgressBarRangeInfo.Indeterminate else
                ProgressBarRangeInfo(state.distanceFraction.coerceIn(0f, 1f), 0f..1f)
        }
    }, contentAlignment = Alignment.Center) {
        if (result.isFailure) {
            Icon(painterResource(R.drawable.il_refresh), null,
                modifier = Modifier.size(watchDp(WatchIcon.XLARGE)), tint = theme.muted)
        } else {
            LottieAnimation(
                composition = result.value,
                progress = {
                    if (state.distanceFraction == 0f && !refreshing) 0f
                    else animatedProgress
                },
                modifier = Modifier.size(animationSize),
                renderMode = RenderMode.AUTOMATIC,
            )
        }
    }
}
