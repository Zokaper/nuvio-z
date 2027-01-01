package com.nuvio.app.features.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.language.AudioLanguageOption
import com.nuvio.app.core.language.LanguagePreferences
import com.nuvio.app.core.language.OtherLanguageAudio
import com.nuvio.app.core.language.SubtitleKind
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.NuvioChoiceCard
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioRemoteStart
import com.nuvio.app.features.downloads.DownloadMobileDataRule
import com.nuvio.app.features.downloads.DownloadMode
import com.nuvio.app.features.downloads.DownloadModeCard
import com.nuvio.app.features.downloads.DownloadModeOrder
import com.nuvio.app.features.downloads.DownloadPolicy
import com.nuvio.app.features.downloads.DownloadPolicyRepository
import com.nuvio.app.features.downloads.DownloadResolutionPreference
import com.nuvio.app.features.downloads.DownloadSizeLevel
import com.nuvio.app.features.downloads.DownloadSizeLevels
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.downloadMobileDataLabel
import com.nuvio.app.features.downloads.downloadModeName
import com.nuvio.app.features.downloads.downloadResolutionLabel
import com.nuvio.app.features.downloads.downloadSizeFigure
import com.nuvio.app.features.downloads.downloadSizeLevelLabel
import com.nuvio.app.features.language.LanguagePreferencesRepository
import com.nuvio.app.features.downloads.DynamicRangePolicy
import com.nuvio.app.features.playback.LanguageStrictness
import com.nuvio.app.features.playback.PlaybackHdrEverydayChoices
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.playback.PlaybackModeCard
import com.nuvio.app.features.playback.PlaybackModeOrder
import com.nuvio.app.features.playback.PlaybackQualityLimitOrder
import com.nuvio.app.features.playback.playbackDynamicRangeDetail
import com.nuvio.app.features.playback.playbackModeName
import com.nuvio.app.features.playback.playbackQualityLimitShortName
import com.nuvio.app.features.player.AvailableLanguageOptions
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.settings.LanguageSelectionDialog
import com.nuvio.app.features.settings.LanguageSelectionOption
import com.nuvio.app.features.settings.myLanguageName
import com.nuvio.app.features.social.SocialIdentityBody
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * First setup's pages (simpler setup, 2027-01-01; approved as `PLAN-simpler-setup-mockup.html`).
 *
 * Each page is one question a person would ask, with the few extras that question needs under it.
 * Every control writes through the same setter Settings uses, the moment it is pressed. Nothing here
 * reads a repository for what it shows: that arrives in [SetupPageValues], so a page can be drawn
 * without the app around it.
 */
internal data class SetupPageValues(
    val playbackMode: PlaybackMode = PlaybackMode.Default,
    val qualityCeilingMbps: Int = 0,
    val dynamicRangePolicy: DynamicRangePolicy = DynamicRangePolicy.ANY,
    val languageStrictness: LanguageStrictness = LanguageStrictness.PREFER,
    val downloadMode: DownloadMode = DownloadMode.MANUAL,
    val downloadPolicy: DownloadPolicy = DownloadPolicy(),
    val mobileDataRule: DownloadMobileDataRule = DownloadMobileDataRule.WIFI_ONLY,
    val languages: LanguagePreferences = LanguagePreferences(),
    val social: SetupSocialValues = SetupSocialValues(),
    val sources: SetupSourcesState = SetupSourcesState(),
    val sourcesStatus: SetupSourcesStatus = SetupSourcesStatus.None,
    /** The working source that is already installed, by its own name. */
    val existingSourceName: String? = null,
    val selectedTheme: AppTheme,
    val amoledEnabled: Boolean = false,
    val isPhone: Boolean = true,
    val isTelevision: Boolean = false,
) {
    /** Something can play: a source that works now, or one set up during this visit. */
    val sourceReady: Boolean
        get() = sources.configuredName != null ||
            sourcesStatus == SetupSourcesStatus.Recommended ||
            sourcesStatus == SetupSourcesStatus.Custom

    /** Nothing can play. Not while an add-on is still loading: that would be a verdict that changes. */
    val sourceMissing: Boolean
        get() = !sourceReady && sourcesStatus != SetupSourcesStatus.Checking
}

