package com.ronan.heyboxlite

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp

/** Long, non-paged lists keep the same crown input and end travel as short watch pages. */
@Composable
internal fun WatchList(
    modifier: Modifier = Modifier,
    spacing: Dp = watchDp(7),
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    val rotary = LocalHeyboxRotaryRequest.current
    LaunchedEffect(rotary?.serial) {
        if (rotary != null) state.scrollBy(rotary.distance.toFloat())
    }
    LazyColumn(modifier.fillMaxSize().testTag("watch-page-content").background(LocalHeyboxTheme.current.background)
        .watchHorizontalPadding(), state = state,
        contentPadding = PaddingValues(top = watchContentTop(), bottom = watchListEndPadding()),
        verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}
