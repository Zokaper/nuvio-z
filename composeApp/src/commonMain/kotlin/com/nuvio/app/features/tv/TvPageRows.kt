package com.nuvio.app.features.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import com.nuvio.app.core.format.extractReleaseYearForDisplay
import com.nuvio.app.features.details.formatRuntimeForDisplay
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.ztv_slow_sources
import org.jetbrains.compose.resources.stringResource

/** What the top of a TV page tells about the thing that is selected. */
internal data class TvStage(
    val name: String,
    val logo: String? = null,
    /** An episode's own title, under a smaller logo. */
    val episode: String? = null,
    val facts: List<String> = emptyList(),
    val age: String? = null,
    val imdb: String? = null,
    val story: String? = null,
    val picture: String? = null,
)

internal class TvPageCard(
    val key: String,
    val onOpen: () -> Unit = {},
    val onHold: (() -> Unit)? = null,
    val stage: TvStage? = null,
    /** Another title: the stage fills in what its row does not know. */
    val preview: MetaPreview? = null,
    val content: @Composable (selected: Boolean) -> Unit,
)

internal class TvPageRow(
    val key: String,
    val title: String,
    val cardWidth: Dp,
    val cards: List<TvPageCard>,
    val gap: Dp = 20.dp,
    /** Where the row starts: on the current episode, for one. */
    val startCard: String? = null,
    /** How far its first card's picture stands in from the card's own edge. */
    val inset: Dp = 0.dp,
    val below: Dp = 20.dp,
)

/** Where the remote is on a TV page. By key, so content that arrives later does not move it. */
internal class TvPageSelection(place: String, button: Int = 0, group: String? = null, cards: Map<String, String> = emptyMap()) {
    /** A row's key, or a name of the page's own for its buttons. */
    var place by mutableStateOf(place)
    var button by mutableStateOf(button)

    /** The part of a row that is open, such as a season. Null is the page's own choice. */
    var group by mutableStateOf(group)
    val cards = mutableStateMapOf<String, String>().apply { putAll(cards) }

    fun cardIndex(row: TvPageRow): Int {
        val wanted = cards[row.key] ?: row.startCard ?: return 0
        return row.cards.indexOfFirst { it.key == wanted }.coerceAtLeast(0)
    }

    fun move(row: TvPageRow, by: Int): Boolean {
        val target = row.cards.getOrNull(cardIndex(row) + by) ?: return false
        cards[row.key] = target.key
        return true
    }

    companion object {
        val Saver = listSaver<TvPageSelection, String>(
            save = { listOf(it.place, it.button.toString(), it.group.orEmpty()) + it.cards.flatMap { card -> listOf(card.key, card.value) } },
            restore = { saved ->
                TvPageSelection(
                    saved[0],
                    saved[1].toInt(),
                    saved[2].ifEmpty { null },
                    saved.drop(3).chunked(2).associate { it[0] to it[1] },
                )
            },
        )
    }
}

/**
 * Rows under a stage. The selected row is always at the top and the next one's name looks out from
 * under it. A row moves under its selection until its last card reaches the margin, and then stops.
 */
@Composable
internal fun TvPageRows(
    rows: List<TvPageRow>,
    selection: TvPageSelection,
    /** The selected row, or -1 while the remote is above the rows. */
    rowAt: Int,
    start: Dp,
    end: Dp,
    onTap: (TvPageRow, TvPageCard) -> Unit,
    modifier: Modifier = Modifier,
    /** False while the row's heading has the selection, rather than one of its cards. */
    cardSelected: Boolean = rowAt >= 0,
    heading: @Composable (TvPageRow) -> Unit = { TvRowTitle(it.title) },
) {
    val shown = rowAt.coerceAtLeast(0)
    val column = rememberLazyListState(initialFirstVisibleItemIndex = shown.coerceAtMost(rows.lastIndex.coerceAtLeast(0)))
    LaunchedEffect(shown, rows.getOrNull(shown)?.key) { column.animateScrollToItem(shown) }
    LazyColumn(
        state = column,
        modifier = modifier.fillMaxSize(),
        // Room under the last row, so it too can come up to the selection's place.
        contentPadding = PaddingValues(bottom = 700.dp),
        userScrollEnabled = false,
    ) {
        itemsIndexed(rows, key = { _, row -> row.key }) { at, row ->
            val fade by animateFloatAsState(if (at == shown) 1f else 0.55f, tween(180), label = "tv_row_fade")
            val cardAt = selection.cardIndex(row)
            // Another season is another list, which starts at its own place rather than travelling there.
            val list = remember(row.cards.firstOrNull()?.key) {
                androidx.compose.foundation.lazy.LazyListState(firstVisibleItemIndex = cardAt)
            }
            LaunchedEffect(cardAt, row.cards.size, list) { list.animateScrollToItem(cardAt) }
            Column(Modifier.graphicsLayer { alpha = fade }.padding(bottom = row.below)) {
                Box(Modifier.height(38.dp).padding(start = start, end = end), contentAlignment = Alignment.CenterStart) { heading(row) }
                LazyRow(
                    state = list,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = start - row.inset, end = end - row.inset, top = 14.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(row.gap),
                    userScrollEnabled = false,
                ) {
                    itemsIndexed(row.cards, key = { _, card -> card.key }, contentType = { _, _ -> row.key }) { index, card ->
                        val selected = at == rowAt && cardSelected && index == cardAt
                        Column(Modifier.zIndex(if (selected) 1f else 0f).width(row.cardWidth).tvTap { onTap(row, card) }) {
                            card.content(selected)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvRowTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Names under a card: what it is, and a quieter line. */
@Composable
internal fun TvCardNames(name: String, line: String?, selected: Boolean, modifier: Modifier = Modifier, centred: Boolean = false, nameLines: Int = 1) {
    val align = if (centred) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start
    Column(modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            text = name,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 21.5.sp, fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else Color(0xFFCFD3D6),
            textAlign = align,
            maxLines = nameLines,
            overflow = TextOverflow.Ellipsis,
        )
        line?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
                color = if (selected) Color(0xFFC4C8CC) else Color(0xFF9AA0A6),
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TvTick(modifier: Modifier = Modifier) {
    Box(
        modifier.size(33.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(25.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(17.dp))
        }
    }
}

/** Where posters are going to be. */
@Composable
internal fun TvWaitingPosters(modifier: Modifier, rows: Int, columns: Int, width: Dp, gap: Dp) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                // The last row may have less room than it needs, and is then cut rather than moved.
                repeat(columns) { Box(Modifier.width(width).height(width * 1.5f).clip(RoundedCornerShape(11.dp)).background(Color(0xFF17181A))) }
            }
        }
    }
}

/** Waiting for long needs a reason: what fills these pages is not the app's own. */
@Composable
internal fun TvSlowSources(modifier: Modifier) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(5_000L)
        slow = true
    }
    if (slow) {
        Text(
            text = stringResource(Res.string.ztv_slow_sources),
            modifier = modifier,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 26.sp),
            color = Color(0xFFC0C4C8),
            maxLines = 1,
        )
    }
}

/** Three lines, ending on a whole word. With [more], what is left out is offered behind that text. */
@Composable
internal fun TvStory(
    text: String,
    width: Dp,
    more: String?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    lines: Int = STORY_LINES,
    /** There is more to read even when all of this fits. */
    always: Boolean = false,
) {
    val style = TvStoryStyle
    val cut = rememberCutStory(text, width, more, lines, always)
    Text(
        text = if (cut.isCut) cutStory(cut.text, more, whole = cut.text == text) else androidx.compose.ui.text.AnnotatedString(text),
        modifier = modifier
            .width(width)
            .tvRing(selected, 5.dp),
        style = style,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.84f),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun cutStory(text: String, more: String?, whole: Boolean = false) = androidx.compose.ui.text.buildAnnotatedString {
    append(text)
    if (!whole) append(" …")
    if (more != null) {
        append(" ")
        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = Color.White))
        append(more)
        pop()
    }
}

