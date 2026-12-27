package com.nuvio.app.features.tracking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.nuvio.app.features.mdblist.MdbListTracker
import com.nuvio.app.features.simkl.SimklAuthRepository
import com.nuvio.app.features.trakt.TraktAuthRepository

/**
 * The services this build can offer. Without the app's own key for a service nobody can connect to it, so
 * it is not shown at all, and comes back by itself in a build that has the key.
 *
 * Somebody still connected from an earlier build keeps theirs in sight: it is the only way to disconnect.
 */
internal fun trackersToOffer(
    hasKey: (TrackingProviderId) -> Boolean,
    isConnected: (TrackingProviderId) -> Boolean,
): Set<TrackingProviderId> = TrackingProviderId.entries.filterTo(LinkedHashSet()) { hasKey(it) || isConnected(it) }

internal fun buildHasKeyFor(provider: TrackingProviderId): Boolean = when (provider) {
    TrackingProviderId.TRAKT -> TraktAuthRepository.hasRequiredCredentials()
    TrackingProviderId.SIMKL -> SimklAuthRepository.hasRequiredCredentials()
    TrackingProviderId.MDBLIST -> MdbListTracker.auth.hasRequiredCredentials()
}

@Composable
internal fun rememberOfferedTrackers(): Set<TrackingProviderId> {
    val trakt by remember { TraktAuthRepository.ensureLoaded(); TraktAuthRepository.isAuthenticated }.collectAsState()
    val simkl by remember { SimklAuthRepository.ensureLoaded(); SimklAuthRepository.isAuthenticated }.collectAsState()
    val mdbList by remember { MdbListTracker.ensureLoaded(); MdbListTracker.isAuthenticated }.collectAsState()
    return remember(trakt, simkl, mdbList) {
        trackersToOffer(::buildHasKeyFor) { provider ->
            when (provider) {
                TrackingProviderId.TRAKT -> trakt
                TrackingProviderId.SIMKL -> simkl
                TrackingProviderId.MDBLIST -> mdbList
            }
        }
    }
}
