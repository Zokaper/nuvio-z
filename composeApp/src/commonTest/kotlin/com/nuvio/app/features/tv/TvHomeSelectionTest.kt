package com.nuvio.app.features.tv

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class TvHomeSelectionTest {
    private fun shelf(key: String, vararg cards: String) = TvShelf(
        key = key,
        title = key,
        cardWidth = 1.dp,
        cardHeight = 1.dp,
        cards = cards.map { TvCard(key = it, preview = null, onOpen = {}) {} },
    )

    @Test
    fun itStartsAtTheFirstCardOfTheFirstShelf() {
        val selection = TvHomeSelection()
        assertEquals(0, selection.shelfIndex(listOf(shelf("a", "1"))))
        assertEquals(0, selection.cardIndex(shelf("a", "1")))
    }

    @Test
    fun itStaysOnItsCardWhenShelvesAndCardsArriveBeforeIt() {
        val selection = TvHomeSelection("b", mapOf("b" to "2"))
        assertEquals(0, selection.shelfIndex(listOf(shelf("b", "1", "2"))))
        assertEquals(1, selection.shelfIndex(listOf(shelf("a", "1"), shelf("b", "1", "2"))))
        assertEquals(2, selection.cardIndex(shelf("b", "0", "1", "2")))
    }

    @Test
    fun whenItsCardGoesTheOneInItsPlaceIsSelected() {
        val selection = TvHomeSelection("a", mapOf("a" to "3"))
        assertEquals(2, selection.cardIndex(shelf("a", "1", "2", "3", "4")))
        assertEquals(2, selection.cardIndex(shelf("a", "1", "2", "4")))
        assertEquals(1, selection.cardIndex(shelf("a", "1", "2")))
    }
}
