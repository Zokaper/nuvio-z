package com.nuvio.app.features.tv

import com.nuvio.app.features.home.MetaPreview
import kotlin.test.Test
import kotlin.test.assertEquals

class TvSearchRowsTest {
    private fun title(name: String, type: String = "movie", id: String = name) = MetaPreview(id = id, type = type, name = name)

    private fun names(query: String, vararg lists: List<MetaPreview>) = tvSearchRows(query, lists.toList()).map { row -> row.type to row.items.map { it.name } }

    @Test
    fun theTitleItselfComesBeforeLongerOnes() {
        val found = names("dune", listOf(title("Dune: Part Two"), title("Jodorowsky's Dune"), title("Dune"), title("Arrakis"), title("Dune Drifter")))
        assertEquals(listOf("movie" to listOf("Dune", "Dune: Part Two", "Dune Drifter", "Jodorowsky's Dune", "Arrakis")), found)
    }

    @Test
    fun signsThatTheKeyboardDoesNotHaveDoNotCount() {
        val found = names("spiderman", listOf(title("The Amazing Spider-Man"), title("Spider-Man"), title("Batman")))
        assertEquals(listOf("Spider-Man", "The Amazing Spider-Man", "Batman"), found.single().second)
    }

    @Test
    fun theKindWithTheBetterMatchComesFirstAndListsOfOneKindAreOneRow() {
        val films = listOf(title("Slow West"), title("The Slow Hustle"), title("Slow Dancing"))
        val more = listOf(title("Slow West"), title("Slow"))
        val series = listOf(title("Slow Horses", "series"))
        assertEquals(listOf("series" to listOf("Slow Horses"), "movie" to listOf("Slow West", "The Slow Hustle", "Slow Dancing", "Slow")), names("slow horses", films, more, series))
    }

    @Test
    fun aHandfulIsOneRow() {
        val found = names("harry", listOf(title("Harry Potter")), listOf(title("Dirty Harry", "series"), title("Harry", "series")))
        assertEquals(listOf(null to listOf("Harry", "Harry Potter", "Dirty Harry")), found)
    }

    @Test
    fun nothingFoundIsNoRow() = assertEquals(emptyList(), names("zzq", emptyList()))
}
