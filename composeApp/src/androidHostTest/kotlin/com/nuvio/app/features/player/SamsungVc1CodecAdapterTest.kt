package com.nuvio.app.features.player

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bytes from The Mentalist S1E1's Blu-ray release, the file that showed the fault. */
class SamsungVc1CodecAdapterTest {
    private val sequence = hex("0000010fdb7e3bf21b8a3bf886f1804a02020309afa11f2704")
    private val entryPoint = hex("0000010e5adff840")
    private val frame = hex("0000010dc04200000300")
    private val header = checkNotNull(vc1SequenceHeader(sequence + entryPoint))
    private val keyframe = sequence + entryPoint + frame

    @Test
    fun `the header ends where the entry point starts`() {
        assertContentEquals(sequence, header)
        assertNull(vc1SequenceHeader(entryPoint + frame))
        assertNull(vc1SequenceHeader(sequence))
        assertNull(vc1SequenceHeader(ByteArray(0)))
    }

    @Test
    fun `only the repeats are skipped, and a flush starts over`() {
        val filter = RepeatedVc1HeaderFilter(header)
        assertEquals(0, filter.skip(keyframe))
        assertEquals(0, filter.skip(frame))
        assertEquals(sequence.size, filter.skip(keyframe))
        filter.onFlush()
        assertEquals(0, filter.skip(keyframe))
        assertEquals(sequence.size, filter.skip(keyframe))
    }

    @Test
    fun `a different header always reaches the decoder`() {
        val filter = RepeatedVc1HeaderFilter(header)
        filter.skip(keyframe)
        val changed = keyframe.copyOf().also { it[6] = 0x11 }
        assertEquals(0, filter.skip(changed))
        val longer = sequence + hex("55") + entryPoint + frame
        assertEquals(0, filter.skip(longer))
        assertEquals(0, filter.skip(sequence))
    }

    @Test
    fun `the sample may start anywhere in the buffer`() {
        val filter = RepeatedVc1HeaderFilter(header)
        filter.skip(keyframe)
        assertEquals(sequence.size, filter.bytesToSkip(ByteBuffer.wrap(ByteArray(7) + keyframe), 7, keyframe.size))
    }

    @Test
    fun `other decoders are left alone`() {
        assertTrue(isSamsungVc1Decoder("c2.sec.vc1.decoder", "video/wvc1"))
        assertTrue(isSamsungVc1Decoder("c2.sec.vc1.decoder.wvc1", "video/wvc1"))
        assertFalse(isSamsungVc1Decoder("c2.qti.vc1.decoder", "video/wvc1"))
        assertFalse(isSamsungVc1Decoder("c2.sec.hevc.decoder", "video/hevc"))
    }

    private fun RepeatedVc1HeaderFilter.skip(sample: ByteArray) = bytesToSkip(ByteBuffer.wrap(sample), 0, sample.size)

    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
