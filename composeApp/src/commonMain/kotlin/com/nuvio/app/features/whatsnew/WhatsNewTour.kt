package com.nuvio.app.features.whatsnew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioRemoteStart
import com.nuvio.app.isDesktop
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_back
import nuvio.composeapp.generated.resources.action_close
import nuvio.composeapp.generated.resources.action_done
import nuvio.composeapp.generated.resources.action_next
import nuvio.composeapp.generated.resources.whats_new_title
import nuvio.composeapp.generated.resources.whats_new_version
import nuvio.composeapp.generated.resources.zwhatsnew_tour_fixes
import nuvio.composeapp.generated.resources.zwhatsnew_tour_improvements
import nuvio.composeapp.generated.resources.zwhatsnew_tour_more_features
import nuvio.composeapp.generated.resources.zwhatsnew_tour_rest_chapter
import nuvio.composeapp.generated.resources.zwhatsnew_tour_rest_title
import nuvio.composeapp.generated.resources.zwhatsnew_tour_skip
import org.jetbrains.compose.resources.stringResource

/*
 * Z (2026-12-29): the What's New tour, for updates big enough to have one (`"tour"` on two or more
 * entries of `changelog.json`). It plays like a video: one feature per page with a moving picture, a
 * chapter bar that fills as the scene runs, and a last page listing everything else. Full screen on
 * phones, a panel of up to 1100 x 700 over the app on a computer.
 */

/** Which page is on show, and each scene's clock. Page [pages] is the list of everything else. */
@Stable
internal class WhatsNewTourState(val pages: Int, start: Int = 0) {
    var page by mutableIntStateOf(start.coerceIn(0, pages))
        private set
    var forward by mutableStateOf(true)
        private set
    /** Counts page turns, so each arriving scene is drawn over the one it replaces. */
    var turns by mutableIntStateOf(0)
        private set
    val clocks = List(pages) { mutableFloatStateOf(0f) }

    val onList: Boolean get() = page == pages
    /** The scene on show; the last feature's stays under the list. */
    val scene: Int get() = page.coerceAtMost(pages - 1)

    fun goTo(target: Int): Boolean {
        val next = target.coerceIn(0, pages)
        if (next == page) return false
        forward = next > page
        if (next < pages) clocks[next].floatValue = 0f
        page = next
        turns++
        return true
    }

    companion object {
        fun saver(pages: Int) = Saver<WhatsNewTourState, Int>(save = { it.page }, restore = { WhatsNewTourState(pages, it) })
    }
}

/**
 * @param event the update being toured.
 * @param others the other updates missed since the last visit, listed under it on the last page.
 * @param onFinish Done, or closing it: both count as seen.
 * @param backLeaves whether a phone's back leaves from the first page. Not after an update, where the
 *   screen has always waited for an answer; on a computer Escape is the close button either way.
 */
@Composable
internal fun WhatsNewTour(
    versionName: String,
    event: WhatsNewEventUi,
    onFinish: () -> Unit,
    others: List<WhatsNewEventUi> = emptyList(),
    debugSection: WhatsNewSection? = null,
    onAction: ((ChangelogAction) -> Unit)? = null,
    onReviewSettings: (() -> Unit)? = null,
    backLeaves: Boolean = true,
) {
    val state = rememberSaveable(event.seq, saver = WhatsNewTourState.saver(event.tour.size)) { WhatsNewTourState(event.tour.size) }
    val list = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 160.dp.toPx() }
    val input = remember(state, list, onFinish, backLeaves) {
        WhatsNewTourInput(
            onPrevious = { state.goTo(state.page - 1) },
            onNext = { state.goTo(state.page + 1) },
            onScroll = { by -> if (state.onList) scope.launch { list.animateScrollBy(by * step) }; state.onList },
            onBack = { if (isDesktop || (!state.goTo(state.page - 1) && backLeaves)) onFinish() },
        )
    }
    WhatsNewTourDialog(input) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WhatsNewTourContent(
                versionName = versionName,
                event = event,
                state = state,
                onFinish = onFinish,
                panel = isDesktop,
                others = others,
                debugSection = debugSection,
                onAction = onAction,
                onReviewSettings = onReviewSettings,
                list = list,
                reducedMotion = rememberReducedMotion(),
            )
        }
    }
}

/**
 * The tour itself, also used by the render harness.
 * @param panel a floating panel with a close button instead of the whole screen.
 * @param playing false leaves the clocks alone, so a test can set them.
 */
