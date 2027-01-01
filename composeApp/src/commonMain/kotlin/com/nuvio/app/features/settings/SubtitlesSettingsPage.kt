package com.nuvio.app.features.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AvailableLanguageOptions
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import nuvio.composeapp.generated.resources.*
import nuvio.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.stringResource

/**
 * Subtitles, on a page of their own.
 *
 * They were sixteen rows across two sections buried in the middle of an eleven-section Playback
 * page. Nothing here is new; every row keeps the storage key it already had, so there is no
 * migration and `AdvancedSettingsDefault.hasTunedAnAdvancedSetting` is unaffected - it keys on
 * stored values, not on where a row is drawn.
 *
 * The dialogs these rows open still live in `PlaybackSettingsPage.kt`, which is where every
 * settings dialog in this package lives; only the rows moved.
 */
internal fun LazyListScope.subtitlesSettingsContent(
    isTablet: Boolean,
    onOpenPlaybackLanguage: () -> Unit,
    // Nuvio Z: only what decides which subtitles are loaded and how styled ones are drawn.
    loadingOnly: Boolean = false,
) {
    item {
        SubtitlesSettingsSection(
            isTablet = isTablet,
            onOpenPlaybackLanguage = onOpenPlaybackLanguage,
            loadingOnly = loadingOnly,
        )
    }
}

