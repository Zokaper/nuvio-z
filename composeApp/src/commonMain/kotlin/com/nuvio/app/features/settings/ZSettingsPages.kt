package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.build.TrailerPlaybackMode
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.downloads.AudioPreference
import com.nuvio.app.features.downloads.DownloadMode
import com.nuvio.app.features.downloads.DownloadPickRule
import com.nuvio.app.features.downloads.DownloadPolicyRepository
import com.nuvio.app.features.downloads.DownloadRange
import com.nuvio.app.features.downloads.DownloadResolutionFallback
import com.nuvio.app.features.downloads.DownloadsPlatformDownloader
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.DynamicRangePolicy
import com.nuvio.app.features.downloads.downloadFallbackLabel
import com.nuvio.app.features.downloads.downloadPickRuleLabel
import com.nuvio.app.features.downloads.downloadRangeLabel
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.mdblist.MdbListTracker
import com.nuvio.app.features.player.NightMode
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.SubtitleBackgroundColorSwatches
import com.nuvio.app.features.player.SubtitleColorSwatches
import com.nuvio.app.features.player.formatPlaybackSpeedLabel
import com.nuvio.app.features.player.skip.NextEpisodeThresholdMode
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.report.ProblemReports
import com.nuvio.app.features.search.SearchHistoryRepository
import com.nuvio.app.features.setup.AdvancedPanelBody
import com.nuvio.app.features.setup.AdvancedSetupControl
import com.nuvio.app.features.setup.AdvancedSetupLive
import com.nuvio.app.features.setup.AdvancedSetupPanel
import com.nuvio.app.features.setup.AdvancedSwatches
import com.nuvio.app.features.setup.DeviceSetupLauncher
import com.nuvio.app.features.setup.PlaybackSetupVariant
import com.nuvio.app.features.setup.SetupCards
import com.nuvio.app.features.setup.SetupCheckRow
import com.nuvio.app.features.setup.SetupDownloadPage
import com.nuvio.app.features.setup.SetupFootnote
import com.nuvio.app.features.setup.SetupLanguagePage
import com.nuvio.app.features.setup.SetupLinkRow
import com.nuvio.app.features.setup.SetupMoreToggle
import com.nuvio.app.features.setup.SetupPageValues
import com.nuvio.app.features.setup.SetupParagraph
import com.nuvio.app.features.setup.SetupPlaybackPage
import com.nuvio.app.features.setup.SetupQuestion
import com.nuvio.app.features.setup.SetupSourcesActions
import com.nuvio.app.features.setup.SetupSourcesBody
import com.nuvio.app.features.setup.SetupSourcesMode
import com.nuvio.app.features.setup.SetupSourcesStatus
import com.nuvio.app.features.setup.SetupToggleRow
import com.nuvio.app.features.setup.SetupValueRow
import com.nuvio.app.features.setup.SetupStep
import com.nuvio.app.features.setup.SetupWizardPlan
import com.nuvio.app.features.setup.SourcesRecovery
import com.nuvio.app.features.setup.playbackSetupVariant
import com.nuvio.app.features.setup.setupStepSubtitle
import com.nuvio.app.features.simkl.SimklAuthRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.rememberOfferedTrackers
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import com.nuvio.app.supportsPosterNavigationMotion
import com.nuvio.app.features.tv.TvFrameRate
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The everyday pages of Settings (approved 2027-01-01, `PLAN-simpler-setup-mockup.html`).
 *
 * Three of them are first setup's own pages. Every page shows what people change, then "More options"
 * with the rest; anything technical is under Advanced settings (`ZSettingsAdvanced.kt`). A control
 * that does nothing on a TV is not drawn there.
 */
internal class ZPageScope(
    val values: SetupPageValues,
    val sourcesActions: SetupSourcesActions,
    val live: AdvancedSetupLive,
    val open: (SettingsPage) -> Unit,
    /** Opens "More options" at once: settings search led here, and the row may be inside. */
    val expanded: Boolean,
    val onCollections: () -> Unit,
    val onSwitchProfile: (() -> Unit)?,
) {
    val player: PlayerSettingsUiState get() = live.values.player
    val isTelevision: Boolean get() = values.isTelevision
    val isPhone: Boolean get() = values.isPhone

    /** Controls shared with Device Setup, by name. */
    @Composable
    fun Controls(vararg controls: AdvancedSetupControl) {
        AdvancedPanelBody(
            // Any panel without a body of its own: the list says what is drawn.
            panel = AdvancedSetupPanel.PlayerControls,
            facts = live.facts,
            values = live.values,
            onSocialEnabledChange = {},
            onOpenSettings = open,
            controlsOverride = controls.toList(),
        )
    }

    @Composable
    fun More(content: @Composable () -> Unit) {
        var shown by rememberSaveable { mutableStateOf(expanded) }
        LaunchedEffect(expanded) { if (expanded) shown = true }
        SetupMoreToggle(expanded = shown, onClick = { shown = !shown })
        if (shown) content()
    }

    /** Names what on this page is not the same on the other devices. */
    @Composable
    fun OnlyHere(what: String) {
        SetupFootnote(
            stringResource(
                when {
                    isTelevision -> Res.string.zset_only_tv
                    isPhone -> Res.string.zset_only_phone
                    else -> Res.string.zset_only_computer
                },
                what,
            ),
        )
    }
}