internal class TvCutStory(val text: String, val isCut: Boolean)

@Composable
internal fun rememberCutStory(text: String, width: Dp, more: String?, lines: Int = STORY_LINES, always: Boolean = false): TvCutStory {
    val measurer = rememberTextMeasurer()
    val style = TvStoryStyle
    val px = with(LocalDensity.current) { width.roundToPx() }
    return remember(text, px, more, style, lines, always) {
        fun fits(candidate: androidx.compose.ui.text.AnnotatedString) =
            measurer.measure(candidate, style, constraints = Constraints(maxWidth = px)).lineCount <= lines
        if (!always && fits(androidx.compose.ui.text.AnnotatedString(text))) return@remember TvCutStory(text, false)
        if (always && fits(cutStory(text, more, whole = true))) return@remember TvCutStory(text, true)
        val words = text.split(' ')
        var low = 1
        var high = words.size
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (fits(cutStory(words.take(middle).joinToString(" "), more))) low = middle else high = middle - 1
        }
        TvCutStory(words.take(low).joinToString(" ").trimEnd(',', ';', ':', '.', '-', ' '), true)
    }
}

/** What is known about another title, and after a moment on it, what its own page knows. */
@Composable
internal fun rememberPreviewStage(preview: MetaPreview?): TvStage? {
    var shown by remember { mutableStateOf<MetaPreview?>(null) }
    LaunchedEffect(preview?.stableKey()) {
        if (preview == null) {
            shown = null
            return@LaunchedEffect
        }
        if (shown != null) delay(160L)
        shown = preview
        if (!preview.description.isNullOrBlank() && !preview.banner.isNullOrBlank() && !preview.logo.isNullOrBlank()) return@LaunchedEffect
        delay(350L)
        shown = preview.filledIn(fetchDetails(preview) ?: return@LaunchedEffect)
    }
    // The first one is there at once. An older one stays until the remote rests.
    return (if (preview == null) null else shown ?: preview)?.toTvStage()
}

internal fun MetaPreview.toTvStage(): TvStage {
    val film = type.equals("movie", ignoreCase = true)
    return TvStage(
        name = name,
        logo = logo,
        facts = listOfNotNull(
            releaseInfo?.let { extractReleaseYearForDisplay(it)?.toString() ?: it },
            if (film) formatRuntimeForDisplay(runtime) else com.nuvio.app.core.i18n.localizedMediaTypeLabel(type),
            tvGenres(genres),
        ),
        age = ageRating,
        imdb = tvImdb(imdbRating),
        story = description,
        picture = banner ?: landscapePoster ?: poster,
    )
}

/** Two of them, or one when two would be a sentence. */
internal fun tvGenres(genres: List<String>): String? =
    genres.take(2).joinToString(", ").takeIf { it.length <= 26 }?.ifBlank { null } ?: genres.firstOrNull()?.ifBlank { null }

internal fun tvImdb(raw: String?): String? = raw?.trim()?.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { value ->
    val tenths = kotlin.math.round(value * 10).toInt()
    "${tenths / 10}.${tenths % 10}"
}

private const val STORY_LINES = 3
