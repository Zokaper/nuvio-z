package com.nuvio.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The drag handle of a list, for a remote, which has nothing to drag with: OK picks the row up, up and
 * down move it, and OK puts it down. Leaving the handle puts it down too. Every step is already saved.
 */
@Composable
internal fun NuvioRemoteDragHandle(
    contentDescription: String,
    tint: Color,
    /** One place up (-1) or down (1). */
    onMove: (direction: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.nuvio.colors
    var held by remember { mutableStateOf(false) }
    val move by rememberUpdatedState(onMove)
    val intoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val margin = with(LocalDensity.current) { 140.dp.toPx() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    IconButton(
        onClick = { held = !held },
        modifier = modifier
            .onSizeChanged { size = it }
            .bringIntoViewRequester(intoView)
            .onFocusChanged { if (!it.isFocused) held = false }
            .onPreviewKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionUp -> -1
                    Key.DirectionDown -> 1
                    Key.DirectionLeft, Key.DirectionRight -> 0
                    else -> return@onPreviewKeyEvent false
                }
                if (!held) return@onPreviewKeyEvent false
                if (direction != 0 && event.type == KeyEventType.KeyDown) {
                    move(direction)
                    scope.launch {
                        // The row glides to its new place, so ask until it has arrived. With room around it:
                        // the page's title lies over the top of the list.
                        repeat(FollowSteps) {
                            delay(FOLLOW_STEP_MS)
                            intoView.bringIntoView(Rect(0f, -margin, size.width.toFloat(), size.height + margin))
                        }
                    }
                }
                true
            }
            .then(if (held) Modifier.background(colors.accent, CircleShape) else Modifier),
    ) {
        Icon(
            imageVector = if (held) Icons.Rounded.UnfoldMore else Icons.Rounded.Menu,
            contentDescription = contentDescription,
            tint = if (held) colors.onAccent else tint,
        )
    }
}

private const val FollowSteps = 5
private const val FOLLOW_STEP_MS = 90L
