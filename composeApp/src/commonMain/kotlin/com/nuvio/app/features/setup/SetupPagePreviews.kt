package com.nuvio.app.features.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.language.LanguagePreferences
import com.nuvio.app.core.language.OtherLanguageAudio
import com.nuvio.app.core.language.SubtitleKind
import com.nuvio.app.core.ui.NuvioQrCode
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.downloads.DownloadMode
import com.nuvio.app.features.downloads.downloadSizeLevelLabel
import com.nuvio.app.features.playback.PlaybackMode
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.settings.myLanguageName
import com.nuvio.app.features.settings.ownScene
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * The picture beside (or above) each of first setup's pages: what the answer does, drawn from the
 * answer as it stands. Fits whatever room it is given; [large] is a TV or a desktop pane.
 *
 * Colour has the accent specimen instead (`SetupSpecimen.Theme`), which shows the app's own controls.
 */
@Composable
internal fun SetupPagePreview(step: SetupStep, values: SetupPageValues, large: Boolean) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MaterialTheme.nuvio.colors.background, MaterialTheme.nuvio.colors.surface)))
            .padding(horizontal = if (large) 44.dp else 16.dp, vertical = if (large) 44.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (step) {
            SetupStep.Sources -> SourcesPreview(values, maxHeight, large)
            SetupStep.PlaybackMode, SetupStep.PlaybackSetup -> PlaybackPreview(values.playbackMode, maxHeight, large)
            SetupStep.DownloadMode -> DownloadPreview(values, maxHeight, large)
            SetupStep.Language -> LanguagePreview(values.languages, maxHeight, large)
            SetupStep.Social -> SocialPreview(values.social.answer, large)
            SetupStep.Done -> PostersPreview(
                ready = !values.sourceMissing,
                caption = stringResource(if (values.sourceMissing) Res.string.zsetup_preview_nothing else Res.string.zsetup_preview_fun),
                height = maxHeight,
                large = large,
            )
            else -> Unit
        }
    }
}

// --- sources -----------------------------------------------------------------------------------

@Composable
private fun SourcesPreview(values: SetupPageValues, height: Dp, large: Boolean) {
    val scan = values.scanLink
    if (scan != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (large) 16.dp else 6.dp)) {
            NuvioQrCode(scan, Modifier.size((height - if (large) 48.dp else 26.dp).coerceIn(80.dp, 300.dp)))
            val shared = values.sources.mode == SetupSourcesMode.SharedCode
            PreviewCaption(stringResource(if (shared) Res.string.zsetup_preview_scan_shared else Res.string.zsetup_preview_scan), large)
        }
        return
    }
    PostersPreview(
        ready = values.sourceReady,
        caption = stringResource(if (values.sourceReady) Res.string.zsetup_preview_ready else Res.string.zsetup_preview_nothing),
        height = height,
        large = large,
    )
}

/** What a phone should scan from a TV right now, or null when there is nothing to scan. */
private val SetupPageValues.scanLink: String?
    get() = when {
        !isTelevision -> null
        sources.mode == SetupSourcesMode.NoTorBox -> TorBoxPlansUrl
        (sources.mode == SetupSourcesMode.TorBoxAccount || sources.mode == SetupSourcesMode.SharedCode) && !sources.busy -> (sources.torBoxLink as? TorBoxLinkState.Waiting)?.link
        else -> null
    }

