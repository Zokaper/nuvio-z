package com.nuvio.app.features.playback

// No imports: compiled standalone by scripts/run-pure-suites.sh.

/**
 * Finds releases of a different show in an addon's answer.
 *
 * Addons search loosely. Asked for Baki S1E1, one put "Baking Championship" and three "Harry Potter:
 * Wizards of Baking" releases on top (`baki-s01e01-sources.json`, 2026-12-23): each really is an
 * S01E01, so the season and episode check had nothing to object to.
 *
 * Two signs count, and neither is "the title looks different". Releases use foreign titles,
 * abbreviations and studio prefixes all the time, and those must pass.
 *
 *  1. **The name matched only inside a longer word**: "baki" in "Baking" or "Tsubaki", and nowhere as
 *     a word of its own. That is a search accident.
 *  2. **A longer title carries another episode's name.** "Baki Hanma S01E01 The World's Strongest
 *     Senior" is not the episode called "Synchronicity". One release that says so settles every release
 *     under that title, and one that agrees clears them, so "Star Wars Andor" survives.
 */
object ReleaseTitleIdentity {

    /**
     * @param titles every name the requested title is known by.
     * @param episodeTitle null for a film, or when the name is only a number.
     * @return the indexes of [releaseNames] that belong to something else.
     */
    fun wrongTitles(
        releaseNames: List<String?>,
        titles: List<String>,
        season: Int?,
        episode: Int?,
        episodeTitle: String?,
    ): Set<Int> {
        val wanted = titles.map(::words).filter { it.isNotEmpty() }.distinct()
        if (wanted.isEmpty()) return emptySet()
        val parsed = releaseNames.map { it?.let(::parse) }
        val wrong = mutableSetOf<Int>()

        parsed.forEachIndexed { index, release ->
            if (release != null && wanted.all { isSearchAccident(release, it) }) wrong += index
        }

        if (season == null || episode == null) return wrong
        val remaining = parsed.withIndex().filter { (index, release) -> release != null && index !in wrong }
        val requestedName = episodeTitle?.let(::words)?.takeIf(::namesAnEpisode) ?: return wrong
        // A release under exactly the right title may name the episode in another language, so it
        // speaks for the episode as well as the catalogue does.
        val rightNames = remaining
            .filter { (_, release) -> release!!.title in wanted }
            .mapNotNull { (_, release) -> release!!.episodeName }
            .plus(element = requestedName)

        val longer = remaining.filter { (_, release) ->
            wanted.none { it == release!!.title } && wanted.any { release!!.title.containsAll(it) }
        }
        val verdicts = longer
            .filter { (_, release) -> release!!.episodeName != null }
            .groupBy({ (_, release) -> release!!.title.toSet() }) { (_, release) ->
                rightNames.any { sameEpisodeName(it, release!!.episodeName!!) }
            }
        val cleared = verdicts.filterValues { votes -> votes.any { it } }.keys
        val condemned = verdicts.filterValues { votes -> votes.none { it } }.keys
        longer.forEach { (index, release) ->
            val title = release!!.title.toSet()
            // "Baki Hanma Son of Ogre" is settled by what is known of "Baki Hanma".
            if (title !in cleared && condemned.any { title.containsAll(it) }) wrong += index
        }
        return wrong
    }

    /** Releases of another film: [certain] ones never play by themselves, [likely] ones only when nothing better is left. */
    class OtherFilms(val certain: Set<Int>, val likely: Set<Int>)

