package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.debug.PlaybackDebugSettings
import com.nuvio.app.core.debug.isDebugBuild
import com.nuvio.app.core.ui.PosterCardStyleRepository
import com.nuvio.app.core.ui.PosterCardStyleUiState
import com.nuvio.app.features.autosync.AutoSyncPreferencesRepository
import com.nuvio.app.features.downloads.DownloadsSettingsPageBody
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackRecoveryRepository
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.ExternalPlayerPlatform
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.setup.SetupFootnote
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamBadgeSettingsRepository
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * Everything under "Advanced settings": one page per subject, each made of upstream's own sections
 * ([ZSettingsPart]) and the rows upstream mixes with everyday ones. No setting was dropped when the
 * everyday pages were made; what is not there is here.
 */
internal fun zAdvancedPages(player: PlayerSettingsUiState, isTelevision: Boolean): List<Pair<SettingsPage, StringResource>> = listOfNotNull(
    SettingsPage.ChoosingFiles to Res.string.zset_choosing_line,
    SettingsPage.PlayerEngine to Res.string.zset_engine_line,
    (SettingsPage.Buffering to Res.string.zset_buffering_line).takeIf { zBufferingApplies(player, isTelevision) },
    // Desktop leaves the sound to the system.
    (SettingsPage.SoundOutput to Res.string.zset_sound_line).takeIf { !isDesktop },
    SettingsPage.SubtitleLoading to Res.string.zset_subtitle_loading_line,
    SettingsPage.SkipTimes to Res.string.zset_skip_times_line,
    SettingsPage.TmdbAndRatings to Res.string.zset_tmdb_line,
    SettingsPage.PostersAndBadges to Res.string.zset_badges_line,
    SettingsPage.MoreConnections to Res.string.zset_connections_line,
    SettingsPage.CrashReports to Res.string.zset_crash_line,
)

private fun zHasBuffers(): Boolean = !isIos && !isDesktop

/** Only Instant spends less on mobile data, and a TV has none. */
private fun zMeteredCapApplies(player: PlayerSettingsUiState, isTelevision: Boolean): Boolean =
    player.playbackMode == PlaybackMode.INSTANT && !isTelevision

internal fun zBufferingApplies(player: PlayerSettingsUiState, isTelevision: Boolean): Boolean =
    zHasBuffers() || zMeteredCapApplies(player, isTelevision)

