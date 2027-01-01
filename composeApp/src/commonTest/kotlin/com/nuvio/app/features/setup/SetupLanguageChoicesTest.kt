package com.nuvio.app.features.setup

import com.nuvio.app.core.language.LanguagePreferences
import com.nuvio.app.core.language.OtherLanguageAudio
import com.nuvio.app.core.language.SubtitleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The Language page's one subtitle question, and the languages it gives the source. */
class SetupLanguageChoicesTest {
    private val plain = LanguagePreferences()

    @Test
    fun eachAnswerIsReadBackAsItself() {
        SubtitleHabit.entries.forEach { habit ->
            OtherLanguageAudio.entries.forEach { audio ->
                assertEquals(habit, plain.copy(otherAudio = audio).withSubtitleHabit(habit).subtitleHabit, "$habit $audio")
            }
        }
    }

    @Test
    fun whenNeededMeansTheLinesTheViewerWouldNotUnderstand() {
        val original = plain.withSubtitleHabit(SubtitleHabit.WhenNeeded)
        assertEquals(SubtitleKind.FORCED to SubtitleKind.FULL, original.ownSubtitles to original.otherSubtitles)
        // A dub is in their language, so a whole subtitle is no longer needed - and is again without it.
        val dubbed = original.withOtherAudio(OtherLanguageAudio.MY_LANGUAGE)
        assertEquals(SubtitleKind.FORCED to SubtitleKind.FORCED, dubbed.ownSubtitles to dubbed.otherSubtitles)
        assertEquals(original, dubbed.withOtherAudio(OtherLanguageAudio.ORIGINAL))
    }

    @Test
    fun aMixOfTheirOwnIsNoneOfTheThreeAndSurvivesTheVoices() {
        val mix = plain.copy(ownSubtitles = SubtitleKind.SDH, otherSubtitles = SubtitleKind.FULL)
        assertNull(mix.subtitleHabit)
        val dubbed = mix.withOtherAudio(OtherLanguageAudio.MY_LANGUAGE)
        assertEquals(SubtitleKind.SDH to SubtitleKind.FULL, dubbed.ownSubtitles to dubbed.otherSubtitles)
    }

    @Test
    fun theSourceGetsTheDevicesLanguageUntilOneIsChosen() {
        assertEquals(SourceLanguages("fr", "fr"), sourceLanguages(plain, listOf("fr-CA", "en")))
        assertEquals(SourceLanguages("de", "de"), sourceLanguages(plain.copy(myLanguage = "de"), listOf("fr")))
        assertEquals(SourceLanguages("de", "en"), sourceLanguages(plain.copy(myLanguage = "de", subtitleLanguage = "en"), listOf("fr")))
        // Nothing the source knows: English, rather than a setup that fails.
        assertEquals(SourceLanguages("en", "en"), sourceLanguages(plain, emptyList()))
        assertEquals(SourceLanguages("en", "en"), sourceLanguages(plain, listOf("xx-YY")))
    }
}