    /**
     * Finds another film of the same series: "Avengers Infinity War" in the answer for "Avengers: Doomsday".
     *
     * The sign is a title that shares a word, lacks one of ours **and has one of its own instead**. A shorter or longer
     * title shows nothing. A translation looks just like it ("Harry Potter e la Pietra Filosofale"), so the
     * film's exact year in the name clears it. One year off does not: "Infinity War" and "Endgame" are one year apart.
     * With no [year] known, the releases under the right title tell it.
     *
     * A title with only something *added* is weaker still: "Avengers Infinity War" for "The Avengers", but also "Leon The
     * Professional" for "Leon". Without the film's year in it, it plays only when nothing better was found, and not at all
     * when what it adds is a sequel's number.
     */
    fun otherFilms(releaseNames: List<String?>, titles: List<String>, year: Int?): OtherFilms {
        val wanted = titles.map(::titleWords).filter { it.isNotEmpty() }.distinct()
        if (wanted.isEmpty()) return OtherFilms(emptySet(), emptySet())
        val found = releaseNames.map { name -> name?.let { titleWords(parse(it).title) }.orEmpty() }
        val others = found.indices.filter { index -> found[index].isNotEmpty() && wanted.all { isSibling(found[index], it) } }
        val longer = found.indices.filter { index ->
            found[index].isNotEmpty() && wanted.any { hasAll(found[index], it) } && wanted.all { adds(found[index], it) }
        }
        if (others.isEmpty() && longer.isEmpty()) return OtherFilms(emptySet(), emptySet())
        val rightYears = year?.let(::setOf) ?: found.indices
            .filter { index -> wanted.any { hasAll(found[index], it) && !adds(found[index], it) } }
            .flatMap { ContentIdentityGuard.yearsNamed(releaseNames[it].orEmpty(), titles) }.toSet()
        val certain = mutableSetOf<Int>()
        val likely = mutableSetOf<Int>()
        others.forEach { index ->
            val named = ContentIdentityGuard.yearsNamed(releaseNames[index].orEmpty(), titles)
            if (named.none { it in rightYears }) certain += index
        }
        longer.forEach { index ->
            val named = ContentIdentityGuard.yearsNamed(releaseNames[index].orEmpty(), titles)
            if (named.any { it in rightYears }) return@forEach
            if (wanted.all { isSequel(found[index], it) }) certain += index else likely += index
        }
        return OtherFilms(certain, likely)
    }

    /** Whether a release name has every telling word of one of [titles]. */
    fun carriesTitle(releaseName: String?, titles: List<String>): Boolean {
        val title = releaseName?.let { titleWords(parse(it).title) }?.takeIf { it.isNotEmpty() } ?: return false
        return titles.map(::titleWords).any { wanted -> wanted.isNotEmpty() && hasAll(title, wanted) }
    }

    private fun isSibling(title: List<String>, wanted: List<String>): Boolean =
        wanted.any { it.length >= 3 && it in title } && !hasAll(title, wanted) && adds(title, wanted)

    /** "Toy Story 2" for "Toy Story". Not 1: "Dune Part One" is "Dune". */
    private fun isSequel(title: List<String>, wanted: List<String>): Boolean =
        title.any { it !in wanted && (it.toIntOrNull() ?: 0) in 2..13 }

    private fun hasAll(title: List<String>, wanted: List<String>): Boolean = wanted.all { has(title, it) }

    private fun adds(title: List<String>, wanted: List<String>): Boolean =
        title.any { !has(wanted, it) && it !in RELEASE_WORDS && it !in EDITION_WORDS }

    /** "Spiderman" has both words of "Spider-Man", and the other way round. A number has to stand alone. */
    private fun has(title: List<String>, word: String): Boolean =
        word in title || word.length >= 3 && !word.all(Char::isDigit) && word in title.joinToString("")

    private fun titleWords(text: String): List<String> = titleWords(words(text))

    /** "Part II", "Chapter Two" and "Vol. 2" are all just 2. */
    private fun titleWords(words: List<String>): List<String> = words
        .map { NUMBERS[it] ?: it }
        .filter { word -> word !in COUNTING_WORDS && (word.all(Char::isDigit) || word.length >= 3 && word !in SMALL_WORDS) }

    private class Release(val title: List<String>, val all: List<String>, val episodeName: List<String>?)