/** Draws [page] if it is one of these. Everything else stays with `SettingsScreen`. */
internal fun LazyListScope.zEverydayPageContent(page: SettingsPage, scope: ZPageScope): Boolean {
    val content: (@Composable ZPageScope.() -> Unit) = when (page) {
        SettingsPage.ContentDiscovery -> { -> ZSourcesPage() }
        SettingsPage.Playback -> { -> ZPlaybackPage() }
        SettingsPage.Downloads -> { -> ZDownloadsPage() }
        SettingsPage.Language -> { -> ZLanguagePage() }
        SettingsPage.Subtitles -> { -> ZSubtitlesPage() }
        SettingsPage.SkippingAndControls -> { -> ZSkippingPage() }
        SettingsPage.Appearance -> { -> ZColourPage() }
        SettingsPage.PosterCustomization -> { -> ZPostersPage() }
        SettingsPage.Homescreen -> { -> ZHomePage() }
        SettingsPage.MetaScreen -> { -> ZFilmPage() }
        SettingsPage.Streams -> { -> ZSourceListPage() }
        SettingsPage.Integrations -> { -> ZServicesPage() }
        SettingsPage.Account -> { -> ZAccountPage() }
        SettingsPage.ThisDevice -> { -> ZThisDevicePage() }
        else -> return false
    }
    item(key = "z-page") {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) { scope.content() }
    }
    return true
}

/** Rows in one card, with a line between them. Rows that do not apply are simply not listed. */
@Composable
internal fun ZRows(vararg rows: (@Composable () -> Unit)?) {
    val shown = rows.filterNotNull()
    if (shown.isEmpty()) return
    SettingsGroup(isTablet = false) {
        shown.forEachIndexed { index, row ->
            if (index > 0) SettingsGroupDivider(isTablet = false)
            row()
        }
    }
}

