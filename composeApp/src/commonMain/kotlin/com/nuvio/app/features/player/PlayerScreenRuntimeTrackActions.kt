package com.nuvio.app.features.player

import co.touchlab.kermit.Logger

/** The startup tag, so the embedded-subtitle verdict reads alongside the rest of the play. */
private val trackLog = Logger.withTag("PlaybackStartup")

internal val PlayerScreenRuntime.subtitleStyle: SubtitleStyleState
    get() = playerSettingsUiState.subtitleStyle

private val PlayerScreenRuntime.subtitlePreferenceItemId: String
    get() = "${playbackSession.videoId}|${activeSeasonNumber ?: -1}|${activeEpisodeNumber ?: -1}"

internal val PlayerScreenRuntime.isAssSubtitleStyleActive: Boolean
    get() {
        if (playerController?.rendersAssNatively != true) return false
        if (useCustomSubtitles) return selectedAddonSubtitle?.formatBadge == SubtitleFormatBadge.ASS
        return subtitleTracks.firstOrNull { it.index == selectedSubtitleIndex }?.formatBadge == SubtitleFormatBadge.ASS
    }

internal val PlayerScreenRuntime.activeSubtitleStyle: SubtitleStyleState
    get() = if (isAssSubtitleStyleActive) playerSettingsUiState.assSubtitleStyle else subtitleStyle

internal val PlayerScreenRuntime.activeAddonSubtitleType: String
    get() = contentType ?: parentMetaType

internal val PlayerScreenRuntime.addonSubtitleFetchKey: String?
    get() = buildAddonSubtitleFetchKey(
        addons = addonsUiState.addons,
        type = activeAddonSubtitleType,
        videoId = activeVideoId,
    )

internal val PlayerScreenRuntime.visibleAddonSubtitles: List<AddonSubtitle>
    get() {
        val filtered = filterAddonSubtitlesForSettings(
            subtitles = addonSubtitles,
            settings = playerSettingsUiState,
        )
        val selectedId = selectedAddonSubtitleId ?: return filtered
        if (filtered.any { it.matchesSelection(selectedId) }) return filtered
        val selectedSub = addonSubtitles.findSelectedAddon(selectedId) ?: return filtered
        return listOf(selectedSub) + filtered
    }

internal val PlayerScreenRuntime.selectedAddonSubtitle: AddonSubtitle?
    get() {
        val selectedId = selectedAddonSubtitleId ?: return null
        return addonSubtitles.findSelectedAddon(selectedId)
            ?: visibleAddonSubtitles.findSelectedAddon(selectedId)
    }

internal fun PlayerScreenRuntime.updateTrackPreference(
    update: (PersistedPlayerTrackPreference) -> PersistedPlayerTrackPreference,
) {
    if (parentMetaId.isBlank()) return
    val current = PlayerTrackPreferenceStorage.load(parentMetaId) ?: PersistedPlayerTrackPreference()
    PlayerTrackPreferenceStorage.save(parentMetaId, update(current))
}

internal fun PlayerScreenRuntime.persistAudioPreference(track: AudioTrack?) {
    isUserExplicitAudioSelection = true
    preferredAudioSelectionApplied = true
    updateTrackPreference { current ->
        current.copy(
            audioLanguage = track?.language,
            audioName = track?.label,
            audioTrackId = track?.id,
        )
    }
}

internal fun PlayerScreenRuntime.persistInternalSubtitlePreference(track: SubtitleTrack?) {
    updateTrackPreference { current ->
        current.copy(
            subtitleType = if (track == null) {
                PersistedSubtitleSelectionType.DISABLED
            } else {
                PersistedSubtitleSelectionType.INTERNAL
            },
            subtitleLanguage = track?.language,
            subtitleName = track?.label,
            subtitleTrackId = track?.id,
            subtitleIsForced = track?.isForced,
            addonSubtitleId = null,
            addonSubtitleUrl = null,
            addonSubtitleItemId = null,
            addonSubtitleAddonName = null,
        )
    }
}

