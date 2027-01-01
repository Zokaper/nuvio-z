package com.nuvio.app.features.player

import android.media.MediaCodec
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import java.util.TreeSet

/**
 * Gives the pictures of Amlogic's VC-1 decoder their own times back.
 *
 * `c2.amlogic.vc1.decoder` returns every picture, but about half with a time that was never put in, so two
 * are due at once and only one is shown: 929 of 1,840 on a Xiaomi TV Box S 3rd Gen (2027-01-01, The Mentalist
 * S1E3). See [PictureTimes].
 */
@OptIn(UnstableApi::class)
internal class AmlogicVc1AdapterFactory(
    private val delegate: MediaCodecAdapter.Factory,
) : MediaCodecAdapter.Factory {
    override fun createAdapter(configuration: MediaCodecAdapter.Configuration): MediaCodecAdapter {
        val adapter = delegate.createAdapter(configuration)
        return if (configuration.codecInfo.name == "c2.amlogic.vc1.decoder") AmlogicVc1CodecAdapter(adapter) else adapter
    }
}

@OptIn(UnstableApi::class)
private class AmlogicVc1CodecAdapter(
    private val delegate: MediaCodecAdapter,
) : MediaCodecAdapter by delegate {
    private val times = PictureTimes()

    override fun queueInputBuffer(index: Int, offset: Int, size: Int, presentationTimeUs: Long, flags: Int) {
        if (size > 0) times.onQueued(presentationTimeUs)
        delegate.queueInputBuffer(index, offset, size, presentationTimeUs, flags)
    }

    override fun dequeueOutputBufferIndex(bufferInfo: MediaCodec.BufferInfo): Int {
        val index = delegate.dequeueOutputBufferIndex(bufferInfo)
        if (index >= 0 && bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0) {
            val given = bufferInfo.presentationTimeUs
            bufferInfo.presentationTimeUs = times.timeOf(given)
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "given=$given used=${bufferInfo.presentationTimeUs}")
        }
        return index
    }

    override fun flush() {
        times.onFlush()
        delegate.flush()
    }

    // Kotlin's `by` does not forward a Java default method.
    override fun registerOnBufferAvailableListener(
        listener: MediaCodecAdapter.OnBufferAvailableListener,
    ): Boolean = delegate.registerOnBufferAvailableListener(listener)

    private companion object {
        const val TAG = "AmlogicVc1"
    }
}

/**
 * Pictures come out in the order they are shown, so one with an unknown time is the earliest that was put in
 * and has not come out. A known time is kept, and anything earlier was dropped by the decoder.
 */
internal class PictureTimes {
    private val waiting = TreeSet<Long>()

    fun onQueued(timeUs: Long) {
        waiting.add(timeUs)
    }

    fun timeOf(givenUs: Long): Long {
        val known = waiting.floor(givenUs + TOLERANCE_US)?.takeIf { it >= givenUs - TOLERANCE_US }
        val time = known ?: waiting.firstOrNull() ?: return givenUs
        waiting.headSet(time, true).clear()
        return time
    }

    fun onFlush() = waiting.clear()

    private companion object {
        const val TOLERANCE_US = 1_000L
    }
}
