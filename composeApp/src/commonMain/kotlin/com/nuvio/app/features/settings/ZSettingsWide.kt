package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSurface
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioBlockFocus
import com.nuvio.app.features.setup.LocalSetupChoicesInRow
import com.nuvio.app.features.tv.LocalTvFocus
import com.nuvio.app.features.tv.TvKey
import com.nuvio.app.features.tv.tvSelfDriven
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.compose_settings_page_root
import org.jetbrains.compose.resources.stringResource

/** The menu's own row for settings search, which is a page beside the menu like any other. */
internal const val ZSearchEntryKey = "search"

/**
 * Settings on a wide window or a TV (layout A, chosen by the maintainer 2027-01-01): the menu on the left
 * and the page itself beside it, which follows the menu as it is moved through.
 *
 * With a remote, one of the two has it, and [inPage] says which. Nothing is guessed from where things are
 * on screen: the menu keeps its own selection, going into a page starts on its first control (or on the one
 * marked with [zPageStart]), and Left or Back out of the page is the menu again, on the row it came from.
 */
internal class ZPaneState(inPage: Boolean) {
    /** The remote is in the page rather than in the menu. */
    var inPage by mutableStateOf(inPage)
        private set

    /** Counts the times a page was entered, so that each of them selects its start. */
    var entered by mutableIntStateOf(0)
        private set

    val menu = FocusRequester()
    val page = FocusRequester()
    val start = FocusRequester()

    /** A page was opened, from the menu or from another page. */
    fun enter() {
        if (!RemoteInput.isTelevision) return
        inPage = true
        entered++
    }

    fun leave() {
        inPage = false
        runCatching { menu.requestFocus() }
    }

    companion object {
        val Saver = androidx.compose.runtime.saveable.Saver<ZPaneState, Boolean>({ it.inPage }, { ZPaneState(it) })
    }
}

@Composable
internal fun rememberZPaneState(): ZPaneState = rememberSaveable(saver = ZPaneState.Saver) { ZPaneState(false) }

private val LocalZPaneState = staticCompositionLocalOf<ZPaneState?> { null }

/** What the remote starts on when its page opens, where the first control would be the wrong one. */
internal fun Modifier.zPageStart(): Modifier = composed { LocalZPaneState.current?.let { focusRequester(it.start) } ?: this }

@Composable
internal fun ZSettingsWide(
    state: ZPaneState,
    menu: List<ZMenuGroup>,
    /** Key of the entry whose page is shown. */
    selected: String,
    windowWidth: Dp,
    topPadding: Dp,
    /** Show an entry's page, without going into it. */
    onShow: (ZMenuEntry) -> Unit,
    page: @Composable () -> Unit,
) {
    val colors = MaterialTheme.nuvio.colors
    val television = RemoteInput.isTelevision
    val search = ZMenuEntry(ZSearchEntryKey, stringResource(Res.string.compose_nav_search))
    val groups = remember(menu, search.title) { listOf(ZMenuGroup("z-search", null, listOf(search))) + menu }

    fun open(entry: ZMenuEntry) {
        if (entry.onClick != null) {
            entry.onClick.invoke()
        } else {
            onShow(entry)
            state.enter()
        }
    }

    if (television) {
        LaunchedEffect(state.entered) {
            if (!state.inPage || state.entered == 0) return@LaunchedEffect
            // The page is there in the next frame, a list's first rows one later.
            repeat(StartTries) {
                withFrameNanos { }
                val started = runCatching { state.start.requestFocus() }.getOrDefault(false) ||
                    runCatching { state.page.requestFocus() }.getOrDefault(false)
                if (started || !state.inPage) return@LaunchedEffect
            }
            state.leave() // a page with nothing to select
        }
    }

    Row(Modifier.fillMaxSize().background(colors.background)) {
        ZMenu(
            state = state,
            groups = groups,
            selected = selected,
            topPadding = topPadding,
            onShow = onShow,
            onOpen = ::open,
            modifier = Modifier.width((windowWidth * 0.27f).coerceIn(246.dp, 320.dp)).fillMaxHeight(),
        )
        Box(
            Modifier.weight(1f).fillMaxHeight().then(if (television) Modifier.zRemotePage(state) else Modifier),
            contentAlignment = Alignment.TopStart,
        ) {
            Box(Modifier.widthIn(max = PageMaxWidth).fillMaxHeight().padding(start = if (television) 12.dp else 20.dp, end = 12.dp)) {
                CompositionLocalProvider(LocalZPaneState provides state, LocalSetupChoicesInRow provides true, content = page)
            }
        }
    }
}