internal fun PlayerScreenRuntime.persistAddonSubtitlePreference(subtitle: AddonSubtitle) {
    updateTrackPreference { current ->
        current.copy(
            subtitleType = PersistedSubtitleSelectionType.ADDON,
            subtitleLanguage = subtitle.language,
            subtitleName = subtitle.display,
            subtitleTrackId = null,
            addonSubtitleId = subtitle.id,
            addonSubtitleUrl = subtitle.url,
            addonSubtitleItemId = subtitlePreferenceItemId,
            addonSubtitleAddonName = subtitle.addonName,
            subtitleIsForced = null,
        )
    }
}

internal fun PlayerScreenRuntime.restorePersistedTrackPreferenceIfNeeded(): Boolean {
    if (trackPreferenceRestoreApplied) return true
    // A pending carry-over describes the selection playing right now; it wins over the stored
    // preference (same ordering as NuvioTV).
    if (pendingEngineSwitchTrackPreference?.sourceIdentity == activePlaybackIdentity) return true
    val preference = PlayerTrackPreferenceStorage.load(parentMetaId)
    if (preference == null) {
        trackPreferenceRestoreApplied = true
        return true
    }

    restorePersistedAudioPreference(preference)

    when (preference.subtitleType) {
        PersistedSubtitleSelectionType.DISABLED -> {
            playerController?.selectSubtitleTrack(-1)
            selectedSubtitleIndex = -1
            selectedAddonSubtitleId = null
            useCustomSubtitles = false
            preferredSubtitleSelectionApplied = true
            isUserExplicitSubtitleSelection = true
        }
        PersistedSubtitleSelectionType.INTERNAL -> {
            if (subtitleTracks.isNotEmpty()) {
                val restoredSubtitleIndex = findPersistedSubtitleTrackIndex(subtitleTracks, preference)
                if (restoredSubtitleIndex >= 0) {
                    if (useCustomSubtitles) {
                        playerController?.clearExternalSubtitleAndSelect(restoredSubtitleIndex)
                    } else {
                        playerController?.selectSubtitleTrack(restoredSubtitleIndex)
                    }
                    selectedSubtitleIndex = restoredSubtitleIndex
                    selectedAddonSubtitleId = null
                    useCustomSubtitles = false
                    preferredSubtitleSelectionApplied = true
                    isUserExplicitSubtitleSelection = true
                }
            }
        }
        PersistedSubtitleSelectionType.ADDON -> {
            if (!isUserExplicitSubtitleSelection) {
                // Z: a stored addon-subtitle URL names a file for one episode. It is reopened
                // directly only on the item it was chosen for; any other episode is remapped from
                // its own fetched list by provider, language and name (upstream `c9d6f5f63`), so an
                // old URL never crosses an episode boundary.
                val persistedUrl = persistedAddonSubtitleUrlForItem(
                    preference = preference,
                    itemId = subtitlePreferenceItemId,
                )
                if (persistedUrl != null) {
                    selectedAddonSubtitleId = preference.addonSubtitleId ?: persistedUrl
                    selectedSubtitleIndex = -1
                    useCustomSubtitles = true
                    if (!maybeAutoSyncRestoredSubtitleAtStart(persistedUrl)) { // AutoSync hook
                        playerController?.setSubtitleUri(persistedUrl)
                    }
                    preferredSubtitleSelectionApplied = true
                    isUserExplicitSubtitleSelection = true
                } else {
                    val fetchKey = addonSubtitleFetchKey.takeUnless {
                        activeSourceUrl.startsWith("file:") && externalSubtitles.isNotEmpty()
                    }
                    if (fetchKey != null && autoFetchedAddonSubtitlesForKey != fetchKey) return false

                    val subtitle = findPersistedAddonSubtitle(addonSubtitles, preference)
                    val canRestoreWhileLoading = subtitle != null && (
                        subtitle.url == preference.addonSubtitleUrl ||
                            preference.addonSubtitleAddonName.isNullOrBlank() ||
                            subtitle.addonName.equals(preference.addonSubtitleAddonName, ignoreCase = true)
                        )
                    if (isLoadingAddonSubtitles && !canRestoreWhileLoading) return false
                    if (subtitle != null) {
                        selectedAddonSubtitleId = subtitle.selectionKey
                        selectedSubtitleIndex = -1
                        useCustomSubtitles = true
                        // Z: the next episode's file is as likely to be off as the first one's was.
                        if (!maybeAutoSyncRestoredSubtitleAtStart(subtitle.url)) {
                            playerController?.setSubtitleUri(subtitle.url)
                        }
                        preferredSubtitleSelectionApplied = true
                        isUserExplicitSubtitleSelection = true
                    } else {
                        selectedAddonSubtitleId = null
                        selectedSubtitleIndex = -1
                        useCustomSubtitles = false
                    }
                }
            }
        }
    }

    // The tracks of a new file can arrive after its first refresh. Counting the choice as restored then lost it: the
    // next episode went from the Arabic that was picked to forced English (Windows, 5 of 5).
    if (preference.subtitleType == PersistedSubtitleSelectionType.INTERNAL &&
        subtitleTracks.isEmpty() && !hasScannedTextTracksOnce
    ) {
        return false
    }

    trackPreferenceRestoreApplied = audioTracks.isNotEmpty() ||
        (preference.audioTrackId.isNullOrBlank() && preference.audioLanguage.isNullOrBlank() &&
            preference.audioName.isNullOrBlank())
    return true
}

