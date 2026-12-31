package com.nuvio.app.core.ui

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import com.nuvio.app.core.debug.isDebugBuild
import kotlin.math.max

/**
 * Nuvio Z: using the app with a remote, a keyboard or a gamepad's D-pad.
 *
 * Android already moves the focus when an arrow is pressed. Three things are missing, and all are
 * done here so no screen has to know about them: showing where the focus is, starting somewhere
 * when nothing is focused, and moving on when Android finds nothing. The last one happens under a
 * floating bar: the page behind it is one full-screen group, which is not "below" the bar.
 *
 * Dialogs, sheets and menus are windows of their own, so each window gets its own [RemoteWindow].
 */
internal object RemoteNavigation {
    private val windows = mutableMapOf<View, RemoteWindow>()

    fun attach(composeView: View) {
        if (composeView in windows || composeView !is RootForTest) return
        val window = RemoteWindow(composeView)
        windows[composeView] = window
        window.attach()
    }

    fun detach(composeView: View) {
        windows.remove(composeView)?.detach()
    }

    /** A window that loses the focus has usually just lost it to a new one. */
    fun attachNewWindows() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        WindowInspector.getGlobalWindowViews().forEach(::attachIn)
    }

    private fun attachIn(view: View) {
        when {
            view is RootForTest -> attach(view)
            view is ViewGroup -> for (index in 0 until view.childCount) attachIn(view.getChildAt(index))
        }
    }
}

private class RemoteWindow(private val composeView: View) {
    private val ring = RemoteFocusRing(composeView)
    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (!focused) composeView.post(RemoteNavigation::attachNewWindows)
    }
    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit
        override fun onViewDetachedFromWindow(view: View) = RemoteNavigation.detach(view)
    }
    private var removeKeyListener: () -> Unit = {}

    fun attach() {
        ring.attach()
        composeView.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        composeView.addOnAttachStateChangeListener(attachListener)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) listenForKeys()
    }

    fun detach() {
        removeKeyListener()
        composeView.removeOnAttachStateChangeListener(attachListener)
        composeView.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
        ring.detach()
    }

    /** Called only for presses that neither the app nor Android's own focus search used. */
    @RequiresApi(Build.VERSION_CODES.P)
    private fun listenForKeys() {
        val listener = View.OnUnhandledKeyEventListener { _, event ->
            event.action == KeyEvent.ACTION_DOWN && onUnusedKey(event.keyCode)
        }
        composeView.addOnUnhandledKeyEventListener(listener)
        removeKeyListener = { composeView.removeOnUnhandledKeyEventListener(listener) }
    }

    private fun onUnusedKey(keyCode: Int): Boolean {
        val isArrow = keyCode in ARROWS
        val isSelect = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
        if (!isArrow && !isSelect) return false
        val selected = ring.selectedBounds()
        val moved = when {
            selected == null -> start()
            isArrow -> step(keyCode, selected)
            else -> false
        }
        if (isDebugBuild) Log.d(TAG, "${KeyEvent.keyCodeToString(keyCode)} from $selected moved=$moved")
        return moved
    }

    /** Nothing is selected: take the first element of the page, not the bar floating over it. */
    private fun start(): Boolean {
        val targets = targets()
        val underBar = targets.filter { it.boundsInRoot.center.y > composeView.height * BAR_FRACTION }
        return underBar.ifEmpty { targets }
            .minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            .focus()
    }

    private fun step(keyCode: Int, from: Rect): Boolean {
        val vertical = keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        val inBar = from.exactCenterY() < composeView.height * BAR_FRACTION
        // Up at the first element of a page that is scrolled down shows its top before leaving it.
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !inBar && scroll(-1)) return true
        val next = targets()
            .mapNotNull { node -> distance(keyCode, from, node.boundsInRoot)?.let { node to it } }
            .minByOrNull { it.second }
            ?.first
        if (next.focus()) return true
        return vertical && !inBar && keyCode == KeyEvent.KEYCODE_DPAD_DOWN && scroll(1)
    }

    /** How far [to] is in the pressed direction, or null when it is not in that direction. */
    private fun distance(keyCode: Int, from: Rect, to: androidx.compose.ui.geometry.Rect): Float? {
        val sideways = max(0f, max(to.left - from.right, from.left - to.right))
        val upright = max(0f, max(to.top - from.bottom, from.top - to.bottom))
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN ->
                if (to.center.y > from.bottom) AHEAD * upright * upright + sideways * sideways else null
            KeyEvent.KEYCODE_DPAD_UP ->
                if (to.center.y < from.top) AHEAD * upright * upright + sideways * sideways else null
            // Sideways stays in the row: the end of a row must not jump to another one.
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (to.center.x > from.right && upright == 0f) sideways else null
            KeyEvent.KEYCODE_DPAD_LEFT -> if (to.center.x < from.left && upright == 0f) sideways else null
            else -> null
        }
    }

    private fun nodes(): List<SemanticsNode> =
        (composeView as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)

    private fun targets(): List<SemanticsNode> = nodes().filter { node ->
        val bounds = node.boundsInRoot
        node.config.getOrNull(SemanticsActions.RequestFocus) != null && !bounds.isEmpty &&
            !(bounds.width >= composeView.width && bounds.height >= composeView.height)
    }

    private fun SemanticsNode?.focus(): Boolean =
        this?.config?.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke() == true

    /** Moves the page itself, for text and pictures nobody can select. */
    private fun scroll(direction: Int): Boolean {
        val page = nodes()
            .filter { node ->
                val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                range != null && node.config.getOrNull(SemanticsActions.ScrollBy) != null &&
                    if (direction > 0) range.value() < range.maxValue() else range.value() > 0f
            }
            .maxByOrNull { it.boundsInRoot.width * it.boundsInRoot.height }
            ?: return false
        val by = direction * page.boundsInRoot.height * PAGE_FRACTION
        return page.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, by) == true
    }

    private companion object {
        const val TAG = "RemoteNavigation"
        const val BAR_FRACTION = 0.12f
        const val PAGE_FRACTION = 0.6f
        const val AHEAD = 13f
        val ARROWS = KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT
    }
}

/**
 * The ring around the selected element, drawn over [composeView] while the app is used without
 * touch. It asks the view where its focus is each time a frame is drawn, and costs nothing when
 * nothing is drawn.
 */
private class RemoteFocusRing(private val composeView: View) : Drawable(), ViewTreeObserver.OnPreDrawListener {
    private val density = composeView.resources.displayMetrics.density
    private val reported = Rect()
    private val next = RectF()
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

    /** Where the focused element is, or null when there is none or it is the whole screen. */
    fun selectedBounds(): Rect? {
        if (!composeView.isFocused) return null
        composeView.getFocusedRect(reported)
        val nothing = reported.isEmpty || reported.left == Int.MIN_VALUE ||
            (reported.width() >= composeView.width && reported.height() >= composeView.height)
        return if (nothing) null else Rect(reported)
    }

    override fun onPreDraw(): Boolean {
        val selected = if (composeView.isInTouchMode) null else selectedBounds()
        next.setEmpty()
        if (selected != null) {
            val gap = 3 * density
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
    val view = LocalView.current
    DisposableEffect(view) {
        val uiMode = view.context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        RemoteInput.isTelevision = uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        RemoteNavigation.attach(view)
        onDispose { RemoteNavigation.detach(view) }
    }
    content()
}
