package com.nuvio.app.features.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.details.components.ImdbRatingSourceLabel
import kotlinx.coroutines.delay

/** What the TV pages are made of: one picture, one kind of button, one panel, one ring. */

internal val TvSelected = Color(0xFFF5F6F7)
internal val TvOnSelected = Color(0xFF111111)
private val TvQuiet = Color(0xFF1F2124)
private val TvPanelColor = Color(0xFF17181A)

/** The selection is white, and stands a little off what it is around. */
internal fun Modifier.tvRing(selected: Boolean, corner: Dp, color: Color = Color.White): Modifier = if (!selected) this else drawWithContent {
    drawContent()
    val off = 4.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-off, -off),
        size = Size(size.width + off * 2, size.height + off * 2),
        cornerRadius = CornerRadius(corner.toPx() + off),
        style = Stroke(3.5.dp.toPx()),
    )
}

/** A finger or a mouse, for a page that keeps its own selection. */
@Composable
internal fun Modifier.tvTap(onTap: () -> Unit): Modifier = this
    .focusProperties { canFocus = false }
    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)

/** A page that is the only thing on screen has the remote from the start, and again once a panel over it goes. */
@Composable
internal fun TvTakeRemote(requester: FocusRequester, focused: () -> Boolean, active: Boolean = true) {
    val covered = RemoteInput.modals > 0
    LaunchedEffect(covered, active) {
        if (covered || !active) return@LaunchedEffect
        repeat(20) {
            withFrameNanos { }
            if (focused()) return@LaunchedEffect
            runCatching { requester.requestFocus() }
            delay(50)
        }
    }
}

/** The picture at the top right, going out to the left and down into the page. [dimmed] when rows pass over it. */
@Composable
internal fun BoxScope.TvPagePicture(image: String?, width: Dp, dimmed: Boolean = false, quiet: Boolean = false) {
    val background = MaterialTheme.colorScheme.background
    val area = Modifier.align(Alignment.TopEnd).width(width).height(width * 9f / 16f)
    Crossfade(image, area, tween(320), label = "tv_page_picture") { shown ->
        if (!shown.isNullOrBlank()) {
            NuvioAsyncImage(
                model = shown,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
            )
        }
    }
    Box(
        area.drawWithCache {
            // Quiet: text stands on most of it, not only on its left part.
            val side = if (quiet) Brush.horizontalGradient(0f to background, 0.18f to background.copy(alpha = 0.9f), 0.6f to background.copy(alpha = 0.55f), 0.94f to Color.Transparent) else Brush.horizontalGradient(
                0f to background,
                0.14f to background.copy(alpha = 0.9f),
                0.29f to background.copy(alpha = 0.62f),
                0.57f to Color.Transparent,
            )
            val bottom = Brush.verticalGradient(
                (if (dimmed) 0.2f else 0.43f) to Color.Transparent,
                (if (dimmed) 0.5f else 0.77f) to background.copy(alpha = 0.7f),
                (if (dimmed) 0.78f else 1f) to background,
            )
            onDrawBehind {
                drawRect(side)
                drawRect(bottom)
            }
        },
    )
}

/** Facts with dots between them, an age in a frame, and the IMDb score. */
@Composable
internal fun TvFacts(facts: List<String>, age: String? = null, imdb: String? = null, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    Row(
        modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        facts.filter { it.isNotBlank() }.forEachIndexed { at, fact ->
            if (at > 0) TvDot()
            Text(fact, style = style, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        age?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Text(
                text = it,
                modifier = Modifier
                    .drawWithContent {
                        drawContent()
                        drawRoundRect(Color.White.copy(alpha = 0.45f), cornerRadius = CornerRadius(5.dp.toPx()), style = Stroke(1.dp.toPx()))
                    }
                    .padding(horizontal = 7.dp, vertical = 1.dp),
                style = style.copy(fontSize = 14.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                maxLines = 1,
            )
        }
        imdb?.let {
            if (facts.isNotEmpty() || age != null) TvDot()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ImdbRatingSourceLabel(storeTextStyle = style)
                Text(it, style = style, color = Color(0xFFF5C518), maxLines = 1)
            }
        }
    }
}

@Composable
private fun TvDot() {
    Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF9AA0A6)))
}

internal val TvStoryStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 26.sp)

@Composable
internal fun TvPill(
    label: String,
    selected: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    note: String? = null,
    enabled: Boolean = true,
    /** Selected earlier and still in force, such as the open season. */
    current: Boolean = false,
    height: Dp = 52.dp,
) {
    val color = when {
        selected -> TvOnSelected
        enabled -> TvSelected
        else -> TvSelected.copy(alpha = 0.45f)
    }
    Row(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(
                when {
                    selected && !enabled -> TvSelected.copy(alpha = 0.6f)
                    selected -> TvSelected
                    current -> Color.White.copy(alpha = 0.16f)
                    else -> TvQuiet.copy(alpha = 0.92f)
                },
            )
            .tvTap(onTap)
            .padding(start = if (icon != null) 17.dp else 21.dp, end = if (trailingIcon != null) 14.dp else 21.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(25.dp)) }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, lineHeight = 22.sp),
                color = color.copy(alpha = 0.72f),
                maxLines = 1,
            )
        }
        trailingIcon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(22.dp)) }
    }
}