internal fun PlayerScreenRuntime.refreshTracks() {
    val ctrl = playerController ?: return
    val previousAudioIndex = selectedAudioIndex
    audioTracks = ctrl.getAudioTracks()
    subtitleTracks = ctrl.getSubtitleTracks()
    val selectedAudio = audioTracks.firstOrNull { it.isSelected }
    if (selectedAudio != null) selectedAudioIndex = selectedAudio.index
    applyTitleLanguagePlan()
    val selectedSub = subtitleTracks.firstOrNull { it.isSelected }
    if (selectedSub != null && !useCustomSubtitles) selectedSubtitleIndex = selectedSub.index
    if (!playbackSnapshot.isLoading) {
        hasScannedTextTracksOnce = true
    }

    if (selectedAudioIndex != previousAudioIndex && !isUserExplicitSubtitleSelection) {
        preferredSubtitleSelectionApplied = false
    }

    val subtitlePreferenceReady = restorePersistedTrackPreferenceIfNeeded()

    val preferredAudioTargets = preferredAudioLanguageTargets

    applyPreferredAudioTrack(preferredAudioTargets)

    if (subtitlePreferenceReady && (preferredAudioSelectionApplied || audioTracks.isEmpty())) {
        tryAutoSelectPreferredSubtitleFromAvailableTracks(preferredAudioTargets)
    }

    // The engine may have just switched: restore the selection captured before the switch.
    applyPendingEngineSwitchTrackPreference()
    logSubtitlePickIfChanged()
}

/**
 * What the subtitle picker saw and chose, each time either changes. Wrong automatic picks could not be
 * reconstructed before this: the log held neither the file's track list nor the outcome. `:on` is
 * what the engine reports as selected, `chosen` is what the picker believes it selected.
 */
