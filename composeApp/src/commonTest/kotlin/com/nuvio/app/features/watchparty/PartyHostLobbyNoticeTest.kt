package com.nuvio.app.features.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartyHostLobbyNoticeTest {
    private fun PartyHostLobbyNotice.at(location: WatchPartyClientLocation?, nowMs: Long, host: String = "ana") =
        trackPartyHostLobby(this, "party", host, location, nowMs)

    @Test fun aHostWhoClosesThePlayerIsNamedForAFewSeconds() {
        val notice = PartyHostLobbyNotice()
            .at(WatchPartyClientLocation.player, 1_000)
            .at(WatchPartyClientLocation.lobby, 5_000)
        assertTrue(notice.shows(5_000))
        // A later snapshot saying the same does not start it again.
        val later = notice.at(WatchPartyClientLocation.lobby, 14_000)
        assertTrue(later.shows(14_999))
        assertFalse(later.shows(15_000))
    }

    @Test fun aHostWhoNeverStartedOrWasJustNamedHostDidNotGoBack() {
        assertFalse(PartyHostLobbyNotice().at(WatchPartyClientLocation.lobby, 1_000).shows(1_000))
        val handedOver = PartyHostLobbyNotice()
            .at(WatchPartyClientLocation.player, 1_000)
            .at(WatchPartyClientLocation.lobby, 2_000, host = "ben")
        assertFalse(handedOver.shows(2_000))
    }

    @Test fun returningToThePlayerTakesItDown() {
        val back = PartyHostLobbyNotice()
            .at(WatchPartyClientLocation.player, 1_000)
            .at(WatchPartyClientLocation.lobby, 2_000)
            .at(WatchPartyClientLocation.player, 3_000)
        assertFalse(back.shows(3_000))
    }

    @Test fun theLineNamesTheHostAndALostConnectionStaysOne() {
        val guest = PartyPlaybackStatusInputs(
            inParty = true, isHost = false, host = PartyStatusPerson("ana", "Ana"), hostWentToLobby = true,
        )
        assertEquals("Ana went back to the lobby", projectPartyPlaybackStatus(guest)?.text)
        assertEquals(PartyStatusKind.HostInLobby, projectPartyPlaybackStatus(guest.copy(hostBuffering = true))?.kind)
        assertEquals(PartyStatusKind.HostOffline, projectPartyPlaybackStatus(guest.copy(hostOffline = true))?.kind)
    }
}
