package com.nuvio.app.features.tracking

import kotlin.test.Test
import kotlin.test.assertEquals

class TrackingOfferTest {
    private fun offer(keys: Set<TrackingProviderId>, connected: Set<TrackingProviderId> = emptySet()) =
        trackersToOffer(hasKey = { it in keys }, isConnected = { it in connected })

    @Test fun aServiceWithoutAKeyIsNotShownAndTheOthersAre() {
        assertEquals(emptySet(), offer(emptySet()))
        assertEquals(setOf(TrackingProviderId.SIMKL), offer(setOf(TrackingProviderId.SIMKL)))
        assertEquals(TrackingProviderId.entries.toSet(), offer(TrackingProviderId.entries.toSet()))
    }

    @Test fun somebodyConnectedCanStillDisconnect() {
        assertEquals(setOf(TrackingProviderId.TRAKT), offer(emptySet(), connected = setOf(TrackingProviderId.TRAKT)))
    }
}
