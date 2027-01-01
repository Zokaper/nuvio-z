package com.nuvio.app.features.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.rememberArtworkBackdrop
import com.nuvio.app.features.details.MetaScreenSectionKey

/** The screens of [TvTitlePage]. Each row belongs to one, and the menu leads to them by name. */
internal enum class TvTitleScreen { Menu, Episodes, Similar, Trailers, Details }

internal fun tvTitleScreenOf(rowKey: String): TvTitleScreen = when (rowKey) {
    MetaScreenSectionKey.EPISODES.name -> TvTitleScreen.Episodes
    MetaScreenSectionKey.COLLECTION.name, MetaScreenSectionKey.MORE_LIKE_THIS.name -> TvTitleScreen.Similar
    MetaScreenSectionKey.TRAILERS.name -> TvTitleScreen.Trailers
    else -> TvTitleScreen.Details
}

/**
 * The page's dark, taken from its picture: the same hue, much darker and never loud. Strong colours
 * count for more, or every page would come out the grey that all pictures average to.
 */
internal fun tvTint(pixels: List<Color>): Color {
    var red = 0f
    var green = 0f
    var blue = 0f
    var total = 0f
    pixels.forEach { pixel ->
        val high = maxOf(pixel.red, pixel.green, pixel.blue)
        val low = minOf(pixel.red, pixel.green, pixel.blue)
        val weight = 0.05f + (high - low)
        red += pixel.red * weight
        green += pixel.green * weight
        blue += pixel.blue * weight
        total += weight
    }
    if (total <= 0f) return Color(0xFF0D0D0D)
    red /= total
    green /= total
    blue /= total
    val high = maxOf(red, green, blue)
    val low = minOf(red, green, blue)
    val spread = high - low
    val sum = high + low
    if (spread < 0.004f) return Color.hsl(0f, 0f, TINT_LIGHT)
    val hue = when (high) {
        red -> 60f * ((green - blue) / spread)
        green -> 60f * ((blue - red) / spread + 2f)
        else -> 60f * ((red - green) / spread + 4f)
    }
    val strength = spread / (if (sum > 1f) 2f - sum else sum).coerceAtLeast(0.01f)
    return Color.hsl((hue + 360f) % 360f, strength.coerceIn(0f, 0.45f), TINT_LIGHT)
}

internal class TvPageTone(val tint: State<Color>, val soft: ImageBitmap?)

/** What is taken from [picture]: the page's colour, and the blur behind a list. The last one stays until the next is there. */
@Composable
internal fun rememberTvPageTone(picture: String?): TvPageTone {
    val now = rememberArtworkBackdrop(picture)
    var last by remember { mutableStateOf<ImageBitmap?>(null) }
    if (now != null) last = now
    val soft = now ?: last
    val plain = MaterialTheme.colorScheme.background
    val target = remember(soft, plain) {
        soft?.let { bitmap ->
            val map = bitmap.toPixelMap()
            val step = (map.width / 24).coerceAtLeast(1)
            tvTint((0 until map.height step step).flatMap { y -> (0 until map.width step step).map { x -> map[x, y] } })
        } ?: plain
    }
    val tint = animateColorAsState(target, tween(360), label = "tv_tint")
    return TvPageTone(tint, soft)
}

/**
 * The picture over the whole page. It goes out into the page's own colour on the left and at the
 * bottom, further when rows stand on it, and is only a blur behind the episodes.
 */
