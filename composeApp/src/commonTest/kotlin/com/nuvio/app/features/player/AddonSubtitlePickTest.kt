package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals

class AddonSubtitlePickTest {
    private fun sub(id: String, language: String = "eng", url: String = "https://subs.example/$id.srt", title: String? = null) =
        AddonSubtitle(id = id, url = url, language = language, display = "English", addonName = "Forced CC Subs", title = title)

    private fun pick(vararg subs: AddonSubtitle, sdh: Boolean? = false, title: String = "The Mentalist") =
        pickFullAddonSubtitle(subs.toList(), "en", sdh, listOf(title, null))?.id

    @Test
    fun fullSkipsForcedAndPutsPlainBeforeSdh() {
        val forced = sub("1", title = "English (Forced)")
        val sdh = sub("2", title = "English SDH")
        val plain = sub("3")
        assertEquals("3", pick(forced, sdh, plain))
        assertEquals("2", pick(forced, sdh))
        assertEquals(null, pick(forced))
        assertEquals("2", pick(plain, forced, sdh, sdh = true))
        assertEquals("3", pick(plain, forced, sdh = true))
        assertEquals("2", pick(forced, sdh, plain, sdh = null))
    }

    @Test
    fun readsTheMarkFromTheFileName() {
        val forced = sub("1", url = "https://x.example/dl/Show.S01E01.en.forced.srt?k=1")
        val encoded = sub("2", url = "https://x.example/Show%20S01E01%5BForced%5D.srt")
        val sdh = sub("3", url = "https://x.example/Show.S01E01_SDH.srt")
        val named = sub("5").copy(fileName = "Show.S01E01.WEB-DL.Forced.srt")
        assertEquals("4", pick(named, forced, encoded, sdh, sub("4")))
        assertEquals("3", pick(forced, encoded, sdh))
    }

    @Test
    fun aServerAFolderOrTheTitleItselfIsNoMark() {
        assertEquals("1", pick(sub("1", url = "https://forced.sdh.cc/forced/1.srt"), sub("2")))
        assertEquals("1", pick(sub("1", url = "https://x.example/Forced.Vengeance.1982.srt"), title = "Forced Vengeance"))
        assertEquals("1", pick(sub("1", title = "Reinforced.S01E01"), sub("2")))
    }

    @Test
    fun otherLanguagesAreLeftAlone() {
        assertEquals("2", pick(sub("1", language = "spa"), sub("2")))
        assertEquals(null, pick(sub("1", language = "spa")))
    }
}
