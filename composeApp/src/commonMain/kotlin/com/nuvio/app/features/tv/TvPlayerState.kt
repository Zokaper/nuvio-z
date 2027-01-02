package com.nuvio.app.features.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import com.nuvio.app.features.details.MetaVideo
import kotlinx.coroutines.Job
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Nuvio Z: the player on a TV keeps its own selection, like the other TV pages. The picture has the
 * remote the whole time, and this says what a key acts on. Nothing looks for the nearest button.
 */
internal class TvPlayerState {
    /** Where the selection is while the controls show. */
    var place by mutableStateOf(TvPlayerPlace.Timeline)
    var wordAt by mutableIntStateOf(0)
    var words: List<TvPlayerWord> = emptyList()
    var actions: TvPlayerActions? = null

    /** A Watch Together line or a social card with buttons is on screen. Those are above the player. */
    var hasNotice = false

    /** The open lists, the last one on top. */
    var lists by mutableStateOf<List<TvPlayerList>>(emptyList())
        private set
    var listAt by mutableIntStateOf(START)
    var panel: TvPanel? = null
    private val before = ArrayDeque<Int>()

    /** What stands over the film and can be pressed: skip, the next episode, still watching. */
    var prompt: TvPlayerPrompt? = null
    var promptAt by mutableIntStateOf(0)

    /** Where the film was when looking for another place began. */
    var seekFrom by mutableStateOf<Long?>(null)
    var seekJob: Job? = null

    val shelf = TvPlayerShelf()
    val press = TvPlayerPress()
    var picture: FocusRequester? = null

    fun open(list: TvPlayerList) {
        before.addLast(listAt)
        lists = lists + list
        listAt = START
        panel = null
    }

    /** True when a list is still open after it. */
    fun back(): Boolean {
        lists = lists.dropLast(1)
        listAt = before.removeLastOrNull() ?: START
        panel = null
        return lists.isNotEmpty()
    }

    fun closeLists() {
        lists = emptyList()
        before.clear()
        listAt = START
        panel = null
    }

    /** The controls come up on the timeline every time. */
    fun rest() {
        place = TvPlayerPlace.Timeline
        wordAt = 0
    }

    companion object {
        /** The list decides where it starts, once it is known. */
        const val START = -1
    }
}

internal enum class TvPlayerPlace { Prompt, Timeline, Words }

internal class TvPlayerWord(val label: String, val icon: Painter, val onOpen: () -> Unit)

internal class TvPlayerPrompt(val actions: List<() -> Unit>)

internal sealed interface TvPlayerList {
    data object Subtitles : TvPlayerList
    data object SubtitleLanguages : TvPlayerList
    data class SubtitleLanguage(val key: String) : TvPlayerList
    data object Audio : TvPlayerList
    data object Chapters : TvPlayerList
    data object Speed : TvPlayerList
    data object PictureSize : TvPlayerList
    data object More : TvPlayerList
}

/** The row of episodes. Seasons are above it, and the row runs on into the next season. */
internal class TvPlayerShelf {
    var season by mutableStateOf<Int?>(null)
    var at by mutableIntStateOf(0)
    var onSeasons by mutableStateOf(false)

    fun start(seasons: TvSeasons, currentSeason: Int?, currentEpisode: Int?) {
        onSeasons = false
        season = currentSeason?.takeIf { it in seasons.numbers } ?: seasons.numbers.firstOrNull()
        at = seasons.indexOf(season, currentSeason, currentEpisode)
    }

    /** False when there is nothing in that direction. */
    fun move(seasons: TvSeasons, by: Int, repeated: Boolean, currentSeason: Int?, currentEpisode: Int?): Boolean {
        val number = seasons.numbers.indexOf(season)
        if (onSeasons) {
            val next = seasons.numbers.getOrNull(number + by) ?: return false
            season = next
            at = seasons.indexOf(next, currentSeason, currentEpisode)
            return true
        }
        val episodes = seasons.of(season)
        if (at + by in episodes.indices) {
            at += by
            return true
        }
        // A held key stops at the end of a season.
        if (repeated) return false
        val next = seasons.numbers.getOrNull(number + by)?.takeIf { seasons.of(it).isNotEmpty() } ?: return false
        season = next
        at = if (by > 0) 0 else seasons.of(next).lastIndex
        return true
    }
}

/** A series' episodes by season, the specials last. */
internal class TvSeasons(episodes: List<MetaVideo>) {
    private val grouped = episodes
        .filter { it.season != null || it.episode != null }
        .groupBy { it.season?.coerceAtLeast(0) ?: 0 }
        .mapValues { (_, list) -> list.sortedBy { it.episode ?: 0 } }
    val numbers: List<Int> = grouped.keys.filter { it > 0 }.sorted() + grouped.keys.filter { it == 0 }

    fun of(season: Int?): List<MetaVideo> = grouped[season].orEmpty()

    fun indexOf(season: Int?, currentSeason: Int?, currentEpisode: Int?): Int =
        if (season != currentSeason) 0 else of(season).indexOfFirst { it.episode == currentEpisode }.coerceAtLeast(0)
}

/** Tells a first press from a held key, and a release that belongs here from one that does not. */
internal class TvPlayerPress(private val clock: TimeSource = TimeSource.Monotonic) {
    private var key: Key? = null
    private var since: TimeMark? = null
    private var last: TimeMark? = null

    /** The press has done its work already, so letting go does nothing. */
    var used = false

    /** How long this key has been held, or null for a first press. */
    fun down(pressed: Key): Long? {
        // A release can go to a window that opened meanwhile, so an old press does not count.
        val held = key == pressed && (last?.elapsedNow()?.inWholeMilliseconds ?: Long.MAX_VALUE) < LOST_MS
        if (!held) {
            key = pressed
            since = clock.markNow()
            used = false
        }
        last = clock.markNow()
        return if (held) since?.elapsedNow()?.inWholeMilliseconds ?: 0L else null
    }

    /** True when the press began here and still has to do its work. */
    fun up(released: Key): Boolean {
        val open = key == released && !used
        if (key == released) key = null
        return open
    }

    private companion object {
        const val LOST_MS = 900L
    }
}

/** How far one press goes: ten seconds, and for a held key more the longer it is held. */
internal fun tvSeekStep(heldMs: Long?, durationMs: Long): Long {
    val step = when {
        heldMs == null -> return 10_000L
        heldMs < 2_000L -> 5_000L
        heldMs < 4_500L -> 10_000L
        else -> 20_000L
    }
    // A short clip would be over in a moment.
    return if (durationMs > 0L) step.coerceAtMost((durationMs / 120).coerceAtLeast(1_000L)) else step
}
