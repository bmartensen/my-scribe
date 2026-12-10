package com.martensening.my_scribe.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Collects 16 kHz mono samples in native memory. Sized from the expected duration up front, so a long
 * message is normally written without a single reallocation.
 */
class PcmAccumulator(expectedSamples: Int) {
    private var buffer: FloatBuffer = allocate(expectedSamples.coerceAtLeast(WHISPER_SAMPLE_RATE))

    val size: Int get() = buffer.position()

    fun append(samples: FloatArray) {
        if (samples.isEmpty()) return
        if (buffer.remaining() < samples.size) {
            val needed = buffer.position().toLong() + samples.size
            val grown = maxOf(needed, buffer.capacity() * 3L / 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            check(grown >= needed) { "audio too long" }
            val larger = allocate(grown)
            buffer.flip()
            larger.put(buffer)
            buffer = larger
        }
        buffer.put(samples)
    }

    /** The collected audio; the accumulator must not be used afterwards. */
    fun toPcmAudio(): PcmAudio {
        val count = buffer.position()
        val samples = buffer.duplicate().apply { flip() }.slice()
        return PcmAudio(samples, count)
    }

    private companion object {
        fun allocate(samples: Int): FloatBuffer =
            ByteBuffer.allocateDirect(samples * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
}