/** One line of a [TvPanel]. */
internal class TvPanelItem(
    val label: String,
    val icon: ImageVector? = null,
    val chosen: Boolean = false,
    /** A quieter second line. */
    val line: String? = null,
    val onPick: () -> Unit,
)

internal class TvPanel(
    val title: String,
    val line: String? = null,
    val text: String? = null,
    val items: List<TvPanelItem> = emptyList(),
    val start: Int = 0,
    /** Nothing to pick, only to read. */
    val reading: Boolean = false,
)

/**
 * The panel at the right of a TV page. It is part of the page's own selection, so opening and closing
 * it never moves the remote: the page passes its keys to [onKey] while [open] is set.
 */
internal class TvPanelState {
    var open by mutableStateOf<TvPanel?>(null)
        private set
    var at by mutableIntStateOf(0)
        private set

    fun show(panel: TvPanel) {
        open = panel
        at = panel.start.coerceIn(0, panel.items.lastIndex.coerceAtLeast(0))
    }

    fun close() {
        open = null
    }

    fun pick(index: Int) {
        val item = open?.items?.getOrNull(index) ?: return
        open = null
        item.onPick()
    }

    /** True when a panel was open, and so used the key. */
    fun onKey(key: TvKey): Boolean {
        val panel = open ?: return false
        when (key) {
            TvKey.Up -> if (at > 0) at--
            TvKey.Down -> if (at < panel.items.lastIndex) at++
            TvKey.Open -> if (panel.reading) close() else pick(at)
            TvKey.Left, TvKey.Back -> close()
            TvKey.Right, TvKey.Hold -> Unit
        }
        return true
    }
}

@Composable
internal fun BoxScope.TvPanelHost(state: TvPanelState) =
    TvPanelHost(state.open, state.at, state::pick, state::close)

@Composable
internal fun BoxScope.TvPanelHost(panel: TvPanel?, at: Int, onPick: (Int) -> Unit, onClose: () -> Unit, veil: Float = 0.45f) {
    // What is on its way out keeps its content.
    var last by remember { mutableStateOf<TvPanel?>(null) }
    var lastAt by remember { mutableIntStateOf(0) }
    if (panel != null) SideEffect { last = panel; lastAt = at }
    val open = panel != null
    AnimatedVisibility(open, Modifier.fillMaxSize(), fadeIn(tween(160)), fadeOut(tween(140)), label = "tv_panel_veil") {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = veil)).tvTap(onClose))
    }
    AnimatedVisibility(
        visible = open,
        modifier = Modifier.align(Alignment.CenterEnd),
        enter = slideInHorizontally(tween(200)) { it / 4 } + fadeIn(tween(160)),
        exit = slideOutHorizontally(tween(160)) { it / 4 } + fadeOut(tween(140)),
        label = "tv_panel",
    ) {
        (panel ?: last)?.let { TvPanelContent(it, if (panel != null) at else lastAt, onPick) }
    }
}

@Composable
private fun TvPanelContent(panel: TvPanel, at: Int, onPick: (Int) -> Unit) {
    val side = if (panel.reading) 24.dp else 0.dp
    Column(
        Modifier
            .width(if (panel.reading) 540.dp else 430.dp)
            .fillMaxHeight()
            .background(TvPanelColor)
            .tvTap { }
            .padding(start = 24.dp, end = 24.dp, top = 40.dp),
    ) {
        Text(
            text = panel.title,
            modifier = Modifier.padding(horizontal = 18.dp),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
            color = TvSelected,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        panel.line?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 3.dp),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 23.sp),
                color = Color(0xFFA6ABB0),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        panel.text?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp + side, top = 14.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (panel.reading) 22.sp else 17.5.sp,
                    lineHeight = if (panel.reading) 33.sp else 26.sp,
                ),
                color = Color(0xFFD5D9DC),
                maxLines = if (panel.reading) 17 else 7,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val list = remember(panel.title) { LazyListState(firstVisibleItemIndex = (at - 4).coerceAtLeast(0)) }
        LaunchedEffect(at, list) {
            val seen = list.layoutInfo.visibleItemsInfo
            val first = seen.firstOrNull()?.index ?: 0
            val whole = (seen.size - 2).coerceAtLeast(1)
            if (at <= first) list.animateScrollToItem((at - 1).coerceAtLeast(0))
            else if (at >= first + whole) list.animateScrollToItem(at - whole + 1)
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            contentPadding = PaddingValues(bottom = 40.dp),
            userScrollEnabled = false,
        ) {
            itemsIndexed(panel.items) { index, item ->
                val selected = index == at
                val color = if (selected) TvOnSelected else Color(0xFFDFE2E5)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(if (item.line == null) 58.dp else 66.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (selected) TvSelected else Color.Transparent)
                        .tvTap { onPick(index) }
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(25.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
                            color = color,
                            maxLines = if (item.line == null) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        item.line?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp),
                                color = color.copy(alpha = 0.66f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (item.chosen) Icon(Icons.Filled.Check, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