internal data class SetupSocialValues(
    /** Null until it has been answered, here or earlier. */
    val answer: Boolean? = null,
    /** This profile's handle, once it has one. */
    val handle: String? = null,
    /** It is on, and there is no handle yet. */
    val needsHandle: Boolean = false,
    val signedIn: Boolean = true,
    /** Whether this account already uses Social could not be checked. */
    val unknown: Boolean = false,
    val draft: String = "",
    val busy: Boolean = false,
    val message: String? = null,
)

// --- playback mode -----------------------------------------------------------------------------

@Composable
internal fun SetupPlaybackPage(values: SetupPageValues) {
    SetupChoices {
        PlaybackModeOrder.forEach { mode ->
            PlaybackModeCard(
                mode = mode,
                isSelected = mode == values.playbackMode,
                onClick = { PlayerSettingsRepository.setPlaybackMode(mode) },
                enabled = mode.isSelectable,
                brief = true,
            )
        }
    }
    SetupPictureQuestions(values)
}

/** The quality limit and HDR, for the modes that pick a file. The rest is in Settings. */
@Composable
private fun SetupPictureQuestions(values: SetupPageValues) {
    val variant = playbackSetupVariant(values.playbackMode.name)
    if (variant == PlaybackSetupVariant.None) return
    // A stored limit need not be one of the steps; the nearest one is shown rather than none.
    val limit = PlaybackQualityLimitOrder.minByOrNull { abs(it - values.qualityCeilingMbps) } ?: 0
    SetupQuestion(
        title = stringResource(Res.string.zsetup_limit_title),
        detail = when {
            limit > 0 -> stringResource(Res.string.zsetup_limit_rate, downloadSizeFigure(gigabytesPerHour(limit)))
            variant == PlaybackSetupVariant.AutomaticBand -> stringResource(Res.string.zsetup_limit_auto_instant)
            else -> stringResource(Res.string.zsetup_limit_auto_streamlined)
        },
    ) {
        NuvioSegmentedChoice(
            segments = PlaybackQualityLimitOrder.map { NuvioSegment(playbackQualityLimitShortName(it), it) },
            selected = limit,
            onSelected = PlayerSettingsRepository::setPlaybackQualityCeilingMbps,
            compact = true,
        )
    }
    SetupQuestion(
        title = stringResource(Res.string.setup_playback_hdr_title),
        detail = when (values.dynamicRangePolicy) {
            DynamicRangePolicy.ANY -> stringResource(Res.string.zsetup_hdr_auto_detail)
            DynamicRangePolicy.AVOID_HDR -> stringResource(Res.string.zsetup_hdr_avoid_detail)
            DynamicRangePolicy.PREFER_HDR -> stringResource(Res.string.zsetup_hdr_prefer_detail)
            // A strict rule, set in Settings: none of the three is it, and the line says what it is.
            else -> playbackDynamicRangeDetail(values.dynamicRangePolicy)
        },
    ) {
        NuvioSegmentedChoice(
            segments = PlaybackHdrEverydayChoices.map { policy ->
                NuvioSegment(
                    stringResource(
                        when (policy) {
                            DynamicRangePolicy.AVOID_HDR -> Res.string.zsetup_hdr_avoid
                            DynamicRangePolicy.PREFER_HDR -> Res.string.zsetup_hdr_prefer
                            else -> Res.string.zsetup_hdr_auto
                        },
                    ),
                    policy,
                )
            },
            selected = values.dynamicRangePolicy.takeIf { it in PlaybackHdrEverydayChoices },
            onSelected = PlayerSettingsRepository::setPlaybackDynamicRangePolicy,
        )
    }
}

/** Mb/s as GB an hour, to the half below 10 and whole above: "about 4.5", "about 16". */
private fun gigabytesPerHour(mbps: Int): Double {
    val exact = mbps * 0.45
    return if (exact < 10) kotlin.math.round(exact * 2) / 2 else kotlin.math.round(exact)
}

// --- downloads ---------------------------------------------------------------------------------

