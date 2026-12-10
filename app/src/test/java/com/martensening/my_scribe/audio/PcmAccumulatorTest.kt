package com.martensening.my_scribe.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmAccumulatorTest {
    @Test
    fun collectsSamplesInADirectBuffer() {
        val accumulator = PcmAccumulator(expectedSamples = 0)
        accumulator.append(floatArrayOf(0.1f, 0.2f))
        accumulator.append(floatArrayOf(0.3f))
        val audio = accumulator.toPcmAudio()
        assertTrue(audio.samples.isDirect)
        assertEquals(3, audio.sampleCount)
        assertEquals(3, audio.samples.remaining())
        assertEquals(0.3f, audio.samples.get(2), 0f)
    }

    @Test
    fun growsBeyondTheExpectedLength() {
        val accumulator = PcmAccumulator(expectedSamples = WHISPER_SAMPLE_RATE)
        val chunk = FloatArray(10_000) { it / 10_000f }
        repeat(5) { accumulator.append(chunk) }
        val audio = accumulator.toPcmAudio()
        assertEquals(50_000, audio.sampleCount)
        assertEquals(chunk[9_999], audio.samples.get(49_999), 0f)
        assertEquals(3_125L, audio.durationMs)
    }
}
