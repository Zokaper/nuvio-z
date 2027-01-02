package com.nuvio.app.features.tv

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import com.nuvio.app.features.player.AddonSubtitle
import com.nuvio.app.features.player.PlayerChapters
import com.nuvio.app.features.player.PlayerResizeMode
import com.nuvio.app.features.player.PlayerScreenRuntime
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.SubtitleOffLanguageKey
import com.nuvio.app.features.player.SubtitleSelectionOption
import com.nuvio.app.features.player.SubtitleUnknownLanguageKey
import com.nuvio.app.features.player.buildSubtitleLanguageItems
import com.nuvio.app.features.player.buildSubtitleSelectionOptions
import com.nuvio.app.features.player.closeTvLists
import com.nuvio.app.features.player.formatPlaybackSpeedLabel
import com.nuvio.app.features.player.formatPlaybackTime
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.player.localizedTrackDisplayName
import com.nuvio.app.features.player.openTvList
import com.nuvio.app.features.player.partyBlocksControl
import com.nuvio.app.features.player.persistAudioPreference
import com.nuvio.app.features.player.preferredSubtitleTargets
import com.nuvio.app.features.player.publishPartyPlayback
import com.nuvio.app.features.player.selectAddonSubtitleByUser
import com.nuvio.app.features.player.selectBuiltInSubtitleByUser
import com.nuvio.app.features.player.selectChapter
import com.nuvio.app.features.player.selectServerAudioTrack
import com.nuvio.app.features.player.selectedAddonSubtitle
import com.nuvio.app.features.player.selectedSubtitleLanguageKey
import com.nuvio.app.features.player.selectedSubtitleOptionId
import com.nuvio.app.features.player.submitPartySpeed
import com.nuvio.app.features.player.subtitleLanguageKey
import com.nuvio.app.features.player.visibleAddonSubtitles
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** The player's lists. Each is written anew while it is open, so tracks that arrive late appear in it. */
@Composable
internal fun PlayerScreenRuntime.tvPlayerPanel(list: TvPlayerList, positionMs: Long): TvPanel = when (list) {
    TvPlayerList.Subtitles -> subtitlesPanel()
    TvPlayerList.SubtitleLanguages -> subtitleLanguagesPanel()
    is TvPlayerList.SubtitleLanguage -> subtitleLanguagePanel(list.key)
    TvPlayerList.Audio -> audioPanel()
    TvPlayerList.Chapters -> chaptersPanel(positionMs)
    TvPlayerList.Speed -> speedPanel()
    TvPlayerList.PictureSize -> sizePanel()
    TvPlayerList.More -> morePanel()
}

private fun panel(title: String, items: List<TvPanelItem>, line: String? = null) =
    TvPanel(title, line = line, items = items, start = items.indexOfFirst { it.chosen }.coerceAtLeast(0))

@Composable
private fun PlayerScreenRuntime.subtitlesPanel(): TvPanel {
    val now = tvSubtitles()
    val shown = tvShortSubtitles(now.languages, now.preferred, now.chosenLanguage) { now.options(it) }
    val all = now.languages.sumOf { now.options(it).size }
    val items = buildList {
        add(TvPanelItem(stringResource(Res.string.compose_action_off), chosen = now.chosen == null) { selectBuiltInSubtitleByUser(-1); closeTvLists() })
        // The chosen one is there even when it is far down its own list.
        val chosen = now.options(now.chosenLanguage).firstOrNull { it.id == now.chosen }
        if (chosen != null && shown.none { it.id == chosen.id }) add(subtitleItem(chosen, now))
        shown.forEach { add(subtitleItem(it, now)) }
        if (all > shown.size) add(TvPanelItem(stringResource(Res.string.ztv_all_languages), line = all.toString()) { openTvList(TvPlayerList.SubtitleLanguages) })
        add(TvPanelItem(stringResource(Res.string.ztv_subtitle_look)) { closeTvLists(); tv.actions?.onSubtitleLook?.invoke() })
    }
    return panel(
        stringResource(Res.string.compose_player_subtitles), items,
        line = if (isLoadingAddonSubtitles) stringResource(Res.string.ztv_subtitles_coming) else null,
    )
}

