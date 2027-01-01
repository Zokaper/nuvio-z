package com.nuvio.app.features.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSurface

internal val TvMenuWidth = 84.dp
private val TvMenuOpenWidth = 264.dp

internal class TvMenuItem(
    val label: String,
    val selected: Boolean,
    val badge: Boolean = false,
    val onOpen: () -> Unit,
    val icon: @Composable (Color) -> Unit,
)

/**
 * Nuvio Z on a TV: the menu down the left side. Icons only until the remote enters it, then it opens
 * over the page with names. Entering it always starts on the page that is open.
 */
@Composable
internal fun TvMenu(
    items: List<TvMenuItem>,
    focus: TvFocus,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }
    val width by animateDpAsState(if (focused) TvMenuOpenWidth else TvMenuWidth, tween(180), label = "tv_menu_width")
    val open by animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "tv_menu_open")
    val background = MaterialTheme.colorScheme.background

    Box(modifier.fillMaxSize()) {
        // Darkens the page behind the open menu.
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = open }.background(
                Brush.horizontalGradient(
                    0f to background,
                    0.26f to background.copy(alpha = 0.985f),
                    0.5f to background.copy(alpha = 0.8f),
                    1f to background.copy(alpha = 0.45f),
                ),
            ),
        )
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(width)
                .focusProperties { canFocus = focused || RemoteInput.menuReachable }
                .tvSelfDriven(
                    requester = focus.menu,
                    surface = RemoteSurface.Menu,
                    onFocused = { now ->
                        if (now) index = items.indexOfFirst { it.selected }.coerceAtLeast(0)
                        focused = now
                    },
                ) { key ->
                    when (key) {
                        TvKey.Up -> true.also { if (index > 0) index-- else RemoteInput.enterTopBar() }
                        TvKey.Down -> true.also { index = (index + 1).coerceAtMost(items.lastIndex) }
                        TvKey.Open -> true.also { items.getOrNull(index)?.onOpen?.invoke() }
                        TvKey.Right -> true.also { onLeave() }
                        TvKey.Left, TvKey.Hold -> true
                        TvKey.Back -> false
                    }
                }
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            items.forEachIndexed { position, item ->
                TvMenuRow(item, marked = focused && position == index, open = open)
            }
        }
    }
}

@Composable
private fun TvMenuRow(item: TvMenuItem, marked: Boolean, open: Float) {
    val colors = MaterialTheme.colorScheme
    val content = when {
        marked -> colors.background
        item.selected -> colors.onBackground
        else -> colors.onBackground.copy(alpha = 0.55f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (marked) colors.onBackground else Color.Transparent)
            .focusProperties { canFocus = false }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = item.onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(56.dp).height(52.dp), contentAlignment = Alignment.Center) {
            item.icon(content)
            if (item.badge) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 13.dp).size(9.dp)
                        .clip(CircleShape).background(Color(0xFF4CD07D)),
                )
            }
        }
        Text(
            text = item.label,
            color = content,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.weight(1f).graphicsLayer { alpha = open },
        )
        Spacer(Modifier.width(8.dp))
    }
}