/** A row that shows its answer and opens the list to pick another. */
@Composable
internal fun <T> ZPick(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    detail: String? = null,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    SetupValueRow(title = title, detail = detail, value = label(selected), onClick = { open = true })
    if (open) {
        IosEnumSelectionDialog(
            title = title,
            options = options,
            selected = selected,
            label = label,
            onSelect = {
                onSelect(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
internal fun ZNavRow(title: String, description: String? = null, onClick: () -> Unit) {
    SettingsNavigationRow(title = title, description = description, isTablet = false, onClick = onClick)
}

// --- watching ----------------------------------------------------------------------------------

@Composable
private fun ZPageScope.ZSourcesPage() {
    val mode = values.sources.mode
    when {
        mode == SetupSourcesMode.Choice && values.sourceReady -> {
            val ours = values.sources.configuredName == null && values.sourcesStatus == SetupSourcesStatus.Recommended
            SetupCheckRow(
                title = if (ours) {
                    stringResource(Res.string.zsetup_sources_ready_name)
                } else {
                    values.sources.configuredName ?: values.existingSourceName.orEmpty()
                },
                detail = if (ours) stringResource(Res.string.zsetup_sources_ready_detail) else null,
            )
            values.sources.recovery?.let { SourcesRecovery(it) }
            SetupCards {
                SetupLinkRow(stringResource(Res.string.zset_sources_other_torbox)) { sourcesActions.onChoose(SetupSourcesMode.Change) }
                SetupLinkRow(stringResource(Res.string.zset_sources_add)) { sourcesActions.onChoose(SetupSourcesMode.Manual) }
                SetupLinkRow(stringResource(Res.string.zset_all_addons)) { open(SettingsPage.Addons) }
            }
        }
        mode == SetupSourcesMode.Choice -> {
            SetupSourcesBody(values, sourcesActions)
            SetupLinkRow(stringResource(Res.string.zset_all_addons)) { open(SettingsPage.Addons) }
        }
        else -> {
            // The line says what to do, such as the address a TV's code is entered at.
            setupStepSubtitle(SetupStep.Sources, values, SetupWizardPlan(isPhone = values.isPhone))?.let { SetupParagraph(it) }
            SetupSourcesBody(values, sourcesActions)
        }
    }
}

@Composable
private fun ZPageScope.ZPlaybackPage() {
    SetupPlaybackPage(values)
    if (playbackSetupVariant(values.playbackMode.name) == PlaybackSetupVariant.None) {
        if (expanded) SetupFootnote(stringResource(Res.string.settings_playback_classic_only))
    } else {
        OnlyHere(stringResource(Res.string.zset_what_picture))
        More {
            val strict = when (values.dynamicRangePolicy) {
                DynamicRangePolicy.REQUIRE_HDR, DynamicRangePolicy.REQUIRE_DOLBY_VISION -> values.dynamicRangePolicy
                else -> DynamicRangePolicy.ANY
            }
            SetupQuestion(
                title = stringResource(Res.string.zset_strict_title),
                detail = stringResource(
                    if (strict == DynamicRangePolicy.ANY) Res.string.zset_strict_any_detail else Res.string.zset_strict_detail,
                ),
            ) {
                NuvioSegmentedChoice(
                    segments = listOf(
                        NuvioSegment(stringResource(Res.string.zset_strict_any), DynamicRangePolicy.ANY),
                        NuvioSegment(stringResource(Res.string.zset_strict_hdr), DynamicRangePolicy.REQUIRE_HDR),
                        NuvioSegment(stringResource(Res.string.zset_strict_dv), DynamicRangePolicy.REQUIRE_DOLBY_VISION),
                    ),
                    selected = strict,
                    onSelected = { if (it != strict) PlayerSettingsRepository.setPlaybackDynamicRangePolicy(it) },
                )
            }
            val sound = player.playbackAudioPreference
            SetupQuestion(
                title = stringResource(Res.string.zset_sound_question),
                detail = stringResource(Res.string.settings_playback_audio_preference_description),
            ) {
                NuvioSegmentedChoice(
                    segments = listOf(
                        NuvioSegment(stringResource(Res.string.zset_auto), AudioPreference.ANY),
                        NuvioSegment(stringResource(Res.string.advanced_setup_audio_surround), AudioPreference.PREFER_SURROUND),
                        NuvioSegment(stringResource(Res.string.advanced_setup_audio_lossless), AudioPreference.PREFER_LOSSLESS),
                        NuvioSegment(stringResource(Res.string.advanced_setup_audio_immersive), AudioPreference.PREFER_IMMERSIVE),
                    ),
                    selected = if (sound == AudioPreference.REQUIRE_LOSSLESS) AudioPreference.PREFER_LOSSLESS else sound,
                    onSelected = PlayerSettingsRepository::setPlaybackAudioPreference,
                    compact = true,
                )
            }
            if (sound == AudioPreference.PREFER_LOSSLESS || sound == AudioPreference.REQUIRE_LOSSLESS) {
                SetupToggleRow(
                    title = stringResource(Res.string.zset_lossless_only),
                    description = stringResource(Res.string.zset_strict_detail),
                    checked = sound == AudioPreference.REQUIRE_LOSSLESS,
                    onCheckedChange = {
                        PlayerSettingsRepository.setPlaybackAudioPreference(
                            if (it) AudioPreference.REQUIRE_LOSSLESS else AudioPreference.PREFER_LOSSLESS,
                        )
                    },
                )
            }
            Controls(AdvancedSetupControl.CodecPreference, AdvancedSetupControl.PreferEmbeddedSubtitles)
        }
    }
    SetupLinkRow(stringResource(Res.string.zset_source_list)) { open(SettingsPage.Streams) }
}

@Composable
private fun ZPageScope.ZDownloadsPage() {
    // The download store starts its engine when it loads, so only this page asks for it.
    LaunchedEffect(Unit) { DownloadsRepository.ensureLoaded() }
    val policy = values.downloadPolicy
    val openFailed = stringResource(Res.string.downloads_open_directory_failed)
    SetupDownloadPage(values)
    More {
        if (values.downloadMode == DownloadMode.AUTOMATIC) {
            ZPick(
                title = stringResource(Res.string.zset_download_missing),
                options = DownloadResolutionFallback.entries,
                selected = policy.resolutionFallback,
                label = { downloadFallbackLabel(it) },
                onSelect = { choice -> DownloadPolicyRepository.update { it.copy(resolutionFallback = choice) } },
            )
        }
        if (values.downloadMode != DownloadMode.MANUAL) {
            ZPick(
                title = stringResource(Res.string.download_pref_pick_rule),
                options = DownloadPickRule.entries,
                selected = policy.pickRule,
                label = { downloadPickRuleLabel(it) },
                onSelect = { choice -> DownloadPolicyRepository.update { it.copy(pickRule = choice) } },
            )
            ZPick(
                title = stringResource(Res.string.download_pref_range),
                options = DownloadRange.entries,
                selected = policy.range,
                label = { downloadRangeLabel(it) },
                onSelect = { choice -> DownloadPolicyRepository.update { it.copy(range = choice) } },
            )
        }
        // iOS hands the transfers to the system, which decides both.
        if (!isIos) {
            Controls(AdvancedSetupControl.DownloadsAtOnce)
            SetupLinkRow(stringResource(Res.string.downloads_settings_open_folder)) {
                if (!DownloadsPlatformDownloader.openDownloadsDirectory()) NuvioToastController.show(openFailed)
            }
        }
    }
    if (isPhone) {
        OnlyHere(stringResource(if (isIos) Res.string.zset_what_mobile_data else Res.string.zset_what_downloads_phone))
    } else {
        OnlyHere(stringResource(Res.string.zset_what_downloads))
    }
}

@Composable
private fun ZPageScope.ZLanguagePage() {
    SetupLanguagePage(values)
    val language by remember { ThemeSettingsRepository.selectedAppLanguage }.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    var restart by remember { mutableStateOf(false) }
    val direction = LocalLayoutDirection.current
    SetupValueRow(
        title = stringResource(Res.string.zset_app_language),
        detail = stringResource(Res.string.zset_app_language_detail),
        value = stringResource(language.labelRes),
        onClick = { picking = true },
    )
    if (picking) {
        AppearanceLanguageBottomSheet(
            selectedLanguage = language,
            onLanguageSelected = {
                ThemeSettingsRepository.setAppLanguage(it)
                picking = false
                val next = if (it.isRightToLeft()) LayoutDirection.Rtl else LayoutDirection.Ltr
                if (isIos && next != direction) restart = true
            },
            onDismiss = { picking = false },
        )
    }
    NuvioStatusModal(
        title = stringResource(Res.string.settings_appearance_app_language_restart_title),
        message = stringResource(Res.string.settings_appearance_app_language_restart_message),
        isVisible = restart,
        onConfirm = { restart = false },
    )
}

@Composable
private fun ZPageScope.ZSubtitlesPage() {
    val style = player.subtitleStyle
    if (player.externalPlayerEnabled) SetupFootnote(stringResource(Res.string.zset_external_subtitles))
    Controls(AdvancedSetupControl.SubtitleSize)
    SetupQuestion(title = stringResource(Res.string.zset_sub_colour)) {
        AdvancedSwatches(
            colors = SubtitleColorSwatches,
            selected = style.textColor.copy(alpha = 1f),
            onSelected = { color ->
                // Picking a colour keeps how see-through the text is, unless it was invisible.
                val alpha = style.textColor.alpha.takeIf { it > 0f } ?: 1f
                PlayerSettingsRepository.setSubtitleStyle(style.copy(textColor = color.copy(alpha = alpha)))
            },
        )
    }
    SetupQuestion(title = stringResource(Res.string.zset_sub_background)) {
        AdvancedSwatches(
            colors = SubtitleBackgroundColorSwatches,
            selected = if (style.backgroundColor.alpha == 0f) {
                Color.Transparent
            } else {
                // The opacity is set below, so a swatch stays picked when only that was changed.
                SubtitleBackgroundColorSwatches.firstOrNull {
                    it.alpha > 0f && it.copy(alpha = 1f) == style.backgroundColor.copy(alpha = 1f)
                } ?: style.backgroundColor
            },
            onSelected = { PlayerSettingsRepository.setSubtitleStyle(style.copy(backgroundColor = it)) },
        )
    }
    Controls(AdvancedSetupControl.SubtitleAutoSync)
    More {
        SubtitleAppearanceSettings(
            style = style,
            isTablet = false,
            enabled = !player.externalPlayerEnabled,
            onStyleChanged = PlayerSettingsRepository::setSubtitleStyle,
            moreOnly = true,
        )
        if (live.facts.subtitleAutoSync) {
            Controls(AdvancedSetupControl.SubtitleAudioSync, AdvancedSetupControl.SubtitleSyncWait)
        }
    }
    if (isTelevision) OnlyHere(stringResource(Res.string.zset_what_size))
}

@Composable
private fun ZPageScope.ZSkippingPage() {
    Controls(
        AdvancedSetupControl.SkipIntro,
        AdvancedSetupControl.AutoSkipSegments,
        AdvancedSetupControl.AutoPlayNextEpisode,
    )
    More {
        if (isPhone) ZTouchRows(player)
        ZNextEpisodeRows(player)
        ZRows(
            { StillWatchingRows(player, isTablet = false) },
        )
        Controls(AdvancedSetupControl.PauseOverlay, AdvancedSetupControl.LoadingOverlay, AdvancedSetupControl.ContentWarnings)
        ZRows(
            if (isDesktop) {
                {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.playback_show_loading_status),
                        description = stringResource(Res.string.playback_show_loading_status_sub),
                        checked = player.showPlayerLoadingStatus,
                        isTablet = false,
                        onCheckedChange = PlayerSettingsRepository::setShowPlayerLoadingStatus,
                    )
                }
            } else {
                null
            },
        )
        if (!isDesktop) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_playback_exo_chapters),
                description = stringResource(Res.string.settings_playback_exo_chapters_description),
                checked = player.androidExoChaptersEnabled,
                onCheckedChange = PlayerSettingsRepository::setAndroidExoChaptersEnabled,
            )
            if (player.androidExoChaptersEnabled) {
                SetupToggleRow(
                    title = stringResource(Res.string.settings_playback_chapter_title),
                    description = stringResource(Res.string.settings_playback_chapter_title_description),
                    checked = player.chapterTitleEnabled,
                    onCheckedChange = PlayerSettingsRepository::setChapterTitleEnabled,
                )
            }
        }
        // ExoPlayer's own sound path: only Android has it.
        if (!isIos && !isDesktop) {
            SetupQuestion(
                title = stringResource(Res.string.settings_playback_night_mode),
                detail = stringResource(Res.string.settings_playback_night_mode_description),
            ) {
                NuvioSegmentedChoice(
                    segments = NightMode.entries.map { NuvioSegment(nightModeLabel(it), it) },
                    selected = player.nightMode,
                    onSelected = PlayerSettingsRepository::setNightMode,
                    compact = true,
                )
            }
        }
    }
    if (isPhone) OnlyHere(stringResource(Res.string.zset_what_touch))
}

