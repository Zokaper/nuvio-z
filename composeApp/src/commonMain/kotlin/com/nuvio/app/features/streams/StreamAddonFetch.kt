package com.nuvio.app.features.streams

import com.nuvio.app.core.network.askAgainIfBroken
import com.nuvio.app.features.addons.fetchAddonResponseText
import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.downloads.AddonSourceKey
import com.nuvio.app.features.downloads.AioDetectionContext
import com.nuvio.app.features.downloads.AioStreamsSupport
import com.nuvio.app.features.downloads.DownloadsRepository

/**
 * Nuvio Z's half of one add-on stream request, called from upstream's shared search
 * ([StreamSearchSessions]) so that file keeps a single Z seam.
 *
 * It asks AIOStreams for its structured facts, and stamps where each stream came from for
 * Watch Together's source matching.
 */
internal suspend fun fetchStreamAddonStreams(
    addon: InstalledStreamAddonTarget,
    url: String,
    forceRefresh: Boolean,
): List<StreamItem> {
    val enhancedHeaders = AioStreamsSupport.requestHeaders(addon.aioContext())
    val payload = askAgainIfBroken("sources of ${addon.addonName}") {
        if (enhancedHeaders.isEmpty()) {
            fetchAddonResponseText(url = url, forceRefresh = forceRefresh)
        } else {
            httpGetTextWithHeaders(
                url,
                enhancedHeaders + if (forceRefresh) mapOf("Cache-Control" to "no-cache") else emptyMap(),
            )
        }
    }
    return StreamParser.parse(
        payload = payload,
        addonName = addon.addonName,
        addonId = addon.addonId,
        addonLogo = addon.manifest.logoUrl,
        addonManifestUrl = addon.manifest.transportUrl,
        partyOriginId = addon.manifest.id,
        partyOriginVersion = addon.manifest.version,
    )
}

/** Part of the search key: "treat as AIOStreams" changes the request, so it must not reuse the old results. */
internal fun InstalledStreamAddonTarget.isTreatedAsAioStreams(): Boolean {
    DownloadsRepository.ensureLoaded()
    return AddonSourceKey(manifest.id, manifest.transportUrl) in DownloadsRepository.sourcePolicy.value.aioOverrides
}

private fun InstalledStreamAddonTarget.aioContext() = AioDetectionContext(
    manifestId = manifest.id,
    manifestName = manifest.name,
    manifestUrl = manifest.transportUrl,
    treatAsAioStreams = isTreatedAsAioStreams(),
)