internal fun LazyListScope.zAdvancedPageContent(
    page: SettingsPage,
    player: PlayerSettingsUiState,
    posters: PosterCardStyleUiState,
    isTelevision: Boolean,
    open: (SettingsPage) -> Unit,
): Boolean {
    when (page) {
        SettingsPage.Advanced -> zPage {
            ZRows(
                *zAdvancedPages(player, isTelevision).map<Pair<SettingsPage, StringResource>, @Composable () -> Unit> { (target, line) ->
                    { ZNavRow(stringResource(target.titleRes), stringResource(line)) { open(target) } }
                }.toTypedArray(),
            )
        }
        SettingsPage.ChoosingFiles -> {
            zPage { ZChoosingRows(player) }
            advancedSettingsContent(isTablet = false, rememberLastProfileEnabled = false, part = ZSettingsPart.ChoosingFiles)
            if (AppFeaturePolicy.downloadsEnabled) {
                item(key = "z-download-sources") { DownloadsSettingsPageBody(isTablet = false, allowedSourcesOnly = true) }
            }
        }
        SettingsPage.PlayerEngine -> {
            advancedSettingsContent(isTablet = false, rememberLastProfileEnabled = false, part = ZSettingsPart.Engine)
            if (AppFeaturePolicy.externalPlayerSupported) zPage { ZExternalPlayerRows(player) }
        }
        SettingsPage.Buffering -> zPage {
            if (zHasBuffers()) {
                val applies = !player.externalPlayerEnabled && player.androidPlaybackEngine != AndroidPlaybackEngine.Libmpv
                SettingsGroup(isTablet = false) {
                    PlaybackBufferSettingsRows(player, isTablet = false, exoOptionsEnabled = applies, startsGroup = true)
                }
            }
            if (zMeteredCapApplies(player, isTelevision)) {
                ZPick(
                    title = stringResource(Res.string.settings_playback_metered_cap),
                    detail = stringResource(Res.string.settings_playback_metered_cap_description),
                    options = PLAYBACK_METERED_CAP_HEIGHTS,
                    selected = PLAYBACK_METERED_CAP_HEIGHTS.minByOrNull { abs(it - player.playbackMeteredCapHeight) } ?: 720,
                    label = { stringResource(Res.string.settings_playback_metered_cap_value, "${it}p") },
                    onSelect = PlayerSettingsRepository::setPlaybackMeteredCapHeight,
                )
            }
        }
        SettingsPage.SoundOutput -> if (isIos) {
            advancedSettingsContent(isTablet = false, rememberLastProfileEnabled = false, part = ZSettingsPart.Sound)
        } else {
            zPage { PlaybackAudioSection(player, isTablet = false, nightMode = false) }
        }
        SettingsPage.SubtitleLoading -> {
            subtitlesSettingsContent(
                isTablet = false,
                onOpenPlaybackLanguage = { open(SettingsPage.Language) },
                loadingOnly = true,
            )
            zPage { ZSubtitleTimingRows(enabled = !player.externalPlayerEnabled) }
        }
        SettingsPage.SkipTimes -> zPage { ZSkipTimesRows(player) }
        SettingsPage.TmdbAndRatings -> zPage {
            ZRows(
                {
                    ZNavRow(
                        stringResource(Res.string.compose_settings_page_tmdb_enrichment),
                        stringResource(Res.string.settings_integrations_tmdb_description),
                    ) { open(SettingsPage.TmdbEnrichment) }
                },
                {
                    ZNavRow(
                        stringResource(Res.string.compose_settings_page_mdblist_ratings),
                        stringResource(Res.string.settings_integrations_mdblist_description),
                    ) { open(SettingsPage.MdbListRatings) }
                },
            )
        }
        SettingsPage.PostersAndBadges -> {
            zPage {
                ZExactPosterRows(posters)
                ZBadgeRows()
            }
            posterCustomizationSettingsContent(isTablet = false, uiState = posters, technicalOnly = true)
        }
        SettingsPage.MoreConnections -> {
            zPage {
                ZRows(
                    {
                        ZNavRow(
                            stringResource(Res.string.compose_settings_page_debrid),
                            stringResource(Res.string.settings_integrations_debrid_description),
                        ) { open(SettingsPage.Debrid) }
                    },
                    if (AppFeaturePolicy.pluginsEnabled) {
                        {
                            ZNavRow(
                                stringResource(Res.string.compose_settings_page_plugins),
                                stringResource(Res.string.settings_content_discovery_plugins_description),
                            ) { open(SettingsPage.Plugins) }
                        }
                    } else {
                        null
                    },
                )
            }
            advancedSettingsContent(isTablet = false, rememberLastProfileEnabled = false, part = ZSettingsPart.Discord)
        }
        SettingsPage.CrashReports -> {
            advancedSettingsContent(isTablet = false, rememberLastProfileEnabled = false, part = ZSettingsPart.CrashReports)
            if (isDebugBuild) {
                zPage {
                    ZRows(
                        {
                            SettingsSwitchRow(
                                title = "Playback diagnostics HUD",
                                description = null,
                                checked = PlaybackDebugSettings.hudEnabled,
                                isTablet = false,
                                onCheckedChange = { PlaybackDebugSettings.hudEnabled = it },
                            )
                        },
                    )
                }
            }
        }
        else -> return false
    }
    return true
}

private fun LazyListScope.zPage(content: @Composable () -> Unit) {
    item { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) { content() } }
}

@Composable
private fun ZChoosingRows(player: PlayerSettingsUiState) {
    LaunchedEffect(Unit) { PlaybackRecoveryRepository.ensureLoaded() }
    val recovery by PlaybackRecoveryRepository.uiState.collectAsStateWithLifecycle()
    val classic = player.playbackMode == PlaybackMode.CLASSIC
    ZRows(
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_stall_switch),
                description = stringResource(Res.string.settings_playback_stall_switch_description),
                checked = recovery.switchWhenStalling,
                isTablet = false,
                onCheckedChange = PlaybackRecoveryRepository::setSwitchWhenStalling,
            )
        },
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_preload_next_episode),
                description = stringResource(Res.string.settings_playback_preload_next_episode_description),
                checked = player.preloadNextEpisodeSources,
                isTablet = false,
                onCheckedChange = PlayerSettingsRepository::setPreloadNextEpisodeSources,
            )
        },
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_allow_torrent_autopick),
                description = stringResource(Res.string.settings_playback_allow_torrent_autopick_description) +
                    if (classic) "\n" + stringResource(Res.string.settings_playback_classic_only) else "",
                checked = player.playbackAllowTorrentAutopick,
                enabled = !classic,
                isTablet = false,
                onCheckedChange = PlayerSettingsRepository::setPlaybackAllowTorrentAutopick,
            )
        },
    )
    SettingsSection(title = stringResource(Res.string.settings_playback_section_next_episode), isTablet = false) {
        // Only shape what the next episode picks, so they wait for it to play by itself.
        val on = player.streamAutoPlayNextEpisodeEnabled
        ZRows(
            if (player.streamAutoPlayMode == StreamAutoPlayMode.MANUAL) {
                {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_auto_play_next_episode_fallback),
                        description = stringResource(Res.string.settings_playback_auto_play_next_episode_fallback_description),
                        checked = player.streamAutoPlayNextEpisodeFallbackEnabled,
                        enabled = on,
                        isTablet = false,
                        onCheckedChange = PlayerSettingsRepository::setStreamAutoPlayNextEpisodeFallbackEnabled,
                    )
                }
            } else {
                null
            },
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_prefer_binge_group),
                    description = stringResource(Res.string.settings_playback_prefer_binge_group_description),
                    checked = player.streamAutoPlayPreferBingeGroup,
                    enabled = on,
                    isTablet = false,
                    onCheckedChange = PlayerSettingsRepository::setStreamAutoPlayPreferBingeGroup,
                )
            },
            if (player.streamAutoPlayPreferBingeGroup) {
                {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_reuse_binge_group),
                        description = stringResource(Res.string.settings_playback_reuse_binge_group_description),
                        checked = player.streamAutoPlayReuseBingeGroup,
                        enabled = on,
                        isTablet = false,
                        onCheckedChange = PlayerSettingsRepository::setStreamAutoPlayReuseBingeGroup,
                    )
                }
            } else {
                null
            },
        )
        if (!on) SetupFootnote(stringResource(Res.string.zset_same_kind))
    }
}