@Composable
private fun ZTouchRows(player: PlayerSettingsUiState) {
    var pickingSpeed by remember { mutableStateOf(false) }
    val ours = !player.externalPlayerEnabled
    SettingsSection(title = stringResource(Res.string.zset_touch), isTablet = false) {
        ZRows(
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_touch_gestures),
                    description = stringResource(Res.string.settings_playback_touch_gestures_description),
                    checked = player.touchGesturesEnabled,
                    enabled = ours,
                    isTablet = false,
                    onCheckedChange = PlayerSettingsRepository::setTouchGesturesEnabled,
                )
            },
            { RememberBrightnessRow(player, isTablet = false) },
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_hold_to_speed),
                    description = stringResource(Res.string.settings_playback_hold_to_speed_description),
                    checked = player.holdToSpeedEnabled,
                    enabled = ours,
                    isTablet = false,
                    onCheckedChange = PlayerSettingsRepository::setHoldToSpeedEnabled,
                )
            },
            if (player.holdToSpeedEnabled && ours) {
                {
                    ZNavRow(
                        stringResource(Res.string.settings_playback_hold_speed),
                        formatPlaybackSpeedLabel(player.holdToSpeedValue),
                    ) { pickingSpeed = true }
                }
            } else {
                null
            },
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_legacy_layout),
                    description = stringResource(Res.string.settings_playback_legacy_layout_description),
                    checked = player.useLegacyPlayerLayout,
                    isTablet = false,
                    onCheckedChange = PlayerSettingsRepository::setUseLegacyPlayerLayout,
                )
            },
        )
    }
    if (pickingSpeed) {
        HoldToSpeedValueDialog(
            selectedSpeed = player.holdToSpeedValue,
            onSpeedSelected = {
                PlayerSettingsRepository.setHoldToSpeedValue(it)
                pickingSpeed = false
            },
            onDismiss = { pickingSpeed = false },
        )
    }
}

