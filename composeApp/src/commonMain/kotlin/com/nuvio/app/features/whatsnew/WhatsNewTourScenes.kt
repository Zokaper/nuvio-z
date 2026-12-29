package com.nuvio.app.features.whatsnew

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.nuvio.app.features.calendar.rememberDateText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_offline_detail
import nuvio.composeapp.generated.resources.player_offline_title
import nuvio.composeapp.generated.resources.stall_switched_title
import nuvio.composeapp.generated.resources.stall_undo
import nuvio.composeapp.generated.resources.zwhatsnew_tour_auto_synced
import nuvio.composeapp.generated.resources.zwhatsnew_tour_speech
import nuvio.composeapp.generated.resources.zwhatsnew_tour_subtitle_line
import nuvio.composeapp.generated.resources.zwhatsnew_tour_subtitles
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/*
 * Z (2026-12-29): the moving pictures of the What's New tour. Every scene is a function of one clock in
 * milliseconds, read only while drawing, so a frame costs no recomposition and the render harness can
 * ask for any moment.
 */

/**
 * How the tour is laid out: [compact] is a phone held upright, [short] a phone on its side, [upright] any
 * screen taller than wide. [tightWords]: the words need more than half of a phone, so the scene moves up.
 */
@Immutable
internal data class TourLayout(
    val compact: Boolean,
    val short: Boolean,
    val upright: Boolean = compact,
    val tightWords: Boolean = false,
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp,
)

/**
 * A scene's length and pictures.
 * @param hold the stretch in which the video stands still: the chapter bar waits with it.
 * @param still the moment shown when the device asks for reduced motion.
 * @param stop when the scene comes to rest for good, so an open tour does not draw frames forever.
 */
internal class TourSceneSpec(
    val length: Float,
    val still: Float,
    val stop: Float,
    val hold: ClosedFloatingPointRange<Float>? = null,
    val art: List<String>,
    val thumbnail: String,
) {
    private val held = hold?.let { it.endInclusive - it.start } ?: 0f

    fun isHeld(time: Float): Boolean = hold != null && time >= hold.start && time < hold.endInclusive

    /** Time the video has actually played: the clock without the [hold]. */
    fun played(time: Float): Float = when {
        hold == null || time < hold.start -> time
        time < hold.endInclusive -> hold.start
        else -> time - held
    }

    fun progress(time: Float): Float = (played(time) / (length - held)).coerceIn(0f, 1f)
}

/** One there-and-back of the slow camera drift; every stop lands where the drift is at rest. */
private const val DriftMs = 48_000f
private const val PadStepMs = 1_100f
private val PadSteps = intArrayOf(0, 1, 2, 3, 4, 3, 2, 1)
private val PadPosters = listOf("shogun", "past-lives", "the-pitt", "severance", "fallout")
private val PadBacks = listOf("switch", "subtitles", "back-pitt", "back-severance", "back-fallout")

/** January 2027 as the demo month: which poster airs on which day. */
private val CalendarArt = mapOf(
    1 to "yellowjackets", 3 to "harry-potter", 5 to "only-murders", 6 to "bad-monkey", 7 to "the-pitt",
    8 to "yellowjackets", 10 to "harry-potter", 12 to "only-murders", 13 to "bad-monkey",
    14 to "three-body-problem", 15 to "yellowjackets", 17 to "harry-potter", 19 to "blue-eye-samurai",
    20 to "ahsoka", 22 to "yellowjackets", 24 to "harry-potter", 26 to "only-murders", 27 to "bad-monkey",
)
private const val CalendarDay = 7
/** 1 January 2027, a Friday; the grid starts on the Sunday before it. */
private const val CalendarFirst = 20_819L
private const val CalendarLead = 5

internal val ChangelogTourScene.spec: TourSceneSpec
    get() = when (this) {
        ChangelogTourScene.INTERNET_RECOVERY -> InternetSpec
        ChangelogTourScene.SOURCE_SWITCH -> SwitchSpec
        ChangelogTourScene.SUBTITLE_SYNC -> SyncSpec
        ChangelogTourScene.CALENDAR -> CalendarSpec
        ChangelogTourScene.CONTROLLER -> ControllerSpec
    }

