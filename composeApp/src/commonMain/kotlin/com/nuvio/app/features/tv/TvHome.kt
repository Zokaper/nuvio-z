package com.nuvio.app.features.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSurface
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.home.HomeHeroMeta
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.HomeHeroMetaRows
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.home.withHeroMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** One thing on a shelf: [preview] is what the top of the screen tells about it. */
internal class TvCard(
    val key: String,
    val preview: MetaPreview?,
    val onOpen: () -> Unit,
    val onHold: (() -> Unit)? = null,
    /** What the card shows. It fills the size its shelf gives it. */
    val content: @Composable () -> Unit,
)

internal class TvShelf(
    val key: String,
    val title: String,
    val cardWidth: Dp,
    val cardHeight: Dp,
    val cards: List<TvCard>,
)

/** Which shelf is selected, and which card in each. By key, so new content does not move it. */
internal class TvHomeSelection(shelf: String? = null, cards: Map<String, String> = emptyMap()) {
    var shelf by mutableStateOf(shelf)
    val cards = mutableStateMapOf<String, String>().apply { putAll(cards) }

    /** Where a key was last seen, for a card that has since gone. */
    private val positions = HashMap<String, Int>()

    fun shelfIndex(shelves: List<TvShelf>): Int {
        val wanted = shelf ?: return 0
        val index = shelves.indexOfFirst { it.key == wanted }
        if (index >= 0) positions[SHELVES] = index
        return if (index >= 0) index else (positions[SHELVES] ?: 0).coerceIn(0, shelves.lastIndex.coerceAtLeast(0))
    }

    fun cardIndex(shelf: TvShelf): Int {
        val wanted = cards[shelf.key] ?: return 0
        val index = shelf.cards.indexOfFirst { it.key == wanted }
        if (index >= 0) positions[shelf.key] = index
        return if (index >= 0) index else (positions[shelf.key] ?: 0).coerceIn(0, shelf.cards.lastIndex.coerceAtLeast(0))
    }

    companion object {
        private const val SHELVES = "\u0000shelves"
        val Saver = listSaver<TvHomeSelection, String>(
            save = { selection -> listOf(selection.shelf.orEmpty()) + selection.cards.flatMap { listOf(it.key, it.value) } },
            restore = { saved ->
                TvHomeSelection(
                    shelf = saved.first().ifEmpty { null },
                    cards = saved.drop(1).chunked(2).associate { it[0] to it[1] },
                )
            },
        )
    }
}

/**
 * Nuvio Z: Home on a TV. The selected title fills the top of the screen and the shelves pass under
 * a selection that stays in one place at the left, so the eye never has to look for it.
 */
@Composable
internal fun TvHome(
    shelves: List<TvShelf>,
    showImdbRating: Boolean,
    /** Shown instead of the shelves while there are none. */
    empty: @Composable () -> Unit,
) {
    val focus = LocalTvFocus.current ?: return
    val selection = rememberSaveable(saver = TvHomeSelection.Saver) { TvHomeSelection() }
    var focused by remember { mutableStateOf(false) }
    val shelfIndex = selection.shelfIndex(shelves)
    val shelf = shelves.getOrNull(shelfIndex)
    val card = shelf?.cards?.getOrNull(selection.cardIndex(shelf))

    // The page is here to be used, so it takes the remote whenever it is the one on screen. A panel
    // over it has the remote until it goes.
    val covered = RemoteInput.modals > 0
    LaunchedEffect(focus.homeActive, covered, shelves.isEmpty()) {
        // Another tab was opened from here, such as Social: Home stays alive under it, without the remote.
        if (!focus.homeActive && focused) RemoteInput.enterPage()
        if (!focus.homeActive || covered || shelves.isEmpty()) return@LaunchedEffect
        repeat(20) {
            withFrameNanos { }
            if (focused) return@LaunchedEffect
            runCatching { focus.home.requestFocus() }
            delay(50)
        }
    }

    fun select(shelfAt: Int, cardAt: Int? = null) {
        val target = shelves.getOrNull(shelfAt) ?: return
        selection.shelf = target.key
        if (cardAt != null) target.cards.getOrNull(cardAt)?.let { selection.cards[target.key] = it.key }
    }

    if (shelves.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(start = TvMenuWidth, top = 48.dp, end = 48.dp)) { empty() }
        return
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .tvSelfDriven(
                requester = focus.home,
                surface = RemoteSurface.Page,
                onFocused = { focused = it },
            ) { key ->
                val at = selection.shelfIndex(shelves)
                val row = shelves.getOrNull(at) ?: return@tvSelfDriven false
                val column = selection.cardIndex(row)
                when (key) {
                    TvKey.Up -> true.also { if (at > 0) select(at - 1) else RemoteInput.enterTopBar() }
                    TvKey.Down -> true.also { if (at < shelves.lastIndex) select(at + 1) }
                    TvKey.Right -> true.also { if (column < row.cards.lastIndex) select(at, column + 1) }
                    TvKey.Left -> true.also {
                        if (column > 0) select(at, column - 1) else focus.menu.requestFocus()
                    }
                    TvKey.Open -> true.also { row.cards.getOrNull(column)?.onOpen?.invoke() }
                    TvKey.Hold -> true.also { row.cards.getOrNull(column)?.onHold?.invoke() }
                    // Back climbs to the start before it leaves.
                    TvKey.Back -> when {
                        column > 0 -> true.also { select(at, 0) }
                        at > 0 -> true.also { select(0, 0) }
                        else -> false
                    }
                }
            },
    ) {
        val stageHeight = maxHeight * STAGE_FRACTION
        TvHomeStage(
            // A card such as View All has no title of its own, and stands for the ones before it.
            preview = card?.preview ?: shelf?.cards?.lastOrNull { it.preview != null }?.preview,
            height = stageHeight,
            width = maxWidth,
            showImdbRating = showImdbRating,
        )
        TvHomeShelves(
            shelves = shelves,
            shelfIndex = shelfIndex,
            selection = selection,
            focused = focused,
            onCardTap = { shelfAt, cardAt ->
                select(shelfAt, cardAt)
                shelves[shelfAt].cards[cardAt].onOpen()
            },
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(maxHeight - stageHeight),
        )
    }
}

