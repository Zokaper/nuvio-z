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
import androidx.media3.ui.PlayerView
import com.nuvio.app.core.ui.RemoteInput
import kotlinx.coroutines.delay

/**
 * Nuvio Z: a film that was on when the TV was switched off comes back a moment after the box wakes.
 *
 * The box opens its home app over whatever was there. An HDR film that shows for a few pictures before
 * that leaves the Xiaomi box sending HDR with nothing in HDR on the screen, and every menu has the
 * wrong colours until the next film ends.
 */
internal class TvWakeHold {
    var holding = false
        private set

    fun stopped(context: Context, picture: View?) {
        val awake = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        if (!RemoteInput.isTelevision || awake) return
        holding = true
        picture?.visibility = View.GONE
    }

    fun release(picture: View?) {
        holding = false
        picture?.visibility = View.VISIBLE
    }

    companion object {
        const val WAKE_MS = 2_500L
    }
}

@Composable
internal fun TvWakeHoldEffect(hold: TvWakeHold, context: Context, view: PlayerView?, onRelease: () -> Unit) {
    if (!RemoteInput.isTelevision) return
    val owner = LocalLifecycleOwner.current
    val released by rememberUpdatedState(onRelease)
    DisposableEffect(owner, view) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) hold.stopped(context, view?.videoSurfaceView)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(owner, view) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!hold.holding) return@repeatOnLifecycle
            delay(TvWakeHold.WAKE_MS)
            hold.release(view?.videoSurfaceView)
            released()
        }
    }
}