private val InternetSpec = TourSceneSpec(8_200f, 3_300f, DriftMs + 3_300f, 1_700f..5_000f, listOf("offline"), "offline")
private val SwitchSpec = TourSceneSpec(8_600f, 6_000f, DriftMs + 2_000f, 1_500f..3_500f, listOf("switch"), "switch")
private val SyncSpec = TourSceneSpec(8_000f, 6_000f, DriftMs, null, listOf("subtitles"), "subtitles")
private val CalendarSpec = TourSceneSpec(
    5_000f, 5_000f, 5_000f, null, CalendarArt.values.distinct().sortedBy { it != "the-pitt" }.map { "poster-$it" }, "back-pitt",
)
private val ControllerSpec = TourSceneSpec(
    8_800f, 2_800f, 8_800f * 5 - 100f, null, PadPosters.map { "poster-$it" } + PadBacks, "back-severance",
)

/** The tour's pictures, decoded once off the main thread and kept while the tour is open. */
internal class TourArt {
    private val images = mutableStateMapOf<String, ImageBitmap?>()

    operator fun get(name: String): ImageBitmap? = images[name]

    /** Every picture of [spec] has been tried; a missing file leaves its place empty, never the page. */
    fun isReady(spec: TourSceneSpec): Boolean = spec.art.all { it in images }

    suspend fun load(names: List<String>) = names.distinct().forEach { name ->
        if (name !in images) {
            images[name] = withContext(Dispatchers.Default) {
                runCatching { Res.readBytes("files/whatsnew/tour-$name.webp").decodeToImageBitmap() }.getOrNull()
            }
        }
    }
}

@Composable
internal fun rememberTourArt(scenes: List<ChangelogTourScene>): TourArt {
    val art = remember { TourArt() }
    LaunchedEffect(scenes) {
        scenes.forEach { art.load(it.spec.art) }
        art.load(scenes.map { it.spec.thumbnail })
    }
    return art
}

internal val TourEase: Easing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)
private val AlignEase: Easing = CubicBezierEasing(0.6f, 0f, 0.15f, 1f)
private val CameraEase: Easing = CubicBezierEasing(0.66f, 0f, 0.12f, 1f)

/** 0 before [from], 1 after [from] + [duration], eased between. */
private fun ramp(time: Float, from: Float, duration: Float, easing: Easing = LinearEasing): Float =
    easing.transform(((time - from) / duration).coerceIn(0f, 1f))

private fun mix(start: Float, stop: Float, fraction: Float) = start + (stop - start) * fraction

private val TourBlack = Color(0xFF0D0D0D)
private val TourGlass = Color(0xDB080809)
private val TourInk = Color(0xFFF5F7F8)
private val TourSoft = Color(0xFFB8BEC5)
internal val TourYellow = Color(0xFFFFC857)
private val TourGreen = Color(0xFF66C98D)

@Composable
internal fun WhatsNewTourScene(
    scene: ChangelogTourScene,
    time: () -> Float,
    art: TourArt,
    layout: TourLayout,
    modifier: Modifier = Modifier,
) {
    // The scenes are pictures: text inside them grows only a little with the system's text size.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Box(modifier.fillMaxSize().background(TourBlack)) {
            when (scene) {
                ChangelogTourScene.INTERNET_RECOVERY -> InternetScene(time, art, layout)
                ChangelogTourScene.SOURCE_SWITCH -> SwitchScene(time, art, layout)
                ChangelogTourScene.SUBTITLE_SYNC -> SyncScene(time, art, layout)
                ChangelogTourScene.CALENDAR -> CalendarScene(time, art, layout)
                ChangelogTourScene.CONTROLLER -> ControllerScene(time, art, layout)
            }
        }
    }
}