@Composable
internal fun SetupDownloadPage(values: SetupPageValues) {
    val policy = values.downloadPolicy
    SetupChoices {
        DownloadModeOrder.forEach { mode ->
            DownloadModeCard(
                mode = mode,
                isSelected = mode == values.downloadMode,
                onClick = { DownloadPolicyRepository.setMode(mode) },
                brief = true,
            )
        }
    }
    if (values.downloadMode == DownloadMode.AUTOMATIC) {
        SetupQuestion(title = stringResource(Res.string.zsetup_download_quality)) {
            NuvioSegmentedChoice(
                // Best first: the order people read a quality ladder in.
                segments = DownloadResolutionPreference.entries.reversed().map { NuvioSegment(setupResolutionLabel(it), it) },
                selected = policy.preferredResolution,
                onSelected = { value -> DownloadPolicyRepository.update { it.copy(preferredResolution = value) } },
            )
        }
    }
    if (values.downloadMode != DownloadMode.MANUAL) {
        val small = DownloadSizeLevels.gigabytesPerHour(policy.sizeLevel, DownloadResolutionPreference.P1080.height)
        val large = DownloadSizeLevels.gigabytesPerHour(policy.sizeLevel, DownloadResolutionPreference.P2160.height)
        SetupQuestion(
            title = stringResource(Res.string.download_pref_size_level),
            detail = if (small == null || large == null) {
                stringResource(Res.string.zsetup_download_any_detail)
            } else {
                stringResource(Res.string.zsetup_download_rates, downloadSizeFigure(small), downloadSizeFigure(large))
            },
        ) {
            NuvioSegmentedChoice(
                segments = DownloadSizeLevel.entries.map { NuvioSegment(downloadSizeLevelLabel(it), it) },
                selected = policy.sizeLevel,
                onSelected = { value -> DownloadPolicyRepository.update { it.copy(sizeLevel = value) } },
                compact = true,
            )
        }
    }
    if (values.isPhone) {
        SetupQuestion(title = stringResource(Res.string.zsetup_download_mobile)) {
            NuvioSegmentedChoice(
                segments = DownloadMobileDataRule.entries.map { NuvioSegment(downloadMobileDataLabel(it), it) },
                selected = values.mobileDataRule,
                onSelected = { value -> DownloadsRepository.updateDeviceSettings { it.copy(mobileData = value) } },
            )
        }
    }
}

@Composable
internal fun setupResolutionLabel(preference: DownloadResolutionPreference): String =
    if (preference == DownloadResolutionPreference.BEST_AVAILABLE) {
        stringResource(Res.string.zsetup_download_best)
    } else {
        downloadResolutionLabel(preference)
    }

// --- language ----------------------------------------------------------------------------------

private enum class SetupLanguageDialog { Mine, Second, Subtitles }

