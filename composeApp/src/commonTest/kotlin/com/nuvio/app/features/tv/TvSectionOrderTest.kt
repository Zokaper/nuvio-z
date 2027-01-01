package com.nuvio.app.features.tv

import com.nuvio.app.features.details.MetaScreenSectionItem
import com.nuvio.app.features.details.MetaScreenSectionKey
import com.nuvio.app.features.details.MetaScreenSectionKey.*
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import kotlin.test.Test
import kotlin.test.assertEquals

class TvSectionOrderTest {
    private val default = listOf(ACTIONS, OVERVIEW, MetaScreenSectionKey.EPISODES, DOWNLOADS, PRODUCTION, CAST, COMMENTS, TRAILERS, DETAILS, COLLECTION, MORE_LIKE_THIS)

    private fun order(keys: List<MetaScreenSectionKey>, series: Boolean = false, off: Set<MetaScreenSectionKey> = emptySet()) = tvSectionOrder(
        MetaScreenSettingsUiState(items = keys.mapIndexed { at, key -> MetaScreenSectionItem(key = key, title = "", description = "", enabled = key !in off, order = at) }),
        series,
    )

    @Test
    fun castStandsLow() {
        assertEquals(listOf(MetaScreenSectionKey.EPISODES, DOWNLOADS, TRAILERS, COLLECTION, MORE_LIKE_THIS, CAST, COMMENTS, PRODUCTION, DETAILS), order(default))
        assertEquals(listOf(MetaScreenSectionKey.EPISODES, DOWNLOADS, MORE_LIKE_THIS, TRAILERS, CAST, COMMENTS, PRODUCTION, DETAILS), order(default - COLLECTION, series = true))
    }

    @Test
    fun movingTheTopOfThePageIsNotAnOrderForTheRows() {
        val moved = listOf(OVERVIEW, MetaScreenSectionKey.EPISODES, ACTIONS) + (default - setOf(OVERVIEW, MetaScreenSectionKey.EPISODES, ACTIONS, DOWNLOADS)) + DOWNLOADS
        assertEquals(order(default), order(moved))
    }

    @Test
    fun anOrderOfTheirOwnIsKeptWithEpisodesFirst() {
        val own = listOf(ACTIONS, OVERVIEW, CAST, MetaScreenSectionKey.EPISODES, DOWNLOADS, TRAILERS, PRODUCTION, COMMENTS, DETAILS, COLLECTION, MORE_LIKE_THIS)
        assertEquals(MetaScreenSectionKey.EPISODES, order(own).first())
        assertEquals(listOf(CAST, DOWNLOADS, TRAILERS), (order(own) - setOf(ACTIONS, OVERVIEW, MetaScreenSectionKey.EPISODES)).take(3))
    }

    @Test
    fun whatIsTurnedOffStaysAway() = assertEquals(false, CAST in order(default, off = setOf(CAST)))
}
