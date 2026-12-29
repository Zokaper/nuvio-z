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

    private fun otherFilms(title: String, year: Int?, vararg names: String): List<String> =
        ReleaseTitleIdentity.otherFilms(names.toList(), listOf(title), year).certain.sorted().map { names[it] }

    @Test
    fun anotherFilmOfTheSeriesIsKnownByItsTitleAlone() {
        val others = arrayOf(
            "Avengers.Infinity.War.2018.2160p.BluRay.REMUX.mkv",
            "Avengers Infinity War 1080p WEB-DL.mkv",
            "Marvels.Avengers.Endgame.IMAX.2160p.mkv",
        )
        for (year in listOf(2026, null)) {
            assertEquals(others.toList(), otherFilms("Avengers: Doomsday", year, *others))
            assertEquals(others.toList(), otherFilms("Avengers: Doomsday", year, *others, "Avengers.Doomsday.2026.2160p.WEB-DL.mkv"))
        }
        assertEquals(listOf("Iron.Man.2.1080p.mkv"), otherFilms("Iron Man 3", null, "Iron.Man.2.1080p.mkv", "Iron.Man.Three.1080p.mkv"))
        assertEquals(listOf("Dune.Part.One.2160p.mkv"), otherFilms("Dune: Part Two", 2024, "Dune.Part.One.2160p.mkv", "Dune.Part.II.2160p.mkv"))
    }

    @Test
    fun aFilmUnderAnotherSpellingOrLanguageIsStillThatFilm() {
        assertEquals(emptyList(), otherFilms("Avengers: Doomsday", 2026, "Avengers.Doomsday.IMAX.2160p.mkv", "Avengers.2026.1080p.mkv", "Vengadores.Doomsday.2026.1080p.mkv", "Avengers.Dia.del.Juicio.2026.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Harry Potter and the Philosopher's Stone", 2001, "Harry.Potter.and.the.Sorcerers.Stone.2001.1080p.mkv", "Harry.Potter.e.la.Pietra.Filosofale.2001.ITA.mkv"))
        assertEquals(emptyList(), otherFilms("Spider-Man: No Way Home", null, "Spiderman.No.Way.Home.1080p.mkv", "Spider.Man.No.Way.Home.EXTENDED.2160p.mkv"))
        assertEquals(emptyList(), otherFilms("Star Wars: Episode IV - A New Hope", 1977, "Star.Wars.1977.1080p.mkv", "Star.Wars.A.New.Hope.1080p.mkv", "Star.Wars.Episode.4.A.New.Hope.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Guardians of the Galaxy Vol. 3", null, "Guardians.of.the.Galaxy.3.2160p.mkv", "Guardians.of.the.Galaxy.Volume.3.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Mission: Impossible - Fallout", null, "Mission.Impossible.BluRay.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Spirited Away", 2001, "Sen.to.Chihiro.no.Kamikakushi.2001.1080p.mkv", "not a release name"))
    }

    @Test
    fun aSequelOneYearApartIsAnotherFilm() {
        val war = "Avengers.Infinity.War.2018.BluRay.1080p.mkv"
        assertEquals(listOf(war), otherFilms("Avengers: Endgame", 2019, war))
        assertEquals(listOf("The.Lord.of.the.Rings.The.Two.Towers.2002.mkv"), otherFilms("The Lord of the Rings: The Return of the King", 2003, "The.Lord.of.the.Rings.The.Two.Towers.2002.mkv"))
        assertEquals(listOf("Toy.Story.2.1080p.mkv"), otherFilms("Toy Story", 1995, "Toy.Story.2.1080p.mkv", "Toy.Story.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Dune", 2021, "Dune.Part.One.2160p.mkv"))
    }

    @Test
    fun aLongerTitleGivesWayButIsNotRefused() {
        val names = listOf("Avengers.Infinity.War.1080p.mkv", "The.Avengers.2012.1080p.mkv", "Marvels.The.Avengers.2160p.mkv", "Avengers.Assemble.2012.720p.mkv")
        for (year in listOf(2012, null)) {
            val found = ReleaseTitleIdentity.otherFilms(names, listOf("The Avengers"), year)
            assertEquals(emptySet(), found.certain)
            assertEquals(setOf(0), found.likely)
        }
        assertEquals(emptyList(), otherFilms("Leon", null, "Leon.The.Professional.1080p.mkv"))
        assertEquals(emptyList(), otherFilms("Ocean's Eleven", null, "Oceans.11.1080p.mkv"))
    }

    @Test
    fun theYearOfRightlyTitledReleasesClearsATranslation() {
        assertEquals(emptyList(), otherFilms("Harry Potter and the Chamber of Secrets", null, "Harry.Potter.and.the.Chamber.of.Secrets.2002.mkv", "Harry.Potter.y.la.camara.secreta.2002.mkv"))
    }

    @Test
    fun filmsAreCheckedForSearchAccidentsOnly() {
        val names = listOf("Heathers.1989.1080p.BluRay.mkv", "Heat.1995.2160p.mkv", "Heat.The.Beginning.1995.mkv")
        assertEquals(listOf(names[0]), wrong("Heat", names, season = null, episode = null))
    }
}