@Composable
private fun PlayerScreenRuntime.subtitleLanguagesPanel(): TvPanel {
    val now = tvSubtitles()
    return panel(
        stringResource(Res.string.ztv_all_languages),
        now.languages.map { key ->
            TvPanelItem(subtitleLanguageName(key), chosen = key == now.chosenLanguage, line = now.options(key).size.toString()) {
                openTvList(TvPlayerList.SubtitleLanguage(key))
            }
        },
    )
}

@Composable
private fun PlayerScreenRuntime.subtitleLanguagePanel(key: String): TvPanel {
    val now = tvSubtitles()
    return panel(subtitleLanguageName(key), now.options(key).map { subtitleItem(it, now) })
}

@Composable
private fun subtitleLanguageName(key: String): String =
    if (key == SubtitleUnknownLanguageKey) stringResource(Res.string.subtitle_language_unknown) else languageLabelForCode(key)

@Composable
private fun PlayerScreenRuntime.subtitleItem(option: SubtitleSelectionOption, now: TvSubtitles): TvPanelItem = when (option) {
    is SubtitleSelectionOption.BuiltIn -> {
        val (name, rest) = tvTrackName(
            localizedTrackDisplayName(option.track.label, option.track.language, option.track.index),
            option.track.language?.languageName(),
        )
        TvPanelItem(
            label = name,
            chosen = option.id == now.chosen,
            line = listOfNotNull(
                rest,
                stringResource(Res.string.settings_playback_option_forced).takeIf { option.track.isForced },
                stringResource(Res.string.ztv_from_video),
            ).joinToString(" · "),
        ) { selectBuiltInSubtitleByUser(option.track.index); closeTvLists() }
    }
    is SubtitleSelectionOption.Addon -> {
        val name = option.subtitle.title ?: languageLabelForCode(option.subtitle.language)
        val said = (option.subtitle.label ?: option.subtitle.display).takeIf { it.isNotBlank() && it != name && it != option.subtitle.language }
        TvPanelItem(
            label = name,
            chosen = option.id == now.chosen,
            line = listOfNotNull(
                option.subtitle.addonName?.takeIf { it.isNotBlank() },
                // An add-on's own number says nothing. Which one of them it is does.
                if (said == null || said.all(Char::isDigit)) now.numberOf(option.subtitle) else said,
            ).joinToString(" · ").ifBlank { null },
        ) { selectAddonSubtitleByUser(option.subtitle); closeTvLists() }
    }
}

@Composable
private fun String.languageName(): String? = takeIf { it.isNotBlank() && it != "und" }?.let { languageLabelForCode(it) }

/** The language first, and what the file calls the track after it. */
internal fun tvTrackName(said: String, language: String?): Pair<String, String?> {
    if (language == null || said.equals(language, ignoreCase = true)) return said to null
    val rest = if (said.startsWith(language, ignoreCase = true)) said.drop(language.length).trim(' ', ',', '-', '·', ':') else said
    return language to rest.ifBlank { null }?.removeSurrounding("(", ")")
}

private class TvSubtitles(
    val languages: List<String>,
    val preferred: List<String>,
    val chosenLanguage: String,
    val chosen: String?,
    val options: (String) -> List<SubtitleSelectionOption>,
) {
    fun numberOf(subtitle: AddonSubtitle): String? {
        val same = options(subtitleLanguageKey(subtitle.language)).mapNotNull { (it as? SubtitleSelectionOption.Addon)?.subtitle }
            .filter { it.addonName == subtitle.addonName }
        return (same.indexOf(subtitle) + 1).takeIf { same.size > 1 && it > 0 }?.toString()
    }
}