@Composable
internal fun BoxScope.TvTitlePicture(image: String?, tone: TvPageTone, screen: TvTitleScreen) {
    val tint by tone.tint
    Box(Modifier.fillMaxSize().drawWithContent { drawRect(tint) })
    Crossfade(image, Modifier.align(Alignment.TopEnd).width(PictureWidth).height(PictureWidth * 9f / 16f), tween(360), label = "tv_title_picture") { shown ->
        if (!shown.isNullOrBlank()) {
            NuvioAsyncImage(
                model = shown,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
            )
        }
    }
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val side = Brush.horizontalGradient(*tvFade(tint, solid = 0.09f, clear = 0.74f))
            val bottom = Brush.verticalGradient(*tvFade(tint, solid = 0.912f, clear = 0.46f))
            onDrawBehind {
                drawRect(side)
                drawRect(bottom)
            }
        },
    )
    val rows by animateFloatAsState(if (screen == TvTitleScreen.Menu) 0f else 1f, tween(260), label = "tv_rows_veil")
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = rows }.drawWithCache {
            val side = Brush.horizontalGradient(*tvFade(tint, solid = 0.15f, clear = 0.82f, most = 0.7f))
            val bottom = Brush.verticalGradient(*tvFade(tint, solid = 0.66f, clear = 0.1f))
            onDrawBehind {
                drawRect(side)
                drawRect(bottom)
            }
        },
    )
    val list by animateFloatAsState(if (screen == TvTitleScreen.Episodes) 1f else 0f, tween(260), label = "tv_list_veil")
    if (list > 0f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = list }.drawWithContent { drawRect(tint); drawContent(); drawRect(Color.Black.copy(alpha = 0.64f)) }) {
            tone.soft?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

/** From [solid] to [clear] without an edge at either end, which a bright picture would show. */
private fun tvFade(tint: Color, solid: Float, clear: Float, most: Float = 1f): Array<Pair<Float, Color>> {
    val stops = (0..FADE_STEPS).map { step ->
        val t = step / FADE_STEPS.toFloat()
        (solid + (clear - solid) * t) to tint.copy(alpha = most * (1f - t * t * (3f - 2f * t)))
    }
    return (if (solid < clear) stops else stops.reversed()).toTypedArray()
}

/** Facts in one quiet line, the score first. */
@Composable
internal fun TvQuietFacts(facts: List<String>, age: String?, imdb: String?, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, lineHeight = 22.sp)
    val shown = facts.filter { it.isNotBlank() }
    val ageAt = if (shown.size > 2) shown.lastIndex else shown.size
    Row(modifier.height(24.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        imdb?.let { Text("$it IMDb", style = style.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1) }
        for (at in 0..shown.size) {
            if (at == ageAt) {
                age?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        text = it,
                        modifier = Modifier
                            .drawWithContent {
                                drawContent()
                                drawRoundRect(Color.White.copy(alpha = 0.4f), cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx()))
                            }
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                        style = style.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
                        color = TvQuietText,
                        maxLines = 1,
                    )
                }
            }
            shown.getOrNull(at)?.let { Text(it, style = style, color = TvQuietText, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

internal class TvTitleButton(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val note: String? = null,
    val enabled: Boolean = true,
    val onHold: (() -> Unit)? = null,
    val onOpen: () -> Unit,
)

/** The page's menu: words under each other, and the selected one is white. */
@Composable
internal fun TvTitleMenu(buttons: List<TvTitleButton>, selected: Int, onTap: (TvTitleButton) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.width(330.dp)) {
        buttons.forEachIndexed { at, button ->
            TvMenuLine(button.label, at == selected, button.note, button.icon, button.enabled, onTap = { onTap(button) })
        }
    }
}

@Composable
internal fun TvMenuLine(
    label: String,
    selected: Boolean,
    note: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    /** Open, while the remote is somewhere else. */
    current: Boolean = false,
    onTap: () -> Unit,
) {
    val color = if (selected) TvOnSelected else Color.White.copy(alpha = if (!enabled) 0.4f else if (current) 1f else 0.82f)
    Row(
        Modifier
            .fillMaxWidth()
            .height(MenuLine)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White.copy(alpha = if (enabled) 1f else 0.6f) else if (current) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .tvTap(onTap)
            .padding(horizontal = MenuInset),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(23.dp)) }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        note?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 21.sp), color = color.copy(alpha = color.alpha * 0.68f), maxLines = 1)
        }
    }
}

@Composable
internal fun TvSeasonList(content: TvTitleContent, selected: Boolean, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val at = content.seasons.indexOf(content.season).coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (at - 4).coerceAtLeast(0))
    LaunchedEffect(at) { list.animateScrollToItem((at - 4).coerceAtLeast(0)) }
    LazyColumn(modifier, state = list, userScrollEnabled = false) {
        itemsIndexed(content.seasons) { _, season ->
            val open = season == content.season
            TvMenuLine(
                label = content.seasonLabel(season),
                selected = selected && open,
                note = content.episodeCount(season).toString(),
                current = open && content.seasons.size > 1,
                onTap = { onPick(season) },
            )
        }
    }
}

/** Episodes under each other. The selected one stays in its place, and the list moves past it. */
@Composable
internal fun TvEpisodeList(row: TvPageRow, at: Int, selected: Boolean, onTap: (TvPageCard) -> Unit, modifier: Modifier = Modifier) {
    val list = remember(row.cards.firstOrNull()?.key) { LazyListState(firstVisibleItemIndex = at) }
    LaunchedEffect(at, row.cards.size, list) { list.animateScrollToItem(at) }
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 96.dp, bottom = 440.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        userScrollEnabled = false,
    ) {
        itemsIndexed(row.cards, key = { _, card -> card.key }) { index, card ->
            Box(Modifier.fillMaxWidth().tvTap { onTap(card) }) { card.content(selected && index == at) }
        }
    }
}

internal val TvQuietText = Color.White.copy(alpha = 0.72f)
internal val MenuLine = 46.dp

/** The menu's words line up with the rest of the page, so its white block stands out to the left. */
internal val MenuInset = 17.dp
private val PictureWidth = 1100.dp
private const val TINT_LIGHT = 0.052f
private const val FADE_STEPS = 12
