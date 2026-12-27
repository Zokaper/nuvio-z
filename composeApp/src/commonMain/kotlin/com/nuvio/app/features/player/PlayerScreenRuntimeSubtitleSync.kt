package com.nuvio.app.features.player

import com.nuvio.app.core.network.askAgainIfBroken
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.autosync.AutoSyncOverride
import com.nuvio.app.features.autosync.AutoSyncPlayerController
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_subtitles_not_loaded
import nuvio.composeapp.generated.resources.player_subtitles_turned_off
import nuvio.composeapp.generated.resources.player_subtitles_turned_on
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

private val subtitleFileLog = co.touchlab.kermit.Logger.withTag("PlaybackStartup")

internal sealed interface SubtitleBeforeToggleOff {
    data class Internal(val index: Int) : SubtitleBeforeToggleOff
    data class Addon(val subtitle: AddonSubtitle) : SubtitleBeforeToggleOff
}

internal fun PlayerScreenRuntime.openSubtitleSyncPanel(subtitle: AddonSubtitle) {
    val controller = playerController as? AutoSyncPlayerController ?: return
    AutoSyncPreferencesRepository.ensureLoaded()
    if (!AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart.value) return
    if (selectedAddonSubtitle?.url != subtitle.url) return
    subtitleSyncPanel = SubtitleSyncPanelState(
        subtitleUrl = subtitle.url,
        audioSyncAvailable = controller.canSyncToAudio(subtitle.url),
        override = autoSyncOverrides[subtitle.url],
    )
}

internal fun PlayerScreenRuntime.applySubtitleSyncAction(action: SubtitleSyncAction) {
    val panel = subtitleSyncPanel ?: return
    subtitleSyncPanel = null
    val url = panel.subtitleUrl
    when (action) {
        SubtitleSyncAction.DISABLE -> autoSyncOverrides[url] = AutoSyncOverride.DISABLED
        SubtitleSyncAction.FORCE_AUDIO -> autoSyncOverrides[url] = AutoSyncOverride.AUDIO
        SubtitleSyncAction.USE_EMBEDDED,
        SubtitleSyncAction.ENABLE,
        -> autoSyncOverrides.remove(url)
    }
    playerController?.setAutoSyncOverrides(autoSyncOverrides.toMap())
    if (selectedAddonSubtitle?.url != url) return
    attachSelectedAddonSubtitleWithAutoSync(url)
}

internal fun PlayerScreenRuntime.selectBuiltInSubtitleByUser(index: Int) {
    if (serverSubtitleTracks.isNotEmpty() && index >= 0) {
        selectServerSubtitleTrack(index)
        return
    }
    val wasCustom = useCustomSubtitles
    isUserExplicitSubtitleSelection = true
    preferredSubtitleSelectionApplied = true
    selectedSubtitleIndex = index
    selectedAddonSubtitleId = null
    useCustomSubtitles = false
    persistInternalSubtitlePreference(subtitleTracks.firstOrNull { it.index == index })
    if (wasCustom) {
        playerController?.clearExternalSubtitleAndSelect(index)
    } else {
        playerController?.selectSubtitleTrack(index)
    }
    if (hasBurnedInServerSubtitle) clearServerSubtitleTrack()
}

/** Whether the subtitle file is there to be fetched, with or without the headers of the film's own source. */
internal suspend fun subtitleFileCanBeFetched(
    headers: Map<String, String>,
    status: suspend (Map<String, String>) -> Int,
): Boolean = listOf(headers, emptyMap()).distinct().any { tried ->
    try {
        askAgainIfBroken("subtitle file") { status(tried) } in 200..299
    } catch (error: CancellationException) {
        throw error
    } catch (_: Throwable) {
        false
    }
}

/**
 * Says so when the picked subtitle file cannot be had, and goes back to what was on before.
 *
 * No engine reports it: the film went on without subtitles, with the dead file shown as chosen.
 */
private fun PlayerScreenRuntime.checkPickedSubtitle(
    addon: AddonSubtitle,
    previousIndex: Int,
    previousPreference: PersistedPlayerTrackPreference?,
) {
    if (!addon.url.startsWith("http", ignoreCase = true)) return
    val headers = sanitizePlaybackHeaders(activeSourceHeaders)
    scope.launch {
        if (subtitleFileCanBeFetched(headers) { httpRequestRaw("GET", addon.url, it, "").status }) return@launch
        // Something else was picked in the meantime.
        if (!useCustomSubtitles || selectedAddonSubtitleId != addon.selectionKey) return@launch
        subtitleFileLog.w { "subtitle file could not be fetched, back to track $previousIndex" }
        useCustomSubtitles = false
        selectedAddonSubtitleId = null
        selectedSubtitleIndex = previousIndex
        updateTrackPreference { previousPreference ?: PersistedPlayerTrackPreference() }
        playerController?.clearExternalSubtitleAndSelect(previousIndex)
        NuvioToastController.show(getString(Res.string.player_subtitles_not_loaded))
    }
}

internal fun PlayerScreenRuntime.selectAddonSubtitleByUser(addon: AddonSubtitle) {
    checkPickedSubtitle(
        addon = addon,
        previousIndex = selectedSubtitleIndex,
        previousPreference = PlayerTrackPreferenceStorage.load(parentMetaId),
    )
    isUserExplicitSubtitleSelection = true
    selectedAddonSubtitleId = addon.selectionKey
    selectedSubtitleIndex = -1
    useCustomSubtitles = true
    preferredSubtitleSelectionApplied = true
    persistAddonSubtitlePreference(addon)
    attachSelectedAddonSubtitleWithAutoSync(addon.url) // AutoSync hook
    if (hasBurnedInServerSubtitle) clearServerSubtitleTrack()
}

internal fun PlayerScreenRuntime.toggleSubtitlesFromControls() {
    val selectedAddon = selectedAddonSubtitle?.takeIf { useCustomSubtitles }
    val selectedInternalIndex = if (serverSubtitleTracks.isNotEmpty()) {
        serverSubtitleTracks.firstOrNull { it.isSelected }?.index ?: -1
    } else {
        selectedSubtitleIndex
    }
    if (selectedAddon != null || selectedInternalIndex >= 0) {
        subtitleBeforeToggleOff = selectedAddon?.let { SubtitleBeforeToggleOff.Addon(it) }
            ?: SubtitleBeforeToggleOff.Internal(selectedInternalIndex)
        selectBuiltInSubtitleByUser(-1)
        showSubtitleToggleToast(Res.string.player_subtitles_turned_off)
        return
    }
    val internalTracks = serverSubtitleTracks.ifEmpty { subtitleTracks }
    val restored = when (val previous = subtitleBeforeToggleOff) {
        is SubtitleBeforeToggleOff.Addon -> addonSubtitles
            .firstOrNull { it.url == previous.subtitle.url }
            ?.also { selectAddonSubtitleByUser(it) } != null
        is SubtitleBeforeToggleOff.Internal -> internalTracks
            .any { it.index == previous.index }
            .also { found -> if (found) selectBuiltInSubtitleByUser(previous.index) }
        null -> false
    }
    subtitleBeforeToggleOff = null
    if (restored) {
        showSubtitleToggleToast(Res.string.player_subtitles_turned_on)
    } else {
        refreshTracks()
        showSubtitleModal = true
    }
}

private fun PlayerScreenRuntime.showSubtitleToggleToast(message: StringResource) {
    scope.launch { NuvioToastController.show(getString(message)) }
}