/** What keeps the words readable: under a scene's own pop-ups, over its picture. */
@Composable
private fun BoxScope.TourShade(layout: TourLayout) {
    val deep = Color(0xFF060607)
    Box(
        Modifier.matchParentSize().drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.2f to Color.Transparent))
            if (layout.compact) {
                drawRect(
                    Brush.verticalGradient(
                        0.38f to Color.Transparent, 0.62f to deep.copy(alpha = 0.82f), 1f to deep.copy(alpha = 0.96f),
                    ),
                )
            } else {
                drawRect(
                    Brush.horizontalGradient(
                        0f to deep.copy(alpha = 0.88f), 0.32f to deep.copy(alpha = 0.55f), 0.62f to Color.Transparent,
                    ),
                )
                drawRect(Brush.verticalGradient(0.58f to Color.Transparent, 1f to deep.copy(alpha = 0.86f)))
            }
        },
    )
}

@Composable
private fun TourPicture(image: ImageBitmap?, modifier: Modifier, alignment: Alignment = Alignment.Center) {
    image ?: return
    Image(image, contentDescription = null, modifier = modifier, alignment = alignment, contentScale = ContentScale.Crop)
}

/** The playing video: it drifts slowly, and stands still and dimmed while it waits. */
@Composable
private fun TourVideo(image: ImageBitmap?, spec: TourSceneSpec, time: () -> Float, alignment: Alignment = Alignment.Center) {
    val loaded by animateFloatAsState(if (image != null) 1f else 0f, tween(400), label = "tour_picture")
    TourPicture(
        image,
        Modifier.fillMaxSize().graphicsLayer {
            val now = time()
            val drift = (0.5f - 0.5f * cos(2 * PI * spec.played(now) / DriftMs)).toFloat()
            scaleX = mix(1.03f, 1.15f, drift)
            scaleY = scaleX
            translationX = -0.01f * size.width * drift
            translationY = -0.01f * size.height * drift
            alpha = loaded * (spec.hold?.let { 1f - 0.5f * (ramp(now, it.start, 600f) - ramp(now, it.endInclusive, 600f)) } ?: 1f)
        },
        alignment,
    )
}