@Composable
internal fun SetupLanguagePage(values: SetupPageValues) {
    val languages = values.languages
    val mine = myLanguageName(languages)
    var dialog by remember { mutableStateOf<SetupLanguageDialog?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }

    SetupValueRow(
        title = mine,
        detail = stringResource(
            if (languages.subtitleLanguage == null) Res.string.zsetup_language_voices_subtitles else Res.string.zsetup_language_voices,
        ),
        value = stringResource(Res.string.zsetup_language_change),
        onClick = { dialog = SetupLanguageDialog.Mine },
    )
    val habit = languages.subtitleHabit
    SetupQuestion(
        title = stringResource(Res.string.zlang_subtitles),
        detail = stringResource(
            when (habit) {
                SubtitleHabit.WhenNeeded -> Res.string.zsetup_language_needed_detail
                SubtitleHabit.Always -> Res.string.zsetup_language_always_detail
                SubtitleHabit.Off -> Res.string.zsetup_language_off_detail
                null -> Res.string.zsetup_language_mix_detail
            },
        ),
    ) {
        NuvioSegmentedChoice(
            segments = listOf(
                NuvioSegment(stringResource(Res.string.zsetup_language_needed), SubtitleHabit.WhenNeeded),
                NuvioSegment(stringResource(Res.string.zsetup_language_always), SubtitleHabit.Always),
                NuvioSegment(stringResource(Res.string.zlang_sub_off), SubtitleHabit.Off),
            ),
            selected = habit,
            onSelected = { value -> LanguagePreferencesRepository.update { it.withSubtitleHabit(value) } },
        )
    }
    SetupQuestion(
        title = stringResource(Res.string.zsetup_language_other_films),
        detail = if (languages.otherAudio == OtherLanguageAudio.ORIGINAL) {
            stringResource(Res.string.zsetup_language_original_detail)
        } else {
            stringResource(Res.string.zsetup_language_dubbed_detail, mine)
        },
    ) {
        NuvioSegmentedChoice(
            segments = listOf(
                NuvioSegment(stringResource(Res.string.zsetup_language_original), OtherLanguageAudio.ORIGINAL),
                NuvioSegment(stringResource(Res.string.zsetup_language_dubbed), OtherLanguageAudio.MY_LANGUAGE),
            ),
            selected = languages.otherAudio,
            onSelected = { value -> LanguagePreferencesRepository.update { it.withOtherAudio(value) } },
        )
    }
    SetupMoreToggle(expanded = more, onClick = { more = !more })
    if (more) {
        SetupCards {
            SetupValueRow(
                title = stringResource(Res.string.zsetup_language_second),
                detail = stringResource(Res.string.zsetup_language_second_detail, mine),
                value = languages.fallbackLanguage?.let { languageLabelForCode(it) }
                    ?: stringResource(Res.string.settings_playback_option_none),
                onClick = { dialog = SetupLanguageDialog.Second },
            )
            SetupValueRow(
                title = stringResource(Res.string.zlang_subtitle_language),
                detail = stringResource(Res.string.zsetup_language_subtitle_detail),
                value = languages.subtitleLanguage?.let { languageLabelForCode(it) } ?: mine,
                onClick = { dialog = SetupLanguageDialog.Subtitles },
            )
        }
        SetupSubtitleKindQuestion(
            title = stringResource(Res.string.zsetup_language_subtitles_own, mine),
            selected = languages.ownSubtitles,
            onSelected = { value -> LanguagePreferencesRepository.update { it.copy(ownSubtitles = value) } },
        )
        SetupSubtitleKindQuestion(
            title = stringResource(Res.string.zsetup_language_subtitles_other),
            detail = stringResource(Res.string.zsetup_language_kinds_detail),
            selected = languages.otherSubtitles,
            onSelected = { value -> LanguagePreferencesRepository.update { it.copy(otherSubtitles = value) } },
        )
        SetupQuestion(
            title = stringResource(Res.string.zsetup_language_files, mine),
            detail = when (values.languageStrictness) {
                LanguageStrictness.OFF -> stringResource(Res.string.zsetup_language_files_off_detail)
                LanguageStrictness.PREFER -> stringResource(Res.string.zsetup_language_files_last_detail, mine)
                LanguageStrictness.REQUIRE -> stringResource(Res.string.zsetup_language_files_avoid_detail)
            },
        ) {
            NuvioSegmentedChoice(
                segments = listOf(
                    NuvioSegment(stringResource(Res.string.zsetup_language_files_off), LanguageStrictness.OFF),
                    NuvioSegment(stringResource(Res.string.zsetup_language_files_last), LanguageStrictness.PREFER),
                    NuvioSegment(stringResource(Res.string.zsetup_language_files_avoid), LanguageStrictness.REQUIRE),
                ),
                selected = values.languageStrictness,
                onSelected = PlayerSettingsRepository::setPlaybackLanguageStrictness,
            )
        }
    }

    SetupLanguageDialogs(dialog, languages, onDismiss = { dialog = null })
}

@Composable
private fun SetupSubtitleKindQuestion(
    title: String,
    selected: SubtitleKind,
    onSelected: (SubtitleKind) -> Unit,
    detail: String? = null,
) {
    SetupQuestion(title = title, detail = detail) {
        NuvioSegmentedChoice(
            segments = listOf(
                NuvioSegment(stringResource(Res.string.zlang_sub_off), SubtitleKind.OFF),
                NuvioSegment(stringResource(Res.string.zsetup_language_kind_foreign), SubtitleKind.FORCED),
                NuvioSegment(stringResource(Res.string.zsetup_language_kind_all), SubtitleKind.FULL),
                NuvioSegment(stringResource(Res.string.zsetup_language_kind_sounds), SubtitleKind.SDH),
            ),
            selected = selected,
            onSelected = onSelected,
            compact = true,
        )
    }
}