private fun PlayerScreenRuntime.tvSubtitles(): TvSubtitles {
    val tracks = serverSubtitleTracks.ifEmpty { subtitleTracks }
    val index = if (serverSubtitleTracks.isEmpty()) selectedSubtitleIndex else serverSubtitleTracks.firstOrNull { it.isSelected }?.index ?: -1
    val addon = selectedAddonSubtitle?.takeIf { useCustomSubtitles }
    // An engine still marks a track of its own while one from elsewhere shows, or after "off".
    val known = if (index < 0) tracks.map { it.copy(isSelected = false) } else tracks
    val language = selectedSubtitleLanguageKey(known, index, addon)
    val wanted = preferredSubtitleTargets(playerSettingsUiState.preferredSubtitleLanguage, playerSettingsUiState.secondaryPreferredSubtitleLanguage)
    val languages = buildSubtitleLanguageItems(known, visibleAddonSubtitles, wanted, showOnlyPreferredLanguages = false, selectedLanguageKey = language)
        .map { it.key }.filter { it != SubtitleOffLanguageKey }
    return TvSubtitles(
        languages = languages,
        preferred = buildSubtitleLanguageItems(known, visibleAddonSubtitles, wanted, showOnlyPreferredLanguages = true, selectedLanguageKey = language)
            .map { it.key }.filter { it != SubtitleOffLanguageKey && it != SubtitleUnknownLanguageKey }
            .takeIf { wanted.isNotEmpty() }.orEmpty(),
        chosenLanguage = language,
        chosen = selectedSubtitleOptionId(known, index, addon),
        options = { key -> buildSubtitleSelectionOptions(key, known, visibleAddonSubtitles) },
    )
}

/**
 * Add-ons can bring hundreds. The first list has the languages that are wanted, a few of each, and
 * everything else is one step further.
 */
internal fun tvShortSubtitles(
    languages: List<String>,
    preferred: List<String>,
    chosenLanguage: String,
    options: (String) -> List<SubtitleSelectionOption>,
): List<SubtitleSelectionOption> {
    val all = languages.flatMap(options)
    if (all.size <= SHORT_LIST) return all
    val first = (preferred + chosenLanguage).distinct().filter { it in languages }.ifEmpty { languages.take(2) }
    return first.flatMap { key ->
        val (own, added) = options(key).partition { it is SubtitleSelectionOption.BuiltIn }
        own + added.take(FROM_ADDONS)
    }
}

private const val SHORT_LIST = 10
private const val FROM_ADDONS = 4

@Composable
private fun PlayerScreenRuntime.audioPanel(): TvPanel {
    val tracks = serverAudioTracks.ifEmpty { audioTracks }
    val chosen = serverAudioTracks.firstOrNull { it.isSelected }?.index ?: selectedAudioIndex
    // The language that plays first: a film can bring ten others.
    val playing = tracks.firstOrNull { it.index == chosen }?.language
    val items = tracks.sortedBy { it.language != playing }.map { track ->
        val (name, rest) = tvTrackName(localizedTrackDisplayName(track.label, track.language, track.index), track.language?.languageName())
        TvPanelItem(name, chosen = track.index == chosen, line = rest) {
            if (serverAudioTracks.isNotEmpty()) {
                selectServerAudioTrack(track.index)
            } else {
                selectedAudioIndex = track.index
                persistAudioPreference(track)
                playerController?.selectAudioTrack(track.index)
            }
            closeTvLists()
        }
    }
    val player = playerController
    val hasSettings = player != null &&
        (player.supportsAudioDelay || player.supportsAudioAmplification || player.supportsNightMode || centerMixAvailable)
    val settings = TvPanelItem(stringResource(Res.string.ztv_sound_settings)) { closeTvLists(); tv.actions?.onSound?.invoke() }.takeIf { hasSettings }
    return panel(stringResource(Res.string.compose_player_audio), items + listOfNotNull(settings))
}

