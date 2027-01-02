package com.nuvio.app

import com.nuvio.app.features.profiles.NuvioProfile
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class PendingProfileSwitchTest {
    private val requests = ProfileSwitchRequests()
    private val only = NuvioProfile(id = "p1", name = "Only", profileIndex = 1)

    /** 2027-01-02: the second opening equalled the finished first one, never ran, and the app stayed locked. */
    @Test
    fun openingTheSameProfileAgainIsANewRequest() {
        val first = requests.next(running = null, only, syncOnEnter = false)
        val second = requests.next(running = null, only, syncOnEnter = false)
        assertNotEquals(first, second)
    }

    @Test
    fun askingAgainWhileItOpensKeepsTheSameRequest() {
        val first = requests.next(running = null, only, syncOnEnter = false)
        assertSame(first, requests.next(first, only.copy(), syncOnEnter = false))
    }

    @Test
    fun anotherProfileOrASyncTakesOver() {
        val first = requests.next(running = null, only, syncOnEnter = false)
        assertNotEquals(first, requests.next(first, only.copy(profileIndex = 2), syncOnEnter = false))
        assertNotEquals(first, requests.next(first, only, syncOnEnter = true))
    }
}