/** The same lists Settings opens, with the same answers in them. */
@Composable
private fun SetupLanguageDialogs(dialog: SetupLanguageDialog?, languages: LanguagePreferences, onDismiss: () -> Unit) {
    if (dialog == null) return
    val all = AvailableLanguageOptions.map { LanguageSelectionOption(it.code, stringResource(it.labelRes)) }
    fun set(change: (LanguagePreferences) -> LanguagePreferences) {
        LanguagePreferencesRepository.update(change)
        onDismiss()
    }
    when (dialog) {
        SetupLanguageDialog.Mine -> LanguageSelectionDialog(
            title = stringResource(Res.string.zlang_my_language),
            options = listOf(
                LanguageSelectionOption(
                    AudioLanguageOption.DEVICE,
                    stringResource(Res.string.settings_playback_option_device_language),
                ),
            ) + all,
            selectedValue = languages.myLanguage,
            onSelect = { value -> set { it.copy(myLanguage = value ?: AudioLanguageOption.DEVICE) } },
            onDismiss = onDismiss,
        )
        SetupLanguageDialog.Second -> LanguageSelectionDialog(
            title = stringResource(Res.string.zsetup_language_second),
            options = listOf(LanguageSelectionOption(null, stringResource(Res.string.settings_playback_option_none))) + all,
            selectedValue = languages.fallbackLanguage,
            onSelect = { value -> set { it.copy(fallbackLanguage = value) } },
            onDismiss = onDismiss,
        )
        SetupLanguageDialog.Subtitles -> LanguageSelectionDialog(
            title = stringResource(Res.string.zlang_subtitle_language),
            options = listOf(LanguageSelectionOption(null, stringResource(Res.string.zlang_same_as_my_language))) + all,
            selectedValue = languages.subtitleLanguage,
            onSelect = { value -> set { it.copy(subtitleLanguage = value) } },
            onDismiss = onDismiss,
        )
    }
}

// --- social ------------------------------------------------------------------------------------

@Composable
internal fun SetupSocialPage(
    values: SetupSocialValues,
    onAnswer: (Boolean) -> Unit,
    onDraftChange: (String) -> Unit,
    onSaveHandle: () -> Unit,
) {
    NuvioChoiceCard(
        title = stringResource(Res.string.zsetup_social_yes),
        selected = values.answer == true,
        onClick = { onAnswer(true) },
        description = stringResource(Res.string.zsetup_social_yes_detail),
    )
    if (values.answer == true) {
        when {
            values.handle != null -> SetupCheckRow(
                title = "@${values.handle}",
                detail = stringResource(Res.string.zsetup_social_handle),
            )
            !values.needsHandle -> Unit
            values.signedIn -> SocialIdentityBody(
                handle = values.draft,
                onHandleChange = onDraftChange,
                message = values.message,
                busy = values.busy,
                onSave = onSaveHandle,
                showHeading = false,
                showHelp = false,
            )
            // Explains, never blocks: Social stays on and the handle is picked later.
            else -> SetupParagraph(stringResource(Res.string.setup_social_identity_signed_out))
        }
    }
    NuvioChoiceCard(
        title = stringResource(Res.string.zsetup_social_no),
        selected = values.answer == false,
        onClick = { onAnswer(false) },
        description = stringResource(Res.string.zsetup_social_no_detail),
    )
    // Only when it really could not be checked.
    if (values.unknown && values.answer == null) SetupParagraph(stringResource(Res.string.setup_social_probe_unknown))
}

// --- done --------------------------------------------------------------------------------------

/** What was answered, each with a way back to its page. A missing source is the one thing it asks for. */
@Composable
internal fun SetupDonePage(steps: List<SetupStep>, values: SetupPageValues, onChange: (SetupStep) -> Unit) {
    SetupCards {
        steps.forEach { step ->
            val missing = step == SetupStep.Sources && values.sourceMissing
            SetupCheckRow(
                title = stringResource(
                    when (step) {
                        SetupStep.Sources -> Res.string.setup_done_sources
                        SetupStep.PlaybackMode -> Res.string.zsetup_done_playback_mode
                        SetupStep.DownloadMode -> Res.string.setup_done_downloads
                        SetupStep.Language -> Res.string.zsetup_done_language
                        else -> Res.string.zsetup_done_social
                    },
                ),
                detail = setupAnswer(step, values),
                done = !missing,
            ) {
                if (missing) {
                    Button(onClick = { onChange(step) }, modifier = Modifier.nuvioRemoteStart()) {
                        Text(stringResource(Res.string.zsetup_sources_set_up))
                    }
                } else {
                    TextButton(onClick = { onChange(step) }) { Text(stringResource(Res.string.zsetup_language_change)) }
                }
            }
        }
    }
}

/** An answer's name inside a sentence: "Auto" as "auto", "4K" as it is. */
internal fun String.sentencePart(): String = replaceFirstChar { it.lowercase() }

