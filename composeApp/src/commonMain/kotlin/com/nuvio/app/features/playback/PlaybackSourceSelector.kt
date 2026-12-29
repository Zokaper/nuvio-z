package com.nuvio.app.features.playback

import com.nuvio.app.features.downloads.AudioPreference
import com.nuvio.app.features.downloads.CodecPreference
import com.nuvio.app.features.downloads.DynamicRangePolicy
import com.nuvio.app.features.downloads.SourceFacts
import com.nuvio.app.features.downloads.SourceFactsExtractor
import com.nuvio.app.features.downloads.SourceRanking
import com.nuvio.app.features.downloads.SourceRankingPreferences
import com.nuvio.app.features.streams.StreamItem

data class PlaybackSourceCandidate(
    val stream: StreamItem,
    val facts: SourceFacts = SourceFactsExtractor.extract(stream),
    val addonOrder: Int = 0,
)

/**
 * The title's facts plus the settings that shape a pick, gathered by the route.
 *
 * The three preference fields exist because they were **not** being applied. `preferencesFor`
 * hardcoded `CodecPreference.ANY` / `DynamicRangePolicy.ANY` and never populated
 * `preferredAudioLanguage`, so a user who set them got them honoured for downloads and
 * silently ignored for everything they watched. They belong here rather than being read
 * inside the selector for the same reason [allowTorrentSources] does: this file stays pure,
 * and the route is the one place that reads settings.
 */
data class PlaybackSelectionContext(
    val runtimeMinutes: Int? = null,
    val isEpisode: Boolean,
    val allowTorrentSources: Boolean = false,
    /**
     * An ISO code, or null.
     *
     * `PlayerSettingsRepository` also stores the sentinels `default`, `device` and `original`.
     * [resolveRankableLanguages] turns those into codes before they reach here - `device` into the
     * OS locale, `original` into the title's own language - so a null now means the user has no
     * opinion rather than, as it used to, that they had one the ranker could not read.
     */
    val preferredAudioLanguage: String? = null,
    val codecPreference: CodecPreference = CodecPreference.ANY,
    val dynamicRangePolicy: DynamicRangePolicy = DynamicRangePolicy.ANY,
    /**
     * What the user wants out of the audio track.
     *
     * Unlike [dynamicRangePolicy] this has **no resolution-shaped default**: there is nothing
     * about a 4K row that implies a lossless track, so `ANY` here means what it says.
     */
    val audioPreference: AudioPreference = AudioPreference.ANY,
    /**
     * The most the user is willing to spend on one stream, in megabits per second, or null.
     *
     * Off by default and deliberately so: the absolute bands already make every row mean the
     * same thing on every title, which is the fix for "High is too big". This is for the
     * separate want behind that complaint - never being *offered* a remux at all - and it is
     * a refusal, not a preference, so nothing should be refused unless it was asked for.
     *
     * Applied by [PlaybackQualityOptions.build] before bucketing, so it shapes Best available
     * as well as the banded rows.
     */
    val qualityCeilingMbps: Double? = null,
    /**
     * What was actually asked for, so a source for a different show can be spotted.
     *
     * ⚠ **Set by the automatic modes only.** A manual pick is the user reading the release name
     * and choosing anyway; overriding that is a refusal wearing a helper's name. Left null,
     * every candidate passes untouched, which is what Classic and every manual path want.
     */
    val identity: RequestedContent? = null,
    val secondaryAudioLanguage: String? = null,
    /**
     * The subtitle language, resolved exactly as [preferredAudioLanguage] is.
     *
     * Ranked on as a **bonus only** - see `SourceRanking.subtitleLanguageBonus`. A release that
     * names your subtitle language is promoted; one that names none is left where it was. Source
     * names carry subtitle languages far less reliably than audio ones, so treating silence as a
     * negative would demote good releases for saying nothing.
     */
    val preferredSubtitleLanguage: String? = null,
    val secondarySubtitleLanguage: String? = null,
    val languageStrictness: LanguageStrictness = LanguageStrictness.PREFER,
    val displayMaxHeight: Int? = null,
    /** Whether this device can show a file whose only picture is Dolby Vision. */
    val showsDolbyVisionOnly: Boolean = true,
    /**
     * "Prefer built-in subtitles": the subtitle language whose release-name claims earn a small
     * ranking hint. Build it with [automaticEmbeddedSubtitleLanguage] - null for Classic and every
     * manual path, which leaves the ordering untouched.
     */
    val preferredEmbeddedSubtitleLanguage: String? = null,
) {
    internal val rankingPreferences: SourceRankingPreferences
        get() = SourceRankingPreferences(
            preferredAudioLanguage = preferredAudioLanguage,
            secondaryAudioLanguage = secondaryAudioLanguage,
            preferredSubtitleLanguage = preferredSubtitleLanguage,
            secondarySubtitleLanguage = secondarySubtitleLanguage,
            codecPreference = codecPreference,
            dynamicRangePolicy = dynamicRangePolicy,
            audioPreference = audioPreference,
            displayMaxHeight = displayMaxHeight,
            preferredEmbeddedSubtitleLanguage = preferredEmbeddedSubtitleLanguage,
        )
}