@Composable
internal fun WhatsNewTourContent(
    versionName: String,
    event: WhatsNewEventUi,
    state: WhatsNewTourState,
    onFinish: () -> Unit,
    panel: Boolean,
    others: List<WhatsNewEventUi> = emptyList(),
    debugSection: WhatsNewSection? = null,
    onAction: ((ChangelogAction) -> Unit)? = null,
    onReviewSettings: (() -> Unit)? = null,
    list: ScrollState = rememberScrollState(),
    reducedMotion: Boolean = false,
    playing: Boolean = true,
    art: TourArt = rememberTourArt(event.scenes),
) {
    val pages = event.tour
    val scenes = event.scenes
    if (playing) TourClock(state, scenes, art, reducedMotion)

    BoxWithConstraints(
        modifier = Modifier
            .then(
                if (panel) {
                    Modifier.padding(32.dp).sizeIn(maxWidth = 1100.dp, maxHeight = 700.dp).clip(MaterialTheme.nuvio.shapes.dialog)
                } else {
                    Modifier
                },
            )
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
            .onPreviewKeyEvent { key ->
                key.type == KeyEventType.KeyDown && when (key.key) {
                    Key.DirectionLeft -> state.goTo(state.page - 1)
                    Key.DirectionRight -> state.goTo(state.page + 1)
                    else -> false
                }
            }
            .pointerInput(state) {
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -45.dp.toPx()) state.goTo(state.page + 1) else if (dragged > 45.dp.toPx()) state.goTo(state.page - 1) },
                ) { change, amount -> change.consume(); dragged += amount }
            },
    ) {
        val safe = if (panel) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing
        val edges = safe.asPaddingValues()
        val height = maxHeight
        val width = maxWidth
        val layout = TourLayout(
            compact = maxWidth < 640.dp,
            short = maxWidth >= 640.dp && maxHeight < 520.dp,
            upright = maxHeight > maxWidth,
            tightWords = maxHeight < 740.dp || LocalDensity.current.fontScale > 1.15f,
            top = edges.calculateTopPadding(),
            bottom = edges.calculateBottomPadding(),
        )
        TourScenes(state, scenes, art, layout, reducedMotion)
        Box(Modifier.matchParentSize().windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))) {
            TourWords(state, pages, layout, height, width, reducedMotion)
        }
        AnimatedVisibility(
            visible = state.onList,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(600, 100)) + slideInVertically(tween(800, 100, TourEase)) { it / 16 },
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(350)) + slideOutVertically(tween(500)) { it / 16 },
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0B)).windowInsetsPadding(safe)) {
                TourList(event, others, debugSection, onAction, onReviewSettings, state, scenes, art, layout, list)
            }
        }
        Box(Modifier.matchParentSize().windowInsetsPadding(safe)) {
            TourHeader(versionName, state, layout, onClose = onFinish.takeIf { panel })
            TourControls(state, pages, scenes, layout, onFinish)
        }
    }
}

/** Runs the scene on show from its beginning, once its pictures are in. */
@Composable
private fun TourClock(state: WhatsNewTourState, scenes: List<ChangelogTourScene>, art: TourArt, reducedMotion: Boolean) {
    val page = state.page
    val spec = scenes.getOrNull(page)?.spec ?: return
    val ready = art.isReady(spec)
    LaunchedEffect(page, ready, reducedMotion) {
        val clock = state.clocks[page]
        if (reducedMotion) {
            clock.floatValue = spec.still
            return@LaunchedEffect
        }
        if (!ready) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (clock.floatValue < spec.stop) {
            withFrameNanos { now ->
                // A long stop (the window was minimised) must not jump the scene ahead.
                clock.floatValue = (clock.floatValue + ((now - last) / 1_000_000f).coerceIn(0f, 60f)).coerceAtMost(spec.stop)
                last = now
            }
        }
    }
}