/** Four films: dark and grey while nothing can play them, in colour once something can. */
@Composable
private fun PostersPreview(ready: Boolean, caption: String, height: Dp, large: Boolean) {
    val posterHeight = (height - if (large) 48.dp else 30.dp).coerceIn(60.dp, 230.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (large) 16.dp else 8.dp)) {
        Row(
            Modifier.widthIn(max = posterHeight * (4 * 2f / 3f) + 48.dp),
            horizontalArrangement = Arrangement.spacedBy(if (large) 14.dp else 8.dp),
        ) {
            SetupSampleTitle.rowItems.take(4).forEach { item ->
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PreviewFloor)
                        .alpha(if (ready) 1f else 0.35f),
                ) {
                    AsyncImage(
                        model = item.poster,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (ready) null else Greyed,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        PreviewCaption(caption, large)
    }
}

// --- what Play and Download do -----------------------------------------------------------------

@Composable
private fun PlaybackPreview(mode: PlaybackMode, height: Dp, large: Boolean) {
    ThreeMoments(
        height = height,
        large = large,
        captions = listOf(
            stringResource(Res.string.zsetup_play_press),
            stringResource(
                when (mode) {
                    PlaybackMode.INSTANT -> Res.string.zsetup_play_found
                    PlaybackMode.STREAMLINED -> Res.string.zsetup_play_resolution
                    PlaybackMode.CLASSIC -> Res.string.zsetup_play_file
                },
            ),
            stringResource(Res.string.zsetup_play_plays),
        ),
        first = { PressedButton(PlayedTitle, stringResource(Res.string.zsetup_play_button), large) },
        second = {
            when (mode) {
                PlaybackMode.INSTANT -> NuvioPicks(stringResource(Res.string.zsetup_play_auto_detail), large)
                PlaybackMode.STREAMLINED -> FrameList(SampleResolutions, 1, large)
                PlaybackMode.CLASSIC -> FrameList(SampleFiles, 1, large)
            }
        },
        third = {
            FrameArt(PlayedTitle)
            Box(
                Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(4.dp)
                    .clip(CircleShape).background(Color.White.copy(alpha = 0.35f)),
            ) {
                Box(Modifier.fillMaxWidth(0.24f).height(4.dp).background(MaterialTheme.nuvio.colors.accent))
            }
        },
    )
}

@Composable
private fun DownloadPreview(values: SetupPageValues, height: Dp, large: Boolean) {
    val mode = values.downloadMode
    ThreeMoments(
        height = height,
        large = large,
        captions = listOf(
            stringResource(Res.string.zsetup_download_press),
            stringResource(
                when (mode) {
                    DownloadMode.AUTOMATIC -> Res.string.zsetup_download_auto
                    DownloadMode.ASSISTED -> Res.string.zsetup_play_resolution
                    DownloadMode.MANUAL -> Res.string.zsetup_play_file
                },
            ),
            stringResource(Res.string.zsetup_download_offline),
        ),
        first = { PressedButton(DownloadedTitle, stringResource(Res.string.zsetup_download_button), large) },
        second = {
            when (mode) {
                DownloadMode.AUTOMATIC -> NuvioPicks(
                    stringResource(
                        Res.string.zsetup_done_pair,
                        setupResolutionLabel(values.downloadPolicy.preferredResolution).sentencePart(),
                        downloadSizeLevelLabel(values.downloadPolicy.sizeLevel).sentencePart(),
                    ),
                    large,
                )
                DownloadMode.ASSISTED -> FrameList(SampleResolutions, 1, large)
                DownloadMode.MANUAL -> FrameList(SampleFiles, 1, large)
            }
        },
        third = {
            FrameList(List(3) { index -> stringResource(Res.string.zsetup_download_episode, index + 1) + if (index < 2) " ✓" else "" }, 2, large)
        },
    )
}

/** Press, what happens, and what comes of it, left to right. */
@Composable
private fun ThreeMoments(
    height: Dp,
    large: Boolean,
    captions: List<String>,
    first: @Composable BoxScope.() -> Unit,
    second: @Composable BoxScope.() -> Unit,
    third: @Composable BoxScope.() -> Unit,
) {
    val frameHeight = (height - if (large) 64.dp else 42.dp).coerceIn(70.dp, 210.dp)
    Row(Modifier.widthIn(max = 720.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (large) 14.dp else 6.dp)) {
        listOf(first, second, third).forEachIndexed { index, frame ->
            if (index > 0) {
                Box(Modifier.height(frameHeight), contentAlignment = Alignment.Center) {
                    Text("›", color = MaterialTheme.nuvio.colors.textMuted, fontSize = if (large) 26.sp else 18.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(frameHeight).clip(RoundedCornerShape(14.dp)).background(PreviewFloor),
                    content = frame,
                )
                PreviewCaption(captions[index], large, Modifier.fillMaxWidth(), lines = 2, quiet = true)
            }
        }
    }
}

@Composable
private fun BoxScope.PressedButton(imdbId: String, label: String, large: Boolean) {
    val colors = MaterialTheme.nuvio.colors
    FrameArt(imdbId)
    Text(
        label,
        modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth()
            .clip(CircleShape).background(colors.accent).padding(vertical = if (large) 8.dp else 5.dp),
        color = colors.onAccent,
        fontSize = if (large) 16.sp else 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
private fun BoxScope.NuvioPicks(detail: String, large: Boolean) {
    val colors = MaterialTheme.nuvio.colors
    Column(Modifier.align(Alignment.Center).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(Res.string.zsetup_play_auto),
            color = colors.textPrimary,
            fontSize = if (large) 18.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(detail, color = colors.textMuted, fontSize = if (large) 15.sp else 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FrameList(rows: List<String>, picked: Int, large: Boolean) {
    val colors = MaterialTheme.nuvio.colors
    Column(Modifier.fillMaxSize().padding(if (large) 12.dp else 6.dp), verticalArrangement = Arrangement.spacedBy(if (large) 8.dp else 4.dp)) {
        rows.forEachIndexed { index, row ->
            Text(
                row,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp))
                    .background(if (index == picked) colors.accent else colors.overlayHover)
                    .padding(horizontal = if (large) 12.dp else 6.dp, vertical = if (large) 7.dp else 3.dp),
                color = if (index == picked) colors.onAccent else colors.textSecondary,
                fontSize = if (large) 15.sp else 11.sp,
                lineHeight = if (large) 20.sp else 15.sp,
                fontWeight = if (index == picked) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FrameArt(imdbId: String) {
    AsyncImage(
        model = SetupSampleTitle.backgroundUrl(imdbId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

// --- language ----------------------------------------------------------------------------------

/** A film in the viewer's language and one that is not, each with the subtitles it would get. */
@Composable
private fun LanguagePreview(languages: LanguagePreferences, height: Dp, large: Boolean) {
    val mine = myLanguageName(languages)
    val korean = languageLabelForCode("ko")
    val english = languageLabelForCode("en")
    // Korean is the example of another language, except to somebody who watches in it.
    val watchesKorean = mine == korean
    val other = if (watchesKorean) english else korean
    val lines = ownScene(mine).lines
    // The stills give way before the captions do: the captions say what the subtitles will be.
    val gap = if (large) 18.dp else 10.dp
    val stillHeight = (height - if (large) 60.dp else 44.dp).coerceAtLeast(56.dp)
    Row(
        Modifier.widthIn(max = (stillHeight * (2 * 16f / 9f) + gap).coerceIn(240.dp, 760.dp)).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        LanguageStill(
            still = if (watchesKorean) KoreanStill else EnglishStill,
            line = lines.getValue(languages.ownSubtitles).first,
            title = stringResource(Res.string.zsetup_language_film, mine),
            kind = languages.ownSubtitles,
            large = large,
        )
        LanguageStill(
            still = if (watchesKorean) EnglishStill else KoreanStill,
            line = lines.getValue(languages.otherSubtitles).first,
            title = stringResource(
                Res.string.zsetup_language_film_voices,
                other,
                if (languages.otherAudio == OtherLanguageAudio.ORIGINAL) other else mine,
            ),
            kind = languages.otherSubtitles,
            large = large,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.LanguageStill(
    still: String,
    line: String?,
    title: String,
    kind: SubtitleKind,
    large: Boolean,
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(PreviewFloor)) {
            AsyncImage(model = still, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (line != null) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))))
                Text(
                    line,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp, vertical = if (large) 12.dp else 6.dp),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = if (large) 18.sp else 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(Color.Black, blurRadius = 6f),
                    ),
                    maxLines = 2,
                )
            }
        }
        PreviewCaption(title, large, Modifier.fillMaxWidth(), lines = 2)
        PreviewCaption(
            stringResource(
                when (kind) {
                    SubtitleKind.OFF -> Res.string.zsetup_language_caption_off
                    SubtitleKind.FORCED -> Res.string.zsetup_language_caption_foreign
                    SubtitleKind.FULL -> Res.string.zsetup_language_caption_all
                    SubtitleKind.SDH -> Res.string.zsetup_language_caption_sounds
                },
            ),
            large,
            Modifier.fillMaxWidth(),
            quiet = true,
        )
    }
}

// --- social ------------------------------------------------------------------------------------

@Composable
private fun SocialPreview(answer: Boolean?, large: Boolean) {
    val colors = MaterialTheme.nuvio.colors
    if (answer != true) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PreviewAvatar(if (answer == null) "?" else "–", colors.overlayHover, 64.dp, 26.sp.value)
            PreviewCaption(stringResource(if (answer == null) Res.string.zsetup_social_choice else Res.string.zsetup_social_no_detail), large)
        }
        return
    }
    Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FriendRow("Maya", Color(0xFFD2603F), stringResource(Res.string.zsetup_social_watching, "Dune"), stringResource(Res.string.zsetup_social_join))
        FriendRow("Sam", Color(0xFF3F7FD2), stringResource(Res.string.zsetup_social_finished), null)
    }
}

@Composable
private fun ColumnScope.FriendRow(name: String, color: Color, doing: String, action: String?) {
    val colors = MaterialTheme.nuvio.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.overlayHover).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewAvatar(name.take(1), color, 38.dp, 16f)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(doing, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        if (action != null) Text(action, style = MaterialTheme.typography.bodyLarge, color = colors.accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PreviewAvatar(text: String, color: Color, size: Dp, fontSize: Float) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = fontSize.sp, fontWeight = FontWeight.Bold)
    }
}

// --- shared ------------------------------------------------------------------------------------

@Composable
private fun PreviewCaption(text: String, large: Boolean, modifier: Modifier = Modifier, lines: Int = 1, quiet: Boolean = false) {
    val colors = MaterialTheme.nuvio.colors
    Text(
        text,
        modifier = modifier,
        color = if (quiet) colors.textMuted else colors.textSecondary,
        fontSize = if (large) 16.sp else 12.sp,
        lineHeight = if (large) 21.sp else 15.sp,
        fontWeight = if (quiet) FontWeight.Medium else FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Behind every picture, so one that has not loaded (or never will, offline) is a dark frame, not a hole. */
private val PreviewFloor = Color(0xFF202226)

private val Greyed = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private const val PlayedTitle = "tt0944947"
private const val DownloadedTitle = "tt1475582"

private val EnglishStill = SetupSampleTitle.episodeStillUrl("tt2707408", 1, 2)
private val KoreanStill = SetupSampleTitle.episodeStillUrl("tt10919420", 1, 1)

private val SampleResolutions = listOf("4K", "1080p", "720p")
private val SampleFiles = listOf("4K · 18 GB", "1080p · 8 GB", "1080p · 4 GB", "720p · 2 GB")
