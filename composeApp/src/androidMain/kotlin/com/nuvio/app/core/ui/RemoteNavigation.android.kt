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
import android.os.SystemClock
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.window.DialogWindowProvider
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
@OptIn(ExperimentalFoundationApi::class)
internal object RemoteNavigation {
    private var stillUntil = 0L

    /**
     * A TV scrolls whatever gets selected towards the middle. That is right for the arrows, but a page
     * that gets its first selection slid down and back up, so what is on screen already stays there.
     */
    fun holdStill() {
        stillUntil = SystemClock.uptimeMillis() + 300L
    }

    fun scrollFreely() {
        stillUntil = 0L
    }

    fun stillUnlessHidden(usual: BringIntoViewSpec) = object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
            if (SystemClock.uptimeMillis() < stillUntil && offset >= 0f && offset + size <= containerSize) 0f
            else usual.calculateScrollDistance(offset, size, containerSize)
    }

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
    private val ring = RemoteFocusRing(
        composeView = composeView,
        hidden = { isBehindModal() || isLost() },
        drawnByItself = { selfDriven != null || pictureSelected },
        selectedNode = ::focusedNode,
        onNothingSelected = ::selectSomethingSoon,
    )
    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (!focused) composeView.post(RemoteNavigation::attachNewWindows)
    }
    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit
        override fun onViewDetachedFromWindow(view: View) = RemoteNavigation.detach(view)
    }
    /** Home, the menu and the player's picture are in the page's window; a dialog over them has its own selection. */
    private val isPage = (composeView.context as? Activity)?.window?.decorView === composeView.rootView
    private val selfDriven get() = RemoteInput.selfDriven.takeIf { isPage }
    private val pictureSelected get() = isPage && RemoteInput.pictureSelected
    private var removeKeyListener: () -> Unit = {}
    private var pressed: Rect? = null
    private var pressedPage: List<androidx.compose.ui.geometry.Rect> = emptyList()
    private val opened = ArrayDeque<Rect>()
    private var settling: Runnable? = null
    /** What was selected when the page started to change, and whether the selection has a place again. */
    private var settledOn: Int? = null
    private var settled = true
    private var returned: Rect? = null
    private var waiting = false
    private var startTries = 0
    private var keyUsed = false
    private var leftPage: Rect? = null
    private val lastInRow = HashMap<Int, Int>()
    private var checkedGeneration = -1
    private var behindModal = false

    fun attach() {
        ring.attach()
        if (isPage) {
            RemoteInput.enterPage = ::enterPage
            RemoteInput.finishTyping = ::finishTyping
            RemoteInput.selectedRow = { ring.selectedBounds()?.let { it.top..it.bottom } }
        }
        selectSomethingSoon()
        if (!isPage) startWhereAsked(START_TRIES)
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
        if (down) {
            stopSettling()
            RemoteNavigation.scrollFreely()
        }
        keyUsed = keyUsed || down
        RemoteInput.menuReachable = code == KeyEvent.KEYCODE_DPAD_LEFT
        // Only for this press: a selection that gets lost a moment later must not end in the menu.
        if (RemoteInput.menuReachable) composeView.post { RemoteInput.menuReachable = false }
        if (selfDriven != null && modal() == null) return onSelfDrivenKey(event, dispatch)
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
                    settleBack()
                }
                return true
            }
        }
        if (code in ARROWS || isSelect(code)) {
            modal()?.let { return onModalKey(it, event, dispatch) }
        }
        val before = ring.selectedBounds()
        if (down && before != null && code in ARROWS) remember(focusedNode())
        // A text field keeps up and down for itself, which would leave no way out of it.
        if (down && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) && isEditing()) {
            if (before != null && step(code, before)) return true
        }
        val origin = if (RemoteInput.isTelevision && down && code in ARROWS) focusedNode() else null
        val handled = dispatch()
        if (origin != null && before != null && selfDriven == null) {
            if (isVertical(code)) correct(code, origin, before) else { stayOutOfBar(origin, before); landOnOpenTab(origin) }
        }
        if (RemoteInput.isTelevision) {
            if (down && code in ARROWS) {
                if (selfDriven == RemoteSurface.Menu) leftPage = before
                showTopSoon()
            }
            if (down && code in ARROWS && ring.selectedBounds() != before && isEditing()) keepKeyboardClosed()
            if (!down && isSelect(code) && isEditing()) keyboard()?.showSoftInput(composeView, 0)
        }
        // An element without a focus effect changes nothing on screen, so ask for a frame.
        composeView.postInvalidateOnAnimation()
        if (!down && isSelect(code)) onOpened()
        if (!down && code == KeyEvent.KEYCODE_BACK) settleBack()
        return handled
    }

    /** A press while Home's shelves or the menu have the remote: they decide what it means. */
    private fun onSelfDrivenKey(event: KeyEvent, dispatch: () -> Boolean): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            // The surface takes the press, or Compose would spend it on dropping the focus. The release decides.
            val used = dispatch()
            if (!down && !event.isCanceled && !used) {
                composeView.findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher?.onBackPressed()
                settleBack()
            }
            return true
        }
        val handled = dispatch()
        if (!down && isSelect(event.keyCode)) {
            pressed = null
            leftPage = null
            settle { start(contentOnly = true) }
        }
        return handled
    }

    private fun finishTyping() {
        composeView.post {
            val field = ring.selectedBounds()
            if (field != null && isEditing()) step(KeyEvent.KEYCODE_DPAD_DOWN, field)
            composeView.postInvalidateOnAnimation()
        }
    }

    /** From the menu into the page beside it: back to where the page was left, or to its start. */
    private fun enterPage() {
        val left = leftPage
        leftPage = null
        pressed = null
        if (left != null && targets().firstOrNull { it.boundsInRoot.isAt(left) }.focus()) return
        settle(first = 0) { start(contentOnly = true) }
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
                    remember(pressed)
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

    /** Without what is inside a hidden page, or inside a surface that keeps its own selection. */
    private fun SemanticsNode.withDescendants(): List<SemanticsNode> = buildList {
        fun visit(node: SemanticsNode) {
            add(node)
            if (RemoteBlockedKey in node.config || RemoteSelfDrivenKey in node.config) return
            node.children.forEach(::visit)
        }
        visit(this@withDescendants)
    }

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
        remember(from)
        settle { start(contentOnly = true) }
    }

    private fun remember(from: Rect?) {
        opened.addLast(from ?: return)
        if (opened.size > REMEMBERED) opened.removeFirst()
    }

    /** After Back: to what was opened, and when that is not there any more, to the start of the page. */
    private fun settleBack() {
        // Back on a phone's screen: nobody needs a selection, and the first thing on a page may be a field.
        if (!RemoteInput.isTelevision && composeView.isInTouchMode) return
        returned = null
        settle(goesBack = true, place = ::returnToOpened)
    }

    /**
     * What was pressed goes away with its page, and Android then selects whatever it finds: the cross,
     * the list on the left, the page behind. [place] puts that right once the new page lies still, and
     * nothing is drawn until then. It keeps looking for a while, because a page that fades out takes
     * the selection with it if that was put on it.
     */
    private fun settle(first: Long = SETTLE_FIRST_MS, goesBack: Boolean = false, place: () -> Boolean) {
        stopSettling()
        settledOn = focusedNode()?.id
        settled = false
        var left = SETTLE_TRIES
        var failed = 0
        var calm = 0
        var lastSeen = 0
        val attempt = object : Runnable {
            override fun run() {
                RemoteNavigation.holdStill()
                val selected = ring.selectedBounds()
                val movedAlone = focusedNode()?.id != settledOn
                val misplaced = isMisplaced(selected, movedAlone)
                // A surface that keeps its own selection has put the remote where it belongs.
                if (misplaced || goesBack && movedAlone && selfDriven == null) {
                    calm = 0
                    settled = false
                    val seen = targets(includeSelected = true).map { it.boundsInRoot }.hashCode()
                    if (seen == lastSeen || first == 0L) {
                        if (place() || misplaced && goesBack && ++failed >= GIVE_UP_TRIES && start(contentOnly = true)) {
                            checkedGeneration = -1
                            settledOn = focusedNode()?.id
                            settled = true
                            if (RemoteInput.isTelevision) showTopSoon()
                        } else if (!misplaced && failed++ >= GIVE_UP_TRIES) {
                            settledOn = focusedNode()?.id // nothing better is known
                            settled = true
                        }
                    }
                    lastSeen = seen
                } else {
                    calm++
                    // Still on what was pressed says nothing yet: the page may only be about to go.
                    settled = movedAlone && calm > 1
                }
                composeView.postInvalidateOnAnimation()
                if (--left > 0 && calm < CALM_TRIES) composeView.postDelayed(this, SETTLE_EVERY_MS) else stopSettling()
            }
        }
        settling = attempt
        RemoteNavigation.holdStill()
        composeView.postDelayed(attempt, first)
    }

    private fun isMisplaced(selected: Rect?, movedAlone: Boolean): Boolean {
        val modal = modal()
        if (modal != null) {
            return modal.config.getOrNull(RemoteModalKey) == true &&
                (!modal.holdsFocus() || movedAlone && (strayedFromStart(selected) || selected != null && isHeadingOf(modal, selected)))
        }
        return when (selfDriven) {
            RemoteSurface.Page -> nodes().none { it.owns(RemoteSurface.Page) }
            // The menu keeps the remote only until the page it opened has something to select.
            RemoteSurface.Menu -> true
            null -> !pictureSelected &&
                (selected == null || isInBar(selected) || focusedNode() == null || isInOtherPane(selected))
        }
    }

    /** Asked for every frame while a page changes: has Android moved the selection by itself? */
    private fun isLost(): Boolean =
        RemoteInput.isTelevision && settling != null && !settled && focusedNode()?.id != settledOn

    /** The pressed button went away with its page, and Android selected the first thing of the next one. */
    private fun strayedFromStart(selected: Rect?): Boolean {
        val from = pressed ?: return false
        if (selected == null || selected == from) return false
        val start = targets(includeSelected = true).firstOrNull { it.config.getOrNull(RemoteStartKey) == true }
        return start != null && start.config.getOrNull(SemanticsProperties.Focused) != true
    }

    /** What was pressed went away with its pane, and Android gave the focus to the pane on its left. */
    private fun isInOtherPane(selected: Rect): Boolean {
        val from = pressed ?: return false
        return onTvTab() && selected.right <= from.left
    }

    /** Android selects a dialog's first button by itself, which can be its cross: [nuvioRemoteStart] overrules it. */
    private fun startWhereAsked(triesLeft: Int) {
        if (!RemoteInput.isTelevision || keyUsed || triesLeft == 0) return
        composeView.postDelayed(
            {
                val start = if (keyUsed || !composeView.hasWindowFocus()) null else {
                    targets(includeSelected = true).firstOrNull { it.config.getOrNull(RemoteStartKey) == true }
                }
                log { "start asked: ${start?.boundsInRoot} touch=${composeView.isInTouchMode} focused=${composeView.isFocused} now=${ring.selectedBounds()}" }
                if (start == null) startWhereAsked(triesLeft - 1) else start.focus()
                composeView.postInvalidateOnAnimation()
            },
            START_EVERY_MS,
        )
    }

    /** On a TV there is no finger to start with, so a page that has been still for a moment gets a selection. */
    private fun selectSomethingSoon() {
        if (!RemoteInput.isTelevision || waiting || settling != null) return
        waiting = true
        composeView.postDelayed(
            {
                waiting = false
                val modal = modal()
                val idle = if (modal != null) {
                    // It opened by itself, without a press in this window to settle after.
                    modal.config.getOrNull(RemoteModalKey) == true && !modal.holdsFocus()
                } else {
                    ring.selectedBounds() == null && !pictureSelected && selfDriven == null
                }
                log { "nothing selected: idle=$idle settling=${settling != null} window=${composeView.hasWindowFocus()}" }
                if (!idle || settling != null) return@postDelayed
                RemoteNavigation.holdStill()
                if (composeView.hasWindowFocus() && start()) {
                    startTries = 0
                    checkedGeneration = -1
                    composeView.postInvalidateOnAnimation()
                } else if (startTries++ < SETTLE_TRIES) {
                    selectSomethingSoon() // a still page draws no frame to ask again
                }
            },
            NOTHING_SELECTED_MS,
        )
    }

    private fun stopSettling() {
        settling?.let(composeView::removeCallbacks)
        settling = null
        settled = true
    }

    private fun returnToOpened(): Boolean {
        val targets = targets(includeSelected = true)
        returned?.let { place -> return targets.firstOrNull { it.boundsInRoot.isAt(place) }.focus() }
        for (index in opened.indices.reversed()) {
            val target = targets.firstOrNull { it.boundsInRoot.isAt(opened[index]) } ?: continue
            returned = opened[index]
            while (opened.size > index) opened.removeLast()
            return target.focus()
        }
        return false
    }

    private fun androidx.compose.ui.geometry.Rect.isAt(other: Rect): Boolean =
        abs(left - other.left) < SAME_PX && abs(top - other.top) < SAME_PX &&
            abs(right - other.right) < SAME_PX && abs(bottom - other.bottom) < SAME_PX

    /** The Back arrow beside a page's title. */
    private fun isHeading(node: SemanticsNode): Boolean =
        node.boundsInRoot.center.y < composeView.height * BAR_FRACTION

    /** The cross of a page that covers the screen. A panel at the side is small enough to start anywhere. */
    private fun isHeadingOf(modal: SemanticsNode, bounds: Rect): Boolean =
        modal.boundsInRoot.width >= composeView.width && bounds.exactCenterY() < composeView.height * BAR_FRACTION

    private fun isInBar(bounds: Rect): Boolean = !onTvTab() && bounds.exactCenterY() < composeView.height * BAR_FRACTION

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

    /** Any build: `adb shell setprop log.tag.RemoteNavigation DEBUG`. */
    private inline fun log(message: () -> String) {
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, message())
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
        log { "${KeyEvent.keyCodeToString(keyCode)} from $selected moved=$moved" }
        return moved
    }

    /** Nothing is selected: take the first element of the page, not the bar floating over it. */
    private fun start(contentOnly: Boolean = false): Boolean {
        val targets = targets()
        targets.firstOrNull { it.config.getOrNull(RemoteStartKey) == true }?.let { return it.focus() }
        if (modal() == null) targets.firstOrNull { it.owns(RemoteSurface.Page) }?.let { return it.focus() }
        val from = pressed
        if (contentOnly && from != null && isPageOf(targets, from)) {
            val middle = androidx.compose.ui.geometry.Offset(from.exactCenterX(), from.exactCenterY())
            return targets.minByOrNull { (it.boundsInRoot.center - middle).getDistanceSquared() }.focus()
        }
        modal()?.let { modal ->
            // A whole page: its cross or Back arrow is the last thing to offer, the remote has its own.
            val whole = modal.boundsInRoot.width >= composeView.width
            val content = if (whole) targets.filterNot(::isHeading) else emptyList()
            val first = content.ifEmpty { targets }.minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            return first.focus()
        }
        // From the picture in the player, the way in is the button in the middle.
        if (pictureSelected) {
            val middle = androidx.compose.ui.geometry.Offset(composeView.width / 2f, composeView.height / 2f)
            return targets.minByOrNull { (it.boundsInRoot.center - middle).getDistanceSquared() }.focus()
        }
        // Beside the menu, the way in is the element nearest to it and to the top.
        if (onTvTab()) {
            val page = targets.filter { !it.owns(RemoteSurface.Menu) }
            val pane = if (contentOnly && from != null) {
                page.filter { it.boundsInRoot.right > from.left && !isHeading(it) }
            } else emptyList()
            val first = pane.ifEmpty { page }.minByOrNull { it.boundsInRoot.left * 2 + it.boundsInRoot.top }
            return (first?.let(::openTabOf) ?: first).focus()
        }
        val underBar = targets.filter { it.boundsInRoot.center.y > composeView.height * BAR_FRACTION }
        return underBar.ifEmpty { if (contentOnly) emptyList() else targets }
            .minWithOrNull(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
            .focus()
    }

    /** A page beside the menu has no bar over it, so its very top is content. */
    private fun onTvTab(): Boolean = nodes().any { it.owns(RemoteSurface.Menu) }

    /** The pressed element went away but its page did not, such as a button that turns into a code. */
    private fun isPageOf(targets: List<SemanticsNode>, from: Rect): Boolean {
        // What is left of it, such as the menu or a list of sections, stays when the page changes.
        val before = pressedPage.filter { it.right > from.left }
        val same = targets.count { it.boundsInRoot in before }
        return same > 1 && same * 2 >= before.size
    }

    private fun step(keyCode: Int, from: Rect): Boolean {
        val vertical = keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        val inBar = isInBar(from) && modal() == null
        // Up at the first element of a page that is scrolled down shows its top before leaving it.
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !inBar && scroll(-1)) return true
        if (vertical && RemoteInput.isTelevision) {
            focusedNode()?.let { if (choose(keyCode, it, from).focus()) return true }
        }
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

    /**
     * On a TV, up and down mean the next row, and which element of it must not depend on where the
     * selection happened to be: the open tab of a row of tabs, the one it was on before, or else the
     * nearest. Compose picks the nearest by one score for both directions, which skips rows.
     */
    private fun choose(keyCode: Int, origin: SemanticsNode, from: Rect): SemanticsNode? {
        val down = keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        val ahead = targets(includeSelected = true, offScreen = true).filter {
            if (it.id == origin.id) return@filter false
            val to = it.place
            if (down) to.center.y > from.bottom && to.bottom > from.bottom else to.center.y < from.top && to.top < from.top
        }
        // Panes beside each other scroll on their own, and the next row of this one comes first.
        val pane = origin.ancestor(SemanticsProperties.VerticalScrollAxisRange)?.id
        val inPane = if (pane == null) emptyList() else {
            ahead.filter { it.ancestor(SemanticsProperties.VerticalScrollAxisRange)?.id == pane }
        }
        val candidates = inPane.ifEmpty {
            ahead.filter { it.place.right > from.left && it.place.left < from.right }.ifEmpty { ahead }
        }
        fun gap(node: SemanticsNode) =
            if (down) node.place.top - from.bottom else from.top - node.place.bottom
        fun isInLine(node: SemanticsNode): Boolean {
            val to = node.ancestor(SemanticsProperties.HorizontalScrollAxisRange)?.place ?: node.place
            return to.right > from.left && to.left < from.right
        }
        val closest = candidates.minByOrNull(::gap) ?: return null
        // A lone button far to the side, such as a heading's, does not stop the way down to what it heads.
        val inLine = candidates.filter(::isInLine).minByOrNull(::gap)
            ?.takeIf { gap(it) - gap(closest) < composeView.height * SKIP_FRACTION }
        val nearest = (inLine ?: closest).place
        val row = candidates.filter {
            val to = it.place
            minOf(to.bottom, nearest.bottom) - max(to.top, nearest.top) > minOf(to.height, nearest.height) / 2f
        }
        if (row.size > 1 && row.all { it.config.getOrNull(SemanticsProperties.Selected) != null }) {
            row.firstOrNull { it.config.getOrNull(SemanticsProperties.Selected) == true }?.let { return it }
        }
        row.firstOrNull { it.ancestor(SemanticsProperties.HorizontalScrollAxisRange)?.let { r -> lastInRow[r.id] } == it.id }
            ?.let { return it }
        return row.minWithOrNull(
            compareBy(
                { max(0f, max(it.place.left - from.right, from.left - it.place.right)) },
                { abs(it.place.left - from.left) },
            ),
        )
    }

    /** With what is off the screen, where the next row often still is. [SemanticsNode.boundsInRoot] is cut to the screen. */
    private val SemanticsNode.place
        get() = androidx.compose.ui.geometry.Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))

    /** Compose has moved already; a press it used for something else, such as a slider, is left alone. */
    private fun correct(keyCode: Int, origin: SemanticsNode, from: Rect) {
        val now = focusedNode() ?: return
        if (now.id == origin.id) return
        val better = choose(keyCode, origin, from) ?: return
        if (better.id != now.id) better.focus()
    }

    /** Sideways out of a row must not end in the buttons over the page. */
    private fun stayOutOfBar(origin: SemanticsNode, from: Rect) {
        val to = ring.selectedBounds() ?: return
        if (to != from && !isInBar(from) && isInBar(to)) origin.focus()
    }

    /** Sideways into a list of sections means the open one, not the one that happens to be level. */
    private fun landOnOpenTab(origin: SemanticsNode) {
        val now = focusedNode() ?: return
        if (now.id == origin.id || isInColumn(origin, now)) return
        openTabOf(now)?.takeIf { it.id != now.id }?.focus()
    }

    /** The open one of the list of sections [node] is in, or null when it is in none. */
    private fun openTabOf(node: SemanticsNode): SemanticsNode? {
        if (node.config.getOrNull(SemanticsProperties.Selected) == null) return null
        val targets = targets(includeSelected = true, offScreen = true)
        // A row of choices, such as Show / Hide. Two of them with as many choices line up like a list would.
        if (targets.any { it.config.getOrNull(SemanticsProperties.Selected) != null && isBeside(it, node) }) return null
        return targets
            .filter { isInColumn(it, node) }
            .firstOrNull { it.config.getOrNull(SemanticsProperties.Selected) == true }
    }

    private fun isBeside(a: SemanticsNode, b: SemanticsNode): Boolean =
        abs(a.place.left - b.place.left) >= SAME_PX &&
            abs(a.place.top - b.place.top) < SAME_PX && abs(a.place.height - b.place.height) < SAME_PX

    private fun isInColumn(a: SemanticsNode, b: SemanticsNode): Boolean =
        abs(a.place.left - b.place.left) < SAME_PX && abs(a.place.width - b.place.width) < SAME_PX

    private fun remember(node: SemanticsNode?) {
        val row = node?.ancestor(SemanticsProperties.HorizontalScrollAxisRange) ?: return
        if (lastInRow.size > REMEMBERED_ROWS) lastInRow.clear()
        lastInRow[row.id] = node.id
    }

    private fun focusedNode(): SemanticsNode? =
        nodes().lastOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }

    private fun SemanticsNode.ancestor(key: SemanticsPropertyKey<*>): SemanticsNode? =
        generateSequence(parent) { it.parent }.firstOrNull { key in it.config }

    private fun SemanticsNode.owns(surface: RemoteSurface): Boolean =
        config.getOrNull(RemoteSelfDrivenKey) == surface

    private fun isVertical(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN

    /**
     * With the first row of a page selected, shows the page's top as well. Selecting only brings the
     * element itself on screen, which left a film's page open with its title scrolled away.
     */
    private fun showTopSoon() {
        composeView.removeCallbacks(showTop)
        composeView.postDelayed(showTop, SHOW_TOP_MS)
    }

    private val showTop = Runnable {
        val selected = focusedNode() ?: return@Runnable
        val page = selected.ancestor(SemanticsProperties.VerticalScrollAxisRange) ?: return@Runnable
        val offset = page.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: return@Runnable
        val bounds = selected.boundsInRoot
        val isFirst = targets().none {
            it.boundsInRoot.center.y < bounds.top &&
                it.ancestor(SemanticsProperties.VerticalScrollAxisRange)?.id == page.id
        }
        if (offset <= 0f || !isFirst || bounds.bottom + offset > page.boundsInRoot.bottom) return@Runnable
        page.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, -offset)
    }

    private fun nodes(): List<SemanticsNode> =
        (composeView as RootForTest).semanticsOwner.unmergedRootSemanticsNode.withDescendants()

    private fun targets(includeSelected: Boolean = false, offScreen: Boolean = false): List<SemanticsNode> {
        // A panel's own background takes clicks too, and is as tall as the screen.
        val modal = modal() ?: return targetsIn(nodes(), includeSelected, offScreen)
        return targetsIn(modal.withDescendants(), includeSelected, offScreen).filter { it.boundsInRoot.height < composeView.height * PANEL_FRACTION }
    }

    private fun targetsIn(nodes: List<SemanticsNode>, includeSelected: Boolean, offScreen: Boolean): List<SemanticsNode> = nodes.filter { node ->
        val bounds = node.boundsInRoot
        node.config.getOrNull(SemanticsActions.RequestFocus) != null && RemoteBlockedKey !in node.config &&
            (!bounds.isEmpty || offScreen && node.layoutInfo.isPlaced && node.size.height > 0) &&
            (includeSelected || node.config.getOrNull(SemanticsProperties.Focused) != true) &&
            !(bounds.width >= composeView.width && bounds.height >= composeView.height)
    }

    /** The action's own answer is not reliable (a text field says no and takes it), so look. */
    private fun SemanticsNode?.focus(): Boolean {
        val request = this?.config?.getOrNull(SemanticsActions.RequestFocus)?.action ?: return false
        val before = ring.selectedBounds()
        val moved = request() || ring.selectedBounds() != before
        log { "focus $boundsInRoot ${config.getOrNull(SemanticsProperties.Text)} moved=$moved now=${ring.selectedBounds()}" }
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
        const val REMEMBERED_ROWS = 60
        const val SHOW_TOP_MS = 260L
        const val SKIP_FRACTION = 0.3f
        const val NOTHING_SELECTED_MS = 500L
        const val START_TRIES = 20
        const val START_EVERY_MS = 100L
        const val SETTLE_TRIES = 30
        const val SETTLE_FIRST_MS = 120L
        const val SETTLE_EVERY_MS = 100L
        const val GIVE_UP_TRIES = 5
        const val CALM_TRIES = 10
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
 * The highlight on the selected element, drawn over [composeView] while the app is used without
 * touch. It asks the view where its focus is each time a frame is drawn, and costs nothing when
 * nothing is drawn. It has the element's own shape, and glides to the next one.
 */
private class RemoteFocusRing(
    private val composeView: View,
    private val hidden: () -> Boolean,
    private val drawnByItself: () -> Boolean,
    private val selectedNode: () -> SemanticsNode?,
    private val onNothingSelected: () -> Unit,
) : Drawable(), ViewTreeObserver.OnPreDrawListener {
    private val density = composeView.resources.displayMetrics.density
    private val reported = Rect()
    private val target = RectF()
    private val next = RectF()
    private val shown = RectF()
    private val from = RectF()
    private val anchor = RectF()
    private var movedAt = 0L
    private var radius = 0f
    private var fromRadius = 0f
    private var shownRadius = 0f
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5 * density
        color = Color.argb(110, 0, 0, 0)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = Color.WHITE
    }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(22, 255, 255, 255)
    }

    fun attach() {
        composeView.overlay.add(this)
        composeView.viewTreeObserver.addOnPreDrawListener(this)
    }

    fun detach() {
        composeView.viewTreeObserver.removeOnPreDrawListener(this)
        composeView.overlay.remove(this)
    }

    /** Where the focused element is, or null when there is none or it draws its own selection. */
    fun selectedBounds(): Rect? {
        if (!composeView.isFocused || drawnByItself()) return null
        composeView.getFocusedRect(reported)
        val nothing = reported.isEmpty || reported.left == Int.MIN_VALUE ||
            (reported.width() >= composeView.width && reported.height() >= composeView.height)
        return if (nothing) null else Rect(reported)
    }

    override fun onPreDraw(): Boolean {
        val selected = if (composeView.isInTouchMode || hidden()) null else selectedBounds()
        next.setEmpty()
        if (selected == null) {
            target.setEmpty()
            onNothingSelected()
        } else {
            val gap = GAP_DP * density
            next.set(selected)
            next.inset(-gap, -gap)
            if (next != target) onTargetMoved(gap)
            val progress = (System.nanoTime() - movedAt) / 1e6f / GLIDE_MS
            if (progress < 1f && !from.isEmpty) {
                val left = (1f - progress) * (1f - progress) * (1f - progress)
                next.set(
                    target.left + (from.left - anchor.left) * left,
                    target.top + (from.top - anchor.top) * left,
                    target.right + (from.right - anchor.right) * left,
                    target.bottom + (from.bottom - anchor.bottom) * left,
                )
                shownRadius = radius + (fromRadius - radius) * left
                composeView.postInvalidateOnAnimation()
            } else {
                next.set(target)
                shownRadius = radius
            }
        }
        if (next != shown) {
            shown.set(next)
            setBounds(0, 0, composeView.width, composeView.height)
            composeView.invalidate()
        }
        return true
    }

    /** Another element, or the same one carried along by a scrolling page, which needs no glide. */
    private fun onTargetMoved(gap: Float) {
        val jump = max(abs(next.centerX() - target.centerX()), abs(next.centerY() - target.centerY()))
        val sameSize = abs(next.width() - target.width()) < 2f && abs(next.height() - target.height()) < 2f
        val scrolled = sameSize && jump < minOf(next.width(), next.height()) * 0.5f
        if (target.isEmpty || !scrolled) {
            fromRadius = shownRadius
            radius = cornerRadius() + gap
            if (target.isEmpty) from.setEmpty() else from.set(shown)
            anchor.set(next)
            movedAt = System.nanoTime()
        }
        target.set(next)
    }

    /** From the element's background or border, or a guess when it has neither. */
    private fun cornerRadius(): Float {
        val node = selectedNode()
        val guess = minOf(minOf(next.width(), next.height()) / 2f, 16 * density)
        node ?: return guess
        val size = node.size
        val candidates = sequenceOf(node) + node.children.asSequence().filter { it.size == size }
        val shape = candidates.firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.Shape) } ?: return guess
        val outline = shape.createOutline(
            Size(size.width.toFloat(), size.height.toFloat()),
            node.layoutInfo.layoutDirection,
            node.layoutInfo.density,
        )
        return when (outline) {
            is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
            is Outline.Rectangle -> 4 * density
            is Outline.Generic -> guess
        }
    }

    override fun draw(canvas: Canvas) {
        if (shown.isEmpty) return
        val round = minOf(shownRadius, shown.width() / 2f, shown.height() / 2f)
        canvas.drawRoundRect(shown, round, round, light)
        canvas.drawRoundRect(shown, round, round, shade)
        canvas.drawRoundRect(shown, round, round, line)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val GAP_DP = 3
        const val GLIDE_MS = 130f
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RemoteNavigationHost(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val uiMode = view.context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        RemoteInput.isTelevision = uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        RemoteNavigation.attach(view)
        onDispose { RemoteNavigation.detach(view) }
    }
    val usual = LocalBringIntoViewSpec.current
    val spec = remember(usual) { RemoteNavigation.stillUnlessHidden(usual) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}
