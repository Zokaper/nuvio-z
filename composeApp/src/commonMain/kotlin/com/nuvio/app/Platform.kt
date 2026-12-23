package com.nuvio.app

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

internal expect val isIos: Boolean
internal expect val isDesktop: Boolean
internal expect val isWindows: Boolean

expect fun platformDisplayMaxHeight(): Int?

/** False where a Dolby Vision file with no ordinary HDR picture inside it plays in green and purple. */
internal expect val showsDolbyVisionOnly: Boolean

internal expect val supportsPosterNavigationMotion: Boolean