@Composable
private fun BoxScope.TourScenes(
    state: WhatsNewTourState,
    scenes: List<ChangelogTourScene>,
    art: TourArt,
    layout: TourLayout,
    reducedMotion: Boolean,
) {
    AnimatedContent(
        targetState = state.scene,
        modifier = Modifier.matchParentSize().clearAndSetSemantics {},
        transitionSpec = {
            ContentTransform(
                targetContentEnter = if (reducedMotion) EnterTransition.None else fadeIn(tween(750)),
                // The old scene stays whole underneath until the new one covers it, so nothing dips to black.
                initialContentExit = if (reducedMotion) ExitTransition.None else fadeOut(tween(50, 750)),
                targetContentZIndex = state.turns.toFloat(),
                sizeTransform = null,
            )
        },
        label = "tour_scene",
    ) { index ->
        val arriving by transition.animateFloat(
            transitionSpec = { if (reducedMotion) snap() else tween(1_300, easing = TourEase) },
            label = "tour_scene_arrive",
        ) { if (it == EnterExitState.PreEnter) 1f else 0f }
        val side = remember { if (state.forward) 1f else -1f }
        WhatsNewTourScene(
            scene = scenes[index],
            time = { state.clocks[index].floatValue },
            art = art,
            layout = layout,
            modifier = Modifier.graphicsLayer {
                scaleX = 1f + 0.09f * arriving
                scaleY = scaleX
                translationX = side * 0.025f * size.width * arriving
                clip = true
            },
        )
    }
}

@Composable
private fun BoxScope.TourWords(
    state: WhatsNewTourState,
    pages: List<WhatsNewItem>,
    layout: TourLayout,
    height: androidx.compose.ui.unit.Dp,
    width: androidx.compose.ui.unit.Dp,
    reducedMotion: Boolean,
) {
    val bottom = layout.bottom + if (layout.compact) 134.dp else if (layout.short) 76.dp else 124.dp
    AnimatedContent(
        targetState = state.page,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = if (layout.compact) 20.dp else 32.dp, end = if (layout.compact) 20.dp else 0.dp, bottom = bottom)
            .then(
                if (layout.compact) Modifier.fillMaxWidth()
                else Modifier.width((width * if (layout.short) 0.48f else 0.42f).coerceAtMost(420.dp)),
            ),
        contentAlignment = Alignment.BottomStart,
        // The three lines move on their own, one after the other.
        transitionSpec = { ContentTransform(EnterTransition.None, ExitTransition.None, targetContentZIndex = state.turns.toFloat(), sizeTransform = null) },
        label = "tour_words",
    ) { index ->
        val item = pages.getOrNull(index)
        if (item == null) {
            Box(Modifier.fillMaxWidth())
        } else {
            val forward = remember { state.forward }
            // Large system text can outgrow the space over the buttons: then the words scroll.
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = (height - bottom - layout.top - 60.dp).coerceAtLeast(80.dp))
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    item.title,
                    style = tourText(if (layout.compact) 32 else if (layout.short) 28 else 44, FontWeight.Bold, 1.08f),
                    color = Color(0xFFF5F7F8),
                    modifier = Modifier.semantics { heading() }.tourLine(this@AnimatedContent, 0, forward, reducedMotion),
                )
                Text(
                    item.description,
                    style = tourText(if (layout.short) 15 else 17, line = 1.5f),
                    color = Color(0xFFDFE2E5),
                    modifier = Modifier.padding(top = if (layout.short) 8.dp else 14.dp).tourLine(this@AnimatedContent, 1, forward, reducedMotion),
                )
                item.tour?.how?.let { how ->
                    Text(
                        how,
                        style = tourText(if (layout.short) 14 else 16, line = 1.5f),
                        color = Color(0xFFB8BEC5),
                        modifier = Modifier.padding(top = if (layout.short) 6.dp else 10.dp).tourLine(this@AnimatedContent, 2, forward, reducedMotion),
                    )
                }
            }
        }
    }
}

/** Line [order] rises into place a little after the one above it, and leaves the other way. */
@Composable
private fun Modifier.tourLine(scope: AnimatedVisibilityScope, order: Int, forward: Boolean, reducedMotion: Boolean): Modifier {
    if (reducedMotion) return this
    val rise = with(LocalDensity.current) { 26.dp.roundToPx() }
    val lift = with(LocalDensity.current) { 14.dp.roundToPx() }
    val delay = 180 + order * 80
    return with(scope) {
        animateEnterExit(
            enter = fadeIn(tween(600, delay)) + slideInVertically(tween(750, delay, TourEase)) { if (forward) rise else -lift },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(300)) { -lift },
            label = "tour_line",
        )
    }
}

