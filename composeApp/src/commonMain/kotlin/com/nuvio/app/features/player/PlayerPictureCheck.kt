package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import co.touchlab.kermit.Logger
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_no_supported_video_track
import org.jetbrains.compose.resources.getString

/*
 * Nuvio Z: sound without a picture, on the players built on mpv.
 *
 * When mpv cannot decode a file's picture it drops that track and plays the sound, and reports no error. The
 * viewer sat in front of a black screen and no other source was tried. Android's main player answers the same
 * question from its own tracks (`VideoPresentation.kt`), and the rule here is the same one: evidence, never a
 * timer, so a slow start is not taken for a missing picture.
 */

private val pictureLog = Logger.withTag("PlaybackPicture")
private const val CHECK_INTERVAL_MS = 1_500L

/** mpv's properties are read one after the other, and a switch in between would look like this for a moment. */
private const val CHECKS_TO_BE_SURE = 2

/**
 * Whether mpv has dropped the picture by itself. Measured on libmpv (2026-12-27): `vid` is then `no` while the
 * option still says `auto`. When the app switches the picture off, as the iPhone does in the background, the
 * option says `no` as well. A file with nothing but sound, or only a cover, has no picture to miss.
 */
internal fun mpvGaveUpOnPicture(property: (String) -> String?): Boolean {
    if (property("vid") != "no") return false
    val asked = property("options/vid")
    if (asked.isNullOrBlank() || asked == "no") return false
    return mpvHasPictureTrack(property("track-list"))
}

private fun mpvHasPictureTrack(trackListJson: String?): Boolean {
    if (trackListJson.isNullOrBlank()) return false
    return runCatching {
        Json.parseToJsonElement(trackListJson).jsonArray.any { element ->
            val track = element as? JsonObject ?: return@any false
            fun flag(name: String) = track[name]?.jsonPrimitive?.booleanOrNull == true
            track["type"]?.jsonPrimitive?.contentOrNull == "video" && !flag("image") && !flag("albumart")
        }
    }.getOrDefault(false)
}

/** Fails a source whose picture cannot be shown, so that the next one is tried or the viewer is told. */
@Composable
internal fun PlayerScreenRuntime.BindPictureCheckEffect() {
    LaunchedEffect(activePlaybackKey) {
        var timesMissing = 0
        while (true) {
            delay(CHECK_INTERVAL_MS)
            // ⚠ A size alone proves nothing: with no picture, mpv on Android still opens an empty window and that
            // has a size too. mpv drops the picture before it reports the file as loaded, so ask after that.
            val hasLoadedWithSize = playbackSnapshot.run { videoWidth > 0 && durationMs > 0L && !isLoading }
            val isMissing = errorMessage == null && playerController?.hasGivenUpOnPicture() == true
            if (hasLoadedWithSize && !isMissing) return@LaunchedEffect
            timesMissing = if (isMissing) timesMissing + 1 else 0
            if (timesMissing < CHECKS_TO_BE_SURE) continue
            pictureLog.w { "sound without a picture: $activeStreamTitle at ${playbackSnapshot.positionMs}ms" }
            // The engine itself is content and would play on under the error.
            playerController?.pause()
            failPlaybackFatally(getString(Res.string.player_no_supported_video_track))
            return@LaunchedEffect
        }
    }
}
