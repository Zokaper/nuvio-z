package com.nuvio.app.features.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * Keeps a row that is resting at its start at its start when something new arrives in front.
 *
 * A keyed row holds on to the card it was showing, so the title you watched last came in off the left edge and
 * had to be scrolled to. A row the viewer has moved is left alone.
 */
@Composable
internal fun KeepRowAtStart(listState: LazyListState, firstKey: String?) {
    val seen = remember(listState) { arrayOf(firstKey) }
    // Before the row is measured, so it never shows the wrong place for a frame.
    SideEffect {
        if (seen[0] == firstKey) return@SideEffect
        seen[0] = firstKey
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            listState.requestScrollToItem(0)
        }
    }
}