/** When the next episode is offered, where the episode's own credits are not known. */
@Composable
private fun ZNextEpisodeRows(player: PlayerSettingsUiState) {
    val mode = player.nextEpisodeThresholdMode
    SetupQuestion(
        title = stringResource(Res.string.zset_offer_next),
        detail = stringResource(Res.string.zset_offer_detail),
    ) {
        NuvioSegmentedChoice(
            segments = listOf(
                NuvioSegment(stringResource(Res.string.zset_offer_time), NextEpisodeThresholdMode.MINUTES_BEFORE_END),
                NuvioSegment(stringResource(Res.string.zset_offer_percent), NextEpisodeThresholdMode.PERCENTAGE),
            ),
            selected = mode,
            onSelected = PlayerSettingsRepository::setNextEpisodeThresholdMode,
        )
    }
    // Half steps, on a slider of whole numbers. The range covers what setup used to offer too.
    val halves: (Float) -> Int = { (it * 2).roundToInt() }
    SettingsGroup(isTablet = false) {
        if (mode == NextEpisodeThresholdMode.PERCENTAGE) {
            SettingsSliderRow(
                title = stringResource(Res.string.zset_offer_percent_row),
                value = halves(player.nextEpisodeThresholdPercent).coerceIn(180, 200),
                valueText = { stringResource(Res.string.settings_playback_threshold_percentage_value, formatStep(it / 2f)) },
                valueRange = 180..200,
                step = 1,
                isTablet = false,
                onValueChange = { PlayerSettingsRepository.setNextEpisodeThresholdPercent(it / 2f) },
            )
        } else {
            SettingsSliderRow(
                title = stringResource(Res.string.zset_offer_time_row),
                value = halves(player.nextEpisodeThresholdMinutesBeforeEnd).coerceIn(0, 10),
                valueText = { stringResource(Res.string.settings_playback_minutes_value, formatStep(it / 2f)) },
                valueRange = 0..10,
                step = 1,
                isTablet = false,
                onValueChange = { PlayerSettingsRepository.setNextEpisodeThresholdMinutesBeforeEnd(it / 2f) },
            )
        }
    }
}

