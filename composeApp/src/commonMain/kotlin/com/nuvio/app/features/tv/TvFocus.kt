package com.nuvio.app.features.tv

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.semantics
import com.nuvio.app.core.ui.RemoteBlockedKey
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSelfDrivenKey
import com.nuvio.app.core.ui.RemoteSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Nuvio Z on a TV: the two halves of the main screen, so each can hand the remote to the other. */
internal class TvFocus {
    val menu = FocusRequester()
    val home = FocusRequester()

    /** True while Home is the page on screen and may take the remote. */
    var homeActive by mutableStateOf(false)
}

internal val LocalTvFocus = staticCompositionLocalOf<TvFocus?> { null }

internal enum class TvKey { Up, Down, Left, Right, Open, Hold, Back }

/**
 * For a surface that keeps its own selection (Home's shelves, the menu): it takes the remote as one
 * piece, draws what is selected itself, and decides what every arrow means. That keeps the order
 * the same every time, where a search for the nearest element depends on what happens to be on
 * screen. [onKey] answers whether the key was used.
 */
internal fun Modifier.tvSelfDriven(
    requester: FocusRequester,
    surface: RemoteSurface,
    onFocused: (Boolean) -> Unit,
    /** False while something else on the page has the remote, so that it is not handed back unasked. */
    reachable: () -> Boolean = { true },
    onKey: (TvKey) -> Boolean,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val currentOnKey by rememberUpdatedState(onKey)
    val press = remember { TvPress() }
    DisposableEffect(Unit) {
        onDispose {
            press.job?.cancel()
            if (TvPress.owner === press) { TvPress.owner = null; RemoteInput.selfDriven = null }
        }
    }
    this
        .focusRequester(requester)
        .onFocusChanged {
            if (press.focused == it.isFocused) return@onFocusChanged
            press.focused = it.isFocused
            if (it.isFocused) {
                TvPress.owner = press
                RemoteInput.selfDriven = surface
            } else if (TvPress.owner === press) {
                // From one page to the next, the next one may have it already.
                TvPress.owner = null
                RemoteInput.selfDriven = null
            }
            if (!it.isFocused) press.job?.cancel()
            onFocused(it.isFocused)
        }
        .onKeyEvent { event ->
            val down = event.type == KeyEventType.KeyDown
            when (event.key) {
                Key.DirectionUp -> if (down) currentOnKey(TvKey.Up) else true
                Key.DirectionDown -> if (down) currentOnKey(TvKey.Down) else true
                Key.DirectionLeft -> if (down) currentOnKey(TvKey.Left) else true
                Key.DirectionRight -> if (down) currentOnKey(TvKey.Right) else true
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (down) {
                        if (!press.down) {
                            press.down = true
                            press.held = false
                            press.job = scope.launch {
                                delay(HOLD_MS)
                                press.held = true
                                currentOnKey(TvKey.Hold)
                            }
                        } else if (!press.held) {
                            // The key repeats, so it is being held.
                            press.job?.cancel()
                            press.held = true
                            currentOnKey(TvKey.Hold)
                        }
                    } else {
                        // A release whose press began on another page is not a press here.
                        val started = press.down
                        press.down = false
                        press.job?.cancel()
                        if (started && !press.held) currentOnKey(TvKey.Open)
                    }
                    true
                }
                // Compose only passes a release on when the press was seen.
                Key.Back, Key.Escape -> if (down) true else currentOnKey(TvKey.Back)
                else -> false
            }
        }
        .semantics { if (reachable()) this[RemoteSelfDrivenKey] = surface else this[RemoteBlockedKey] = true }
        .focusable()
}

private class TvPress {
    var focused = false
    var down = false
    var held = false
    var job: Job? = null

    companion object {
        /** The surface that has the remote now. */
        var owner: TvPress? = null
    }
}

private const val HOLD_MS = 550L