/** A message at the top of the video. [shown] goes 0 to 1 as it drops in. */
@Composable
private fun BoxScope.TourPill(title: String, detail: String, layout: TourLayout, shown: () -> Float, action: String? = null) {
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = layout.top + if (layout.compact) 76.dp else if (layout.short) 60.dp else 88.dp)
            .padding(horizontal = if (layout.compact) 16.dp else 32.dp)
            .graphicsLayer {
                val now = shown()
                alpha = now
                translationY = (now - 1f) * 26.dp.toPx()
                scaleX = mix(0.96f, 1f, now)
                scaleY = scaleX
            }
            .clip(RoundedCornerShape(30.dp))
            .background(TourGlass)
            .padding(start = 20.dp, end = if (action != null) 10.dp else 20.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(9.dp).background(TourYellow, CircleShape))
        Column(Modifier.weight(1f, fill = false)) {
            Text(title, style = tourText(16, FontWeight.SemiBold), color = TourInk)
            Text(detail, style = tourText(14), color = TourSoft)
        }
        action?.let {
            Text(
                it,
                style = tourText(14, FontWeight.SemiBold),
                color = Color(0xFF111111),
                maxLines = 1,
                modifier = Modifier.background(TourInk, CircleShape).padding(horizontal = 15.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
internal fun tourText(size: Int, weight: FontWeight = FontWeight.Normal, line: Float = 1.35f): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = size.sp, lineHeight = (size * line).sp, fontWeight = weight, letterSpacing = 0.sp)

@Composable
private fun BoxScope.InternetScene(time: () -> Float, art: TourArt, layout: TourLayout) {
    // Upright, the crop follows the two riders instead of the empty middle of the street.
    TourVideo(art["offline"], InternetSpec, time, if (layout.upright) BiasAlignment(-0.4f, 0f) else Alignment.Center)
    TourShade(layout)
    TourPill(
        stringResource(Res.string.player_offline_title),
        stringResource(Res.string.player_offline_detail),
        layout,
        shown = { ramp(time(), 1_700f, 550f, TourEase) - ramp(time(), 5_000f, 450f, TourEase) },
    )
}

@Composable
private fun BoxScope.SwitchScene(time: () -> Float, art: TourArt, layout: TourLayout) {
    TourVideo(art["switch"], SwitchSpec, time)
    TourShade(layout)
    Box(
        Modifier
            .align(if (layout.compact) BiasAlignment(0f, -0.3f) else Alignment.Center)
            .graphicsLayer { alpha = ramp(time(), 1_500f, 300f) - ramp(time(), 3_500f, 300f) },
    ) {
        Canvas(Modifier.size(52.dp)) {
            val stroke = Stroke(4.dp.toPx())
            val inset = stroke.width / 2
            val box = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(Color.White.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), box, style = stroke)
            drawArc(Color.White, time() * 0.4f % 360f, 90f, false, Offset(inset, inset), box, style = stroke)
        }
    }
    TourPill(
        stringResource(Res.string.stall_switched_title),
        "1080p · WEB-DL",
        layout,
        shown = { ramp(time(), 3_500f, 550f, TourEase) - ramp(time(), 7_800f, 450f, TourEase) },
        action = stringResource(Res.string.stall_undo),
    )
}

/** Speech as bars: tall where someone talks. The three stretches match [SubtitleBlocks]. */
private val SpeechBars: List<Float> = List(44) { index ->
    val x = index / 43f
    val talking = (x > 0.03f && x < 0.27f) || (x > 0.38f && x < 0.6f) || (x > 0.72f && x < 0.95f)
    if (talking) 8f + abs(sin(index * 2.3f) * 18f) else 3f
}
private val SubtitleBlocks = listOf(0.02f to 0.25f, 0.38f to 0.22f, 0.72f to 0.23f)

@Composable
private fun BoxScope.SyncScene(time: () -> Float, art: TourArt, layout: TourLayout) {
    TourVideo(art["subtitles"], SyncSpec, time)
    TourShade(layout)
    BoxWithConstraints(Modifier.matchParentSize()) {
        val width = if (layout.compact) maxWidth - 40.dp else min(maxWidth * 0.46f, 480.dp)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = if (layout.compact) 20.dp else 32.dp)
                .padding(bottom = if (layout.compact) maxHeight * (if (layout.tightWords) 0.53f else 0.47f) else if (layout.short) 86.dp else 138.dp)
                .width(width),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!layout.compact) SubtitleCard(time, Modifier.align(Alignment.End).padding(bottom = 18.dp))
            Text(
                stringResource(Res.string.zwhatsnew_tour_subtitle_line),
                style = tourText(if (layout.compact || layout.short) 21 else 28, line = 1.25f)
                    .copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 8f), textAlign = TextAlign.Center),
                color = Color.White,
                modifier = Modifier.padding(bottom = 16.dp).graphicsLayer {
                    alpha = ramp(time(), 2_700f, 400f, TourEase)
                    translationY = (1f - alpha) * 6.dp.toPx()
                },
            )
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(TourGlass).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SyncTrack(stringResource(Res.string.zwhatsnew_tour_speech), 26.dp) {
                    val bar = 3.dp.toPx()
                    SpeechBars.forEachIndexed { index, bars ->
                        val height = bars.dp.toPx()
                        drawRoundRect(
                            Color.White.copy(alpha = if (bars > 3f) 1f else 0.35f),
                            Offset((size.width - bar) * index / SpeechBars.lastIndex, (size.height - height) / 2),
                            Size(bar, height),
                            CornerRadius(bar / 2),
                        )
                    }
                }
                SyncTrack(stringResource(Res.string.zwhatsnew_tour_subtitles), 18.dp) {
                    val late = 0.09f * size.width * (1f - ramp(time(), 1_500f, 1_100f, AlignEase))
                    val color = lerp(TourYellow, TourGreen, ramp(time(), 2_000f, 500f))
                    SubtitleBlocks.forEach { (start, length) ->
                        drawRoundRect(color, Offset(size.width * start + late, 0f), Size(size.width * length, size.height), CornerRadius(6.dp.toPx()))
                    }
                }
            }
        }
    }
    // Upright, the faces are lower than the top of the picture; anywhere else the card would cover one.
    if (layout.compact) SubtitleCard(time, Modifier.align(Alignment.TopEnd).padding(top = layout.top + 72.dp, end = 20.dp))
}

