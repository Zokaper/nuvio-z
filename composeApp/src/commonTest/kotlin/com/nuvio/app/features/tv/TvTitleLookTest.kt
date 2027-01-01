package com.nuvio.app.features.tv

import androidx.compose.ui.graphics.Color
import com.nuvio.app.features.details.MetaScreenSectionKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TvTitleLookTest {
    @Test
    fun aPageIsAlwaysDarkWhateverItsPictureIs() {
        listOf(Color.White, Color.Black, Color.Red, Color.Yellow, Color(0xFF1E90FF), Color.Gray).forEach { colour ->
            val tint = tvTint(List(20) { colour })
            assertTrue(maxOf(tint.red, tint.green, tint.blue) < 0.09f, "$colour gave $tint")
        }
    }

    @Test
    fun theStrongColourOfAGreyPictureIsTheOneTaken() {
        val tint = tvTint(List(30) { Color.Gray } + List(10) { Color(0xFF1E90FF) })
        assertTrue(tint.blue > tint.red)
    }

    @Test
    fun noPictureIsNoProblem() = assertTrue(tvTint(emptyList()).red < 0.09f)

    @Test
    fun everyRowHasAScreen() {
        assertEquals(TvTitleScreen.Episodes, tvTitleScreenOf(MetaScreenSectionKey.EPISODES.name))
        assertEquals(TvTitleScreen.Similar, tvTitleScreenOf(MetaScreenSectionKey.COLLECTION.name))
        assertEquals(TvTitleScreen.Details, tvTitleScreenOf(MetaScreenSectionKey.CAST.name))
        assertEquals(TvTitleScreen.Details, tvTitleScreenOf(MetaScreenSectionKey.DOWNLOADS.name))
    }

    @Test
    fun longGenresAreCutToOne() {
        assertEquals("Crime, Drama", tvGenres(listOf("Crime", "Drama", "Mystery")))
        assertEquals("Sci-Fi & Fantasy", tvGenres(listOf("Sci-Fi & Fantasy", "Action & Adventure")))
        assertEquals(null, tvGenres(emptyList()))
    }
}