@Composable
private fun ZExternalPlayerRows(player: PlayerSettingsUiState) {
    val apps = remember { ExternalPlayerPlatform.availablePlayers() }
    var pickingPlayer by remember { mutableStateOf(false) }
    var pickingApp by remember { mutableStateOf(false) }
    val external = player.externalPlayerEnabled
    SettingsSection(title = stringResource(Res.string.zset_external_player), isTablet = false) {
        ZRows(
            {
                ZNavRow(
                    stringResource(Res.string.settings_playback_player_preference),
                    stringResource(
                        if (external) {
                            Res.string.settings_playback_player_preference_external
                        } else {
                            Res.string.settings_playback_player_preference_internal
                        },
                    ),
                ) { pickingPlayer = true }
            },
            if (isIos && external) {
                {
                    ZNavRow(
                        stringResource(Res.string.settings_playback_external_player_app),
                        apps.firstOrNull { it.id == player.externalPlayerId }?.name ?: stringResource(
                            if (apps.isEmpty()) {
                                Res.string.settings_playback_external_player_none_available
                            } else {
                                Res.string.settings_playback_not_set
                            },
                        ),
                    ) { pickingApp = true }
                }
            } else {
                null
            },
            if (!isIos && external) {
                {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_external_player_forward_subtitles),
                        description = stringResource(Res.string.settings_playback_external_player_forward_subtitles_description),
                        checked = player.externalPlayerForwardSubtitles,
                        isTablet = false,
                        onCheckedChange = PlayerSettingsRepository::setExternalPlayerForwardSubtitles,
                    )
                }
            } else {
                null
            },
            if (external) {
                {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_external_player_send_skip_segments),
                        description = stringResource(Res.string.settings_playback_external_player_send_skip_segments_description),
                        checked = player.externalPlayerSendSkipSegments,
                        isTablet = false,
                        onCheckedChange = PlayerSettingsRepository::setExternalPlayerSendSkipSegments,
                    )
                }
            } else {
                null
            },
        )
    }
    if (pickingPlayer) {
        PlayerPreferenceDialog(
            isExternal = external,
            onPreferenceSelected = {
                PlayerSettingsRepository.setExternalPlayerEnabled(it)
                pickingPlayer = false
            },
            onDismiss = { pickingPlayer = false },
        )
    }
    if (pickingApp) {
        ExternalPlayerSelectionDialog(
            players = apps,
            selectedPlayerId = player.externalPlayerId,
            onPlayerSelected = {
                PlayerSettingsRepository.setExternalPlayerId(it)
                pickingApp = false
            },
            onDismiss = { pickingApp = false },
        )
    }
}

/** How subtitles are matched to the film. Only while that is on, like the rows on the Subtitles page. */
@Composable
private fun ZSubtitleTimingRows(enabled: Boolean) {
    val on by remember {
        AutoSyncPreferencesRepository.ensureLoaded()
        AutoSyncPreferencesRepository.preferredSubtitleAutoSyncOnStart
    }.collectAsStateWithLifecycle()
    if (!on) return
    SettingsSection(title = stringResource(Res.string.settings_playback_subtitle_auto_sync), isTablet = false) {
        SettingsGroup(isTablet = false) {
            AutoSyncPlaybackSettingsRows(isTablet = false, enabled = enabled, detailsOnly = true)
            AudioSyncPlaybackSettingsRows(isTablet = false, enabled = enabled, detailsOnly = true)
        }
    }
}