/** The subtitle card as the subtitle picker shows it. */
@Composable
private fun SubtitleCard(time: () -> Float, modifier: Modifier) {
    Column(
        modifier = modifier
            .graphicsLayer {
                val now = ramp(time(), 2_700f, 550f, TourEase)
                alpha = now
                translationY = (now - 1f) * 22.dp.toPx()
                scaleX = mix(0.96f, 1f, now)
                scaleY = scaleX
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF2F3F4))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SubtitleTag("OpenSubtitles")
            SubtitleTag(stringResource(Res.string.zwhatsnew_tour_auto_synced), synced = true)
        }
        Text("English", style = tourText(15, FontWeight.SemiBold), color = Color(0xFF1B1C1E))
        Text("Past.Lives.2023.1080p.BluRay", style = tourText(13), color = Color(0xFF565B61), maxLines = 1)
    }
}

@Composable
private fun SyncTrack(label: String, height: Dp, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = tourText(14), color = TourSoft, maxLines = 1, modifier = Modifier.width(80.dp))
        // Clipped, so blocks that start late do not run out of the box.
        Canvas(Modifier.weight(1f).height(height).clip(RoundedCornerShape(6.dp)), draw)
    }
}

@Composable
private fun SubtitleTag(text: String, synced: Boolean = false) {
    val ink = Color(0xFF1B1C1E)
    Row(
        Modifier.background(Color(0xFFD5D7DA), CircleShape).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (synced) Icon(Icons.Rounded.Sync, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
        Text(text, style = tourText(13, FontWeight.SemiBold), color = ink, maxLines = 1)
    }
}

/** The camera starts inside one day's poster and pulls back until the whole month is in view. */
@Composable
private fun BoxScope.CalendarScene(time: () -> Float, art: TourArt, layout: TourLayout) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val gap = if (layout.compact) 4.dp else 6.dp
        val width = if (layout.compact) maxWidth - 32.dp else if (layout.upright) min(maxWidth - 64.dp, 580.dp) else min(maxWidth * 0.52f, 540.dp)
        val left = if (layout.compact) 16.dp else maxWidth - 32.dp - width
        val top = layout.top + if (layout.compact) 66.dp else if (layout.short) 20.dp else 74.dp
        val cellWidth = (width - gap * 6) / 7
        val cellHeight = cellWidth / 0.74f
        val titleHeight = 36.dp
        val weekHeight = 20.dp + gap
        val slot = CalendarLead + CalendarDay - 1
        val dayX = (cellWidth + gap) * (slot % 7) + cellWidth / 2
        val dayY = titleHeight + weekHeight + (cellHeight + gap) * (slot / 7) + cellHeight / 2
        val zoom = max(maxWidth / cellWidth, maxHeight / cellHeight) * 1.03f
        val sceneWidth = maxWidth
        val sceneHeight = maxHeight
        val around = { ramp(time(), 670f, 700f) }

        Column(
            Modifier
                .offset(left, top)
                .width(width)
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer {
                    val out = 1f - ramp(time(), 120f, 1_700f, CameraEase)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = mix(1f, zoom, out)
                    scaleY = scaleX
                    translationX = (sceneWidth / 2 - left - dayX * zoom).toPx() * out
                    translationY = (sceneHeight / 2 - top - dayY * zoom).toPx() * out
                },
        ) {
            Box(Modifier.height(titleHeight).graphicsLayer { alpha = around() }) {
                Text(rememberDateText(CalendarFirst, "MMMMy"), style = tourText(22, FontWeight.Bold, 1.2f), color = TourInk, modifier = Modifier.padding(start = 4.dp))
            }
            Row(Modifier.height(weekHeight).graphicsLayer { alpha = around() }, horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(7) { index ->
                    Text(
                        rememberDateText(CalendarFirst - CalendarLead + index, "EEE"),
                        style = tourText(13, FontWeight.SemiBold).copy(textAlign = TextAlign.Center),
                        color = Color(0xFF969CA3),
                        maxLines = 1,
                        modifier = Modifier.width(cellWidth),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                repeat(6) { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(7) { column ->
                            val index = week * 7 + column - CalendarLead + 1
                            CalendarCell(index, art, time, around, Modifier.size(cellWidth, cellHeight), layout.compact)
                        }
                    }
                }
            }
        }
    }
    TourShade(layout)
}

