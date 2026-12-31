package com.nuvio.app.core.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import com.nuvio.app.core.debug.isDebugBuild

/**
 * Nuvio Z: using the app with a remote, a keyboard or a gamepad's D-pad.
 *
 * Android already moves the focus when an arrow is pressed. What it does not do is show where the
 * focus is, or find a way back in when no element holds it. Both are done here, around the whole
 * app, so no screen has to know about it.
 */
internal object RemoteNavigation {
    private const val TAG = "RemoteNavigation"

    var focusManager: FocusManager? = null
    var hasFocus: Boolean = false
    var ring: RemoteFocusRing? = null

    /** Wraps the activity's own key handling: [dispatch] runs first and usually does the work. */
    fun onKeyEvent(event: KeyEvent, dispatch: () -> Boolean): Boolean {
        val direction = event.direction()
        if (direction == null || event.action != KeyEvent.ACTION_DOWN) return dispatch()

        val before = ring?.selectedBounds()
        val hadFocus = hasFocus
        val handled = dispatch()
        // Nothing was selected and nothing is now: start at the first element of the screen.
        val recovered = !hadFocus && !hasFocus && focusManager?.moveFocus(FocusDirection.Next) == true
        if (isDebugBuild) {
            Log.d(
                TAG,
                "$direction handled=$handled focus=$hadFocus->$hasFocus recovered=$recovered " +
                    "$before -> ${ring?.selectedBounds()}",
            )
        }
        return handled || recovered
    }

    private fun KeyEvent.direction(): FocusDirection? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> FocusDirection.Up
        KeyEvent.KEYCODE_DPAD_DOWN -> FocusDirection.Down
        KeyEvent.KEYCODE_DPAD_LEFT -> FocusDirection.Left
        KeyEvent.KEYCODE_DPAD_RIGHT -> FocusDirection.Right
        else -> null
    }
}

/**
 * The ring around the selected element, drawn over [composeView] while the app is used without
 * touch. It asks the view where its focus is each time a frame is drawn, and costs nothing when
 * nothing is drawn.
 */
internal class RemoteFocusRing(private val composeView: View) : Drawable(), ViewTreeObserver.OnPreDrawListener {
    private val density = composeView.resources.displayMetrics.density
    private val reported = Rect()
    private val shown = RectF()
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6 * density
        color = Color.argb(140, 0, 0, 0)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
        color = Color.WHITE
    }

    fun attach() {
        composeView.overlay.add(this)
        composeView.viewTreeObserver.addOnPreDrawListener(this)
    }

    fun detach() {
        composeView.viewTreeObserver.removeOnPreDrawListener(this)
        composeView.overlay.remove(this)
    }

    /** Where the focused element is, or null when the view answers with itself or with nothing. */
    fun selectedBounds(): Rect? {
        if (!composeView.isFocused) return null
        composeView.getFocusedRect(reported)
        val nothing = reported.isEmpty || reported.left == Int.MIN_VALUE ||
            (reported.width() >= composeView.width && reported.height() >= composeView.height)
        return if (nothing) null else Rect(reported)
    }

    override fun onPreDraw(): Boolean {
        val selected = if (composeView.isInTouchMode) null else selectedBounds()
        val gap = 3 * density
        val next = RectF()
        if (selected != null) {
            next.set(selected)
            next.inset(-gap, -gap)
        }
        if (next != shown) {
            shown.set(next)
            setBounds(0, 0, composeView.width, composeView.height)
            composeView.invalidate()
        }
        return true
    }

    override fun draw(canvas: Canvas) {
        if (shown.isEmpty) return
        // Pills and round buttons get a round ring, cards a rounded rectangle.
        val radius = minOf(minOf(shown.width(), shown.height()) / 2f, 16 * density)
        canvas.drawRoundRect(shown, radius, radius, shade)
        canvas.drawRoundRect(shown, radius, radius, line)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

@Composable
internal fun RemoteNavigationHost(content: @Composable () -> Unit) {
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    DisposableEffect(view, focusManager) {
        val ring = RemoteFocusRing(view)
        ring.attach()
        RemoteNavigation.focusManager = focusManager
        RemoteNavigation.ring = ring
        onDispose {
            ring.detach()
            if (RemoteNavigation.ring === ring) {
                RemoteNavigation.ring = null
                RemoteNavigation.focusManager = null
            }
        }
    }
    Box(Modifier.fillMaxSize().onFocusChanged { RemoteNavigation.hasFocus = it.hasFocus }) { content() }
}