/**
 * The language "Prefer built-in subtitles" ranks for, or null when it must not apply.
 *
 * ⚠ **Streamlined and Instant automatic picks only.** Classic is the user reading release names,
 * a manual pick is the same thing in any mode, and a download is not a play - in all three the
 * user's own choice stands and this returns null, which makes the ranking hint zero for everyone.
 *
 * [primarySubtitleTarget] is the already-resolved first subtitle target (sentinels such as `none`,
 * `forced` and `device` resolved by the caller); a blank one also returns null.
 */
fun automaticEmbeddedSubtitleLanguage(
    enabled: Boolean,
    mode: PlaybackMode,
    manualSelection: Boolean,
    downloadIntent: Boolean,
    primarySubtitleTarget: String?,
): String? {
    if (!enabled || manualSelection || downloadIntent) return null
    if (mode != PlaybackMode.STREAMLINED && mode != PlaybackMode.INSTANT) return null
    return primarySubtitleTarget?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * How hard the automatic picker tries to honour the user's audio language.
 *
 * ⚠ **The default was [REQUIRE] and is now [PREFER], because REQUIRE had never actually run.**
 * It was chosen for a real reported failure - being handed a source with no English audio *or*
 * subtitles, which a soft preference is exactly what produces, since `SourceRanking` carries
 * language as a tie-break under resolution and a tie-break loses to the first source one step
 * sharper. But the preference it was strict about arrived as the sentinel `device`, which the
 * picker discarded, so for any profile that had never opened the language dialog there was no
 * language to require and the setting did nothing.
 *
 * [resolveRankableLanguages] now resolves those sentinels, which makes this live for the first
 * time. Shipping it live *and* strict in the same change would have altered what plays for every
 * existing install at once, on a preference none of them had stated - so it ships live and soft,
 * and REQUIRE is a deliberate choice that now behaves as documented.
 */
enum class LanguageStrictness {
    /** Language is not considered at all. */
    OFF,

    /** Ranked on, never excluded. */
    PREFER,

    /**
     * A source that names its languages, does not name yours, and carries no subtitles you can
     * read is moved behind every source that does.
     *
     * **Behind, not deleted.** It stays in the failure chain, so if every watchable source is
     * dead the app still has somewhere to go rather than dropping to the source list - see
     * [PlaybackSourceSelector.select].
     */
    REQUIRE,
}

sealed interface PlaybackSelectionResult {
    data class Play(
        val stream: StreamItem,
        val fallbacks: List<StreamItem>,
    ) : PlaybackSelectionResult

    data class AskUncached(val stream: StreamItem) : PlaybackSelectionResult
    data class NeedsManual(val reason: String) : PlaybackSelectionResult
}

object PlaybackSourceSelector {
    const val MIN_HEALTHY_SEEDERS = 5

    /**
     * Plays the chosen quality option.
     *
     * The option already *is* a ranked group of real sources, so there is nothing left to
     * filter on quality here - no resolution ceiling, no byte cap, no overflow tier. What
     * survives is the part that was never about quality: which protocols are safe to start
     * unattended, and which debrid links might still be a "preparing" placeholder.
     */
    fun select(
        option: PlaybackQualityOption,
        context: PlaybackSelectionContext,
    ): PlaybackSelectionResult = select(option.candidates, context)

    /**
     * Plays the best of [candidates] with no quality constraint.
     *
     * Used by Best available and by the sticky-pin path, which has already decided *which*
     * release it wants and only needs the safety gates applied.
     */
    fun select(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): PlaybackSelectionResult {
        val eligible = candidates
            .filter { candidate -> isPlaybackProtocolEligible(candidate, context.allowTorrentSources) }
            .let { byLanguage(it, context) }
            .let { byContentIdentity(it, context) }
        val playable = eligible.filterNot(::isUncachedDebrid)
        playable.firstOrNull()?.let { selected ->
            return PlaybackSelectionResult.Play(
                stream = selected.stream,
                fallbacks = playable.drop(1).map(PlaybackSourceCandidate::stream),
            )
        }
        eligible.firstOrNull(::isUncachedDebrid)?.let { uncached ->
            return PlaybackSelectionResult.AskUncached(uncached.stream)
        }
        return PlaybackSelectionResult.NeedsManual(
            if (candidates.isEmpty()) "No source matched this quality"
            else "No source can be auto-played safely",
        )
    }

    /**
     * [select], with the rows below [option] behind it.
     *
     * A row can hold a single release - the only 4K of an old show - and a chain of one ends in an error
     * while playable 1080p releases sit unused. Lower rows only: a failure may cost quality, never
     * raise it past what was chosen.
     *
     * [unattended]: nobody chose this row, the connection did (Instant, the next episode). A row with nothing cached
     * then gives way to the first lower one that is ready. It used to ask "Nothing is cached" with cached sources one
     * row down, and the next episode did not start at all (2026-12-25). Someone who tapped the row is still asked.
     */
    fun selectWithLowerRows(
        option: PlaybackQualityOption,
        options: List<PlaybackQualityOption>,
        context: PlaybackSelectionContext,
        unattended: Boolean = false,
    ): PlaybackSelectionResult {
        val result = select(option, context)
        val position = options.indexOfFirst { it.id == option.id }
        if (unattended && result !is PlaybackSelectionResult.Play && position >= 0) {
            val ready = options.drop(position + 1).firstOrNull { select(it, context) is PlaybackSelectionResult.Play }
            return ready?.let { selectWithLowerRows(it, options, context) } ?: result
        }
        // Best available already holds the whole catalogue.
        if (result !is PlaybackSelectionResult.Play || position < 0) return result
        if (option.variant == PlaybackQualityOption.Variant.BEST) return result
        val chain = mutableListOf(result.stream)
        chain += result.fallbacks
        options.drop(position + 1).forEach { row ->
            val lower = select(row, context) as? PlaybackSelectionResult.Play ?: return@forEach
            (listOf(lower.stream) + lower.fallbacks).forEach { stream ->
                if (chain.none { it === stream }) chain += stream
            }
        }
        return result.copy(fallbacks = chain.drop(1))
    }

    /**
     * The candidate [select] would start for [option], without starting it.
     *
     * The sheet describes each row by the source that will actually open, and that is not
     * `option.candidates.first()`: the protocol and cache gates below can skip several
     * candidates before landing on one. Describing the first entry would name a release the
     * user never receives, which is the same class of untruth as quoting a season pack's
     * bandwidth for a row.
     */
    fun previewSelection(
        option: PlaybackQualityOption,
        context: PlaybackSelectionContext,
    ): PlaybackSourceCandidate? = option.candidates
        .filter { isPlaybackProtocolEligible(it, context.allowTorrentSources) }
        .let { byLanguage(it, context) }
        .let { byContentIdentity(it, context) }
        .let { eligible -> eligible.firstOrNull { !isUncachedDebrid(it) } ?: eligible.firstOrNull() }

    /**
     * Reorders so anything the user cannot watch sits behind everything they can.
     *
     * **A partition, never a filter**, and that is the whole design. Deleting the unwatchable
     * candidates would be simpler and would reintroduce the dead end this mode exists to avoid:
     * a title whose every release is tagged for another market would produce no playable source
     * at all, the chain would have nothing to run, and the user would land on the source list
     * with a toast - having asked for a quality and been given a wall of release names. Moving
     * them to the back costs nothing when a watchable source works and saves the play when none
     * does.
     *
     * A stable partition, so the ranking inside each half is exactly the one the caller built.
     */
    private fun byLanguage(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): List<PlaybackSourceCandidate> {
        if (context.languageStrictness != LanguageStrictness.REQUIRE) return candidates
        if (context.preferredAudioLanguage.isNullOrBlank()) return candidates
        val preferences = context.rankingPreferences
        val (watchable, rest) = candidates.partition {
            SourceRanking.isLanguageWatchable(it.facts, preferences)
        }
        return if (watchable.isEmpty()) candidates else watchable + rest
    }

    /**
     * Moves anything that is confidently the wrong content behind everything that is not.
     *
     * **A partition, never a filter** - the same shape, and the same argument, as [byLanguage]
     * directly above. Deleting these candidates would be simpler and would reintroduce a dead
     * end: an addon that returns *only* mislabelled entries would leave nothing to play, the
     * chain would have nothing to run, and the user would land on the source list having asked
     * for a quality. Demoting costs nothing when a correct source exists - which, in the
     * reported Daredevil case, it did, ranked third and fourth behind two wrong ones - and
     * saves the play when none does.
     *
     * A stable partition, so the ranking inside each half is exactly the one the caller built.
     */
    private fun byContentIdentity(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): List<PlaybackSourceCandidate> {
        val identity = context.identity ?: return candidates
        val (right, wrong) = candidates.partition { candidate ->
            ContentIdentityGuard.evaluate(
                releaseName = candidate.facts.filename ?: candidate.stream.name,
                requestedSeason = identity.season,
                requestedEpisode = identity.episode,
                requestedYear = identity.year,
                requestedTitles = identity.titles,
            ) == null
        }
        return if (right.isEmpty()) candidates else right + wrong
    }

    /**
     * The catalogue without releases of a different title.
     *
     * Removed rather than moved back, unlike [byContentIdentity]: the quality rows are built from
     * this list, and a row whose only source is another show is an offer to play the wrong thing.
     *
     * **This can leave nothing.** It used to give the whole list back when every release was wrong, so asking for a film
     * two months before it came out played an older one from the same series. Another film's title or year, and a
     * title that only matched inside a longer word, are certain enough to refuse everything on. Episode names are not:
     * they may be in another language, so a list judged wrong by those alone still plays.
     */
    fun withoutOtherTitles(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): List<PlaybackSourceCandidate> {
        val identity = context.identity ?: return candidates
        val wrong = ReleaseTitleIdentity.wrongTitles(
            // Only a real filename. An addon's display name ("Torrentio 1080p") is not a release title.
            releaseNames = candidates.map { it.facts.filename },
            titles = identity.titles,
            season = identity.season,
            episode = identity.episode,
            episodeTitle = identity.episodeTitle,
        )
        val isFilm = identity.season == null && identity.episode == null
        val otherYear = if (!isFilm) emptySet() else candidates.indices.filterTo(mutableSetOf()) { index ->
            ContentIdentityGuard.evaluate(
                releaseName = candidates[index].facts.filename,
                requestedSeason = null,
                requestedEpisode = null,
                requestedYear = identity.year,
                requestedTitles = identity.titles,
            ) != null
        }
        val others = if (!isFilm) null else {
            ReleaseTitleIdentity.otherFilms(candidates.map { it.facts.filename }, identity.titles, identity.year)
        }
        val right = candidates.filterIndexed { index, _ ->
            index !in wrong && index !in otherYear && index !in others?.certain.orEmpty()
        }
        val better = if (others == null) right else candidates.filterIndexed { index, candidate ->
            index !in others.likely && right.any { it === candidate }
        }
        if (better.isNotEmpty()) return better
        if (right.isNotEmpty() || isFilm) return right
        val certain = ReleaseTitleIdentity.wrongTitles(candidates.map { it.facts.filename }, identity.titles, null, null, null)
        return candidates.filterIndexed { index, _ -> index !in certain }
    }

    /**
     * The catalogue without Dolby Vision files this device would show in green and purple, as long as
     * something is left.
     *
     * A web release tagged Dolby Vision and nothing else has no other picture in it. Discs always carry
     * an ordinary HDR one, so those stay whatever their name says.
     */
    fun withoutUnshowableDolbyVision(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): List<PlaybackSourceCandidate> {
        if (context.showsDolbyVisionOnly) return candidates
        val showable = candidates.filterNot { candidate ->
            val quality = candidate.facts.releaseQuality.orEmpty().uppercase()
            candidate.facts.dynamicRange == setOf("DOLBY_VISION") && "WEB" in quality
        }
        return showable.ifEmpty { candidates }
    }

    /**
     * Why each candidate was demoted, for the log. Empty when nothing was.
     *
     * Separate from [byContentIdentity] because the rejection has to be *countable* before it
     * is trusted: the addon is very likely matching on release names too, so this guard catches
     * a symptom whose cause is upstream, and the false-positive rate is the only thing that
     * says whether it is helping.
     */
    fun contentIdentityRejections(
        candidates: List<PlaybackSourceCandidate>,
        context: PlaybackSelectionContext,
    ): List<Pair<PlaybackSourceCandidate, ContentIdentityGuard.Rejection>> {
        val identity = context.identity ?: return emptyList()
        return candidates.mapNotNull { candidate ->
            ContentIdentityGuard.evaluate(
                releaseName = candidate.facts.filename ?: candidate.stream.name,
                requestedSeason = identity.season,
                requestedEpisode = identity.episode,
                requestedYear = identity.year,
                requestedTitles = identity.titles,
            )?.let { candidate to it }
        }
    }

    /**
     * A short human description of a source: `1080p · WEB-DL · TorBox`.
     *
     * Used by the quality sheet to say what a row would open and by the failure chain to say
     * what it just gave up on. Both need the same words, so there is one function.
     */
    fun describe(facts: SourceFacts?): String = listOfNotNull(
        facts?.resolution.qualityLabel.takeIf { it.isNotBlank() },
        facts?.releaseQuality?.takeIf { it.isNotBlank() },
        (facts?.debridService ?: facts?.providerName)?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    /**
     * The same words without the resolution: `WEB-DL · DV · TorBox`.
     *
     * For callers that have already said which resolution this is - the quality sheet puts it
     * in a badge - where repeating it would be noise. Dynamic range is not in that badge and
     * is the one thing here the user chooses between two otherwise identical 4K releases on.
     */
    fun describeRelease(facts: SourceFacts?): String = listOfNotNull(
        facts?.releaseQuality?.takeIf { it.isNotBlank() },
        dynamicRangeLabel(facts),
        (facts?.debridService ?: facts?.providerName)?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    /**
     * `BLURAY · TorBox` - [describeRelease] with the dynamic range left out.
     *
     * For a surface that shows dynamic range and audio as their own marks rather than folded
     * into a sentence. Rolling `DV` into the release string put the two facts that actually
     * separate one release from another - what it does to your screen and to your speakers -
     * inside a run of text whose loudest tokens were the rip type and the host, which are the
     * two least useful things on offer. A caller that badges them must not print them twice.
     */
    fun describeProvenance(facts: SourceFacts?): String = listOfNotNull(
        facts?.releaseQuality?.takeIf { it.isNotBlank() },
        (facts?.debridService ?: facts?.providerName)?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    /**
     * What the file *is*: `4K · DV · 18.2 GB`.
     *
     * For the Best available card, which has no resolution badge above it and quotes no
     * bandwidth of its own, so [describeRelease] was left carrying the whole card - and
     * `WEB-DL · TorBox` tells a user nothing about what they are about to receive. Which
     * protocol a release was ripped from and which host is serving it are the least useful
     * facts on hand; resolution, dynamic range and size are the ones being chosen between.
     *
     * Every part is omitted when unknown rather than placeholdered. A source that reported no
     * size reads `4K · DV`, because a card admitting it does not know is worth more than one
     * printing a figure it invented - the whole reason this sheet stopped quoting presets.
     */
    fun describeBestRelease(
        facts: SourceFacts?,
        // Passed in rather than called: `formatFileSize` reaches the generated resource
        // bundle, and this file's whole point is that it compiles and runs without Compose.
        formatSize: (Long) -> String,
    ): String = listOfNotNull(
        facts?.resolution.qualityLabel.takeIf { it.isNotBlank() },
        dynamicRangeLabel(facts),
        facts?.sizeBytes?.takeIf { it > 0L }?.let(formatSize),
    ).joinToString(" · ")

    /** One compact, non-lossy dynamic-range label, or null. */
    fun dynamicRangeLabel(facts: SourceFacts?): String? {
        val ranges = facts?.dynamicRange.orEmpty()
        val hasDv = "DOLBY_VISION" in ranges
        val hdrLabel = when {
            "HDR10_PLUS" in ranges -> "HDR10+"
            "HDR10" in ranges -> "HDR10"
            "HDR" in ranges -> "HDR"
            "HLG" in ranges -> "HLG"
            else -> null
        }
        return when {
            hasDv && hdrLabel != null -> "$hdrLabel/DV"
            hasDv -> "DV"
            else -> hdrLabel
        }
    }

    /**
     * The host worth measuring the connection against for [option], if there is one.
     *
     * Deliberately built from [previewSelection] rather than from the whole bucket: the probe
     * should pull bytes from the host that will actually serve this card, and it must not mint
     * a debrid link to find one - a candidate still needing `clientResolve` has no URL here and
     * the probe falls back to a neutral endpoint.
     */
    fun probeTarget(
        option: PlaybackQualityOption,
        context: PlaybackSelectionContext,
    ): ProbeTarget? {
        val candidate = previewSelection(option, context) ?: return null
        return ProbeTarget(
            url = candidate.stream.playableDirectUrl,
            headers = candidate.stream.behaviorHints.proxyHeaders?.request.orEmpty(),
            providerId = candidate.facts.debridService ?: candidate.facts.providerId,
        )
    }

    data class ProbeTarget(
        /** Null when the source still needs resolving; the caller measures a neutral endpoint. */
        val url: String?,
        val headers: Map<String, String>,
        val providerId: String?,
    )

    // `rank` used to live here: a third ordering, hardcoding `CodecPreference.ANY` and
    // `DynamicRangePolicy.ANY`, with **no callers anywhere in either repository**. It was
    // listed as one of the two places user preferences needed wiring into, which would have
    // been wiring them into nothing. `PlaybackQualityOptions.rankingFor` is the ordering, and
    // now it is the only one.

    internal fun isPlaybackProtocolEligible(
        candidate: PlaybackSourceCandidate,
        allowTorrentSources: Boolean,
    ): Boolean {
        val stream = candidate.stream
        val directUrl = stream.playableDirectUrl?.trim()?.lowercase()
        if (directUrl != null && (directUrl.startsWith("http://") || directUrl.startsWith("https://"))) {
            return ".torrent" !in directUrl
        }
        if (stream.isDirectDebridStream) return true
        // Cache state is not a transport. Torrentio/AIOStreams commonly return only an
        // infohash and ask the client to mint the debrid URL. A known-cached item in that
        // shape used to fall through to the raw-torrent gate while an uncached one was
        // admitted, which inverted the safe behaviour and broke Streamlined entirely.
        if (
            stream.p2pInfoHash != null &&
            (candidate.facts.isDebridReady != null || isDebridBacked(candidate) || stream.isAddonDebridCandidate)
        ) return true
        return allowTorrentSources && stream.isTorrentStream && stream.p2pInfoHash != null &&
            (candidate.facts.seeders ?: 0) >= MIN_HEALTHY_SEEDERS
    }

    /**
     * Whether this candidate must not be auto-played because the provider may still be
     * preparing it.
     *
     * **Unknown is not cached.** An uncached debrid request answers with the provider's
     * placeholder video - a two-minute "being prepared" slate - and auto-playing one is
     * indistinguishable from the app being broken. Requiring *positive* evidence of a cached
     * copy is the only safe default, because a debrid addon that advertises its cache state
     * only in the display name leaves [SourceFacts.isDebridReady] null rather than false.
     *
     * The *unknown* case is scoped to debrid-backed candidates on purpose. Plugin scrapers and
     * plain direct links legitimately have no cache state at all, and treating their null as
     * "not ready" would empty the candidate set and turn Instant into a mode that never plays
     * anything.
     *
     * ⚠ **An explicit "not cached" is never scoped.** It used to need the same debrid evidence,
     * and an AIOStreams instance that sends no `streamData` (Lioness, 2026-10-11) gave none: its
     * `[TB⏳]` links are plain `https://` URLs, playback builds facts without the addon's
     * manifest, so `isAioStreams` was false and the hourglass was waved through. Three
     * uncached candidates sat in the failure chain, and the second one played Torbox's
     * two-minute "being prepared" slate. A source that says it is not ready is not ready,
     * whoever serves it.
     */
    private fun isUncachedDebrid(candidate: PlaybackSourceCandidate): Boolean {
        if (candidate.facts.isDebridReady == false) return true
        return candidate.facts.isDebridReady == null && isDebridBacked(candidate)
    }

    /**
     * Positive evidence that a debrid provider stands behind this candidate.
     *
     * ⚠ **`isAioStreams` is on this list because leaving it off cost a play.** AIOStreams hands
     * back an ordinary `https://` link to its own proxy, so a candidate coming through it has no
     * `debridService`, no `clientResolve` and is not an `isDirectDebridStream` - it matched none
     * of the three tests below, [isUncachedDebrid] therefore did not apply, and a source with
     * *unknown* cache state was auto-played. What came back was the provider's two-minute
     * "being prepared" slate, which played happily and ended the chain. Every AIOStreams stream
     * is debrid-backed by construction; the aggregator exists to front one.
     */
    private fun isDebridBacked(candidate: PlaybackSourceCandidate): Boolean =
        candidate.facts.debridService != null ||
            candidate.stream.clientResolve != null ||
            candidate.stream.isDirectDebridStream ||
            candidate.facts.isAioStreams
}

/**
 * The requested title's identity, for [ContentIdentityGuard] and [ReleaseTitleIdentity].
 *
 * Every field is optional and an absent one always passes: the guards can only reject on two facts
 * that both exist and disagree.
 */
data class RequestedContent(
    val season: Int? = null,
    val episode: Int? = null,
    val year: Int? = null,
    val titles: List<String> = emptyList(),
    val episodeTitle: String? = null,
)

/**
 * Whether the stream request has settled enough to decide on.
 *
 * Firing on the first quiet moment picks from a half-filled list; never firing leaves the
 * quality sheet spinning with every row disabled and only the dismiss button working. The
 * third clause is what closes that second failure: a fetch can finish with streams present
 * that all fail the protocol or cache gates, and `toEmptyStateReason` deliberately reports
 * no empty state in that case - so without it, "settled but nothing is selectable" waited
 * forever for a signal that was never coming.
 */
internal fun isStreamlinedSelectionReady(
    requestToken: String?,
    expectedRequestToken: String,
    isAnyLoading: Boolean,
    candidateCount: Int,
    hasTerminalEmptyState: Boolean,
    hasStreams: Boolean = false,
): Boolean =
    requestToken == expectedRequestToken &&
        !isAnyLoading &&
        (candidateCount > 0 || hasTerminalEmptyState || hasStreams)

/**
 * How long a tapped quality row waits for the fetch to settle before giving up.
 *
 * Wall-clock, and generous. [isStreamlinedSelectionReady] closes every *known* way the signal
 * fails to arrive, but it is still a wait on a condition owned by addons and plugins the app
 * does not control: a scraper that neither answers nor errors leaves `isAnyLoading` true
 * forever, and the sheet sits with every row disabled and only dismiss working. That is a
 * hang, and a hang the user cannot even name - they tapped a quality and nothing happened.
 *
 * Twenty seconds is past any fetch worth waiting for and well short of the point where
 * someone force-quits. Deliberately not tuned to be tight: this is a backstop for a wait
 * nothing else bounds, not a performance budget, and firing it early would take a slow but
 * working addon away from a user who would have got a source.
 */
const val STREAMLINED_SELECTION_TIMEOUT_MS: Long = 20_000L

/**
 * How long the progress overlay may show with nothing left to run before it gives up.
 *
 * Short, because by the time this is reachable everything has already settled: no candidate
 * armed, no link resolving, the fetch finished and matching. There is nothing to wait for,
 * only a frame or two of slack for the legitimately transient case - a tier pick raises
 * `streamlinedPlaybackStarting` and seeds its chain in the same frame, and this must not
 * outrun it.
 */
const val PLAYBACK_PROGRESS_STALL_GRACE_MS: Long = 1_500L