    private fun isSearchAccident(release: Release, wanted: List<String>): Boolean {
        if (release.title.isEmpty()) return false
        val telling = wanted.filter { it.length >= 3 && it !in SMALL_WORDS && !it.all(Char::isDigit) }
        if (telling.isEmpty() || telling.any { it in release.all }) return false
        if (runsTogether(release.all, wanted.joinToString(""))) return false
        return telling.any { word ->
            // A plural or a possessive is the same word: "Simpson" and "Simpsons".
            release.all.any { it.contains(word) && it != word + "s" } && release.all.none { it == word + "s" }
        }
    }

    /** "Spider-Man" against "Spiderman", and "WandaVision" against "Wanda Vision". */
    private fun runsTogether(words: List<String>, joined: String): Boolean {
        for (start in words.indices) {
            var run = ""
            for (end in start until words.size) {
                run += words[end]
                if (run == joined) return true
                if (run.length >= joined.length) break
            }
        }
        return false
    }

    private fun parse(name: String): Release {
        // "[Group] Title - 01" and "Title S01E01 [EZTVx.to].mkv": brackets never hold the title.
        val bare = name.replace(EXTENSION, "").replace(BRACKETED, " ").trim()
        val marker = MARKERS.mapNotNull { it.find(bare) }.minByOrNull { it.range.first }
        val title = words(if (marker == null) "" else bare.substring(0, marker.range.first))
        val afterEpisode = EPISODE.find(bare)?.let { bare.substring(it.range.last + 1) }
        return Release(
            title = title.filterNot { YEAR.matches(it) }.ifEmpty { title },
            all = words(bare),
            episodeName = afterEpisode?.let(::episodeName),
        )
    }

    private fun episodeName(rest: String): List<String>? {
        // "S01E01-GROUP" names a release group, not an episode.
        if (GROUP_ONLY.matches(rest)) return null
        return words(rest)
            .takeWhile { it !in RELEASE_WORDS && !TECHNICAL.matches(it) }
            .takeIf(::namesAnEpisode)
    }

    private fun namesAnEpisode(words: List<String>): Boolean =
        words.any { it.length >= 4 && !it.all(Char::isDigit) && it !in GENERIC_EPISODE_WORDS }

    /** Shared telling words, or one spelling inside the other, are agreement: names get cut short. */
    private fun sameEpisodeName(a: List<String>, b: List<String>): Boolean {
        val tellingA = a.filter { it.length >= 4 && it !in SMALL_WORDS }.toSet()
        val tellingB = b.filter { it.length >= 4 && it !in SMALL_WORDS }.toSet()
        if (tellingA.any { it in tellingB }) return true
        val joinedA = a.joinToString("")
        val joinedB = b.joinToString("")
        return joinedA.startsWith(joinedB) || joinedB.startsWith(joinedA)
    }

    /** Lowercase words with accents folded, so "Pokémon" and "Pokemon" are one word. */
    internal fun words(text: String): List<String> {
        val folded = StringBuilder(text.length)
        for (char in text.lowercase()) {
            when {
                char == '\'' || char == '’' -> Unit
                char == '&' -> folded.append(" and ")
                else -> {
                    val plain = FOLDS[char]
                    when {
                        plain != null -> folded.append(plain)
                        char.isLetterOrDigit() -> folded.append(char)
                        else -> folded.append(' ')
                    }
                }
            }
        }
        return folded.split(' ').filter { it.isNotEmpty() }
    }

    private val FOLDS: Map<Char, String> = buildMap {
        fun fold(from: String, to: String) = from.forEach { put(it, to) }
        fold("àáâãäåā", "a"); fold("çćč", "c"); fold("èéêëēě", "e"); fold("ìíîïī", "i")
        fold("ñń", "n"); fold("òóôõöøō", "o"); fold("ùúûüū", "u"); fold("ýÿ", "y")
        fold("šś", "s"); fold("žźż", "z"); fold("ß", "ss"); fold("æ", "ae"); fold("œ", "oe")
    }

