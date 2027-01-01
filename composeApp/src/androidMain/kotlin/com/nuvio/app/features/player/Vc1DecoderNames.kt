package com.nuvio.app.features.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Finds the VC-1 decoder of Amlogic TV boxes, which is registered as `video/vc1` where Media3 asks for
 * `video/wvc1`. Without it a Blu-ray in VC-1 went to libmpv, in software: 7 pictures a second at 1080p
 * on a Xiaomi TV Box S 3rd Gen (2027-01-01).
 */
@OptIn(UnstableApi::class)
internal class Vc1NameMediaCodecSelector(private val delegate: MediaCodecSelector) : MediaCodecSelector {
    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean,
    ): List<MediaCodecInfo> {
        val found = delegate.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        if (mimeType != MimeTypes.VIDEO_VC1 || found.isNotEmpty()) return found
        return delegate.getDecoderInfos(OTHER_NAME, requiresSecureDecoder, requiresTunnelingDecoder).map { info ->
            MediaCodecInfo.newInstance(
                info.name,
                MimeTypes.VIDEO_VC1,
                /* codecMimeType = */ OTHER_NAME,
                info.capabilities,
                info.hardwareAccelerated,
                info.softwareOnly,
                info.vendor,
                /* forceDisableAdaptive = */ false,
                /* forceSecure = */ false,
            )
        }
    }

    private companion object {
        const val OTHER_NAME = "video/vc1"
    }
}
