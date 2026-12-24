package com.nuvio.app.features.playback

import com.nuvio.app.features.playback.PlaybackProblemAction.ChooseSource
import com.nuvio.app.features.playback.PlaybackProblemAction.GoBack
import com.nuvio.app.features.playback.PlaybackProblemAction.NextSource
import com.nuvio.app.features.playback.PlaybackProblemAction.OpenDownloads
import com.nuvio.app.features.playback.PlaybackProblemAction.StreamInstead
import com.nuvio.app.features.playback.PlaybackProblemAction.TryAgain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackProblemTest {
    private fun actions(kind: PlaybackProblemKind, next: Boolean = false, choose: Boolean = true) =
        playbackProblemActions(PlaybackProblem(kind = kind, hasNextSource = next, canChooseSource = choose))

    @Test
    fun theLikeliestFixComesFirst() {
        assertEquals(listOf(ChooseSource, TryAgain, GoBack), actions(PlaybackProblemKind.NoneWouldPlay))
        assertEquals(listOf(NextSource, ChooseSource, GoBack), actions(PlaybackProblemKind.NoneWouldPlay, next = true))
        assertEquals(listOf(NextSource, ChooseSource, GoBack), actions(PlaybackProblemKind.StoppedWorking, next = true))
        assertEquals(listOf(ChooseSource, TryAgain, GoBack), actions(PlaybackProblemKind.DidNotStart))
        assertEquals(listOf(StreamInstead, OpenDownloads, GoBack), actions(PlaybackProblemKind.DamagedDownload))
    }

    @Test
    fun aFileThisDeviceCannotPlayIsNotTriedAgain() {
        assertEquals(listOf(NextSource, ChooseSource, GoBack), actions(PlaybackProblemKind.CannotDecode, next = true))
        assertEquals(listOf(ChooseSource, GoBack), actions(PlaybackProblemKind.CannotDecode))
    }

    @Test
    fun thereIsAlwaysAWayOutAndItIsLast() {
        for (kind in PlaybackProblemKind.entries) for (next in listOf(true, false)) for (choose in listOf(true, false)) {
            val actions = actions(kind, next, choose)
            assertEquals(GoBack, actions.last())
            assertEquals(actions.distinct(), actions)
            assertTrue(choose || actions.none { it == ChooseSource || it == StreamInstead })
        }
    }

    @Test
    fun minutesAreWholeAndNeverNegative() {
        assertEquals(0, playbackProblemMinutes(59_999))
        assertEquals(12, playbackProblemMinutes(12 * 60_000L + 40_000))
        assertEquals(0, playbackProblemMinutes(-1))
    }
}
