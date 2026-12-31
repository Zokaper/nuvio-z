package com.nuvio.app.core.ui

import android.app.Activity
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
import android.view.Window
import android.view.inspector.WindowInspector
import android.view.inputmethod.InputMethodManager
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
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
import androidx.compose.ui.window.DialogWindowProvider
import com.nuvio.app.core.debug.isDebugBuild
import kotlin.math.abs
import kotlin.math.max

/**
 * Nuvio Z: using the app with a remote, a keyboard or a gamepad's D-pad.
 *
 * Android already moves the focus when an arrow is pressed. Three things are missing, and all are
 * done here so no screen has to know about them: showing where the focus is, starting somewhere
 * when nothing is focused, and moving on when Android finds nothing. The last one happens under a
 * floating bar: the page behind it is one full-screen group, which is not "below" the bar.
 *
 * It also remembers what was opened, so a new page starts on its content and going back returns to
 * the poster that was pressed, instead of both starting on the bar.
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
    private val ring = RemoteFocusRing(composeView, hidden = ::isBehindModal)
    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (!focused) composeView.post(RemoteNavigation::attachNewWindows)
    }
    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit
        override fun onViewDetachedFromWindow(view: View) = RemoteNavigation.detach(view)
    }
    private var removeKeyListener: () -> Unit = {}
    private var pressed: Rect? = null
    private var pressedPage: List<androidx.compose.ui.geometry.Rect> = emptyList()
    private val opened = ArrayDeque<Rect>()
    private var settling: Runnable? = null
    private var checkedGeneration = -1
    private var behindModal = false

    fun attach() {
        ring.attach()
        composeView.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        composeView.addOnAttachStateChangeListener(attachListener)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) listenForKeys()
        ownWindow()?.let { window ->
            window.callback = RemoteWindowCallback(window.callback ?: return@let, ::onKey)
        }
    }

    /** The activity's or dialog's window. A menu has none, and needs none: its rows draw focus. */
    private fun ownWindow(): Window? {
        val dialog = generateSequence(composeView.parent) { it.parent }
            .filterIsInstance<DialogWindowProvider>().firstOrNull()
        if (dialog != null) return dialog.window
        val window = (composeView.context as? Activity)?.window
        return window?.takeIf { it.decorView === composeView.rootView }
    }

    /** Every press in this window; [dispatch] is the app's own handling. */
    private fun onKey(event: KeyEvent, dispatch: () -> Boolean): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val code = event.keyCode
        if (down) stopSettling()
        if (down && event.repeatCount == 0 && isSelect(code)) {
            pressed = ring.selectedBounds()
            pressedPage = targets().map { it.boundsInRoot }
        }
        // Compose spends the first Back on dropping the selection, so it would take two to go back.
        if (code == KeyEvent.KEYCODE_BACK && ring.selectedBounds() != null) {
            val owner = composeView.findViewTreeOnBackPressedDispatcherOwner()
            if (owner != null) {
                if (!down && !event.isCanceled) {
                    owner.onBackPressedDispatcher.onBackPressed()
                    settle(::returnToOpened)
                }
                return true
            }
        }
        if (code in ARROWS || isSelect(code)) {
            modal()?.let { return onModalKey(it, event, dispatch) }
        }
        val before = ring.selectedBounds()
        // A text field keeps up and down for itself, which would leave no way out of it.
        if (down && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) && isEditing()) {
            if (before != null && step(code, before)) return true
        }
        val handled = dispatch()
        if (RemoteInput.isTelevision) {
            if (down && code in ARROWS && ring.selectedBounds() != before && isEditing()) keepKeyboardClosed()
            if (!down && isSelect(code) && isEditing()) keyboard()?.showSoftInput(composeView, 0)
        }
        // An element without a focus effect changes nothing on screen, so ask for a frame.
        composeView.postInvalidateOnAnimation()
        if (!down && isSelect(code)) onOpened()
        if (!down && code == KeyEvent.KEYCODE_BACK) settle(::returnToOpened)
        return handled
    }

    /** A press while something covers the page: the selection starts, moves and stays inside it. */
    private fun onModalKey(modal: SemanticsNode, event: KeyEvent, dispatch: () -> Boolean): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val code = event.keyCode
        val inside = modal.holdsFocus()
        val before = ring.selectedBounds()
        when {
            !inside -> if (down && code in ARROWS) start()
            isSelect(code) -> {
                dispatch()
                if (!down) {
                    if (RemoteInput.isTelevision && isEditing()) keyboard()?.showSoftInput(composeView, 0)
                    settle { start(contentOnly = true) }
                }
            }
            !down -> dispatch()
            else -> {
                val vertical = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                val used = !(vertical && isEditing()) && dispatch()
                val left = modal()?.holdsFocus() != true
                if (before != null && (left || !used)) step(code, before)
                if (RemoteInput.isTelevision && ring.selectedBounds() != before && isEditing()) keepKeyboardClosed()
            }
        }
        checkedGeneration = -1
        composeView.postInvalidateOnAnimation()
        return true
    }

    private fun modal(): SemanticsNode? =
        if (RemoteInput.modals == 0) null else nodes().lastOrNull { it.config.getOrNull(RemoteModalKey) != null }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.withDescendants() }

    private fun SemanticsNode.holdsFocus(): Boolean =
        withDescendants().any { it.config.getOrNull(SemanticsProperties.Focused) == true }

    /** Asked for every frame, so worked out only after a press or when a modal comes or goes. */
    private fun isBehindModal(): Boolean {
        if (checkedGeneration != RemoteInput.modalGeneration) {
            checkedGeneration = RemoteInput.modalGeneration
            behindModal = modal()?.holdsFocus() == false
        }
        return behindModal
    }

    /** A field opens the keyboard as soon as it is selected, in the way of moving past it. OK opens it. */
    private fun keepKeyboardClosed() {
        for (delay in KEYBOARD_CLOSE_MS) {
            composeView.postDelayed({ keyboard()?.hideSoftInputFromWindow(composeView.windowToken, 0) }, delay)
        }
    }

    private fun keyboard(): InputMethodManager? =
        composeView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

    private fun onOpened() {
        val from = pressed?.takeUnless(::isInBar) ?: return
        opened.addLast(from)
        if (opened.size > REMEMBERED) opened.removeFirst()
        settle { start(contentOnly = true) }
    }

    /** Tries [place] while the new page is loading, for as long as the selection is on the bar. */
    private fun settle(place: () -> Boolean) {
        stopSettling()
        var left = SETTLE_TRIES
        val attempt = object : Runnable {
            override fun run() {
                val selected = ring.selectedBounds()
                val modal = modal()
                val lost = if (modal != null) {
                    modal.config.getOrNull(RemoteModalKey) == true && !modal.holdsFocus()
                } else {
                    !RemoteInput.pictureSelected && (selected == null || isInBar(selected))
                }
                if (lost && place()) {
                    checkedGeneration = -1
                    composeView.postInvalidateOnAnimation()
                    return
                }
                if (--left > 0) composeView.postDelayed(this, SETTLE_EVERY_MS)
            }
        }
        settling = attempt
        composeView.postDelayed(attempt, SETTLE_FIRST_MS)
    }

    private fun stopSettling() {
        settling?.let(composeView::removeCallbacks)
        settling = null
    }

    private fun returnToOpened(): Boolean {
        val targets = targets()
        for (index in opened.indices.reversed()) {
            val target = targets.firstOrNull { it.boundsInRoot.isAt(opened[index]) } ?: continue
            while (opened.size > index) opened.removeLast()
            return target.focus()
        }
        return false
    }

    private fun androidx.compose.ui.geometry.Rect.isAt(other: Rect): Boolean =
        abs(left - other.left) < SAME_PX && abs(top - other.top) < SAME_PX &&
            abs(right - other.right) < SAME_PX && abs(bottom - other.bottom) < SAME_PX

    private fun isInBar(bounds: Rect): Boolean = bounds.exactCenterY() < composeView.height * BAR_FRACTION

    private fun isSelect(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER

    private fun isEditing(): Boolean = nodes().any { node ->
        node.config.getOrNull(SemanticsProperties.Focused) == true &&
            node.config.getOrNull(SemanticsActions.SetText) != null
    }

    fun detach() {
        stopSettling()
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
        if (!isArrow && !isSelect(keyCode)) return false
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
    private fun start(contentOnly: Boolean = false): Boolean {
        val targets = targets()
        val from = pressed
        if (contentOnly && from != null && isPageOf(targets)) {
            val middle = androidx.compose.ui.geometry.Offset(from.exactCenterX(), from.exactCenterY())
            return targets.minByOrNull { (it.boundsInRoot.center - middle).getDistanceSquared() }.focus()
        }
        if (modal() != null) {
            return targets.minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left })).focus()
        }
        // From the picture in the player, the way in is the button in the middle.
        if (RemoteInput.pictureSelected) {
            val middle = androidx.compose.ui.geometry.Offset(composeView.width / 2f, composeView.height / 2f)
            return targets.minByOrNull { (it.boundsInRoot.center - middle).getDistanceSquared() }.focus()
        }
        val underBar = targets.filter { it.boundsInRoot.center.y > composeView.height * BAR_FRACTION }
        return underBar.ifEmpty { if (contentOnly) emptyList() else targets }
            .minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            .focus()
    }

    /** The pressed element went away but its page did not, such as a button that turns into a code. */
    private fun isPageOf(targets: List<SemanticsNode>): Boolean {
        val same = targets.count { it.boundsInRoot in pressedPage }
        return same > 1 && same * 2 >= pressedPage.size
    }

    private fun step(keyCode: Int, from: Rect): Boolean {
        val vertical = keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        val inBar = isInBar(from) && modal() == null
        // Up at the first element of a page that is scrolled down shows its top before leaving it.
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !inBar && scroll(-1)) return true
        val moved = targets()
            .mapNotNull { node -> distance(keyCode, from, node.boundsInRoot)?.let { node to it } }
            .sortedBy { it.second }
            .any { (node, _) -> node.focus() }
        if (moved) return true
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

    private fun targets(): List<SemanticsNode> {
        // A panel's own background takes clicks too, and is as tall as the screen.
        val modal = modal() ?: return targetsIn(nodes())
        return targetsIn(modal.withDescendants()).filter { it.boundsInRoot.height < composeView.height * PANEL_FRACTION }
    }

    private fun targetsIn(nodes: List<SemanticsNode>): List<SemanticsNode> = nodes.filter { node ->
        val bounds = node.boundsInRoot
        node.config.getOrNull(SemanticsActions.RequestFocus) != null && !bounds.isEmpty &&
            node.config.getOrNull(SemanticsProperties.Focused) != true &&
            !(bounds.width >= composeView.width && bounds.height >= composeView.height)
    }

    /** The action's own answer is not reliable (a text field says no and takes it), so look. */
    private fun SemanticsNode?.focus(): Boolean {
        val request = this?.config?.getOrNull(SemanticsActions.RequestFocus)?.action ?: return false
        val before = ring.selectedBounds()
        val moved = request() || ring.selectedBounds() != before
        if (moved && RemoteInput.isTelevision && config.getOrNull(SemanticsActions.SetText) != null) keepKeyboardClosed()
        return moved
    }

    /** Moves the page itself, for text and pictures nobody can select. */
    private fun scroll(direction: Int): Boolean {
        val page = (modal()?.withDescendants() ?: nodes())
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
        const val PANEL_FRACTION = 0.85f
        const val AHEAD = 13f
        val KEYBOARD_CLOSE_MS = longArrayOf(0, 100, 300)
        const val REMEMBERED = 20
        const val SAME_PX = 8f
        const val SETTLE_TRIES = 20
        const val SETTLE_FIRST_MS = 400L
        const val SETTLE_EVERY_MS = 150L
        val ARROWS = KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT
    }
}