    private val EXTENSION = Regex("""\.(mkv|mp4|avi|m4v|ts|webm)\b.*$""", RegexOption.IGNORE_CASE)
    private val BRACKETED = Regex("""\[[^\]]*]""")
    private val EPISODE = Regex("""(?:^|[^a-z0-9])(?:s\d{1,2}[ ._-]?e\d{1,3}|\d{1,2}x\d{2,3})(?![0-9])""", RegexOption.IGNORE_CASE)
    private val YEAR = Regex("""(?:19|20)\d{2}""")

    /** Where a title stops. */
    private val MARKERS = listOf(
        EPISODE,
        Regex("""(?:^|[^a-z0-9])s\d{1,2}(?![a-z0-9])""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|[^a-z0-9])(?:season|saison|stagione|staffel|temporada|episode|ep)[ ._-]?\d{1,3}""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|[^a-z0-9])\(?(?:19|20)\d{2}(?![0-9])"""),
        Regex("""[ _]-[ _]\d{1,3}(?:v\d)?(?![0-9])"""),
        Regex("""(?:^|[^a-z0-9])(?:480|576|720|1080|2160)[pi](?![a-z0-9])""", RegexOption.IGNORE_CASE),
    )
    private val GROUP_ONLY = Regex("""-[A-Za-z0-9]+""")
    private val TECHNICAL = Regex("""\d{3,4}[pi]|[xh]26[45]|\d+bit|v\d|ddp?\d*|aac\d*|hdr\d*|[48]k|uhd|\d+""")

    private val SMALL_WORDS = setOf(
        "the", "and", "for", "with", "from", "not", "der", "die", "das", "les", "una", "uno", "los", "las",
    )
    private val GENERIC_EPISODE_WORDS = setOf(
        "episode", "part", "chapter", "pilot", "finale", "folge", "episodio", "capitulo", "chapitre",
    )

    private val COUNTING_WORDS = setOf("part", "chapter", "volume", "vol", "episode")
    private val NUMBERS = buildMap {
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen")
            .forEachIndexed { index, word -> put(word, "${index + 1}") }
        // Not "i": it is a word far more often.
        listOf("ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x").forEachIndexed { index, word -> put(word, "${index + 2}") }
    }
    private val EDITION_WORDS = setOf(
        "imax", "open", "matte", "remastered", "remaster", "restored", "theatrical", "directors", "director", "cut", "edition",
        "unrated", "final", "ultimate", "special", "anniversary", "criterion", "uhd", "hybrid", "cam", "hdcam", "hdts", "telesync",
        "www", "com", "org", "net", "movie", "film", "marvel", "marvels", "disney", "disneys", "dc",
    )

    /** What follows an episode number when no episode name does. */
    private val RELEASE_WORDS = setOf(
        "web", "webrip", "webdl", "bluray", "blu", "bdrip", "bd", "brrip", "remux", "hdtv", "dvd", "dvdrip",
        "multi", "multisub", "multisubs", "dual", "dubbed", "dub", "subbed", "sub", "subs", "nf", "amzn", "dsnp",
        "atvp", "hmax", "max", "hulu", "pcok", "cr", "it", "stan", "roku", "dscp", "repack", "proper", "real",
        "internal", "extended", "uncut", "uncensored", "hevc", "avc", "av1", "xvid", "divx", "aac", "ac3", "eac3",
        "flac", "opus", "dts", "truehd", "atmos", "hdr", "sdr", "dv", "ai", "upscale", "upscaled", "complete",
        "french", "truefrench", "vff", "vf", "vostfr", "vfq", "german", "deutsch", "italian", "ita", "spanish",
        "castellano", "latino", "esp", "eng", "english", "jpn", "jap", "japanese", "nordic", "swedish",
        "danish", "norwegian", "finnish", "polish", "pl", "lektor", "dubbing", "rus", "russian", "hindi",
        "tamil", "telugu", "korean", "chinese", "arabic", "hebrew", "turkish", "portuguese", "dutch", "czech",
        "hungarian", "romanian", "greek", "thai", "ukrainian", "bulgarian",
    )
}