private fun PlayerScreenRuntime.logSubtitlePickIfChanged() {
    if (subtitleTracks.isEmpty() && addonSubtitles.isEmpty()) return
    val tracks = subtitleTracks.joinToString(" ") { track ->
        buildString {
            append(track.index).append(':').append(track.language ?: "?")
            if (track.isForced) append(":forced")
            if (track.isDefault) append(":default")
            if (track.isExternal) append(":external")
            if (track.isSelected) append(":on")
            append(":\"").append(track.label.take(40)).append('"')
        }
    }
    val audio = audioTracks.firstOrNull { it.index == selectedAudioIndex }
    val chosen = when {
        selectedAddonSubtitleId != null ->
            "addon:${selectedAddonSubtitle?.language}:${selectedAddonSubtitle?.addonName}"
        selectedSubtitleIndex >= 0 -> "track:$selectedSubtitleIndex"
        else -> "none"
    }
    val line = "subtitle_pick chosen=$chosen applied=$preferredSubtitleSelectionApplied " +
        "explicit=$isUserExplicitSubtitleSelection audioApplied=$preferredAudioSelectionApplied " +
        "scanned=$hasScannedTextTracksOnce loading=${playbackSnapshot.isLoading} " +
        "pref=${playerSettingsUiState.preferredSubtitleLanguage}/${playerSettingsUiState.secondaryPreferredSubtitleLanguage} " +
        "forcedMode=${subtitleStyle.useForcedSubtitles} audio=${audio?.language}:${audio?.label?.substringBefore(" (")} " +
        "addons=${addonSubtitles.size}${if (isLoadingAddonSubtitles) "(loading)" else ""} tracks=[$tracks]"
    if (line == subtitlePickLoggedLine) return
    subtitlePickLoggedLine = line
    trackLog.i { line }
}

private fun PlayerScreenRuntime.tryAutoSelectPreferredSubtitleFromAvailableTracks(
    preferredAudioTargets: List<String>,
) {
    if (isUserExplicitSubtitleSelection) return

    val preferredSubtitleLanguage = normalizeLanguageCode(
        playerSettingsUiState.preferredSubtitleLanguage,
    )
    val preferredSubtitleTargets = if (
        preferredSubtitleLanguage == SubtitleLanguageOption.NONE ||
        preferredSubtitleLanguage == SubtitleLanguageOption.FORCED
    ) {
        emptyList()
    } else {
        resolvePreferredSubtitleLanguageTargets(
            preferredSubtitleLanguage = playerSettingsUiState.preferredSubtitleLanguage,
            secondaryPreferredSubtitleLanguage = playerSettingsUiState.secondaryPreferredSubtitleLanguage,
            deviceLanguages = DeviceLanguagePreferences.preferredLanguageCodes(),
        )
    }
    if (preferredSubtitleSelectionApplied) {
        // Addon subtitles can arrive after the first pass settled on a lower-ranked language or on none;
        // run the selection again when one ranks higher than the current choice.
        fun targetRank(language: String?): Int {
            if (language == null) return Int.MAX_VALUE
            val rank = preferredSubtitleTargets.indexOfFirst { target ->
                SubtitleLanguageMatching.matchesLanguageCode(language, target)
            }
            return if (rank >= 0) rank else Int.MAX_VALUE
        }
        val currentSelectedLang = when {
            selectedAddonSubtitle != null -> selectedAddonSubtitle?.language
            selectedSubtitleIndex >= 0 -> subtitleTracks.firstOrNull { it.index == selectedSubtitleIndex }?.language
            else -> null
        }
        val currentRank = targetRank(currentSelectedLang)
        val bestAddonRank = addonSubtitles
            .filter { !subtitleStyle.useForcedSubtitles || !addonSubtitleIsForced(it) }
            .minOfOrNull { targetRank(it.language) } ?: Int.MAX_VALUE
        if (bestAddonRank >= currentRank) return
        // Wait for the full addon list unless it already holds a primary-language subtitle.
        if (isLoadingAddonSubtitles && bestAddonRank > 0) return
    }

    val selectedAudioTrack = audioTracks.firstOrNull { track -> track.index == selectedAudioIndex }
        ?: audioTracks.firstOrNull { it.isSelected }
    val selectionPlan = resolveSubtitleAutoSelectionPlan(
        selectedAudioTrack = selectedAudioTrack,
        preferredAudioTargets = preferredAudioTargets,
        preferredSubtitleTargets = preferredSubtitleTargets,
        useForcedSubtitles = subtitleStyle.useForcedSubtitles,
    )
    if (selectionPlan == null) {
        disableAutomaticSubtitleSelection()
        return
    }
    if (selectionPlan.targets.isEmpty()) {
        disableAutomaticSubtitleSelection()
        preferredSubtitleSelectionApplied = true
        return
    }

    // "Prefer built-in subtitles" (Streamlined/Instant auto picks only). mpv has opened the file, so
    // its track list is the authority. A confirmed container track wins over sidecar and addon
    // subtitles in the same language; anything else falls through to the ordinary path below,
    // unchanged - no source retry. Forced-only selection never enters here.
    if (
        selectionPlan.mode == SubtitleAutoSelectionMode.NORMAL_ONLY &&
        hasScannedTextTracksOnce &&
        isEmbeddedSubtitlePreferenceActive(
            enabled = playerSettingsUiState.playbackPreferEmbeddedSubtitles,
            mode = playerSettingsUiState.playbackMode,
            sourceAutoPicked = activeSourceAutoPicked,
            userChoseSubtitle = isUserExplicitSubtitleSelection,
        )
    ) {
        val target = selectionPlan.targets.first()
        val verification = verifyEmbeddedSubtitles(subtitleTracks, target)
        if (embeddedSubtitleVerificationLoggedFor != activeSourceUrl) {
            embeddedSubtitleVerificationLoggedFor = activeSourceUrl
            trackLog.i {
                "embedded_subtitles outcome=${verification.outcome.name.lowercase()} target=$target " +
                    "embedded=${verification.embeddedLanguages.joinToString(",").ifEmpty { "none" }} " +
                    "hinted=${activeSourceFacts?.releaseSubtitleLanguages.orEmpty().joinToString(",").ifEmpty { "none" }}"
            }
        }
        if (verification.outcome == EmbeddedSubtitleOutcome.CONFIRMED) {
            val embeddedIndex = verification.trackIndex
            preferredSubtitleSelectionApplied = true
            if (selectedSubtitleIndex != embeddedIndex || selectedAddonSubtitleId != null) {
                if (useCustomSubtitles) {
                    playerController?.clearExternalSubtitleAndSelect(embeddedIndex)
                } else {
                    playerController?.selectSubtitleTrack(embeddedIndex)
                }
                selectedSubtitleIndex = embeddedIndex
                selectedAddonSubtitleId = null
                useCustomSubtitles = false
            }
            return
        }
    }

    val internalIndex = findPreferredSubtitleTrackIndex(
        tracks = subtitleTracks,
        targets = selectionPlan.targets,
        mode = selectionPlan.mode,
        selectedAudioTrack = selectedAudioTrack,
        preferSdh = titleLanguagePlan?.preferSdh,
    )
    if (internalIndex >= 0 && hasScannedTextTracksOnce) {
        val matchedTrack = subtitleTracks[internalIndex]
        val trackVariant = SubtitleLanguageMatching.detectTrackLanguageVariant(
            language = matchedTrack.language,
            name = matchedTrack.label,
            trackId = matchedTrack.id,
        )
        val matchedTargetPosition = selectionPlan.targets.indexOfFirst { target ->
            val normalizedTarget = SubtitleLanguageMatching.normalizeLanguageCode(target)
            trackVariant == normalizedTarget ||
                SubtitleLanguageMatching.matchesLanguageCode(trackVariant, target)
        }
        if (matchedTargetPosition > 0 && isLoadingAddonSubtitles) {
            return
        }
        if (matchedTargetPosition > 0 && !isLoadingAddonSubtitles) {
            val primaryAddonMatch = addonSubtitles.firstOrNull { subtitle ->
                SubtitleLanguageMatching.matchesLanguageCode(subtitle.language, selectionPlan.targets.first())
            }
            if (primaryAddonMatch != null) {
                preferredSubtitleSelectionApplied = true
                selectedAddonSubtitleId = primaryAddonMatch.selectionKey
                selectedSubtitleIndex = -1
                useCustomSubtitles = true
                if (!maybeAutoSyncPreferredSubtitleAtStart(primaryAddonMatch)) { // AutoSync hook
                    playerController?.setSubtitleUri(primaryAddonMatch.url)
                }
                return
            }
        }
        preferredSubtitleSelectionApplied = true
        if (selectedSubtitleIndex != internalIndex || selectedAddonSubtitleId != null) {
            if (useCustomSubtitles) {
                playerController?.clearExternalSubtitleAndSelect(internalIndex)
            } else {
                playerController?.selectSubtitleTrack(internalIndex)
            }
            selectedSubtitleIndex = internalIndex
            selectedAddonSubtitleId = null
            useCustomSubtitles = false
        }
        return
    }

    if (selectionPlan.mode == SubtitleAutoSelectionMode.FORCED_ONLY) {
        val requiredForcedTarget = selectionPlan.targets.firstOrNull() ?: return
        if (!hasScannedTextTracksOnce) return
        if (isLoadingAddonSubtitles) {
            val currentTrack = subtitleTracks.firstOrNull { it.index == selectedSubtitleIndex }
            if (currentTrack != null && !currentTrack.isForced) {
                disableAutomaticSubtitleSelection()
            }
            return
        }
        val forcedAddonMatch = if (selectedAudioTrack != null) {
            addonSubtitles.firstOrNull { subtitle ->
                addonSubtitleIsForced(subtitle) &&
                    addonSubtitleMatchesLanguage(subtitle, requiredForcedTarget) &&
                    addonSubtitleMatchesSelectedAudioLanguage(subtitle, selectedAudioTrack)
            }
        } else {
            null
        }
        preferredSubtitleSelectionApplied = true
        if (forcedAddonMatch != null) {
            selectedAddonSubtitleId = forcedAddonMatch.selectionKey
            selectedSubtitleIndex = -1
            useCustomSubtitles = true
            playerController?.setSubtitleUri(forcedAddonMatch.url)
        } else {
            disableAutomaticSubtitleSelection()
        }
        return
    }

    val selectedAddon = selectedAddonSubtitle
    val selectedAddonMatchesTarget = selectedAddon != null &&
        (!subtitleStyle.useForcedSubtitles || !addonSubtitleIsForced(selectedAddon)) &&
        selectionPlan.targets.any { target ->
            SubtitleLanguageMatching.matchesLanguageCode(selectedAddon.language, target)
        }
    if (selectedAddonMatchesTarget && selectedAddon != null) {
        val selectedMatchesPrimary = SubtitleLanguageMatching.matchesLanguageCode(
            selectedAddon.language,
            selectionPlan.targets.first(),
        )
        if (selectedMatchesPrimary) {
            preferredSubtitleSelectionApplied = true
            maybeAutoSyncPreferredSubtitleAtStart(selectedAddon) // AutoSync hook
            return
        }
    }

    if (!hasScannedTextTracksOnce) return
    if (playbackSnapshot.isLoading) return

    val addonMatch = if (isLoadingAddonSubtitles) null else selectionPlan.targets.firstNotNullOfOrNull { target ->
        addonSubtitles.firstOrNull { subtitle ->
            (!subtitleStyle.useForcedSubtitles || !addonSubtitleIsForced(subtitle)) &&
                SubtitleLanguageMatching.matchesLanguageCode(subtitle.language, target)
        }
    }
    if (addonMatch != null) {
        preferredSubtitleSelectionApplied = true
        if (addonMatch.selectionKey == selectedAddonSubtitleId) return
        selectedAddonSubtitleId = addonMatch.selectionKey
        selectedSubtitleIndex = -1
        useCustomSubtitles = true
        if (!maybeAutoSyncPreferredSubtitleAtStart(addonMatch)) { // AutoSync hook
            playerController?.setSubtitleUri(addonMatch.url)
        }
    } else if (!preferredSubtitleSelectionApplied) {
        disableAutomaticSubtitleSelection()
        // Slower add-ons may still return a match, so only finish once loading is done.
        preferredSubtitleSelectionApplied = !isLoadingAddonSubtitles
    }
}

private fun PlayerScreenRuntime.disableAutomaticSubtitleSelection() {
    if (selectedSubtitleIndex != -1 || subtitleTracks.any { it.isSelected }) {
        playerController?.selectSubtitleTrack(-1)
    }
    selectedSubtitleIndex = -1
    selectedAddonSubtitleId = null
    useCustomSubtitles = false
}