@Composable
private fun CalendarCell(day: Int, art: TourArt, time: () -> Float, around: () -> Float, modifier: Modifier, compact: Boolean) {
    val inMonth = day in 1..31
    val picked = day == CalendarDay
    val shape = RoundedCornerShape(if (compact) 7.dp else 10.dp)
    Box(
        modifier
            .graphicsLayer { alpha = if (picked) 1f else around() * if (inMonth) 1f else 0.4f }
            .drawBehind {
                if (!picked) return@drawBehind
                // The ring lands last, once the month is in view.
                val ring = ramp(time(), 1_420f, 500f)
                val out = 4.dp.toPx() * ring
                drawRoundRect(
                    Color.White.copy(alpha = ring), Offset(-out, -out), Size(size.width + out * 2, size.height + out * 2),
                    CornerRadius((if (compact) 11.dp else 14.dp).toPx()), Stroke(2.dp.toPx()),
                )
            }
            .clip(shape)
            .background(if (inMonth) Color(0xFF242424) else Color.Transparent),
    ) {
        val poster = CalendarArt[day]?.let { art["poster-$it"] }
        if (poster != null) {
            TourPicture(poster, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = if (picked) ramp(time(), 920f, 500f) else 1f }
                    .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.62f), 0.45f to Color.Transparent)),
            )
        }
        Text(
            (if (day < 1) day + 31 else if (day > 31) day - 31 else day).toString(),
            style = tourText(if (compact) 13 else 14, FontWeight.SemiBold),
            color = TourInk,
            modifier = Modifier.padding(start = if (compact) 5.dp else 7.dp, top = if (compact) 2.dp else 4.dp)
                .graphicsLayer { alpha = if (picked) ramp(time(), 920f, 500f) else 1f },
        )
    }
}

/** Where the focus ring is, in posters: whole at rest, between two while it moves. */
private fun padFocus(time: Float): Float {
    val step = (time / PadStepMs).toInt()
    val to = PadSteps[step % PadSteps.size]
    val from = if (step == 0) to else PadSteps[(step - 1) % PadSteps.size]
    return mix(from.toFloat(), to.toFloat(), ramp(time % PadStepMs, 0f, 400f, TourEase))
}

/** The d-pad key held right now: 1 right, -1 left, 0 none. */
private fun padKey(time: Float): Int {
    val step = (time / PadStepMs).toInt()
    if (step == 0 || time % PadStepMs > 260f) return 0
    return if (PadSteps[step % PadSteps.size] > PadSteps[(step - 1) % PadSteps.size]) 1 else -1
}