// --- look --------------------------------------------------------------------------------------

@Composable
private fun ZPageScope.ZColourPage() {
    AdvancedPanelBody(
        panel = AdvancedSetupPanel.ThemePalette,
        facts = live.facts,
        values = live.values,
        onSocialEnabledChange = {},
    )
}

@Composable
private fun ZPageScope.ZPostersPage() {
    if (isTelevision) SetupParagraph(stringResource(Res.string.zset_posters_tv))
    Controls(AdvancedSetupControl.LandscapePosters, AdvancedSetupControl.PosterWidth, AdvancedSetupControl.PosterCorners)
    SetupToggleRow(
        title = stringResource(Res.string.zset_titles_under),
        checked = !live.values.hidePosterLabels,
        onCheckedChange = { com.nuvio.app.core.ui.PosterCardStyleRepository.setHideLabelsEnabled(!it) },
    )
    More {
        Controls(AdvancedSetupControl.CardDepth, AdvancedSetupControl.CardDepthPreset)
        TextButton(onClick = com.nuvio.app.core.ui.PosterCardStyleRepository::resetToDefaults) {
            Text(stringResource(Res.string.zset_reset))
        }
    }
}

@Composable
private fun ZPageScope.ZHomePage() {
    val home by remember { HomeCatalogSettingsRepository.uiState }.collectAsStateWithLifecycle()
    val watching by remember {
        ContinueWatchingPreferencesRepository.ensureLoaded()
        ContinueWatchingPreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    // Home on a TV has one layout of its own: no banner, and one kind of Continue Watching card.
    if (!isTelevision) Controls(AdvancedSetupControl.HeroSection)
    Controls(AdvancedSetupControl.ContinueWatchingVisible)
    if (!isTelevision) Controls(AdvancedSetupControl.ContinueWatchingStyle)
    SetupLinkRow(stringResource(Res.string.zset_rows)) { open(SettingsPage.HomeRows) }
    More {
        Controls(AdvancedSetupControl.EpisodeThumbnails)
        if (!isTelevision && watching.useEpisodeThumbnails) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_continue_watching_blur_next_up_title),
                description = stringResource(Res.string.settings_continue_watching_blur_next_up_description),
                checked = watching.blurNextUp,
                onCheckedChange = ContinueWatchingPreferencesRepository::setBlurNextUp,
            )
        }
        SetupToggleRow(
            title = stringResource(Res.string.layout_hide_unreleased),
            description = stringResource(Res.string.layout_hide_unreleased_sub),
            checked = home.hideUnreleasedContent,
            onCheckedChange = HomeCatalogSettingsRepository::setHideUnreleasedContent,
        )
        SetupToggleRow(
            title = stringResource(Res.string.layout_catalog_type),
            description = stringResource(Res.string.layout_catalog_type_sub),
            checked = home.showCatalogType,
            onCheckedChange = HomeCatalogSettingsRepository::setShowCatalogType,
        )
        SetupCards {
            SetupLinkRow(stringResource(Res.string.zset_cw_rules)) { open(SettingsPage.ContinueWatching) }
            SetupLinkRow(stringResource(Res.string.collections_header), onClick = onCollections)
        }
    }
}