@Composable
private fun SubtitlesSettingsSection(
    isTablet: Boolean,
    onOpenPlaybackLanguage: () -> Unit,
    loadingOnly: Boolean,
) {
    var showAddonSubtitleStartupModeDialog by remember { mutableStateOf(false) }
    var showLibassRenderModeDialog by remember { mutableStateOf(false) }
    // Read in place rather than threaded down: `SettingsScreen.kt` differs by 602 lines
    // between the repositories, so twenty more value parameters would be twenty more hand-ports.
    // This is the pattern `advancedSettingsContent` and `SettingsRootPage` already follow.
    val autoPlayPlayerSettings by PlayerSettingsRepository.uiState.collectAsStateWithLifecycle()
    val useLibass = autoPlayPlayerSettings.useLibass
    val libassRenderMode = autoPlayPlayerSettings.libassRenderMode
    val androidPlaybackEngine = autoPlayPlayerSettings.androidPlaybackEngine
    val sectionSpacing = if (isTablet) 18.dp else 12.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(sectionSpacing),
    ) {
        SettingsSection(
            title = stringResource(Res.string.settings_subtitles_section_languages),
            isTablet = isTablet,
        ) {
            // With an external player on, nothing in this section reaches anything: it picks its
            // own subtitles and renders them itself. The *language* rows are the exception, which
            // is part of why they moved - they still apply when subtitle forwarding is on, and
            // they now say so where they are drawn.
            val isExternalPlayer = autoPlayPlayerSettings.externalPlayerEnabled
            val otherSubtitleOptionsEnabled = !isExternalPlayer

            SettingsGroup(isTablet = isTablet) {
                if (!loadingOnly) {
                // ⚠ **A pointer, not a duplicate.** The two language pickers moved to
                // Playback - Language, beside the audio ones, because they are one answer to one
                // question. A settings search for "subtitle language" still lands here, so the
                // row that used to be the answer now says where the answer went. Restating the
                // current value would make it look editable from two places.
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_subtitles_languages_moved),
                    description = stringResource(Res.string.settings_subtitles_languages_moved_description),
                    isTablet = isTablet,
                    onClick = onOpenPlaybackLanguage,
                )
                SettingsGroupDivider(isTablet = isTablet)
                AutoSyncPlaybackSettingsRows(isTablet = isTablet, enabled = otherSubtitleOptionsEnabled)
                SettingsGroupDivider(isTablet = isTablet)
                AudioSyncPlaybackSettingsRows(isTablet = isTablet, enabled = otherSubtitleOptionsEnabled)
                SubtitleSyncWaitSettingsRow(isTablet = isTablet, enabled = otherSubtitleOptionsEnabled)
                // Z: "Use Forced Subtitles" is gone - Forced is one of the subtitle choices in
                // Playback → Language now, per group of titles (`LanguageSettingsSections`).
                SettingsGroupDivider(isTablet = isTablet)
                }
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_subtitle_show_preferred_only),
                    description = stringResource(Res.string.settings_playback_subtitle_show_preferred_only_description),
                    checked = autoPlayPlayerSettings.subtitleStyle.showOnlyPreferredLanguages,
                    enabled = otherSubtitleOptionsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        PlayerSettingsRepository.setSubtitleStyle(
                            autoPlayPlayerSettings.subtitleStyle.copy(showOnlyPreferredLanguages = enabled),
                        )
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                // Read by all three native bridges since they were written and writable from
                // nowhere, so it has been stuck off for every user who ever wanted it.
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_subtitle_strip_sdh),
                    description = stringResource(Res.string.settings_playback_subtitle_strip_sdh_description),
                    checked = autoPlayPlayerSettings.subtitleStyle.stripSdh,
                    enabled = otherSubtitleOptionsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        PlayerSettingsRepository.setSubtitleStyle(
                            autoPlayPlayerSettings.subtitleStyle.copy(stripSdh = enabled),
                        )
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_playback_addon_subtitle_startup_mode),
                    description = addonSubtitleStartupModeLabel(autoPlayPlayerSettings.addonSubtitleStartupMode),
                    enabled = otherSubtitleOptionsEnabled,
                    isTablet = isTablet,
                    onClick = { showAddonSubtitleStartupModeDialog = true },
                )
            }
        }

        val libassApplies = !isIos && androidPlaybackEngine != AndroidPlaybackEngine.Libmpv
        if (!loadingOnly || libassApplies) SettingsSection(
            title = stringResource(Res.string.settings_subtitles_section_rendering),
            isTablet = isTablet,
        ) {
            val subtitleRenderingEnabled = !autoPlayPlayerSettings.externalPlayerEnabled
            if (!loadingOnly) SubtitleAppearanceSettings(
                style = autoPlayPlayerSettings.subtitleStyle,
                isTablet = isTablet,
                enabled = subtitleRenderingEnabled,
                onStyleChanged = PlayerSettingsRepository::setSubtitleStyle,
            )
            if (libassApplies) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_enable_libass),
                        description = stringResource(Res.string.settings_playback_enable_libass_description),
                        checked = useLibass,
                        enabled = subtitleRenderingEnabled,
                        isTablet = isTablet,
                        onCheckedChange = PlayerSettingsRepository::setUseLibass,
                    )
                    // How ExoPlayer draws them; desktop's mpv has neither choice.
                    if (useLibass && !isDesktop) {
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsNavigationRow(
                            title = stringResource(Res.string.settings_playback_render_mode),
                            description = libassRenderModeLabel(libassRenderMode, autoPlayPlayerSettings.tunnelingEnabled),
                            enabled = subtitleRenderingEnabled,
                            isTablet = isTablet,
                            onClick = { showLibassRenderModeDialog = true },
                        )
                        LibassRenderScaleRow(autoPlayPlayerSettings.libassRenderScale, subtitleRenderingEnabled, isTablet)
                    }
                }
            }
        }
    }

    if (showAddonSubtitleStartupModeDialog) {
        AddonSubtitleStartupModeDialog(
            selectedMode = autoPlayPlayerSettings.addonSubtitleStartupMode,
            onModeSelected = {
                PlayerSettingsRepository.setAddonSubtitleStartupMode(it)
                showAddonSubtitleStartupModeDialog = false
            },
            onDismiss = { showAddonSubtitleStartupModeDialog = false },
        )
    }

    if (showLibassRenderModeDialog) {
        LibassRenderModeDialog(
            selectedMode = libassRenderMode,
            onModeSelected = { mode ->
                PlayerSettingsRepository.setLibassRenderMode(mode)
                showLibassRenderModeDialog = false
            },
            onDismiss = { showLibassRenderModeDialog = false },
        )
    }

}