/** Passes everything on to [inner], and key presses through [onKey]. */
private class RemoteWindowCallback(
    private val inner: Window.Callback,
    private val onKey: (KeyEvent, () -> Boolean) -> Boolean,
) : Window.Callback by inner {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = onKey(event) { inner.dispatchKeyEvent(event) }

    // Java default methods, which `by` does not pass on.
    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) inner.onPointerCaptureChanged(hasCapture)
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<android.view.KeyboardShortcutGroup>?,
        menu: android.view.Menu?,
        deviceId: Int,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) inner.onProvideKeyboardShortcuts(data, menu, deviceId)
    }
}

/**
 * The ring around the selected element, drawn over [composeView] while the app is used without
 * touch. It asks the view where its focus is each time a frame is drawn, and costs nothing when
 * nothing is drawn.
 */
private class RemoteFocusRing(
    private val composeView: View,
    private val hidden: () -> Boolean,
) : Drawable(), ViewTreeObserver.OnPreDrawListener {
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
        if (!composeView.isFocused || RemoteInput.pictureSelected) return null
        composeView.getFocusedRect(reported)
        val nothing = reported.isEmpty || reported.left == Int.MIN_VALUE ||
            (reported.width() >= composeView.width && reported.height() >= composeView.height)
        return if (nothing) null else Rect(reported)
    }

    override fun onPreDraw(): Boolean {
        val selected = if (composeView.isInTouchMode || hidden()) null else selectedBounds()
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
