package com.nuvio.app.features.player

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.autosync.SubtitleSyncNotice
import com.nuvio.app.features.playback.PlaybackLoadingScreen
import com.nuvio.app.features.playback.PlaybackLoadingState
import com.nuvio.app.features.playback.PlaybackProgressStep
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.Test

/**
 * Draws what the phone's player says about subtitle sync to `composeApp/build/subtitle-sync-render/`.
 *
 * ```
 * ./gradlew :composeApp:testAndroidHostTest --rerun --tests "*SubtitleSyncRenderHarness"
 * ```
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land-xhdpi", application = Application::class)
class SubtitleSyncRenderHarness {
    @get:Rule val compose = createComposeRule()

    @Test fun busy() = pill(SubtitleSyncNotice.Busy)
    @Test fun small() = pill(SubtitleSyncNotice.BusySmall)
    @Test fun synced() = pill(SubtitleSyncNotice.Synced)
    @Test fun switched() = pill(SubtitleSyncNotice.Switched)
    @Test fun failed() = pill(SubtitleSyncNotice.Failed)
    @Test @Config(qualifiers = "w393dp-h852dp-port-xhdpi") fun failedUpright() = pill(SubtitleSyncNotice.Failed, "failed-upright")

    @Test fun hold() = draw("hold") { Hold() }
    @Test @Config(qualifiers = "w393dp-h852dp-port-xhdpi") fun holdUpright() = draw("hold-upright") { Hold() }

    @Composable
    private fun Hold() = PlaybackLoadingScreen(
        state = PlaybackLoadingState(
            step = PlaybackProgressStep.StartingPlayback,
            stageOverride = "Syncing subtitles…",
            stageDetail = "Starts within 12 seconds",
        ),
        artwork = null,
        logo = null,
        title = "Mayday",
        formatSize = { it.toString() },
        onBack = {},
        onPlayNow = {},
    )

    private fun pill(notice: SubtitleSyncNotice, name: String = notice.name.lowercase()) = draw(name) {
        MobilePartyOverlays(
            partyStatus = subtitleSyncStatus(notice),
            state = PlayerControlsState(),
            locked = false,
            controlsVisible = false,
            gestureFeedbackShowing = false,
            horizontalSafePadding = 0.dp,
            socialCard = null,
            onDismissSocialCard = {},
            onEvent = { _, _ -> true },
        )
    }

    private fun draw(name: String, content: @Composable BoxScope.() -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3A4A5E), Color(0xFF1B1F27), Color(0xFF57402B))))) { content() }
            }
        }
        repeat(20) { compose.mainClock.advanceTimeBy(100); Thread.sleep(50) }
        val out = File("build/subtitle-sync-render").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
