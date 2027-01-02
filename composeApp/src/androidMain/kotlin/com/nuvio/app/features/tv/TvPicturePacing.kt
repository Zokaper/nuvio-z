@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nuvio.app.features.tv

import android.util.Log
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import kotlin.math.abs
import kotlin.math.roundToInt

/** Nuvio Z: the Android half of [PicturePacer]. Does nothing unless the TV follows the film's frame rate. */
internal class TvPacedAdapterFactory(private val delegate: MediaCodecAdapter.Factory) : MediaCodecAdapter.Factory {
    override fun createAdapter(configuration: MediaCodecAdapter.Configuration): MediaCodecAdapter {
        val adapter = delegate.createAdapter(configuration)
        val isVideo = configuration.format.sampleMimeType?.startsWith("video/") == true
        return if (isVideo && TvFrameRateSwitch.wanted) TvPacedAdapter(adapter) else adapter
    }
}

/** How long the TV shows one picture, and how many of those one of the film's lasts. */
internal data class TvPace(val turnNs: Long, val turns: Int) {
    fun fits(tv: Float): Boolean = abs(1_000_000_000.0 / tv - turnNs) < turnNs / 1_000

    companion object {
        /** Set while the TV follows the film. Read by the player's own thread. */
        @Volatile
        var current: TvPace? = null

        fun of(film: Float, tv: Float): TvPace = TvPace((1_000_000_000.0 / tv).toLong(), (tv / film).roundToInt().coerceAtLeast(1))
    }
}

private class TvPacedAdapter(private val delegate: MediaCodecAdapter) : MediaCodecAdapter by delegate {
    private val pacer = PicturePacer()
    private var shown = 0
    private var movedBefore = 0

    override fun releaseOutputBuffer(index: Int, renderTimeStampNs: Long) {
        val pace = TvPace.current ?: return delegate.releaseOutputBuffer(index, renderTimeStampNs)
        delegate.releaseOutputBuffer(index, pacer.next(renderTimeStampNs, pace.turnNs, pace.turns))
        if (++shown % REPORT_EVERY == 0) {
            if (pacer.moved > movedBefore) Log.i(TAG, "kept ${pacer.moved - movedBefore} of $REPORT_EVERY pictures in step")
            movedBefore = pacer.moved
        }
    }

    override fun flush() {
        pacer.restart()
        delegate.flush()
    }

    // Kotlin's `by` does not forward a Java default method.
    override fun registerOnBufferAvailableListener(listener: MediaCodecAdapter.OnBufferAvailableListener): Boolean =
        delegate.registerOnBufferAvailableListener(listener)

    private companion object {
        const val TAG = "TvFrameRate"
        const val REPORT_EVERY = 240
    }
}
