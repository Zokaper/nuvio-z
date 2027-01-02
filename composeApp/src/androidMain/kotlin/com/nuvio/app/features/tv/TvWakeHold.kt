package com.nuvio.app.features.tv

import android.content.Context
import android.os.PowerManager
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoTimeoutException
import androidx.media3.ui.PlayerView
import com.nuvio.app.core.ui.RemoteInput
import kotlinx.coroutines.delay

/**
 * Nuvio Z: a film that was on when the TV was switched off comes back a moment after the box wakes.
 *
 * The box opens its home app over whatever was there. An HDR film that shows for a few pictures before
 * that leaves the Xiaomi box sending HDR with nothing in HDR on the screen, and every menu has the
 * wrong colours until the next film ends.
 *
 * Switching the TV off also pauses the film, and gives the video decoder back. One that was kept through
 * standby never showed another picture (2027-01-02): the film stood still until the app took it for a bad
 * source and opened another. The source itself stays open, so nothing has to load again.
 */
internal class TvWakeHold {
    var holding = false
        private set

    fun stopped(context: Context, player: Player, picture: View?, pause: () -> Unit) {
        if (!isSwitchedOff(context)) return
        holding = true
        pause()
        player.pause()
        player.setVideoDisabled(true)
        picture?.visibility = View.GONE
    }

    fun release(player: Player, picture: View?) {
        holding = false
        picture?.visibility = View.VISIBLE
        player.setVideoDisabled(false)
    }

    private fun Player.setVideoDisabled(disabled: Boolean) {
        trackSelectionParameters = trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled)
            .build()
    }

    companion object {
        const val WAKE_MS = 2_500L

        /** A TV that goes to standby takes the box with it. */
        fun isSwitchedOff(context: Context): Boolean = RemoteInput.isTelevision &&
            !(context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
    }
}

/**
 * A player that took too long to close says so while it closes. By then the next source is opening, and
 * the error was taken for that one's: it went to libmpv, without HDR, for nothing.
 */
internal fun Throwable.isFromClosing(): Boolean =
    (cause as? ExoTimeoutException)?.timeoutOperation == ExoTimeoutException.TIMEOUT_OPERATION_RELEASE

@Composable
internal fun TvWakeHoldEffect(
    hold: TvWakeHold,
    context: Context,
    player: Player,
    view: PlayerView?,
    pause: () -> Unit,
    onRelease: () -> Unit,
) {
    if (!RemoteInput.isTelevision) return
    val owner = LocalLifecycleOwner.current
    val released by rememberUpdatedState(onRelease)
    val paused by rememberUpdatedState(pause)
    DisposableEffect(owner, player, view) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) hold.stopped(context, player, view?.videoSurfaceView) { paused() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(owner, player, view) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!hold.holding) return@repeatOnLifecycle
            delay(TvWakeHold.WAKE_MS)
            TvFrameRateSwitch.matchAgain()
            hold.release(player, view?.videoSurfaceView)
            released()
        }
    }
}
