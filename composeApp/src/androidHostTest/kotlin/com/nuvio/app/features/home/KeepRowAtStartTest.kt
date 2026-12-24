package com.nuvio.app.features.home

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class KeepRowAtStartTest {
    @get:Rule
    val compose = createComposeRule()

    private val cards = mutableStateOf(List(12) { "card$it" })
    private val state = LazyListState()

    private fun show(keep: Boolean) = compose.setContent {
        // Read here, as Home does: the row is handed its cards and is measured after they change.
        val shown = cards.value
        if (keep) KeepRowAtStart(state, shown.firstOrNull())
        LazyRow(Modifier.width(300.dp), state = state) {
            items(shown, key = { it }) { Box(Modifier.size(100.dp)) }
        }
    }

    private fun firstShownAfterANewCard(): String {
        compose.runOnIdle { cards.value = listOf("new") + cards.value }
        return compose.runOnIdle { cards.value[state.firstVisibleItemIndex] }
    }

    @Test
    fun withoutItANewCardArrivesOutOfSight() {
        show(keep = false)
        assertEquals("card0", firstShownAfterANewCard())
    }

    @Test
    fun aRowAtItsStartShowsTheNewCard() {
        show(keep = true)
        assertEquals("new", firstShownAfterANewCard())
    }

    @Test
    fun aRowTheViewerMovedStaysPut() {
        show(keep = true)
        compose.runOnIdle { runBlocking { state.scrollToItem(4) } }
        assertEquals("card4", firstShownAfterANewCard())
    }
}
