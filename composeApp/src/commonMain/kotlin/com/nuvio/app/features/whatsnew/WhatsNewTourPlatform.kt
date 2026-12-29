package com.nuvio.app.features.whatsnew

import androidx.compose.runtime.Composable

/** What the tour does with input that does not arrive through Compose. Each returns whether it was used. */
internal class WhatsNewTourInput(
    val onPrevious: () -> Boolean,
    val onNext: () -> Boolean,
    /** Scrolls the last page's list; the argument is a direction and share of a step, down positive. */
    val onScroll: (Float) -> Boolean,
    /** Escape, a controller's B, or a phone's back. */
    val onBack: () -> Unit,
)

/**
 * The window the tour lives in: edge to edge on phones, over the dimmed app on a computer. The desktop
 * actual also hands the arrow keys and a controller to [input], which never reach a dialog there.
 */
@Composable
internal expect fun WhatsNewTourDialog(input: WhatsNewTourInput, content: @Composable () -> Unit)

/** Whether the device asks apps not to animate. */
@Composable
internal expect fun rememberReducedMotion(): Boolean