/** One page's answer in a few words: "Instant, auto quality". */
@Composable
internal fun setupAnswer(step: SetupStep, values: SetupPageValues): String = when (step) {
    SetupStep.Sources ->
        stringResource(if (values.sourceMissing) Res.string.zsetup_done_source_missing else Res.string.zsetup_done_source_ready)
    SetupStep.PlaybackMode -> {
        val name = playbackModeName(values.playbackMode)
        if (playbackSetupVariant(values.playbackMode.name) == PlaybackSetupVariant.None) {
            name
        } else {
            val limit = PlaybackQualityLimitOrder.minByOrNull { abs(it - values.qualityCeilingMbps) } ?: 0
            stringResource(Res.string.zsetup_done_play_quality, name, playbackQualityLimitShortName(limit).sentencePart())
        }
    }
    SetupStep.DownloadMode -> {
        val name = downloadModeName(values.downloadMode)
        val size = downloadSizeLevelLabel(values.downloadPolicy.sizeLevel).sentencePart()
        when {
            values.downloadMode == DownloadMode.MANUAL -> name
            values.downloadPolicy.sizeLevel == DownloadSizeLevel.ANY -> stringResource(Res.string.zsetup_done_pair, name, size)
            else -> stringResource(Res.string.zsetup_done_download_files, name, size)
        }
    }
    SetupStep.Language -> stringResource(
        Res.string.zsetup_done_pair,
        myLanguageName(values.languages),
        stringResource(
            when (values.languages.subtitleHabit) {
                SubtitleHabit.WhenNeeded -> Res.string.zsetup_done_subtitles_needed
                SubtitleHabit.Always -> Res.string.zsetup_done_subtitles_always
                SubtitleHabit.Off -> Res.string.zsetup_done_subtitles_off
                null -> Res.string.zsetup_done_subtitles_mix
            },
        ),
    )
    else -> {
        val on = stringResource(Res.string.zsetup_done_social_on)
        val handle = values.social.handle
        when {
            values.social.answer != true -> stringResource(Res.string.zsetup_done_social_off)
            handle != null -> stringResource(Res.string.zsetup_done_pair, on, "@$handle")
            else -> on
        }
    }
}

// --- the pieces they are built from ------------------------------------------------------------

/** Choices that belong together sit closer than the questions around them. */
/** True where a page has the width for its choices side by side, as Settings has beside its menu. */
internal val LocalSetupChoicesInRow = staticCompositionLocalOf { false }

/** The few answers to one question: under each other, or side by side and equally tall. */
@Composable
internal fun SetupChoices(content: @Composable () -> Unit) {
    if (!LocalSetupChoicesInRow.current) return SetupCards(content)
    Layout(content, Modifier.fillMaxWidth()) { cards, constraints ->
        val gap = 8.dp.roundToPx()
        val width = (constraints.maxWidth - gap * (cards.size - 1)) / cards.size.coerceAtLeast(1)
        val height = cards.maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0
        val placed = cards.map { it.measure(Constraints.fixed(width, height)) }
        layout(constraints.maxWidth, height) {
            placed.forEachIndexed { index, card -> card.placeRelative(index * (width + gap), 0) }
        }
    }
}

@Composable
internal fun SetupCards(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

private val SetupRowShape = RoundedCornerShape(16.dp)

/** A row that leads somewhere: what it is, and an arrow. */
@Composable
internal fun SetupLinkRow(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SetupRow(modifier = modifier, onClick = onClick, title = title) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.nuvio.colors.textMuted,
        )
    }
}

/** A row that opens a list: what it is, what for, and the answer now. */
@Composable
internal fun SetupValueRow(title: String, detail: String?, value: String, onClick: () -> Unit) {
    SetupRow(onClick = onClick, title = title, detail = detail) {
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.nuvio.colors.textSecondary,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Something that is done, or the one thing that is not. */
@Composable
internal fun SetupCheckRow(
    title: String,
    detail: String?,
    done: Boolean = true,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.nuvio.colors
    SetupRow(
        title = title,
        detail = detail,
        leading = {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(if (done) colors.success else colors.warning),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (done) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                )
            }
        },
        trailing = trailing,
    )
}

@Composable
private fun SetupRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.nuvio.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(SetupRowShape)
            .background(colors.overlayHover)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        trailing()
    }
}

@Composable
internal fun SetupMoreToggle(expanded: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(stringResource(if (expanded) Res.string.zsetup_fewer_options else Res.string.zsetup_more_options))
    }
}
