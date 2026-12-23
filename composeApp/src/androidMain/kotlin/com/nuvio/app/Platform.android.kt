package com.nuvio.app

import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

internal actual val isIos: Boolean = false
internal actual val isDesktop: Boolean = false
internal actual val isWindows: Boolean = false
// Without a Dolby Vision decoder the file goes to libmpv, and the hardware decoder it uses drops the
// colour data the picture needs. Seen on an S20+, 2026-12-23.
internal actual val showsDolbyVisionOnly: Boolean by lazy {
    runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
            !codec.isEncoder && codec.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION, ignoreCase = true) }
        }
    }.getOrDefault(true)
}
actual fun platformDisplayMaxHeight(): Int? = runCatching {
    android.content.res.Resources.getSystem().displayMetrics.let {
        minOf(it.widthPixels, it.heightPixels)
    }
}.getOrNull()

internal actual val supportsPosterNavigationMotion: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
