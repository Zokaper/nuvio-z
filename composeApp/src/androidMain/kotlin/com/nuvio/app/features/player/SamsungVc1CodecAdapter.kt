package com.nuvio.app.features.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import java.nio.ByteBuffer

/**
 * Leaves repeated sequence headers out of VC-1 sent to Samsung's decoder.
 *
 * Blu-ray VC-1 repeats its sequence header at every keyframe, about once a second. Samsung's software
 * decoder (`c2.sec.vc1.decoder`, on both Exynos and Snapdragon phones) starts over when it meets one and
 * loses the frames the pictures around it are built from, so two to four frames came out as black blocks
 * every second. The repeats carry nothing new. Measured on an S20+ outside the app (2026-12-23, The
 * Mentalist S1E1): 121 of 1,187 frames were wrong with them, 0 of 708 without.
 *
 * Only an exact repeat of the header the decoder was configured with is dropped, and the first one after a
 * flush is kept.
 */
@OptIn(UnstableApi::class)
internal class SamsungVc1AdapterFactory(
    private val delegate: MediaCodecAdapter.Factory,
) : MediaCodecAdapter.Factory {
    override fun createAdapter(configuration: MediaCodecAdapter.Configuration): MediaCodecAdapter {
        val adapter = delegate.createAdapter(configuration)
        if (!isSamsungVc1Decoder(configuration.codecInfo.name, configuration.format.sampleMimeType)) return adapter
        val header = configuration.format.initializationData.firstOrNull()?.let(::vc1SequenceHeader) ?: return adapter
        return SamsungVc1CodecAdapter(adapter, RepeatedVc1HeaderFilter(header))
    }
}

internal fun isSamsungVc1Decoder(codecName: String, mimeType: String?): Boolean =
    mimeType == MimeTypes.VIDEO_VC1 && codecName.contains(".sec.", ignoreCase = true)

@OptIn(UnstableApi::class)
private class SamsungVc1CodecAdapter(
    private val delegate: MediaCodecAdapter,
    private val filter: RepeatedVc1HeaderFilter,
) : MediaCodecAdapter by delegate {
    private var inputIndex = -1
    private var inputBuffer: ByteBuffer? = null

    override fun getInputBuffer(index: Int): ByteBuffer? =
        delegate.getInputBuffer(index).also {
            inputIndex = index
            inputBuffer = it
        }

    override fun queueInputBuffer(index: Int, offset: Int, size: Int, presentationTimeUs: Long, flags: Int) {
        val skip = inputBuffer?.takeIf { index == inputIndex }?.let { filter.bytesToSkip(it, offset, size) } ?: 0
        inputBuffer = null
        delegate.queueInputBuffer(index, offset + skip, size - skip, presentationTimeUs, flags)
    }

    override fun flush() {
        filter.onFlush()
        inputBuffer = null
        delegate.flush()
    }

    // Kotlin's `by` does not forward a Java default method.
    override fun registerOnBufferAvailableListener(
        listener: MediaCodecAdapter.OnBufferAvailableListener,
    ): Boolean = delegate.registerOnBufferAvailableListener(listener)
}

/** Says how much of the start of each sample repeats [header]. */
internal class RepeatedVc1HeaderFilter(private val header: ByteArray) {
    private var decoderHasHeader = false

    fun bytesToSkip(data: ByteBuffer, offset: Int, size: Int): Int {
        // Something must follow the header, and it must be another unit, or this is a longer, different header.
        if (size < header.size + START_CODE_SIZE) return 0
        for (i in header.indices) if (data.get(offset + i) != header[i]) return 0
        if (!data.isStartCode(offset + header.size)) return 0
        if (!decoderHasHeader) {
            decoderHasHeader = true
            return 0
        }
        return header.size
    }

    fun onFlush() {
        decoderHasHeader = false
    }
}

/** The sequence header at the start of [configuration], up to the next unit, or null if it has none. */
internal fun vc1SequenceHeader(configuration: ByteArray): ByteArray? {
    val data = ByteBuffer.wrap(configuration)
    if (configuration.size <= START_CODE_SIZE || !data.isStartCode(0)) return null
    if (configuration[START_CODE_SIZE - 1] != SEQUENCE_HEADER) return null
    val end = (START_CODE_SIZE..configuration.size - START_CODE_SIZE).firstOrNull(data::isStartCode) ?: return null
    return configuration.copyOf(end)
}

private fun ByteBuffer.isStartCode(at: Int): Boolean =
    get(at) == 0.toByte() && get(at + 1) == 0.toByte() && get(at + 2) == 1.toByte()

/** `00 00 01`, then the unit type. */
private const val START_CODE_SIZE = 4
private const val SEQUENCE_HEADER: Byte = 0x0F