@Composable
private fun BoxScope.ControllerScene(time: () -> Float, art: TourArt, layout: TourLayout) {
    PadBacks.forEachIndexed { index, name ->
        TourPicture(
            art[name],
            Modifier.fillMaxSize().graphicsLayer {
                val now = time()
                val step = (now / PadStepMs).toInt()
                val fade = ramp(now % PadStepMs, 0f, 800f)
                val to = PadSteps[step % PadSteps.size]
                val from = if (step == 0) to else PadSteps[(step - 1) % PadSteps.size]
                alpha = 0.5f * if (to == from) (if (index == to) 1f else 0f) else when (index) {
                    to -> fade
                    from -> 1f - fade
                    else -> 0f
                }
            },
        )
    }
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to TourBlack.copy(alpha = 0.1f), 0.94f to TourBlack)))
    TourShade(layout)
    BoxWithConstraints(Modifier.matchParentSize()) {
        val posterWidth = when {
            layout.compact -> maxWidth * 0.15f
            layout.short -> 58.dp
            else -> (maxWidth * 0.082f).coerceIn(58.dp, 92.dp)
        }
        val gap = if (layout.compact) 10.dp else 14.dp
        val padWidth = if (layout.compact) maxWidth * 0.46f else if (layout.short) 120.dp else (maxWidth * 0.19f).coerceIn(130.dp, 220.dp)
        Column(
            modifier = if (layout.compact) {
                Modifier.align(Alignment.TopCenter).padding(top = layout.top + 84.dp)
            } else {
                Modifier.align(Alignment.CenterEnd).width(maxWidth * 0.56f).padding(end = 32.dp, bottom = 60.dp)
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (layout.short) 14.dp else 30.dp),
        ) {
            Row(
                Modifier.drawWithContent {
                    drawContent()
                    val focus = padFocus(time())
                    val width = posterWidth.toPx()
                    val height = width * 1.5f
                    val grown = 1.1f
                    val x = focus * (width + gap.toPx()) - width * (grown - 1f) / 2
                    drawRoundRect(
                        Color.White, Offset(x, -height * (grown - 1f) / 2), Size(width * grown, height * grown),
                        CornerRadius(13.dp.toPx()), Stroke(3.dp.toPx()),
                    )
                },
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                PadPosters.forEachIndexed { index, name ->
                    val near = { (1f - abs(padFocus(time()) - index)).coerceIn(0f, 1f) }
                    Box(
                        Modifier.size(posterWidth, posterWidth * 1.5f).graphicsLayer {
                            scaleX = 1f + 0.1f * near()
                            scaleY = scaleX
                            alpha = mix(0.65f, 1f, near())
                        }.clip(RoundedCornerShape(12.dp)),
                    ) { TourPicture(art["poster-$name"], Modifier.fillMaxSize()) }
                }
            }
            TourGamepad(padWidth) { padKey(time()) }
        }
    }
}

private const val PadBody = "M58 14h104c26 0 38 20 46 54 6 27 8 58-10 62-17 4-27-16-38-32-5-7-10-8-18-8H78c-8 0-13 1-18 8-11 16-21 36-38 32C4 126 6 95 12 68 20 34 32 14 58 14z"
private const val PadTop = "M58 15h104c22 0 34 15 42 42-10-17-24-26-42-26H58c-18 0-32 9-42 26 8-27 20-42 42-42z"

@Composable
private fun TourGamepad(width: Dp, key: () -> Int) {
    val body = remember { PathParser().parsePathString(PadBody).toPath() }
    val top = remember { PathParser().parsePathString(PadTop).toPath() }
    Canvas(Modifier.size(width, width * (140f / 220f))) {
        val pressed = key()
        val button = Color(0xFF4A4E55)
        val edge = Color(0xFF6B7078)
        withTransform({ scale(size.width / 220f, size.width / 220f, Offset.Zero) }) {
            drawPath(body, Color(0xFF25282D))
            drawPath(body, edge, style = Stroke(2f))
            drawPath(top, Color(0xFF363A41))
            val arm = Size(12f, 12f)
            listOf(Offset(53f, 34f), Offset(53f, 58f), Offset(53f, 46f)).forEach { drawRect(button, it, arm) }
            drawRect(if (pressed < 0) Color.White else button, Offset(41f, 46f), arm)
            drawRect(if (pressed > 0) Color.White else button, Offset(65f, 46f), arm)
            listOf(Offset(161f, 37f), Offset(161f, 67f), Offset(146f, 52f), Offset(176f, 52f)).forEach { drawCircle(button, 7f, it) }
            listOf(Offset(84f, 80f), Offset(136f, 80f)).forEach {
                drawCircle(Color(0xFF15171A), 13f, it)
                drawCircle(edge, 13f, it, style = Stroke(2f))
            }
            drawRoundRect(button, Offset(100f, 40f), Size(20f, 7f), CornerRadius(3.5f))
        }
    }
}