@Composable
private fun ZPageScope.ZFilmPage() {
    val page by remember { MetaScreenSettingsRepository.uiState }.collectAsStateWithLifecycle()
    Controls(
        AdvancedSetupControl.DetailBackground,
        AdvancedSetupControl.EpisodeCardStyle,
        AdvancedSetupControl.OverallRatings,
        AdvancedSetupControl.EpisodeRatings,
        AdvancedSetupControl.BlurUnwatchedEpisodes,
    )
    SetupLinkRow(stringResource(Res.string.zset_parts)) { open(SettingsPage.PageParts) }
    More {
        SetupToggleRow(
            title = stringResource(Res.string.zset_tmdb_extras),
            description = stringResource(Res.string.zset_tmdb_extras_detail),
            checked = live.values.tmdbEnabled,
            onCheckedChange = TmdbSettingsRepository::setEnabled,
        )
        if (AppFeaturePolicy.heroTrailerPlaybackSupported && AppFeaturePolicy.trailerPlaybackMode == TrailerPlaybackMode.IN_APP) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_meta_hero_trailer_playback),
                description = stringResource(
                    if (AppFeaturePolicy.youTubeTrailerPlaybackEnabled) {
                        Res.string.settings_meta_hero_trailer_playback_description
                    } else {
                        Res.string.settings_meta_hero_trailer_playback_description_direct_only
                    },
                ),
                checked = page.heroTrailerPlayback,
                onCheckedChange = MetaScreenSettingsRepository::setHeroTrailerPlayback,
            )
        }
        if (supportsPosterNavigationMotion) {
            SetupToggleRow(
                title = stringResource(Res.string.settings_meta_poster_transition),
                description = stringResource(Res.string.settings_meta_poster_transition_description),
                checked = page.posterTransitionEnabled,
                onCheckedChange = MetaScreenSettingsRepository::setPosterTransitionEnabled,
            )
        }
        Controls(AdvancedSetupControl.DetailTabLayout, AdvancedSetupControl.RandomEpisode)
    }
}

@Composable
private fun ZPageScope.ZSourceListPage() {
    // A TV draws the list beside the film, where there is no background to choose.
    if (!isTelevision) Controls(AdvancedSetupControl.SourceBackground)
    Controls(
        AdvancedSetupControl.SourceSizeBadges,
        AdvancedSetupControl.SourceBadgePlacement,
        AdvancedSetupControl.SourceAddonLogo,
    )
    SetupLinkRow(stringResource(Res.string.zset_badges)) { open(SettingsPage.PostersAndBadges) }
}

// --- you ---------------------------------------------------------------------------------------

@Composable
private fun ZPageScope.ZServicesPage() {
    val offered = rememberOfferedTrackers()
    val trakt by remember { TraktAuthRepository.isAuthenticated }.collectAsStateWithLifecycle()
    val simkl by remember { SimklAuthRepository.isAuthenticated }.collectAsStateWithLifecycle()
    val mdbList by remember { MdbListTracker.isAuthenticated }.collectAsStateWithLifecycle()
    if (offered.isNotEmpty()) {
        SettingsSection(title = stringResource(Res.string.zset_history_group), isTablet = false) {
            ZRows(
                *TrackingProviderId.entries.filter { it in offered }.map<TrackingProviderId, @Composable () -> Unit> { provider ->
                    {
                        val connected = when (provider) {
                            TrackingProviderId.TRAKT -> trakt
                            TrackingProviderId.SIMKL -> simkl
                            TrackingProviderId.MDBLIST -> mdbList
                        }
                        ZNavRow(
                            provider.displayName,
                            stringResource(if (connected) Res.string.zset_connected else Res.string.zset_connect),
                        ) { open(SettingsPage.TraktAuthentication) }
                    }
                }.toTypedArray(),
            )
        }
    }
    SettingsSection(title = stringResource(Res.string.zset_ratings_group), isTablet = false) {
        ZRows(
            {
                ZNavRow(
                    stringResource(Res.string.compose_settings_page_mdblist_ratings),
                    stringResource(Res.string.settings_integrations_mdblist_description),
                ) { open(SettingsPage.MdbListRatings) }
            },
        )
    }
    SettingsSection(title = stringResource(Res.string.zset_own_films_group), isTablet = false) {
        ZRows(
            {
                ZNavRow(
                    stringResource(Res.string.compose_settings_page_media_servers),
                    stringResource(Res.string.settings_content_discovery_media_servers_description),
                ) { open(SettingsPage.MediaServers) }
            },
        )
    }
}

@Composable
private fun ZPageScope.ZAccountPage() {
    val profiles by remember { ProfileRepository.state }.collectAsStateWithLifecycle()
    ZRows(
        onSwitchProfile?.let { switch ->
            {
                ZNavRow(
                    stringResource(Res.string.zset_switch_profile),
                    stringResource(Res.string.compose_settings_root_switch_profile_description),
                    onClick = switch,
                )
            }
        },
        {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_advanced_remember_last_profile),
                description = stringResource(Res.string.settings_advanced_remember_last_profile_description),
                checked = profiles.rememberLastProfileEnabled,
                isTablet = false,
                onCheckedChange = ProfileRepository::setRememberLastProfileEnabled,
            )
        },
    )
    var showDelete by rememberSaveable { mutableStateOf(expanded) }
    AccountSettingsBody(
        isTablet = false,
        showDelete = showDelete,
        beforeDelete = { SetupMoreToggle(expanded = showDelete, onClick = { showDelete = !showDelete }) },
    )
}

