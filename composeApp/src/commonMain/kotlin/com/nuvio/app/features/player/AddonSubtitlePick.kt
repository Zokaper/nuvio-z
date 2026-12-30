package com.nuvio.app.features.player

/**
 * Z: which add-on subtitle an automatic pick takes, when a full track is wanted. The same rules as for the
 * file's own tracks ([findBestInternalSubtitleTrackIndex]): never a forced one, and plain before SDH or the
 * reverse per [preferSdh] (null keeps the add-on's order), each falling back to the other.
 *
 * Add-ons rarely say more than a language and an address, so an unmarked subtitle counts as a plain full one.
 *
 * @param titles what the film or episode is called, so that "Forced Vengeance" keeps its subtitles.
 */
internal fun pickFullAddonSubtitle(
    subtitles: List<AddonSubtitle>,
    target: String,
    preferSdh: Boolean?,
    titles: List<String?>,
): AddonSubtitle? {
    val candidates = subtitles.filter { subtitle ->
        SubtitleLanguageMatching.matchesLanguageCode(subtitle.language, target) &&
            !addonSubtitleIsMarkedForced(subtitle, titles)
    }
    if (preferSdh == null) return candidates.firstOrNull()
    return candidates.firstOrNull { addonSubtitleIsMarkedSdh(it) == preferSdh } ?: candidates.firstOrNull()
}

/** Whole words only, and never the add-on's name or the server's: a wrong yes costs the viewer this subtitle. */
internal fun addonSubtitleIsMarkedForced(subtitle: AddonSubtitle, titles: List<String?>): Boolean =
    "forced" in subtitle.markerWords() && titles.none { "forced" in it.words() }

/** Only orders candidates, so a wrong answer never costs a subtitle. */
internal fun addonSubtitleIsMarkedSdh(subtitle: AddonSubtitle): Boolean {
    val words = subtitle.markerWords()
    return "sdh" in words || "hoh" in words || "cc" in subtitle.title.words() ||
        HearingImpaired.containsMatchIn("${subtitle.id} ${subtitle.title.orEmpty()}")
}

private val HearingImpaired = Regex("""hearing[ _.-]?impaired|[(\[]hi[)\]]""", RegexOption.IGNORE_CASE)

private fun AddonSubtitle.markerWords(): Set<String> =
    id.withoutAddress().words() + title.words() + fileName.words() + url.withoutAddress().words()

/** The file's name of an address; anything else as it is. */
private fun String.withoutAddress(): String =
    if ("://" in this) substringBefore('?').substringBefore('#').substringAfter("://").substringAfterLast('/', "") else this

private fun String?.words(): Set<String> =
    orEmpty().lowercase().split(NotAWord).filterTo(mutableSetOf()) { it.isNotEmpty() }

private val NotAWord = Regex("%[0-9a-f]{2}|[^a-z0-9]+")
