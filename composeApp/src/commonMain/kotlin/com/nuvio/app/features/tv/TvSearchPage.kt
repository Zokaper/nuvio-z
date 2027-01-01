package com.nuvio.app.features.tv

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.i18n.localizedMediaTypeLabel
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.core.ui.RemoteSurface
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.search.DiscoverEmptyStateReason
import com.nuvio.app.features.search.DiscoverUiState
import com.nuvio.app.features.search.SearchEmptyStateReason
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.search.SearchRepository
import com.nuvio.app.features.search.SearchUiState
import com.nuvio.app.features.watching.application.WatchingState
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * Nuvio Z: Search on a TV. Its own keyboard stands beside the results, so nothing covers them and
 * nothing has to be closed to reach them. What the page asks for and remembers stays with
 * `SearchScreen`; this is only what it looks like and how a remote moves over it.
 */
@Composable
internal fun TvSearchPage(
    query: String,
    onQuery: (String) -> Unit,
    recent: List<String>,
    results: SearchUiState,
    /** True until what is in [results] is the answer to [query]. */
    waiting: Boolean,
    discover: DiscoverUiState,
    sourcesLoading: Boolean,
    network: NetworkCondition,
    onRetrySearch: () -> Unit,
    onRetryDiscover: () -> Unit,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onOpen: (MetaPreview) -> Unit,
    onHold: (MetaPreview) -> Unit,
    requester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val menu = LocalTvFocus.current?.menu
    val panel = remember { TvPanelState() }
    var focused by remember { mutableStateOf(false) }
    var place by rememberSaveable { mutableStateOf(TvSearchPlace.Keys) }
    var keyRow by rememberSaveable { mutableIntStateOf(1) }
    var keyColumn by rememberSaveable { mutableIntStateOf(0) }
    var recentAt by rememberSaveable { mutableIntStateOf(0) }
    var filterAt by rememberSaveable { mutableIntStateOf(0) }
    var gridAt by rememberSaveable { mutableIntStateOf(0) }
    val cards = rememberSaveable(saver = TvPageSelection.Saver) { TvPageSelection("") }
    // What was asked for goes on to its results once they are there, unless the remote moved on.
    var goOn by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }

    // Keys can come faster than the page is drawn, so each one adds to what the one before it made.
    var typed by remember { mutableStateOf(query) }
    val onText = { text: String ->
        typed = text
        onQuery(text)
    }

    val idle = query.isBlank()
    val asked = query.trim()
    val here = !waiting && !results.isLoading
    var shown by remember { mutableStateOf(if (!idle && here) TvSearchAnswer(asked, tvSearchRows(asked, results.sections.map { it.items })) else null) }
    LaunchedEffect(asked, waiting, results) {
        if (asked.isEmpty()) shown = null
        if (asked.isEmpty() || waiting) return@LaunchedEffect
        // Lists answer one after the other. Showing each would move the best match about under the reader.
        if (results.isLoading) {
            if (results.sections.isEmpty()) return@LaunchedEffect
            delay(PATIENCE_MS)
        }
        shown = TvSearchAnswer(asked, tvSearchRows(asked, results.sections.map { it.items }))
    }
    // The last answer stays while the next one is fetched, if it can have anything to do with it.
    val answer = shown?.takeIf { !idle && (it.query == asked || asked.startsWith(it.query) || it.query.startsWith(asked)) }
    val offline = network == NetworkCondition.NoInternet || network == NetworkCondition.ServersUnreachable

    val typeTitles = mapOf("movie" to stringResource(Res.string.media_movies), "series" to stringResource(Res.string.media_series))
    val resultsTitle = stringResource(Res.string.ztv_results)
    val discoverTitle = listOfNotNull(
        // Many lists say it themselves: "Trending Movies".
        discover.selectedType?.let { localizedMediaTypeLabel(it) }
            ?.takeUnless { type -> discover.selectedCatalog?.catalogName.orEmpty().contains(type, ignoreCase = true) },
        discover.selectedCatalog?.catalogName,
        discover.selectedGenre,
    ).joinToString(" · ")
    val best = answer?.rows?.firstOrNull()?.items?.firstOrNull()
    val nothing = !idle && answer != null && answer.rows.isEmpty() && answer.query == asked
    val onKeys = place == TvSearchPlace.Keys

    fun openResult(title: MetaPreview) {
        // Remembered now that it led somewhere, and not once for every letter on the way.
        if (asked.isNotEmpty()) SearchHistoryRepository.recordSearch(asked)
        onOpen(title)
    }

    fun rowOf(key: String, title: String, items: List<MetaPreview>) = TvPageRow(
        key = key,
        title = title,
        cardWidth = PosterWide,
        gap = PosterGap,
        below = 14.dp,
        cards = items.map { item ->
            TvPageCard(item.stableKey(), onOpen = { openResult(item) }, onHold = { onHold(item) }, preview = item) { selected ->
                TvPosterCard(
                    item,
                    WatchingState.isPosterWatched(watchedKeys, item, fullyWatchedSeriesKeys),
                    selected,
                    marked = onKeys && !nothing && item === best,
                )
                TvCardNames(item.name, item.releaseInfo?.take(4), selected)
            }
        },
    )

    val rows = when {
        idle -> emptyList()
        nothing -> if (results.emptyStateReason == SearchEmptyStateReason.NoResults && discover.items.isNotEmpty()) {
            listOf(rowOf("else", discoverTitle, discover.items))
        } else {
            emptyList()
        }
        else -> answer?.rows.orEmpty().map { rowOf(it.type ?: "all", it.type?.let { type -> typeTitles[type] ?: localizedMediaTypeLabel(type) } ?: resultsTitle, it.items) }
    }
    val message = when {
        !idle && offline && results.sections.isEmpty() && answer?.rows.isNullOrEmpty() -> TvSearchMessage(
            stringResource(if (network == NetworkCondition.NoInternet) Res.string.network_no_internet_connection else Res.string.network_cannot_reach_servers),
            stringResource(Res.string.network_please_check_connection),
            onRetrySearch,
        )
        nothing -> when (results.emptyStateReason) {
            SearchEmptyStateReason.NoActiveAddons -> TvSearchMessage(stringResource(Res.string.home_empty_no_sources_title), stringResource(Res.string.search_empty_no_sources_message))
            SearchEmptyStateReason.NoSearchCatalogs -> TvSearchMessage(stringResource(Res.string.compose_search_empty_no_search_catalogs_title), stringResource(Res.string.compose_search_empty_no_search_catalogs_message))
            SearchEmptyStateReason.RequestFailed -> TvSearchMessage(
                stringResource(Res.string.compose_search_empty_failed_title),
                results.errorMessage ?: stringResource(Res.string.compose_search_empty_failed_message),
                onRetrySearch,
            )
            SearchEmptyStateReason.NoResults, null -> TvSearchMessage(stringResource(Res.string.ztv_nothing_found, asked), stringResource(Res.string.ztv_check_spelling))
        }
        idle && discover.items.isEmpty() && !discover.isLoading && !sourcesLoading -> when (discover.emptyStateReason) {
            null -> null
            DiscoverEmptyStateReason.NoActiveAddons -> TvSearchMessage(stringResource(Res.string.home_empty_no_sources_title), stringResource(Res.string.search_empty_no_sources_message))
            DiscoverEmptyStateReason.NoDiscoverCatalogs -> TvSearchMessage(stringResource(Res.string.discover_empty_no_catalogs_title), stringResource(Res.string.discover_empty_no_catalogs_message))
            DiscoverEmptyStateReason.NoResults -> TvSearchMessage(stringResource(Res.string.discover_empty_no_results_title), stringResource(Res.string.discover_empty_no_results_message))
            DiscoverEmptyStateReason.RequestFailed -> TvSearchMessage(
                stringResource(Res.string.discover_empty_load_failed_title),
                discover.errorMessage ?: stringResource(Res.string.discover_empty_load_failed_message),
                onRetryDiscover,
            )
        }
        else -> null
    }
    val rowAt = if (place == TvSearchPlace.Results) rows.indexOfFirst { it.key == cards.place }.let { if (it < 0 && rows.isNotEmpty()) 0 else it } else -1

    val allGenres = stringResource(Res.string.discover_all_genres)
    val pickCatalog = stringResource(Res.string.discover_select_catalog)
    val pickGenre = stringResource(Res.string.discover_select_genre)
    val pickType = stringResource(Res.string.discover_select_type)
    var goToGrid by remember { mutableStateOf(false) }
    val filters = buildList {
        if (discover.typeOptions.size > 1) {
            val other = discover.typeOptions.singleOrNull { it != discover.selectedType }
            add(
                TvSearchFilter(localizedMediaTypeLabel(discover.selectedType ?: discover.typeOptions.first()), if (other != null) Icons.Rounded.SwapHoriz else Icons.Rounded.ArrowDropDown) {
                    if (other != null) {
                        SearchRepository.selectDiscoverType(other)
                    } else {
                        panel.show(
                            TvPanel(
                                pickType,
                                items = discover.typeOptions.map { type -> TvPanelItem(localizedMediaTypeLabel(type), chosen = type == discover.selectedType) { SearchRepository.selectDiscoverType(type) } },
                                start = discover.typeOptions.indexOf(discover.selectedType),
                            ),
                        )
                    }
                },
            )
        }
        discover.selectedCatalog?.let { open ->
            add(
                TvSearchFilter(open.catalogName, Icons.Rounded.ArrowDropDown) {
                    val names = discover.catalogOptions.groupingBy { it.catalogName }.eachCount()
                    panel.show(
                        TvPanel(
                            pickCatalog,
                            items = discover.catalogOptions.map { option ->
                                val label = if ((names[option.catalogName] ?: 0) > 1) "${option.catalogName} · ${option.addonName}" else option.catalogName
                                TvPanelItem(label, chosen = option.key == open.key) { goToGrid = true; SearchRepository.selectDiscoverCatalog(option.key) }
                            },
                            start = discover.catalogOptions.indexOf(open),
                        ),
                    )
                },
            )
            if (open.genreOptions.isNotEmpty() && (open.genreOptions.size > 1 || open.genreRequired)) {
                val genres = (if (open.genreRequired) emptyList() else listOf<String?>(null)) + open.genreOptions
                add(
                    TvSearchFilter(discover.selectedGenre ?: allGenres, Icons.Rounded.ArrowDropDown) {
                        panel.show(
                            TvPanel(
                                pickGenre,
                                items = genres.map { genre -> TvPanelItem(genre ?: allGenres, chosen = genre == discover.selectedGenre) { goToGrid = true; SearchRepository.selectDiscoverGenre(genre) } },
                                start = genres.indexOf(discover.selectedGenre),
                            ),
                        )
                    },
                )
            }
        }
    }
    val grid = discover.items
    val at = gridAt.coerceIn(0, grid.lastIndex.coerceAtLeast(0))

    // Another list starts at its beginning.
    val list = Triple(discover.selectedType, discover.selectedCatalogKey, discover.selectedGenre)
    var openList by remember { mutableStateOf(list) }
    LaunchedEffect(list) {
        if (openList != list) gridAt = 0
        openList = list
    }
    LaunchedEffect(goToGrid, discover.isLoading, grid.size) {
        if (!goToGrid || discover.isLoading) return@LaunchedEffect
        withFrameNanos { }
        if (grid.isNotEmpty() && place == TvSearchPlace.Filters) place = TvSearchPlace.Grid
        goToGrid = false
    }
    LaunchedEffect(idle, place, at, grid.size, discover.canLoadMore, discover.isLoading) {
        if (idle && place == TvSearchPlace.Grid && at >= grid.size - COLUMNS * 3 && discover.canLoadMore && !discover.isLoading) SearchRepository.loadMoreDiscover()
    }
    // Nothing may hold a place that is not there any more.
    LaunchedEffect(idle, place, rows.isEmpty(), message, recent.isEmpty(), grid.isEmpty(), discover.isLoading) {
        when (place) {
            TvSearchPlace.Keys -> Unit
            TvSearchPlace.Results -> if (idle || (rows.isEmpty() && message?.onRetry == null && answer != null)) place = TvSearchPlace.Keys
            TvSearchPlace.Recent -> if (!idle || recent.isEmpty()) place = TvSearchPlace.Keys
            TvSearchPlace.Filters -> if (!idle) place = TvSearchPlace.Keys
            TvSearchPlace.Grid -> if (!idle) place = TvSearchPlace.Keys else if (grid.isEmpty() && !discover.isLoading && message?.onRetry == null) place = TvSearchPlace.Filters
        }
    }

    fun toKeys() {
        place = TvSearchPlace.Keys
        cards.cards.clear()
    }

    fun toRight(): Boolean {
        when {
            !idle -> if (rows.isNotEmpty() || message?.onRetry != null) {
                cards.place = rows.firstOrNull()?.key.orEmpty()
                place = TvSearchPlace.Results
            } else {
                return false
            }
            recent.isNotEmpty() -> { recentAt = 0; place = TvSearchPlace.Recent }
            filters.isNotEmpty() -> place = TvSearchPlace.Filters
            message?.onRetry != null -> place = TvSearchPlace.Grid
            else -> return false
        }
        return true
    }
    LaunchedEffect(goOn, answer, waiting) {
        if (!goOn || answer?.query != asked || waiting) return@LaunchedEffect
        goOn = false
        // With nothing found, the page says so first.
        if (place == TvSearchPlace.Keys && !nothing) toRight()
    }

    fun press(key: TvSearchKey) {
        when (key) {
            TvSearchKey.Space -> if (typed.isNotEmpty() && !typed.endsWith(' ')) onText("$typed ")
            TvSearchKey.Delete -> onText(typed.dropLast(1))
            TvSearchKey.Clear -> onText("")
            TvSearchKey.System -> typing = true
            is TvSearchKey.Letter -> onText(typed + key.letter.lowercaseChar())
        }
    }

    val remove = stringResource(Res.string.action_remove)
    val removeAll = stringResource(Res.string.ztv_remove_all)
    val cancel = stringResource(Res.string.action_cancel)

    fun onKey(key: TvKey): Boolean {
        if (panel.onKey(key)) return true
        goOn = false
        goToGrid = false
        when (place) {
            TvSearchPlace.Keys -> when (key) {
                TvKey.Up -> if (keyRow > 0) keyRow-- else RemoteInput.enterTopBar()
                TvKey.Down -> if (keyRow < KeyRows.lastIndex) keyRow++
                TvKey.Left -> {
                    val row = KeyRows[keyRow]
                    val left = (keyColumn - 1 downTo 0).firstOrNull { row[it] != row[keyColumn] }
                    if (left != null) keyColumn = left else menu?.let { runCatching { it.requestFocus() } }
                }
                TvKey.Right -> {
                    val row = KeyRows[keyRow]
                    val right = (keyColumn + 1..row.lastIndex).firstOrNull { row[it] != row[keyColumn] }
                    if (right != null) keyColumn = right else toRight()
                }
                TvKey.Open -> press(KeyRows[keyRow][keyColumn])
                TvKey.Hold -> if (KeyRows[keyRow][keyColumn] == TvSearchKey.Delete) onText("") else press(KeyRows[keyRow][keyColumn])
                // One letter at a time, as on a phone. "Clear" is for all of it.
                TvKey.Back -> if (typed.isEmpty()) return false else onText(typed.dropLast(1))
            }
            TvSearchPlace.Recent -> when (key) {
                TvKey.Left -> if (recentAt > 0) recentAt-- else toKeys()
                TvKey.Right -> if (recentAt < recent.lastIndex) recentAt++
                TvKey.Down -> if (filters.isNotEmpty()) place = TvSearchPlace.Filters
                TvKey.Up -> RemoteInput.enterTopBar()
                TvKey.Open -> recent.getOrNull(recentAt)?.let { place = TvSearchPlace.Keys; goOn = true; onText(it) }
                TvKey.Hold -> recent.getOrNull(recentAt)?.let { picked ->
                    panel.show(
                        TvPanel(
                            picked,
                            items = listOf(
                                TvPanelItem(remove, Icons.Rounded.Delete) {
                                    SearchHistoryRepository.removeSearch(picked)
                                    recentAt = recentAt.coerceAtMost((recent.size - 2).coerceAtLeast(0))
                                },
                                TvPanelItem(removeAll, Icons.Rounded.Delete) { recent.forEach(SearchHistoryRepository::removeSearch) },
                                TvPanelItem(cancel, Icons.Rounded.Close) {},
                            ),
                        ),
                    )
                }
                TvKey.Back -> toKeys()
            }
            TvSearchPlace.Filters -> when (key) {
                TvKey.Left -> if (filterAt > 0) filterAt-- else toKeys()
                TvKey.Right -> if (filterAt < filters.lastIndex) filterAt++
                TvKey.Up -> if (recent.isNotEmpty()) place = TvSearchPlace.Recent else RemoteInput.enterTopBar()
                TvKey.Down -> if (grid.isNotEmpty() || message?.onRetry != null) place = TvSearchPlace.Grid
                TvKey.Open -> filters.getOrNull(filterAt.coerceAtMost(filters.lastIndex))?.onOpen?.invoke()
                TvKey.Hold -> Unit
                TvKey.Back -> toKeys()
            }
            TvSearchPlace.Grid -> when (key) {
                TvKey.Left -> if (at % COLUMNS > 0) gridAt = at - 1 else toKeys()
                TvKey.Right -> if (at % COLUMNS < COLUMNS - 1 && at < grid.lastIndex) gridAt = at + 1
                TvKey.Up -> if (at >= COLUMNS) gridAt = at - COLUMNS else if (filters.isNotEmpty()) place = TvSearchPlace.Filters
                TvKey.Down -> if (at / COLUMNS < grid.lastIndex / COLUMNS) gridAt = (at + COLUMNS).coerceAtMost(grid.lastIndex)
                TvKey.Open -> if (grid.isEmpty()) message?.onRetry?.invoke() else onOpen(grid[at])
                TvKey.Hold -> grid.getOrNull(at)?.let(onHold)
                TvKey.Back -> if (filters.isNotEmpty()) { gridAt = 0; place = TvSearchPlace.Filters } else toKeys()
            }
            TvSearchPlace.Results -> {
                val row = rows.getOrNull(rowAt)
                val card = row?.cards?.getOrNull(cards.cardIndex(row))
                when (key) {
                    TvKey.Left -> if (row == null || !cards.move(row, -1)) toKeys()
                    TvKey.Right -> row?.let { cards.move(it, 1) }
                    TvKey.Up -> if (rowAt > 0) cards.place = rows[rowAt - 1].key else RemoteInput.enterTopBar()
                    TvKey.Down -> rows.getOrNull(rowAt + 1)?.let { cards.place = it.key }
                    TvKey.Open -> if (card != null) card.onOpen() else message?.onRetry?.invoke()
                    TvKey.Hold -> card?.onHold?.invoke()
                    TvKey.Back -> toKeys()
                }
            }
        }
        return true
    }

    val held = remember { TvHeldKeys() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
            .onPreviewKeyEvent { event ->
                if (typing || panel.open != null) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                when (event.key) {
                    // Held, it takes all of the text, and then the release means nothing more.
                    Key.Back -> {
                        val repeats = down && held.back
                        held.back = down
                        if (repeats && place == TvSearchPlace.Keys && typed.isNotEmpty()) {
                            held.cleared = true
                            onText("")
                        }
                        val spent = held.cleared
                        if (!down) held.cleared = false
                        spent
                    }
                    // Held on the keys, Right goes straight to what was found, and no further.
                    Key.DirectionRight -> {
                        val repeats = down && held.down
                        held.down = down
                        if (!down) held.used = false
                        if (repeats && place == TvSearchPlace.Keys) held.used = toRight() || held.used
                        held.used
                    }
                    Key.MediaPlay, Key.MediaPlayPause -> if (place == TvSearchPlace.Keys) {
                        if (down) toRight()
                        true
                    } else {
                        false
                    }
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Escape -> false
                    Key.Backspace -> if (typed.isNotEmpty()) { if (down) onText(typed.dropLast(1)); true } else false
                    else -> {
                        // A keyboard that is connected to the TV.
                        val letter = event.utf16CodePoint.takeIf { it in 32..0xFFFF }?.toChar()?.takeIf { it == ' ' || it.isLetterOrDigit() || it in "-':.,&!?" }
                        if (letter == null) return@onPreviewKeyEvent false
                        if (down) {
                            toKeys()
                            onText(typed + letter)
                        }
                        true
                    }
                }
            }
            .tvSelfDriven(requester, RemoteSurface.Page, { focused = it }, reachable = { !typing }) { onKey(it) },
    ) {
        val inGrid = idle && place == TvSearchPlace.Grid && grid.isNotEmpty()
        val preview = when {
            inGrid -> grid[at]
            idle -> null
            rowAt >= 0 -> rows[rowAt].let { it.cards.getOrNull(cards.cardIndex(it))?.preview }
            nothing -> null
            else -> best
        }
        val stage = rememberPreviewStage(preview)
        val live = focused && panel.open == null && !typing
        TvPagePicture(stage?.picture, 800.dp, dimmed = true, quiet = true)

        TvSearchKeys(query, typing, live && onKeys, keyRow, keyColumn, Modifier.padding(start = KeysStart, top = 34.dp)) { row, column ->
            place = TvSearchPlace.Keys
            keyRow = row
            keyColumn = column
            press(KeyRows[row][column])
        }
        if (typing) {
            TvSystemKeyboard(typed, onText, Modifier.padding(start = KeysStart, top = 34.dp).width(KeysWidth)) { done ->
                typing = false
                goOn = done && typed.isNotBlank()
                runCatching { requester.requestFocus() }
            }
        }

        val canChoose = live && onKeys && (rows.isNotEmpty() || (idle && (recent.isNotEmpty() || filters.isNotEmpty())))
        if (stage != null) {
            TvSearchStage(stage, note = if (onKeys) stringResource(Res.string.ztv_best_match) else null, hint = canChoose, Modifier.padding(start = RightStart, top = 32.dp, end = 48.dp))
        }
        if (idle) {
            val without = if (recent.isEmpty()) 140.dp else 0.dp
            val top by animateDpAsState(if (inGrid) 264.dp else 284.dp - without, tween(220), label = "tv_search_grid")
            if (!inGrid) {
                if (recent.isNotEmpty()) {
                    TvSearchHeading(stringResource(Res.string.compose_search_recent_searches), canChoose, Modifier.padding(start = RightStart, top = 44.dp))
                    TvRecentSearches(recent, recentAt.takeIf { live && place == TvSearchPlace.Recent }, Modifier.offset(x = RightStart - Edge, y = 84.dp)) { tapped ->
                        goOn = true
                        onText(tapped)
                    }
                    if (live && place == TvSearchPlace.Recent) {
                        Text(
                            stringResource(Res.string.ztv_hold_to_remove),
                            Modifier.padding(start = RightStart, top = 140.dp),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                            color = Quiet,
                        )
                    }
                }
                TvSearchHeading(stringResource(Res.string.compose_search_discover_title), canChoose && recent.isEmpty(), Modifier.padding(start = RightStart, top = 184.dp - without))
                if (grid.isEmpty() && message == null && filters.isEmpty()) TvSlowSources(Modifier.padding(start = RightStart, top = 228.dp - without))
                Row(Modifier.padding(start = RightStart, top = 222.dp - without), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    filters.forEachIndexed { index, filter ->
                        TvPill(filter.label, selected = live && place == TvSearchPlace.Filters && index == filterAt.coerceAtMost(filters.lastIndex), trailingIcon = filter.icon, height = 44.dp, onTap = {
                            place = TvSearchPlace.Filters
                            filterAt = index
                            filter.onOpen()
                        })
                    }
                }
            } else {
                TvSearchHeading(discoverTitle, false, Modifier.padding(start = RightStart, top = 232.dp))
            }
            when {
                message != null -> TvSearchNotice(message, live && place == TvSearchPlace.Grid, Modifier.padding(start = RightStart, top = top + 20.dp, end = 48.dp))
                grid.isEmpty() -> TvWaitingPosters(Modifier.padding(start = RightStart, top = top + 14.dp), rows = 2, columns = COLUMNS, PosterWide, PosterGap)
                else -> TvDiscoverGrid(
                    grid, at, selected = live && place == TvSearchPlace.Grid, watchedKeys, fullyWatchedSeriesKeys,
                    Modifier.offset(x = RightStart - Edge, y = top).width(GridWidth + Edge * 2).height(maxHeight - 264.dp),
                ) { index ->
                    gridAt = index
                    place = TvSearchPlace.Grid
                    onOpen(grid[index])
                }
            }
        } else {
            if (message != null && stage == null) {
                TvSearchNotice(message, live && place == TvSearchPlace.Results && rows.isEmpty(), Modifier.padding(start = RightStart, top = 60.dp, end = 48.dp))
            }
            if (rows.isNotEmpty()) {
                // A new answer is new rows, which start at their own beginning.
                Box(Modifier.offset(x = RightStart - Edge, y = 218.dp).width(maxWidth - RightStart + Edge).height(maxHeight - 218.dp).clipToBounds()) {
                    TvPageRows(
                        rows = rows,
                        selection = cards,
                        rowAt = rowAt,
                        start = Edge,
                        end = 48.dp,
                        cardSelected = live && rowAt >= 0,
                        onTap = { row, card ->
                            place = TvSearchPlace.Results
                            cards.place = row.key
                            cards.cards[row.key] = card.key
                            card.onOpen()
                        },
                    )
                }
            } else if (message == null) {
                TvWaitingPosters(Modifier.padding(start = RightStart, top = 270.dp), rows = 1, columns = COLUMNS, PosterWide, PosterGap)
                TvSlowSources(Modifier.padding(start = RightStart, top = 226.dp))
            }
        }
        TvPanelHost(panel)
    }
}