@Composable
private fun TvHomeShelves(
    shelves: List<TvShelf>,
    shelfIndex: Int,
    selection: TvHomeSelection,
    focused: Boolean,
    onCardTap: (shelf: Int, card: Int) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = shelfIndex)
    LaunchedEffect(shelfIndex, shelves.getOrNull(shelfIndex)?.key) { listState.animateScrollToItem(shelfIndex) }
    BoxWithConstraints(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Room under the last shelf, so it too can come up to the selection's place.
            contentPadding = PaddingValues(bottom = maxHeight),
            userScrollEnabled = false,
        ) {
            itemsIndexed(shelves, key = { _, shelf -> shelf.key }, contentType = { _, _ -> "shelf" }) { at, shelf ->
                TvHomeShelf(
                    shelf = shelf,
                    cardIndex = selection.cardIndex(shelf),
                    current = at == shelfIndex,
                    focused = focused,
                    onCardTap = { onCardTap(at, it) },
                )
            }
        }
        // Passed cards go out under the menu's icons.
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier.fillMaxHeight().width(TvMenuWidth + 12.dp).background(
                Brush.horizontalGradient(0f to background, 0.62f to background, 1f to background.copy(alpha = 0f)),
            ),
        )
    }
}

@Composable
private fun TvHomeShelf(
    shelf: TvShelf,
    cardIndex: Int,
    current: Boolean,
    focused: Boolean,
    onCardTap: (Int) -> Unit,
) {
    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = cardIndex)
    LaunchedEffect(cardIndex, shelf.cards.getOrNull(cardIndex)?.key) { rowState.animateScrollToItem(cardIndex) }
    val fade by animateFloatAsState(if (current) 1f else 0.62f, tween(180), label = "tv_shelf_fade")
    Column(Modifier.graphicsLayer { alpha = fade }) {
        Text(
            text = shelf.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = ShelfStart, end = 48.dp),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            LazyRow(
                state = rowState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = ShelfStart,
                    end = (maxWidth - ShelfStart - shelf.cardWidth).coerceAtLeast(48.dp),
                    top = 12.dp,
                    bottom = 22.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                userScrollEnabled = false,
            ) {
                itemsIndexed(shelf.cards, key = { _, card -> card.key }, contentType = { _, _ -> "card" }) { at, card ->
                    TvCardFrame(
                        card = card,
                        width = shelf.cardWidth,
                        height = shelf.cardHeight,
                        selected = current && at == cardIndex,
                        focused = focused,
                        onTap = { onCardTap(at) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvCardFrame(
    card: TvCard,
    width: Dp,
    height: Dp,
    selected: Boolean,
    focused: Boolean,
    onTap: () -> Unit,
) {
    val scale by animateFloatAsState(if (selected && focused) SELECTED_SCALE else 1f, tween(140), label = "tv_card_scale")
    Box(
        Modifier
            .zIndex(if (selected) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .width(width)
            .height(height)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .focusProperties { canFocus = false }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap),
    ) {
        card.content()
        if (selected) {
            Box(Modifier.fillMaxSize().border(3.dp, Color.White.copy(alpha = if (focused) 1f else 0.35f), CardShape))
        }
    }
}

/** The selected title: its picture, name and description. Follows the selection once it rests. */
@Composable
private fun TvHomeStage(preview: MetaPreview?, height: Dp, width: Dp, showImdbRating: Boolean) {
    var shown by remember { mutableStateOf(preview) }
    LaunchedEffect(preview?.stableKey(), preview) {
        if (preview == null) return@LaunchedEffect
        if (shown != null && shown?.stableKey() != preview.stableKey()) delay(REST_MS)
        shown = preview
        if (!preview.description.isNullOrBlank() && !preview.banner.isNullOrBlank()) return@LaunchedEffect
        delay(DETAILS_REST_MS)
        shown = preview.filledIn(fetchDetails(preview) ?: return@LaunchedEffect)
    }
    val title = shown ?: return
    val background = MaterialTheme.colorScheme.background
    val pictureWidth = width * 0.68f

    Box(Modifier.fillMaxWidth().height(height + PICTURE_UNDER)) {
        Crossfade(
            targetState = title.banner ?: title.landscapePoster ?: title.poster,
            animationSpec = tween(320),
            modifier = Modifier.align(Alignment.TopEnd).width(pictureWidth).fillMaxHeight(),
            label = "tv_stage_picture",
        ) { picture ->
            if (picture != null) {
                NuvioAsyncImage(
                    model = picture,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    alignment = Alignment.TopCenter,
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).width(pictureWidth).fillMaxHeight().drawWithCache {
                val side = Brush.horizontalGradient(
                    0f to background,
                    0.18f to background.copy(alpha = 0.82f),
                    0.45f to background.copy(alpha = 0.25f),
                    0.7f to Color.Transparent,
                )
                val bottom = Brush.verticalGradient(
                    0.45f to Color.Transparent,
                    0.8f to background.copy(alpha = 0.72f),
                    1f to background,
                )
                onDrawBehind {
                    drawRect(side)
                    drawRect(bottom)
                }
            },
        )
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = ShelfStart, top = 36.dp)
                .width(width * 0.44f)
                .height(height - 36.dp - 22.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            TvStageTitle(title)
            Spacer(Modifier.height(14.dp))
            HomeHeroMetaRows(
                item = title,
                isTablet = true,
                showImdbRating = showImdbRating,
                showMdbListRatings = false,
            )
            title.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TvStageTitle(title: MetaPreview) {
    var logoFailed by remember(title.logo) { mutableStateOf(false) }
    if (!title.logo.isNullOrBlank() && !logoFailed) {
        NuvioAsyncImage(
            model = title.logo,
            contentDescription = title.name,
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().height(92.dp),
            alignment = Alignment.BottomStart,
            contentScale = ContentScale.Fit,
            onError = { logoFailed = true },
        )
    } else {
        Text(
            text = title.name,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal suspend fun fetchDetails(preview: MetaPreview): MetaDetails? =
    try {
        MetaDetailsRepository.fetch(type = preview.type, id = preview.id)
    } catch (error: Throwable) {
        if (error is CancellationException) throw error
        null
    }

/** Adds what the shelf did not know. What is already on screen stays as it is. */
internal fun MetaPreview.filledIn(details: MetaDetails): MetaPreview {
    val full = withHeroMeta(HomeHeroMeta(details = details))
    return copy(
        banner = banner?.takeIf { it.isNotBlank() } ?: details.background,
        logo = logo?.takeIf { it.isNotBlank() } ?: details.logo,
        description = description?.takeIf { it.isNotBlank() } ?: details.description,
        releaseInfo = releaseInfo?.takeIf { it.isNotBlank() } ?: details.releaseInfo,
        genres = genres.ifEmpty { full.genres },
        imdbRating = imdbRating?.takeIf { it.isNotBlank() } ?: full.imdbRating,
        runtime = runtime?.takeIf { it.isNotBlank() } ?: full.runtime,
        status = status?.takeIf { it.isNotBlank() } ?: full.status,
        ageRating = ageRating?.takeIf { it.isNotBlank() } ?: full.ageRating,
    )
}

private val ShelfStart = TvMenuWidth + 20.dp
private val CardShape = RoundedCornerShape(12.dp)
private val PICTURE_UNDER = 40.dp
private const val STAGE_FRACTION = 0.49f
private const val SELECTED_SCALE = 1.05f
private const val REST_MS = 160L
private const val DETAILS_REST_MS = 350L