// --- app ---------------------------------------------------------------------------------------

@Composable
private fun ZPageScope.ZThisDevicePage() {
    SetupParagraph(
        stringResource(
            when {
                isTelevision -> Res.string.zset_device_intro_tv
                isPhone -> Res.string.zset_device_intro_phone
                else -> Res.string.zset_device_intro_computer
            },
        ),
    )
    var zoomOpen by rememberSaveable { mutableStateOf(false) }
    val zoom by remember { ThemeSettingsRepository.desktopUiZoom }.collectAsStateWithLifecycle()
    ZRows(
        if (isDesktop) {
            {
                ZNavRow(
                    stringResource(Res.string.settings_appearance_desktop_ui_zoom),
                    zoom.label + "  ·  " + stringResource(Res.string.settings_appearance_desktop_ui_zoom_shortcut),
                ) { zoomOpen = true }
            }
        } else {
            null
        },
        { ZNavRow(stringResource(Res.string.zset_device_picture), stringResource(SettingsPage.Playback.titleRes)) { open(SettingsPage.Playback) } },
        if (isTelevision && TvFrameRate.available) {
            {
                SettingsSwitchRow(
                    title = stringResource(Res.string.ztv_frame_rate),
                    description = stringResource(Res.string.ztv_frame_rate_line),
                    checked = TvFrameRate.enabled,
                    isTablet = false,
                    onCheckedChange = TvFrameRate::set,
                )
            }
        } else {
            null
        },
        if (isTelevision) {
            { ZNavRow(stringResource(Res.string.settings_playback_subtitle_size), stringResource(SettingsPage.Subtitles.titleRes)) { open(SettingsPage.Subtitles) } }
        } else {
            null
        },
        if (AppFeaturePolicy.downloadsEnabled && (isPhone || !isIos)) {
            {
                ZNavRow(
                    stringResource(if (isPhone) Res.string.download_pref_mobile_data else Res.string.download_pref_concurrency),
                    stringResource(SettingsPage.Downloads.titleRes),
                ) { open(SettingsPage.Downloads) }
            }
        } else {
            null
        },
        if (isPhone) {
            { ZNavRow(stringResource(Res.string.zset_device_touch), stringResource(SettingsPage.SkippingAndControls.titleRes)) { open(SettingsPage.SkippingAndControls) } }
        } else {
            null
        },
        if (!isTelevision && zNavigationPageAvailable()) {
            { ZNavRow(stringResource(Res.string.zset_menu), stringResource(zNavigationDescription())) { open(SettingsPage.Navigation) } }
        } else {
            null
        },
        if (isDesktop) {
            {
                ZNavRow(
                    stringResource(Res.string.compose_settings_page_hover_preview),
                    stringResource(Res.string.settings_appearance_hover_preview_description),
                ) { open(SettingsPage.HoverPreview) }
            }
        } else {
            null
        },
        if (isPhone && AppFeaturePolicy.notificationsEnabled) {
            {
                ZNavRow(
                    stringResource(SettingsPage.Notifications.titleRes),
                    stringResource(Res.string.compose_settings_root_notifications_description),
                ) { open(SettingsPage.Notifications) }
            }
        } else {
            null
        },
        PlatformSettingsExtensions.startupRows?.let { rows -> { rows(false) } },
        { ZRecentSearchesRow() },
        if (isPhone) {
            {
                val shake by ProblemReports.shakeEnabled.collectAsStateWithLifecycle()
                SettingsSwitchRow(
                    title = stringResource(Res.string.report_shake_setting),
                    description = stringResource(Res.string.report_shake_setting_description),
                    checked = shake,
                    isTablet = false,
                    onCheckedChange = ProblemReports::setShakeEnabled,
                )
            }
        } else {
            null
        },
    )
    // Device Setup on demand (2026-10-24): the same questions, one after another.
    SetupLinkRow(stringResource(Res.string.zset_device_all)) { DeviceSetupLauncher.open() }
    if (zoomOpen) {
        DesktopUiZoomBottomSheet(
            selectedZoom = zoom,
            onZoomSelected = {
                ThemeSettingsRepository.setDesktopUiZoom(it)
                zoomOpen = false
            },
            onDismiss = { zoomOpen = false },
        )
    }
}

/** Recent searches are kept on the device they were made on. */
@Composable
private fun ZRecentSearchesRow() {
    val enabled by remember {
        SearchHistoryRepository.ensureLoaded()
        SearchHistoryRepository.enabled
    }.collectAsStateWithLifecycle()
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_content_discovery_recent_searches),
        description = stringResource(Res.string.settings_content_discovery_recent_searches_description),
        checked = enabled,
        isTablet = false,
        onCheckedChange = SearchHistoryRepository::setEnabled,
    )
}
