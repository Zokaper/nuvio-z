package com.nuvio.app.features.autosync

import com.nuvio.app.features.autosync.AutoSyncSyncedSubtitle.Status
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SubtitleSyncNoticeTest {
    private fun busy(url: String, via: AutoSyncVia = AutoSyncVia.EMBEDDED) = Status(url, AutoSyncState.IN_PROGRESS, via)
    private fun synced(url: String, via: AutoSyncVia = AutoSyncVia.EMBEDDED) = Status(url, AutoSyncState.SYNCED, via)
    private fun ended(url: String, state: AutoSyncState) = Status(url, state, AutoSyncVia.EMBEDDED)

    @Test
    fun aRunIsSilentThenSpokenThenSmall() {
        val run = SubtitleSyncProgress().on(busy("a"), 100)
        assertNull(run.notice(2_099))
        assertEquals(SubtitleSyncNotice.Busy, run.notice(2_100))
        assertEquals(SubtitleSyncNotice.Busy, run.notice(7_099))
        assertEquals(SubtitleSyncNotice.BusySmall, run.notice(7_100))
        assertEquals(2_000, run.nextChangeInMs(100))
        assertEquals(5_000, run.nextChangeInMs(2_100))
        assertEquals(60_000, run.nextChangeInMs(7_100))
        assertNull(run.notice(67_100))
        assertNull(run.nextChangeInMs(67_100))
        assertEquals(SubtitleSyncNotice.Synced, run.on(synced("a"), 200_000).notice(200_000))
    }

    @Test
    fun aQuickResultSaysNothing() {
        val run = SubtitleSyncProgress().on(busy("a"), 0).on(synced("a"), 1_900)
        assertNull(run.notice(1_900))
    }

    @Test
    fun aResultSomebodyWaitedForIsSaidForThreeSeconds() {
        val run = SubtitleSyncProgress().on(busy("a"), 0).on(synced("a"), 9_000)
        assertEquals(SubtitleSyncNotice.Synced, run.notice(9_000))
        assertEquals(3_000, run.nextChangeInMs(9_000))
        assertNull(run.notice(12_000))
        assertNull(run.nextChangeInMs(12_000))
    }

    @Test
    fun listeningThatMovesToAnotherFileIsOneRunAndSaysSo() {
        val run = SubtitleSyncProgress().on(busy("a"), 0).on(busy("a", AutoSyncVia.AUDIO), 4_000)
            .on(busy("b", AutoSyncVia.AUDIO), 8_000)
        assertEquals(SubtitleSyncNotice.BusySmall, run.notice(8_000))
        assertEquals(SubtitleSyncNotice.Switched, run.on(synced("b", AutoSyncVia.AUDIO), 9_000).notice(9_000))
    }

    @Test
    fun pickingAnotherFileYourselfStartsOver() {
        val run = SubtitleSyncProgress().on(busy("a"), 0).on(busy("b"), 10_000)
        assertNull(run.notice(10_000))
        assertEquals(SubtitleSyncNotice.Synced, run.on(synced("b"), 13_000).notice(13_000))
    }

    @Test
    fun givingUpIsAlwaysSaid() {
        for (state in listOf(AutoSyncState.NO_FIT, AutoSyncState.NO_REFERENCE, AutoSyncState.FAILED)) {
            val run = SubtitleSyncProgress().on(busy("a"), 0).on(ended("a", state), 500)
            assertEquals(SubtitleSyncNotice.Failed, run.notice(500), state.name)
            assertNull(run.notice(6_500), state.name)
        }
    }

    @Test
    fun workingAfterAllIsSaidToo() {
        val failed = SubtitleSyncProgress().on(busy("a"), 0).on(ended("a", AutoSyncState.FAILED), 60_000)
        assertEquals(SubtitleSyncNotice.Synced, failed.on(synced("a", AutoSyncVia.AUDIO), 90_000).notice(90_000))
    }

    @Test
    fun aTouchUpOfTheSameResultIsNotNews() {
        val done = SubtitleSyncProgress().on(busy("a"), 0).on(synced("a"), 5_000)
        assertNull(done.on(synced("a", AutoSyncVia.AUDIO), 60_000).notice(60_000))
    }

    @Test
    fun aFileThatAlreadyFitJustFades() {
        val run = SubtitleSyncProgress().on(busy("a"), 0)
        assertNull(run.on(ended("a", AutoSyncState.NOT_NEEDED), 9_000).notice(9_000))
        assertNull(run.on(ended("a", AutoSyncState.DISABLED), 9_000).notice(9_000))
        assertNull(run.on(null, 9_000).notice(9_000))
    }

    @Test
    fun theStartWaitsOnlyWhileThereIsSomethingToWaitFor() {
        assertEquals(SubtitleStart.Deciding, subtitleStart(picked = false, addonSubtitleOn = false, state = null, pickedForMs = 0))
        assertEquals(SubtitleStart.Deciding, subtitleStart(picked = true, addonSubtitleOn = true, state = null, pickedForMs = 1_000))
        assertEquals(SubtitleStart.Syncing, subtitleStart(picked = true, addonSubtitleOn = true, state = AutoSyncState.IN_PROGRESS, pickedForMs = 9_000))
        // No subtitles, or the film's own: nothing will ever be synced.
        assertEquals(SubtitleStart.Settled, subtitleStart(picked = true, addonSubtitleOn = false, state = null, pickedForMs = 500))
        assertEquals(SubtitleStart.Settled, subtitleStart(picked = true, addonSubtitleOn = true, state = null, pickedForMs = 1_500))
        for (state in AutoSyncState.entries - AutoSyncState.IN_PROGRESS) {
            assertEquals(SubtitleStart.Settled, subtitleStart(picked = true, addonSubtitleOn = true, state = state, pickedForMs = 0), state.name)
        }
    }
}
