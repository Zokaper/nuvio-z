package com.nuvio.app.features.tv

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import com.nuvio.app.core.ui.RemoteInput
import kotlin.math.roundToInt

/**
 * Nuvio Z: a TV tells apps it is 960x540, a phone on its side, and everything comes out too large.
 * This gives the app the room of a tablet instead, which its tablet pages are made for. Dialogs
 * take it over from the activity.
 */
internal object TvScale {
    private const val HEIGHT_DP = 675f

    fun apply(base: Context): Context {
        val uiMode = base.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        if (uiMode.currentModeType != Configuration.UI_MODE_TYPE_TELEVISION) return base
        RemoteInput.isTelevision = true // before anything asks
        TvFrameRateSwitch.start(base)
        val metrics = base.resources.displayMetrics
        val height = minOf(metrics.widthPixels, metrics.heightPixels)
        val dpi = (height / HEIGHT_DP * 160).roundToInt()
        if (dpi >= metrics.densityDpi) return base
        val scaled = Configuration(base.resources.configuration).apply {
            densityDpi = dpi
            screenWidthDp = metrics.widthPixels * 160 / dpi
            screenHeightDp = metrics.heightPixels * 160 / dpi
            smallestScreenWidthDp = minOf(screenWidthDp, screenHeightDp)
        }
        return base.createConfigurationContext(scaled)
    }
}