private enum class TvSearchPlace { Keys, Recent, Filters, Grid, Results }

private class TvSearchAnswer(val query: String, val rows: List<TvSearchRow>)

private class TvSearchMessage(val title: String, val text: String, val onRetry: (() -> Unit)? = null)

private class TvSearchFilter(val label: String, val icon: ImageVector, val onOpen: () -> Unit)

private class TvHeldKeys {
    var down = false
    var used = false
    var back = false
    var cleared = false
}

private sealed interface TvSearchKey {
    data object Space : TvSearchKey
    data object Delete : TvSearchKey
    data object Clear : TvSearchKey
    data object System : TvSearchKey
    data class Letter(val letter: Char) : TvSearchKey
}

private val KeyRows: List<List<TvSearchKey>> = listOf(
    listOf(TvSearchKey.Space, TvSearchKey.Space, TvSearchKey.Delete, TvSearchKey.Delete, TvSearchKey.Clear, TvSearchKey.Clear),
) + (('A'..'Z') + ('1'..'9') + '0').map { TvSearchKey.Letter(it) }.chunked(6) + listOf(List(6) { TvSearchKey.System })

@Composable
private fun TvSearchKeys(
    query: String,
    hideText: Boolean,
    selected: Boolean,
    atRow: Int,
    atColumn: Int,
    modifier: Modifier,
    onTap: (Int, Int) -> Unit,
) {
    Column(modifier.width(KeysWidth)) {
        val long = query.length > 14
        Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.CenterStart) {
            if (!hideText) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        Text(
                            // Its end is what is being typed.
                            text = if (query.length > 23) "…" + query.takeLast(22) else query,
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (long) 25.sp else 35.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(Modifier.padding(horizontal = 3.dp).width(3.dp).height(37.dp).background(Color.White))
                    if (query.isEmpty()) {
                        Text(
                            stringResource(Res.string.ztv_movies_and_series),
                            Modifier.padding(start = 4.dp),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal),
                            color = Color(0xFF8C9298),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.5.dp).background(Color(0xFF6A6E73)))
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(KeyGap)) {
            KeyRows.forEachIndexed { row, keys ->
                Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    keys.distinct().forEach { key ->
                        val first = keys.indexOf(key)
                        val span = keys.count { it == key }
                        val here = row == atRow && keys[atColumn] == key
                        TvSearchKeyBox(key, selected && here, here && !selected, KeyWidth * span + KeyGap * (span - 1)) { onTap(row, first) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSearchKeyBox(key: TvSearchKey, selected: Boolean, left: Boolean, width: Dp, onTap: () -> Unit) {
    val word = key !is TvSearchKey.Letter
    val color = if (selected) TvOnSelected else Color(0xFFE3E6E8)
    Row(
        Modifier
            .width(width)
            .height(52.dp)
            .tvRing(left, 11.dp, LeftColor)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) TvSelected else if (word) Color(0xFF2B2D32) else Color(0xFF202226))
            .tvTap(onTap),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (key == TvSearchKey.System) Icon(Icons.Rounded.Mic, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(
            text = when (key) {
                TvSearchKey.Space -> stringResource(Res.string.ztv_space)
                TvSearchKey.Delete -> stringResource(Res.string.ztv_delete)
                TvSearchKey.Clear -> stringResource(Res.string.ztv_clear)
                TvSearchKey.System -> stringResource(Res.string.ztv_other_keyboard)
                is TvSearchKey.Letter -> key.letter.toString()
            },
            style = MaterialTheme.typography.titleMedium.copy(fontSize = if (word) 18.5.sp else 23.5.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The TV's own keyboard, for speaking and for letters that the page's keyboard does not have. */
@Composable
private fun TvSystemKeyboard(query: String, onQuery: (String) -> Unit, modifier: Modifier, onLeave: (done: Boolean) -> Unit) {
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var value by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    var had by remember { mutableStateOf(false) }
    PlatformBackHandler(true) { onLeave(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { field.requestFocus() }
        keyboard?.show()
    }
    BasicTextField(
        value = value,
        onValueChange = {
            value = it
            onQuery(it.text)
        },
        modifier = modifier
            .height(60.dp)
            .padding(top = 9.dp)
            .focusRequester(field)
            .onFocusChanged { if (it.isFocused) had = true else if (had) onLeave(false) },
        textStyle = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = Color.White),
        singleLine = true,
        decorationBox = { text -> Box(Modifier.padding(horizontal = 10.dp)) { text() } },
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions {
            keyboard?.hide()
            had = false
            onLeave(true)
        },
    )
}

@Composable
private fun TvSearchHint(shown: Boolean) {
    if (!shown) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        Text(
            stringResource(Res.string.ztv_hold_right),
            Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun TvSearchHeading(text: String, hint: Boolean, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        TvRowTitle(text)
        TvSearchHint(hint)
    }
}

@Composable
private fun TvSearchStage(stage: TvStage, note: String?, hint: Boolean, modifier: Modifier) {
    val long = stage.name.length > 34
    Column(modifier) {
        Row(Modifier.height(26.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            note?.let { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 24.sp), color = Color(0xFFB4B9BE)) }
            TvSearchHint(hint)
        }
        Box(Modifier.height(44.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = stage.name,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (long) 25.sp else 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TvFacts(stage.facts, stage.age, stage.imdb, Modifier.padding(top = 5.dp))
        stage.story?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Text(
                text = it,
                modifier = Modifier.padding(top = 9.dp).width(625.dp),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 26.sp),
                color = Color.White.copy(alpha = 0.84f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvRecentSearches(recent: List<String>, selected: Int?, modifier: Modifier, onTap: (String) -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val at = selected ?: return@LaunchedEffect
        // Only when it would stand outside.
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == at }
        if (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset - info.afterContentPadding) {
            list.animateScrollToItem((at - 1).coerceAtLeast(0))
        }
    }
    LazyRow(
        state = list,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = Edge, end = RightStart),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        itemsIndexed(recent, key = { _, it -> it }) { at, text ->
            TvPill(text, selected = at == selected, onTap = { onTap(text) }, icon = Icons.Rounded.History, height = 44.dp)
        }
    }
}

@Composable
private fun TvDiscoverGrid(
    items: List<MetaPreview>,
    at: Int,
    selected: Boolean,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    modifier: Modifier,
    onTap: (Int) -> Unit,
) {
    val rows = remember(items) { items.chunked(COLUMNS) }
    val row = (at / COLUMNS).coerceIn(0, rows.lastIndex.coerceAtLeast(0))
    val list = rememberLazyListState(initialFirstVisibleItemIndex = row)
    LaunchedEffect(row) { list.animateScrollToItem(row) }
    LazyColumn(
        state = list,
        modifier = modifier.clipToBounds(),
        contentPadding = PaddingValues(start = Edge, top = 14.dp, bottom = 400.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        userScrollEnabled = false,
    ) {
        itemsIndexed(rows) { rowAt, titles ->
            Row(horizontalArrangement = Arrangement.spacedBy(PosterGap)) {
                titles.forEachIndexed { column, item ->
                    val index = rowAt * COLUMNS + column
                    Box(Modifier.width(PosterWide).tvTap { onTap(index) }) {
                        TvPosterCard(item, WatchingState.isPosterWatched(watchedKeys, item, fullyWatchedSeriesKeys), selected && index == at)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSearchNotice(message: TvSearchMessage, selected: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            message.title,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            message.text,
            Modifier.padding(top = 6.dp).width(600.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.5.sp, lineHeight = 26.sp),
            color = Quiet,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        message.onRetry?.let {
            TvPill(stringResource(Res.string.action_retry), selected, it, Modifier.padding(top = 20.dp), icon = Icons.Rounded.Refresh)
        }
    }
}

private val Quiet = Color(0xFFC0C4C8)
private val LeftColor = Color(0xFF8B9095)
private val KeyWidth = 52.5.dp
private val KeyGap = 7.5.dp
private val KeysWidth = KeyWidth * 6 + KeyGap * 5
private val KeysStart = 21.dp
private val RightStart = 426.dp

/** Room for the ring at the left edge of what scrolls. */
private val Edge = 14.dp
private val PosterWide = 140.dp
private val PosterGap = 17.5.dp
private const val COLUMNS = 4
private val GridWidth = PosterWide * COLUMNS + PosterGap * (COLUMNS - 1)
private const val PATIENCE_MS = 700L
