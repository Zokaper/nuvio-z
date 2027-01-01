package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogOption
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AudioOutputChannels
import com.nuvio.app.features.player.MAX_STILL_WATCHING_EPISODE_THRESHOLD
import com.nuvio.app.features.player.MIN_STILL_WATCHING_EPISODE_THRESHOLD
import com.nuvio.app.features.player.NightMode
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.effectiveDownmixEnabled
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/*
 * Nuvio Z: rows upstream 1.1.0 spread over its own split settings pages, for ours. Kept in one file
 * so the pages they are drawn on carry a call each instead of a second copy of upstream's layout.
 * Every row here is indexed in `SettingsSearch.kt`.
 */

@Composable
internal fun RememberBrightnessRow(settings: PlayerSettingsUiState, isTablet: Boolean) {
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_playback_remember_brightness),
        description = stringResource(Res.string.settings_playback_remember_brightness_description),
        checked = settings.rememberBrightness,
        enabled = !settings.externalPlayerEnabled && settings.touchGesturesEnabled,
        isTablet = isTablet,
        onCheckedChange = PlayerSettingsRepository::setRememberBrightness,
    )
}

@Composable
internal fun ChapterRows(settings: PlayerSettingsUiState, isTablet: Boolean) {
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_playback_exo_chapters),
        description = stringResource(Res.string.settings_playback_exo_chapters_description),
        checked = settings.androidExoChaptersEnabled,
        enabled = !settings.externalPlayerEnabled,
        isTablet = isTablet,
        onCheckedChange = PlayerSettingsRepository::setAndroidExoChaptersEnabled,
    )
    if (settings.androidExoChaptersEnabled) {
        SettingsGroupDivider(isTablet = isTablet)
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_playback_chapter_title),
            description = stringResource(Res.string.settings_playback_chapter_title_description),
            checked = settings.chapterTitleEnabled,
            enabled = !settings.externalPlayerEnabled,
            isTablet = isTablet,
            onCheckedChange = PlayerSettingsRepository::setChapterTitleEnabled,
        )
    }
}

@Composable
internal fun StillWatchingRows(settings: PlayerSettingsUiState, isTablet: Boolean) {
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_playback_still_watching),
        description = stringResource(Res.string.settings_playback_still_watching_description),
        checked = settings.stillWatchingEnabled,
        isTablet = isTablet,
        onCheckedChange = PlayerSettingsRepository::setStillWatchingEnabled,
    )
    if (settings.stillWatchingEnabled) {
        SettingsGroupDivider(isTablet = isTablet)
        SettingsSliderRow(
            title = stringResource(Res.string.settings_playback_still_watching_threshold),
            value = settings.stillWatchingEpisodeThreshold,
            valueText = { it.toString() },
            valueRange = MIN_STILL_WATCHING_EPISODE_THRESHOLD..MAX_STILL_WATCHING_EPISODE_THRESHOLD,
            step = 1,
            isTablet = isTablet,
            onValueChange = PlayerSettingsRepository::setStillWatchingEpisodeThreshold,
        )
    }
}

