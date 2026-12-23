package com.nuvio.app.features.playback

import kotlin.test.Test
import kotlin.test.assertEquals

/** Names are from real addon answers. The ones that must survive matter more than the ones that go. */
class ReleaseTitleIdentityTest {

    private fun wrong(
        title: String,
        names: List<String>,
        episodeTitle: String? = null,
        season: Int? = 1,
        episode: Int? = 1,
    ): List<String> = ReleaseTitleIdentity
        .wrongTitles(names, listOf(title), season, episode, episodeTitle)
        .sorted()
        .map { names[it] }

    @Test
    fun aTitleFoundOnlyInsideALongerWordIsAnotherShow() {
        val baking = listOf(
            "Baking.Championship.Next.Gen.S01E01.1080p.WEB.h264-FREQUENCY.mkv",
            "Harry Potter Wizards of Baking S01E01 Platform 9 3 4 REPACK 1080p AMZN WEB-DL-Kitsune[EZTVx.to].mkv",
            "Next Level Baker S01E01 Baking Spirits Bright 1080p DSNP WEB-DL DDP5 1 H 264-RAWR.mkv",
            "KAMITSUBAKI.CITY.UNDER.CONSTRUCTION.S01E01.1080p.CR.WEB-DL.AAC2.0.H.264-VARYG.mkv",
            "Kunoichi Tsubaki no Mune no Uchi - S01E01 - 1080p WEB x264 -NanDesuKa (CR).mkv",
        )
        val right = "Baki - S01E01 (USBD REMUX 1080p AVC DTS-HD MA Dual-Audio).mkv"
        assertEquals(baking, wrong("Baki", baking + right, "Synchronicity"))
    }

    @Test
    fun aLongerTitleNamingAnotherEpisodeIsAnotherShow() {
        val others = listOf(
            "Baki.Hanma.S01E01.The.Worlds.Strongest.Senior.1080p.NF.WEB-DL.DDP5.1.x264-AGLET.mkv",
            "Baki Hanma S01E01 MULTi 1080p WEB x264 E-AC-3 -Tsundere-Raws (NF).mkv",
            "[GST] Hanma Baki Son of Ogre - S01E01 [720p][Multi-Subs].mkv",
            "Baki Dou - S01E01 -  The Unstoppable Yawn - 2160p HDR Ai Upscale -Mesc.mkv",
            "BAKI.DOU.The.Invincible.Samurai.S01E01.1080p.NF.WEB-DL.MULTi.DDP5.1.H.264-VARYG.mkv",
        )
        val right = listOf(
            "BAKI.2018.S01E01.Synchronicity.1080p.NF.WEB-DL.MULTi.AAC2.0.H.264-VARYG.mkv",
            "BAKI_S01E01_La synchronicité.mkv",
            "BAKI_S01E01_Sincronismo.mkv",
            "[Erai-raws] Baki (2018) - 01 [1080p][Multiple Subtitle].mkv",
            "Baki.S01E01.MULTi.1080p.WEB-DL.H.264-DSiTE.mkv",
        )
        assertEquals(others, wrong("Baki", others + right, "Synchronicity"))
    }

    @Test
    fun bornAgainIsNotDaredevil() {
        val others = listOf(
            "Daredevil.Born.Again.2026.S02E06.Requiem.2160p.WEB-DL.mkv",
            "Daredevil.Rinascita.S02E06.Requiem.1080p.WEB-DL.mkv",
        )
        val right = listOf(
            "Marvels.Daredevil.S02E06.Regrets.Only.1080p.BluRay.x265.mkv",
            "Daredevil.S02E06.1080p.WEBRip.mkv",
        )
        assertEquals(others, wrong("Daredevil", others + right, "Regrets Only", season = 2, episode = 6))
    }

    @Test
    fun aStudioPrefixSurvivesWhenItsEpisodeAgrees() {
        val names = listOf(
            "Star.Wars.Andor.S01E01.Kassa.2160p.WEB-DL.mkv",
            "Star.Wars.Andor.S01E01.NORDiC.1080p.WEB-DL.mkv",
            "Andor.S01E01.1080p.WEB.mkv",
        )
        assertEquals(emptyList(), wrong("Andor", names, "Kassa"))
    }

    @Test
    fun aRightlyTitledReleaseSpeaksForTheEpisodeInItsLanguage() {
        // The catalogue names the episode in Spanish; every release names it in English.
        val names = listOf(
            "Marvels.Daredevil.S02E06.Regrets.Only.1080p.mkv",
            "Daredevil.S02E06.Regrets.Only.720p.mkv",
        )
        assertEquals(emptyList(), wrong("Daredevil", names, "Solo arrepentimientos", season = 2, episode = 6))
    }

    @Test
    fun foreignTitlesAbbreviationsAndSpellingsAreNotEvidence() {
        assertEquals(emptyList(), wrong("Money Heist", listOf("La.Casa.de.Papel.S01E01.Efectuar.lo.acordado.mkv"), "Do as Planned"))
        assertEquals(emptyList(), wrong("The Big Bang Theory", listOf("tbbt.s01e01.720p.mkv"), "Pilot"))
        assertEquals(emptyList(), wrong("Spider-Man", listOf("Spiderman.S01E01.mkv"), "Night of the Lizard"))
        assertEquals(emptyList(), wrong("WandaVision", listOf("Wanda.Vision.S01E01.mkv"), "Filmed Before a Live Studio Audience"))
        assertEquals(emptyList(), wrong("Pokémon", listOf("Pokemon.S01E01.mkv"), "I Choose You"))
        assertEquals(emptyList(), wrong("Los Simpson", listOf("The.Simpsons.S01E01.mkv"), "Sin blanca navidad"))
        assertEquals(emptyList(), wrong("Baki", listOf("刃牙 001.mp4", "S01E01-The World's Strongest Senior.mkv"), "Synchronicity"))
    }

    @Test
    fun aReleaseGroupIsNotAnEpisodeName() {
        assertEquals(emptyList(), wrong("Andor", listOf("Star.Wars.Andor.S01E01-FLUX.mkv"), "Kassa"))
    }

    @Test
    fun aNumberedEpisodeNameSettlesNothing() {
        assertEquals(emptyList(), wrong("Baki", listOf("Baki.Hanma.S01E01.The.Worlds.Strongest.Senior.mkv"), "Episode 1"))
    }

    @Test
    fun filmsAreCheckedForSearchAccidentsOnly() {
        val names = listOf("Heathers.1989.1080p.BluRay.mkv", "Heat.1995.2160p.mkv", "Heat.The.Beginning.1995.mkv")
        assertEquals(listOf(names[0]), wrong("Heat", names, season = null, episode = null))
    }
}