@Composable
private fun ZSkipTimesRows(player: PlayerSettingsUiState) {
    var editingClient by remember { mutableStateOf(false) }
    var editingKey by remember { mutableStateOf(false) }
    val notSet = stringResource(Res.string.settings_playback_not_set)
    ZRows(
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_anime_skip),
                description = stringResource(Res.string.settings_playback_anime_skip_description),
                checked = player.animeSkipEnabled,
                isTablet = false,
                onCheckedChange = PlayerSettingsRepository::setAnimeSkipEnabled,
            )
        },
        if (player.animeSkipEnabled) {
            {
                ZNavRow(
                    stringResource(Res.string.settings_playback_anime_skip_client_id),
                    player.animeSkipClientId.ifBlank { notSet },
                ) { editingClient = true }
            }
        } else {
            null
        },
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_intro_submit_enabled),
                description = stringResource(Res.string.settings_playback_intro_submit_enabled_description),
                checked = player.introSubmitEnabled,
                isTablet = false,
                onCheckedChange = PlayerSettingsRepository::setIntroSubmitEnabled,
            )
        },
        if (player.introSubmitEnabled) {
            {
                ZNavRow(
                    stringResource(Res.string.settings_playback_introdb_api_key),
                    player.introDbApiKey.ifBlank { notSet },
                ) { editingKey = true }
            }
        } else {
            null
        },
    )
    if (editingClient) {
        AnimeSkipClientIdDialog(
            initialValue = player.animeSkipClientId,
            onSave = {
                PlayerSettingsRepository.setAnimeSkipClientId(it)
                editingClient = false
            },
            onDismiss = { editingClient = false },
        )
    }
    if (editingKey) {
        IntroDbApiKeyDialog(
            initialValue = player.introDbApiKey,
            onSave = {
                PlayerSettingsRepository.setIntroDbApiKey(it)
                editingKey = false
            },
            onDismiss = { editingKey = false },
        )
    }
}

/** Posters and cards offers three sizes; these are all six. */
@Composable
private fun ZExactPosterRows(posters: PosterCardStyleUiState) {
    val widths = listOf(
        104 to Res.string.settings_poster_width_compact,
        112 to Res.string.settings_poster_width_dense,
        120 to Res.string.settings_poster_width_standard,
        126 to Res.string.settings_poster_width_balanced,
        134 to Res.string.settings_poster_width_comfort,
        140 to Res.string.settings_poster_width_large,
    )
    ZPick(
        title = stringResource(Res.string.zset_poster_size),
        options = widths,
        selected = widths.minBy { (width, _) -> abs(width - posters.widthDp) },
        label = { (width, label) -> stringResource(Res.string.settings_poster_option_with_value, stringResource(label), "${width}dp") },
        onSelect = { (width, _) -> PosterCardStyleRepository.setWidthDp(width) },
    )
}

@Composable
private fun ZBadgeRows() {
    val badges by remember {
        StreamBadgeSettingsRepository.ensureLoaded()
        StreamBadgeSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    var editingUrls by rememberSaveable { mutableStateOf(false) }
    var pickingPlayerBadges by rememberSaveable { mutableStateOf(false) }
    SettingsSection(title = stringResource(Res.string.settings_stream_badges_section), isTablet = false) {
        ZRows(
            {
                ZNavRow(
                    stringResource(Res.string.settings_stream_badge_urls_title),
                    badgeRulesPreview(badges.rules),
                ) { editingUrls = true }
            },
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_stream_badges_in_player_title),
                    description = stringResource(Res.string.settings_stream_badges_in_player_description),
                    checked = badges.showInPlayer,
                    enabled = badges.rules.hasImport,
                    isTablet = false,
                    onCheckedChange = StreamBadgeSettingsRepository::setShowInPlayer,
                )
            },
            if (badges.showInPlayer && badges.rules.hasImport) {
                {
                    ZNavRow(
                        stringResource(Res.string.settings_stream_player_badges_title),
                        playerBadgesLabel(badges.rules, badges.playerBadgeSource),
                    ) { pickingPlayerBadges = true }
                }
            } else {
                null
            },
        )
    }
    if (editingUrls) BadgeUrlManagerDialog(currentRules = badges.rules, onDismiss = { editingUrls = false })
    if (pickingPlayerBadges) {
        PlayerBadgesDialog(
            rules = badges.rules,
            selectedSource = badges.playerBadgeSource,
            onSourceSelected = {
                StreamBadgeSettingsRepository.setPlayerBadgeSource(it)
                pickingPlayerBadges = false
            },
            onDismiss = { pickingPlayerBadges = false },
        )
    }
}