/** Android only: night mode and the downmix run inside ExoPlayer, and iOS and desktop use mpv. */
@Composable
internal fun PlaybackAudioSection(settings: PlayerSettingsUiState, isTablet: Boolean, nightMode: Boolean = true) {
    var showNightModeDialog by remember { mutableStateOf(false) }
    var showChannelsDialog by remember { mutableStateOf(false) }
    val exoOptionsEnabled = !settings.externalPlayerEnabled &&
        settings.androidPlaybackEngine != AndroidPlaybackEngine.Libmpv
    SettingsSection(
        title = stringResource(Res.string.settings_playback_page_audio),
        isTablet = isTablet,
    ) {
        SettingsGroup(isTablet = isTablet) {
            if (nightMode) SettingsNavigationRow(
                title = stringResource(Res.string.settings_playback_night_mode),
                description = stringResource(Res.string.settings_playback_night_mode_description),
                enabled = exoOptionsEnabled,
                isTablet = isTablet,
                trailingContent = { ValueBox(text = nightModeLabel(settings.nightMode)) },
                onClick = { showNightModeDialog = true },
            )
            if (nightMode) SettingsGroupDivider(isTablet = isTablet)
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_playback_remember_audio_delay),
                description = stringResource(Res.string.settings_playback_remember_audio_delay_description),
                checked = settings.rememberAudioDelayPerDevice,
                enabled = !settings.externalPlayerEnabled,
                isTablet = isTablet,
                onCheckedChange = PlayerSettingsRepository::setRememberAudioDelayPerDevice,
            )
            if (LocalShowAdvancedSettings.current) {
                // Runs in the app's FFmpeg decoder, which ExoPlayer only prefers with that decoder priority.
                val downmixEnabled = exoOptionsEnabled && settings.decoderPriority == 2
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_playback_downmix),
                    description = stringResource(Res.string.settings_playback_downmix_description),
                    checked = settings.effectiveDownmixEnabled,
                    enabled = downmixEnabled,
                    isTablet = isTablet,
                    onCheckedChange = PlayerSettingsRepository::setDownmixEnabled,
                )
                if (settings.effectiveDownmixEnabled) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.settings_playback_downmix_channels),
                        description = settings.audioOutputChannels.settingValue,
                        enabled = downmixEnabled,
                        isTablet = isTablet,
                        onClick = { showChannelsDialog = true },
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_downmix_maintain_volume),
                        description = stringResource(Res.string.settings_playback_downmix_maintain_volume_description),
                        checked = settings.maintainOriginalAudioOnDownmix,
                        enabled = downmixEnabled,
                        isTablet = isTablet,
                        onCheckedChange = PlayerSettingsRepository::setMaintainOriginalAudioOnDownmix,
                    )
                }
            }
        }
    }

    if (showNightModeDialog) {
        IosEnumSelectionDialog(
            title = stringResource(Res.string.settings_playback_night_mode),
            options = NightMode.entries,
            selected = settings.nightMode,
            label = { nightModeLabel(it) },
            description = {
                when (it) {
                    NightMode.OFF -> null
                    NightMode.LIGHT -> stringResource(Res.string.settings_playback_night_mode_light_desc)
                    NightMode.MEDIUM -> stringResource(Res.string.settings_playback_night_mode_medium_desc)
                    NightMode.STRONG -> stringResource(Res.string.settings_playback_night_mode_strong_desc)
                }
            },
            onSelect = {
                PlayerSettingsRepository.setNightMode(it)
                showNightModeDialog = false
            },
            onDismiss = { showNightModeDialog = false },
        )
    }
    if (showChannelsDialog) {
        IosEnumSelectionDialog(
            title = stringResource(Res.string.settings_playback_downmix_channels),
            options = AudioOutputChannels.entries,
            selected = settings.audioOutputChannels,
            label = { it.settingValue },
            onSelect = {
                PlayerSettingsRepository.setAudioOutputChannels(it)
                showChannelsDialog = false
            },
            onDismiss = { showChannelsDialog = false },
        )
    }
}

@Composable
internal fun nightModeLabel(mode: NightMode): String = stringResource(
    when (mode) {
        NightMode.OFF -> Res.string.settings_playback_night_mode_off
        NightMode.LIGHT -> Res.string.settings_playback_night_mode_light
        NightMode.MEDIUM -> Res.string.settings_playback_night_mode_medium
        NightMode.STRONG -> Res.string.settings_playback_night_mode_strong
    },
)

/** How sharply styled (ASS) subtitles are drawn, for heavy typesetting on slow devices. */
@Composable
internal fun LibassRenderScaleRow(scale: String, enabled: Boolean, isTablet: Boolean) {
    if (!LocalShowAdvancedSettings.current) return
    var showDialog by remember { mutableStateOf(false) }
    SettingsGroupDivider(isTablet = isTablet)
    SettingsNavigationRow(
        title = stringResource(Res.string.settings_playback_render_scale),
        description = stringResource(Res.string.settings_playback_render_scale_description),
        enabled = enabled,
        isTablet = isTablet,
        trailingContent = { ValueBox(text = libassRenderScales.firstOrNull { it.first == scale }?.second ?: scale) },
        onClick = { showDialog = true },
    )
    if (showDialog) {
        DialogSurface(
            onDismissRequest = { showDialog = false },
            title = stringResource(Res.string.settings_playback_render_scale),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                libassRenderScales.forEach { (value, label) ->
                    DialogOption(
                        text = label,
                        selected = value == scale,
                        onClick = {
                            PlayerSettingsRepository.setLibassRenderScale(value)
                            showDialog = false
                        },
                    )
                }
            }
            DialogButtons {
                DialogButton(text = stringResource(Res.string.action_done), onClick = { showDialog = false })
            }
        }
    }
}

private val libassRenderScales = listOf(
    "FULL" to "1:1",
    "THREE_QUARTER" to "¾",
    "HALF" to "½",
    "THIRD" to "⅓",
    "QUARTER" to "¼",
)
