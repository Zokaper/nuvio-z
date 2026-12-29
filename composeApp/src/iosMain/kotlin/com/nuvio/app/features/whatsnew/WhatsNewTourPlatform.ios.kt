package com.nuvio.app.features.whatsnew

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
internal actual fun WhatsNewTourDialog(input: WhatsNewTourInput, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = input.onBack,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            usePlatformInsets = false,
        ),
        content = content,
    )
}

@Composable
internal actual fun rememberReducedMotion(): Boolean = remember { UIAccessibilityIsReduceMotionEnabled() }
