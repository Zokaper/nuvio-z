package com.nuvio.app.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics

/** Nuvio Z: what shared code needs to know about being used with a remote. */
internal object RemoteInput {
    /** True on a TV, where arrows and OK are all there is. Set by Android at start. */
    var isTelevision by mutableStateOf(false)

    /** True while the player's picture is what the remote acts on, rather than one of its buttons. */
    var pictureSelected by mutableStateOf(false)
}

/**
 * For content that stays composed while something else is on screen: arrows cannot select it and a
 * screen reader does not read it. The counterpart of [nuvioBlockPointerEvents] for touch.
 */
internal fun Modifier.nuvioBlockFocus(): Modifier =
    clearAndSetSemantics {}
        .focusProperties { onEnter = { cancelFocusChange() } }
        .focusGroup()