@Composable
private fun BoxScope.TourHeader(versionName: String, state: WhatsNewTourState, layout: TourLayout, onClose: (() -> Unit)?) {
    val edge = if (layout.compact) 20.dp else 32.dp
    Row(
        Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = edge, end = edge - 14.dp, top = if (layout.short) 4.dp else 12.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.whats_new_title), style = tourText(16, FontWeight.SemiBold), color = Color(0xFFF5F7F8), maxLines = 1)
        if (!layout.compact) {
            Text(
                stringResource(Res.string.whats_new_version, versionName),
                style = tourText(14), color = Color(0xFFB8BEC5), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Box(Modifier.weight(1f))
        if (!state.onList) {
            Box(
                Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { state.goTo(state.pages) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(Res.string.zwhatsnew_tour_skip), style = tourText(16, FontWeight.SemiBold), color = Color(0xFFE6E8EA), maxLines = 1) }
        }
        onClose?.let {
            TourRoundButton(Icons.Rounded.Close, stringResource(Res.string.action_close), Modifier.padding(start = 8.dp, end = 14.dp).size(44.dp), onClick = it)
        }
    }
}

@Composable
private fun TourRoundButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color(0xFFF5F7F8), modifier = Modifier.size(24.dp)) }
}

@Composable
private fun BoxScope.TourControls(
    state: WhatsNewTourState,
    pages: List<WhatsNewItem>,
    scenes: List<ChangelogTourScene>,
    layout: TourLayout,
    onFinish: () -> Unit,
) {
    val next = remember { FocusRequester() }
    val hasBack = state.page > 0
    // Enter and a controller's A always have the main button to press, also after Back goes away.
    LaunchedEffect(hasBack) { if (isDesktop) runCatching { next.requestFocus() } }

    val buttons: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasBack) {
                TourRoundButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(Res.string.action_back), Modifier.size(48.dp)) {
                    state.goTo(state.page - 1)
                }
            }
            // Not a Material button: this one has focus from the start, and their focus tint greys it.
            val touch = remember { MutableInteractionSource() }
            val hovered by touch.collectIsHoveredAsState()
            val pressed by touch.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "tour_next")
            Box(
                Modifier.height(48.dp)
                    .then(if (layout.compact) Modifier.weight(1f) else Modifier.widthIn(min = 104.dp))
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (hovered) Color.White else Color(0xFFF5F7F8))
                    .focusRequester(next)
                    .nuvioRemoteStart()
                    .clickable(touch, indication = null, role = Role.Button) { if (state.onList) onFinish() else state.goTo(state.page + 1) }
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (state.onList) Res.string.action_done else Res.string.action_next),
                    style = tourText(16, FontWeight.SemiBold), color = Color(0xFF111111), maxLines = 1,
                )
            }
        }
    }
    if (layout.compact) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
            TourChapters(state, pages, scenes, labels = false, Modifier.fillMaxWidth().padding(bottom = 4.dp))
            buttons(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = if (layout.short) 12.dp else 22.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = if (layout.short) Alignment.CenterVertically else Alignment.Bottom,
        ) {
            TourChapters(state, pages, scenes, labels = !layout.short, Modifier.weight(1f), narrow = layout.upright)
            buttons(Modifier)
        }
    }
}

