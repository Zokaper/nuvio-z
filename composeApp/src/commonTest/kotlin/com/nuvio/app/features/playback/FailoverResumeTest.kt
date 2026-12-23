package com.nuvio.app.features.playback

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FailoverResumeTest {

    @BeforeTest
    fun start() {
        FailoverResume.beginLaunch("reset")
        FailoverResume.beginLaunch("launch")
    }

    @Test
    fun `a source that died mid-episode hands its position to the next one`() {
        FailoverResume.record("tt1:1:2", hasStarted = true, lastPlayedMs = 2_400_000L)
        assertEquals(2_397_000L, FailoverResume.resumePosition("tt1:1:2", launchResumeMs = 1_320_000L))
        assertTrue(FailoverResume.appliesTo("tt1:1:2"))
    }

    @Test
    fun `the route being recomposed for the same launch keeps the position`() {
        FailoverResume.record("tt1:1:2", hasStarted = true, lastPlayedMs = 48_998L)
        FailoverResume.beginLaunch("launch")
        assertEquals(45_998L, FailoverResume.resumePosition("tt1:1:2", launchResumeMs = 6_442L))
    }

    @Test
    fun `a backup that never starts does not lose the position`() {
        FailoverResume.record("tt1:1:2", hasStarted = true, lastPlayedMs = 2_400_000L)
        FailoverResume.record("tt1:1:2", hasStarted = false, lastPlayedMs = 0L)
        assertEquals(2_397_000L, FailoverResume.resumePosition("tt1:1:2", launchResumeMs = 0L))
    }

    @Test
    fun `a source that never started keeps the launch's resume point`() {
        FailoverResume.record("tt1:1:2", hasStarted = false, lastPlayedMs = 1_320_000L)
        assertEquals(1_320_000L, FailoverResume.resumePosition("tt1:1:2", 1_320_000L))
        assertFalse(FailoverResume.appliesTo("tt1:1:2"))
    }

    @Test
    fun `a few seconds of play is not worth overriding the launch for`() {
        FailoverResume.record("tt1", hasStarted = true, lastPlayedMs = 4_000L)
        assertFalse(FailoverResume.appliesTo("tt1"))
    }

    @Test
    fun `it never reaches another episode, a later play, or a viewer who left`() {
        FailoverResume.record("tt1:1:2", hasStarted = true, lastPlayedMs = 2_400_000L)
        assertEquals(0L, FailoverResume.resumePosition("tt1:1:3", launchResumeMs = 0L))
        FailoverResume.beginLaunch("next launch")
        assertFalse(FailoverResume.appliesTo("tt1:1:2"))

        FailoverResume.record("tt1:1:2", hasStarted = true, lastPlayedMs = 2_400_000L)
        FailoverResume.clear()
        assertFalse(FailoverResume.appliesTo("tt1:1:2"))
    }

    @Test
    fun `no video id means nothing is noted`() {
        FailoverResume.record(null, hasStarted = true, lastPlayedMs = 2_400_000L)
        FailoverResume.record(" ", hasStarted = true, lastPlayedMs = 2_400_000L)
        assertFalse(FailoverResume.appliesTo(null))
        assertFalse(FailoverResume.appliesTo(" "))
    }
}