@Composable
private fun PlayerScreenRuntime.chaptersPanel(positionMs: Long): TvPanel {
    val now = PlayerChapters.indexAt(chapters, positionMs)
    return panel(
        stringResource(Res.string.compose_player_chapters),
        chapters.mapIndexed { at, chapter ->
            TvPanelItem(
                label = chapter.title?.takeIf { it.isNotBlank() } ?: "${stringResource(Res.string.compose_player_chapters)} ${at + 1}",
                chosen = at == now,
                line = formatPlaybackTime(chapter.startMs),
            ) { closeTvLists(); selectChapter(at) }
        },
    )
}

@Composable
private fun PlayerScreenRuntime.speedPanel(): TvPanel = panel(
    stringResource(Res.string.compose_player_speed),
    listOf(1f, 1.25f, 1.5f, 2f).map { speed ->
        TvPanelItem(formatPlaybackSpeedLabel(speed), chosen = abs(nominalPlaybackSpeed - speed) < 0.01f) {
            if (!partyBlocksControl()) {
                partyRateNudge = null
                if (!submitPartySpeed(speed)) {
                    playerController?.setPlaybackSpeed(speed)
                    publishPartyPlayback(rate = speed)
                }
            }
            closeTvLists()
        }
    },
)

@Composable
private fun PlayerScreenRuntime.sizePanel(): TvPanel = panel(
    stringResource(Res.string.ztv_picture_size),
    PlayerResizeMode.entries.map { mode ->
        TvPanelItem(tvSizeName(mode), chosen = mode == resizeMode) {
            resizeMode = mode
            lastSyncedSettingsResizeMode = mode
            PlayerSettingsRepository.setResizeMode(mode)
            closeTvLists()
        }
    },
)

@Composable
private fun tvSizeName(mode: PlayerResizeMode): String = stringResource(
    when (mode) {
        PlayerResizeMode.Fit -> Res.string.compose_player_resize_fit
        PlayerResizeMode.Fill -> Res.string.compose_player_resize_fill
        PlayerResizeMode.Zoom -> Res.string.compose_player_resize_zoom
        PlayerResizeMode.Stretch -> Res.string.compose_player_resize_stretch
    },
)

@Composable
private fun PlayerScreenRuntime.morePanel(): TvPanel {
    val actions = tv.actions
    val leave = { action: () -> Unit -> { closeTvLists(); action() } }
    return panel(
        stringResource(Res.string.ztv_more),
        listOfNotNull(
            // A film has these two in its line of words already.
            TvPanelItem(stringResource(Res.string.compose_player_chapters), Icons.AutoMirrored.Rounded.Toc) { openTvList(TvPlayerList.Chapters) }.takeIf { isSeries && chapters.isNotEmpty() },
            actions?.onSources?.takeIf { isSeries }?.let { TvPanelItem(stringResource(Res.string.compose_player_sources), Icons.Rounded.Cloud, onPick = leave(it)) },
            TvPanelItem(stringResource(Res.string.compose_player_speed), Icons.Rounded.Speed, line = formatPlaybackSpeedLabel(nominalPlaybackSpeed)) { openTvList(TvPlayerList.Speed) },
            TvPanelItem(stringResource(Res.string.ztv_picture_size), Icons.Rounded.AspectRatio, line = tvSizeName(resizeMode)) { openTvList(TvPlayerList.PictureSize) },
            actions?.onWatchTogether?.let { TvPanelItem(stringResource(Res.string.watch_party_title), Icons.Rounded.Groups, onPick = leave(it)) },
            actions?.onStreamInfo?.let { TvPanelItem(stringResource(Res.string.cd_stream_info), Icons.Rounded.Info, onPick = leave(it)) },
            actions?.onExternalPlayer?.let { TvPanelItem(stringResource(Res.string.streams_open_external_player), Icons.AutoMirrored.Rounded.OpenInNew, onPick = leave(it)) },
            actions?.onSwitchEngine?.let { TvPanelItem(stringResource(Res.string.cd_switch_player_engine), Icons.Rounded.SwapHoriz, onPick = leave(it)) },
            actions?.onSubmitIntro?.let { TvPanelItem(stringResource(Res.string.submit_intro_action), Icons.Rounded.Flag, onPick = leave(it)) },
        ),
    )
}