/** The seek bar: a chapter per page. The one on show fills as its scene plays, and waits when the video does. */
@Composable
private fun TourChapters(state: WhatsNewTourState, pages: List<WhatsNewItem>, scenes: List<ChangelogTourScene>, labels: Boolean, modifier: Modifier, narrow: Boolean = false) {
    val rest = stringResource(Res.string.zwhatsnew_tour_rest_chapter)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(pages.size + 1) { index ->
            val title = pages.getOrNull(index)?.title ?: rest
            val current = state.page == index
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Tab) { state.goTo(index) }
                    .semantics { contentDescription = title; selected = current }
                    .heightIn(min = if (labels) 62.dp else 40.dp)
                    .padding(top = if (labels) 10.dp else 16.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(7.dp).drawBehind {
                        val height = (if (current) 7.dp else 5.dp).toPx()
                        val top = androidx.compose.ui.geometry.Offset(0f, (size.height - height) / 2)
                        val radius = CornerRadius(height / 2)
                        drawRoundRect(Color.White.copy(alpha = 0.26f), top, Size(size.width, height), radius)
                        val time = state.clocks.getOrNull(index)?.floatValue ?: 0f
                        val spec = scenes.getOrNull(index)?.spec
                        val filled = if (state.onList || index < state.page) 1f else if (current && spec != null) spec.progress(time) else 0f
                        if (filled > 0f) {
                            val color = if (current && spec?.isHeld(time) == true) TourYellow else Color.White
                            drawRoundRect(color, top, Size((size.width * filled).coerceAtLeast(height), height), radius)
                        }
                    },
                )
                if (labels) {
                    Text(
                        title, style = tourText(if (narrow) 13 else 14, line = 1.3f), color = if (current) Color.White else Color(0xFFA9AFB5),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        // The column already says it.
                        modifier = Modifier.padding(top = 8.dp).clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

/** The last page: the toured features to go back to, then everything else in the update. */
@Composable
private fun TourList(
    event: WhatsNewEventUi,
    others: List<WhatsNewEventUi>,
    debugSection: WhatsNewSection?,
    onAction: ((ChangelogAction) -> Unit)?,
    onReviewSettings: (() -> Unit)?,
    state: WhatsNewTourState,
    scenes: List<ChangelogTourScene>,
    art: TourArt,
    layout: TourLayout,
    scroll: ScrollState,
) {
    val rest = remember(event) { event.withoutTour() }
    val title: @Composable () -> Unit = {
        Text(
            stringResource(Res.string.zwhatsnew_tour_rest_title),
            style = tourText(if (layout.compact) 32 else if (layout.short) 26 else 42, FontWeight.Bold, 1.08f),
            color = Color(0xFFF5F7F8),
            modifier = Modifier.semantics { heading() },
        )
    }
    val sections: @Composable () -> Unit = {
        debugSection?.let { WhatsNewSectionContent(it, onAction = null) }
        rest.forEach { TourSection(it, onAction) }
        others.forEach { WhatsNewEventContent(it, onAction, imageContent = {}, showImage = false) }
    }
    if (layout.compact) {
        Column(
            Modifier.fillMaxSize().padding(top = 64.dp, bottom = 118.dp).verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            title()
            onReviewSettings?.let { NewSettingsCard(it) }
            TourRecap(event.tour, scenes, art, state, 1.6f)
            sections()
        }
    } else {
        Row(
            Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = if (layout.short) 56.dp else 84.dp, bottom = if (layout.short) 68.dp else 104.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(Modifier.weight(0.36f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                title()
                TourRecap(event.tour, scenes, art, state, 2f)
            }
            Column(
                Modifier.weight(0.64f).verticalScroll(scroll).padding(end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                onReviewSettings?.let { NewSettingsCard(it) }
                sections()
            }
        }
    }
}

@Composable
private fun TourRecap(pages: List<WhatsNewItem>, scenes: List<ChangelogTourScene>, art: TourArt, state: WhatsNewTourState, ratio: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        pages.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { state.goTo(index) },
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(12.dp)).background(Color(0xFF242424))) {
                            art[scenes[index].spec.thumbnail]?.let {
                                androidx.compose.foundation.Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Text(pages[index].title, style = tourText(14, FontWeight.SemiBold, 1.25f), color = Color(0xFFB8BEC5), modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** A category of the toured update. Unlike the ordinary screen's, its fixes are open: this page is the list. */
@Composable
private fun TourSection(section: WhatsNewSection, onAction: ((ChangelogAction) -> Unit)?) {
    val (label, accent) = when (section.category) {
        WhatsNewCategory.NewFeatures -> stringResource(Res.string.zwhatsnew_tour_more_features) to Color(0xFFFFB547)
        WhatsNewCategory.Improvements -> stringResource(Res.string.zwhatsnew_tour_improvements) to Color(0xFF49B6FF)
        else -> stringResource(Res.string.zwhatsnew_tour_fixes) to Color(0xFF66C98D)
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(accent, CircleShape))
            Text(label, style = tourText(15, FontWeight.SemiBold), color = accent, modifier = Modifier.semantics { heading() })
        }
        section.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = Color(0xFF2A2E2E))
            Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                WhatsNewTitleRow(item, tourText(16))
                if (item.description.isNotBlank()) Text(item.description, style = tourText(15, line = 1.45f), color = Color(0xFFB8BEC5))
                WhatsNewActionButton(item, onAction)
            }
        }
    }
}

internal val WhatsNewEventUi.scenes: List<ChangelogTourScene> get() = tour.mapNotNull { it.tour?.scene }

/** The update's sections without the entries that had a page of their own. */
internal fun WhatsNewEventUi.withoutTour(): List<WhatsNewSection> = sections.mapNotNull { section ->
    section.items.filterNot { it in tour }.takeIf { it.isNotEmpty() }?.let { WhatsNewSection(section.category, it) }
}
