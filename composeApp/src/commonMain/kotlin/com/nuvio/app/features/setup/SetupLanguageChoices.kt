package com.nuvio.app.features.setup

import com.nuvio.app.core.language.AudioLanguageOption
import com.nuvio.app.core.language.LanguagePreferences
import com.nuvio.app.core.language.OtherLanguageAudio
import com.nuvio.app.core.language.SubtitleKind
import com.nuvio.app.core.language.normalizeLanguageCode

/**
 * The Language page's one question about subtitles (simpler setup, 2027-01-01), over the two settings
 * it stands for: subtitles on films in my language, and on films in other languages. Any other pair is
 * the user's own mix, set under More options, and shows as none of the three.
 */
internal enum class SubtitleHabit {
    /** Only when somebody speaks a language the viewer did not ask to hear. */
    WhenNeeded,
    Always,
    Off,
}

private fun SubtitleHabit.kinds(otherAudio: OtherLanguageAudio): Pair<SubtitleKind, SubtitleKind> = when (this) {
    // A dub is in the viewer's language, so there too only the foreign lines need a subtitle.
    SubtitleHabit.WhenNeeded ->
        SubtitleKind.FORCED to if (otherAudio == OtherLanguageAudio.MY_LANGUAGE) SubtitleKind.FORCED else SubtitleKind.FULL
    SubtitleHabit.Always -> SubtitleKind.FULL to SubtitleKind.FULL
    SubtitleHabit.Off -> SubtitleKind.OFF to SubtitleKind.OFF
}

/** Which of the three the stored settings are, or null for the user's own mix. */
internal val LanguagePreferences.subtitleHabit: SubtitleHabit?
    get() = SubtitleHabit.entries.firstOrNull { it.kinds(otherAudio) == (ownSubtitles to otherSubtitles) }

internal fun LanguagePreferences.withSubtitleHabit(habit: SubtitleHabit): LanguagePreferences {
    val (own, other) = habit.kinds(otherAudio)
    return copy(ownSubtitles = own, otherSubtitles = other)
}

/** Original voices or a dub. "When needed" stays "when needed": what is needed changes with the voices. */
internal fun LanguagePreferences.withOtherAudio(audio: OtherLanguageAudio): LanguagePreferences {
    val habit = subtitleHabit
    val changed = copy(otherAudio = audio)
    return if (habit == null) changed else changed.withSubtitleHabit(habit)
}

/** The languages the source sorts by: the viewer's own, and their subtitles'. AIOStreams' codes. */
internal data class SourceLanguages(val audio: String = "en", val subtitles: String = "en")

/** [deviceLanguages] answers for "the device's language", most preferred first. English when unknown. */
internal fun sourceLanguages(preferences: LanguagePreferences, deviceLanguages: List<String>): SourceLanguages {
    val mine = if (normalizeLanguageCode(preferences.myLanguage) == AudioLanguageOption.DEVICE) {
        deviceLanguages.firstOrNull()
    } else {
        preferences.myLanguage
    }
    val audio = sourceLanguageCode(mine) ?: "en"
    return SourceLanguages(audio = audio, subtitles = sourceLanguageCode(preferences.subtitleLanguage) ?: audio)
}

/** A device says "en-US" where the source only knows "en". */
private fun sourceLanguageCode(code: String?): String? {
    val dashed = code?.replace('_', '-')
    return aioStreamsLanguageCodeFor(dashed) ?: aioStreamsLanguageCodeFor(dashed?.substringBefore('-')?.lowercase())
}