/** The page's side of the agreement: arrows stay in it, except that Left past its edge is the menu. */
private fun Modifier.zRemotePage(state: ZPaneState): Modifier = composed {
    val focusManager = LocalFocusManager.current
    this
        .alpha(if (state.inPage) 1f else 0.6f)
        .then(if (state.inPage) Modifier else Modifier.nuvioBlockFocus())
        .onKeyEvent { event ->
            if (!state.inPage || event.key != Key.DirectionLeft) return@onKeyEvent false
            if (event.type == KeyEventType.KeyDown) {
                // Compose takes anything further left, also a row down. Only something in this row counts.
                val row = RemoteInput.selectedRow()
                val moved = focusManager.moveFocus(FocusDirection.Left)
                val now = RemoteInput.selectedRow()
                if (!moved || row != null && now != null && (now.first >= row.last || now.last <= row.first)) state.leave()
            }
            true
        }
        .focusRequester(state.page)
        .focusProperties {
            onExit = {
                val arrow = requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right ||
                    requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down
                if (state.inPage && arrow) cancelFocusChange()
            }
        }
        .focusGroup()
}

@Composable
private fun ZMenu(
    state: ZPaneState,
    groups: List<ZMenuGroup>,
    selected: String,
    topPadding: Dp,
    onShow: (ZMenuEntry) -> Unit,
    onOpen: (ZMenuEntry) -> Unit,
    modifier: Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val television = RemoteInput.isTelevision
    val appMenu = LocalTvFocus.current?.menu
    val entries = groups.flatMap { it.entries }
    var focused by remember { mutableStateOf(false) }
    var marked by remember { mutableStateOf(selected) }
    val show by rememberUpdatedState(onShow)
    val current by rememberUpdatedState(entries)
    // Moved from elsewhere, such as by a search result. While the remote is here, the menu leads.
    LaunchedEffect(selected, focused) { if (!focused) marked = selected }
    LaunchedEffect(marked) {
        if (!focused || marked == selected) return@LaunchedEffect
        delay(ShowDelayMs) // so that moving fast does not draw every page on the way
        current.firstOrNull { it.key == marked }?.let(show)
    }

    fun move(by: Int) {
        val at = entries.indexOfFirst { it.key == marked }.coerceAtLeast(0)
        marked = entries[(at + by).coerceIn(0, entries.lastIndex)].key
    }

    val remote = if (!television) Modifier else Modifier
        .focusProperties { canFocus = !state.inPage }
        .tvSelfDriven(
            requester = state.menu,
            surface = RemoteSurface.Page,
            onFocused = { focused = it },
            reachable = { !state.inPage },
        ) { key ->
            val entry = entries.firstOrNull { it.key == marked }
            when (key) {
                TvKey.Up -> true.also { move(-1) }
                TvKey.Down -> true.also { move(1) }
                TvKey.Open -> true.also { entry?.let(onOpen) }
                // Right goes into what is beside it; something that is done at once takes OK.
                TvKey.Right -> true.also { if (entry != null && entry.onClick == null) onOpen(entry) }
                TvKey.Left -> true.also { runCatching { appMenu?.requestFocus() } }
                TvKey.Hold -> true
                TvKey.Back -> false
            }
        }
        .semantics { contentDescription = entries.firstOrNull { it.key == marked }?.title.orEmpty() }

    Column(modifier.then(remote).alpha(if (television && state.inPage) 0.6f else 1f)) {
        Text(
            stringResource(Res.string.compose_settings_page_root),
            Modifier.padding(start = 30.dp, top = topPadding, bottom = 6.dp),
            style = MaterialTheme.typography.displayLarge,
            color = tokens.colors.textPrimary,
            maxLines = 1,
        )
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            groups.forEach { group ->
                if (group.title != null) {
                    Text(
                        group.title,
                        Modifier.padding(start = 14.dp, top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.colors.textMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else if (group.key != "z-search") {
                    Spacer(Modifier.height(12.dp))
                }
                group.entries.forEach { entry ->
                    ZMenuRow(
                        entry = entry,
                        marked = television && focused && marked == entry.key,
                        open = if (television && focused) false else selected == entry.key,
                        onClick = { onOpen(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ZMenuRow(entry: ZMenuEntry, marked: Boolean, open: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.nuvio.colors
    val intoView = remember { BringIntoViewRequester() }
    LaunchedEffect(marked) { if (marked) intoView.bringIntoView() }
    val content = if (marked) colors.onAccent else colors.textPrimary
    Row(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(intoView)
            .clip(RoundedCornerShape(12.dp))
            .background(if (marked) colors.accent else if (open) colors.overlayHover else Color.Transparent)
            .then(if (RemoteInput.isTelevision) Modifier.focusProperties { canFocus = false } else Modifier)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = open }
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.key == ZSearchEntryKey) Icon(Icons.Rounded.Search, contentDescription = null, Modifier.size(20.dp), tint = content)
        Text(
            entry.title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = content,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.badge) ZNewBadge()
    }
}

/** Wide enough for a row with its switch, narrow enough to read across. */
private val PageMaxWidth = 720.dp
private const val ShowDelayMs = 130L
private const val StartTries = 20
