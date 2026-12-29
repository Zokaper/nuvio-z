package com.nuvio.app.features.report

import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.AppEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSHomeDirectory
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIDevice
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIModalPresentationOverFullScreen
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.posix.memcpy
import platform.posix.uname
import platform.posix.utsname
import kotlin.experimental.ExperimentalNativeApi
import kotlin.math.max

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var shown: UIViewController? = null

/** From the app delegate, first thing. */
@OptIn(ExperimentalNativeApi::class)
fun startProblemReports() {
    // Setting a hook takes over from the default, which ends the app; so this ends it as before.
    setUnhandledExceptionHook { error ->
        ProblemReports.noteCrash(error)
        terminateWithUnhandledException(error)
    }
    ProblemReports.start(
        directory = "${NSHomeDirectory()}/Library/Application Support/report",
        device = "${machine()}, ${UIDevice.currentDevice.systemName()} ${UIDevice.currentDevice.systemVersion}",
    )
    scope.launch {
        ProblemReports.state.map { it.step != null }.distinctUntilChanged().collect { if (it) present() else dismiss() }
    }
}

/** From UIWindow, which hears a shake when nothing in front of it does. */
fun phoneShaken() = ProblemReports.shaken()

/** Over whatever is in front: a tab, a pushed page, a sheet or the player each have their own view controller. */
@OptIn(ExperimentalComposeUiApi::class)
private fun present() {
    if (shown != null) return
    var front = keyWindow()?.rootViewController ?: return ProblemReports.close()
    while (true) front = front.presentedViewController?.takeUnless { it.isBeingDismissed() } ?: break
    val form = ComposeUIViewController(
        configure = { opaque = false },
        content = {
            val state by ProblemReports.state.collectAsStateWithLifecycle()
            AppEnvironment { ReportSurface(state, ReportActions.live) }
        },
    )
    form.view.backgroundColor = UIColor.clearColor
    form.modalPresentationStyle = UIModalPresentationOverFullScreen
    shown = form
    front.presentViewController(form, animated = false, completion = null)
}

private fun dismiss() {
    shown?.dismissViewControllerAnimated(false, completion = null)
    shown = null
}

private fun keyWindow(): UIWindow? {
    val windows = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
        .flatMap { it.windows.filterIsInstance<UIWindow>() }
    return windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
}

@OptIn(ExperimentalForeignApi::class)
private fun machine(): String = memScoped {
    val info = alloc<utsname>()
    if (uname(info.ptr) == 0) info.machine.toKString() else "iPhone"
}

internal actual object ReportPlatform {
    @OptIn(ExperimentalForeignApi::class)
    actual suspend fun screenshot(): ByteArray? = withContext(Dispatchers.Main) {
        val window = keyWindow() ?: return@withContext null
        val (width, height) = window.bounds.useContents { size.width to size.height }
        if (width <= 0 || height <= 0) return@withContext null
        val scale = 1280.0 / max(width, height)
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), true, scale.coerceAtMost(2.0))
        window.drawViewHierarchyInRect(CGRectMake(0.0, 0.0, width, height), afterScreenUpdates = false)
        val image = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        val data = image?.let { UIImageJPEGRepresentation(it, 0.72) } ?: return@withContext null
        ByteArray(data.length.toInt()).apply {
            if (isNotEmpty()) usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        }
    }
}
