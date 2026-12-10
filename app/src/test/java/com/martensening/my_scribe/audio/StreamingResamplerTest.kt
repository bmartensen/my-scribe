package com.martensening.my_scribe.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class StreamingResamplerTest {
    private fun sine(frequency: Double, rate: Int, seconds: Double, amplitude: Float = 0.8f) =
        FloatArray((rate * seconds).toInt()) { amplitude * sin(2 * PI * frequency * it / rate).toFloat() }

    private fun resample(input: FloatArray, inputRate: Int, chunk: Int = input.size): FloatArray {
        val resampler = StreamingResampler(inputRate)
        val parts = mutableListOf<FloatArray>()
        var offset = 0
        while (offset < input.size) {
            val length = minOf(chunk, input.size - offset)
            parts += resampler.process(input.copyOfRange(offset, offset + length))
            offset += length
        }
        parts += resampler.flush()
        return parts.fold(FloatArray(0)) { all, part -> all + part }
    }

    /** RMS of the middle half, away from the start and end transients. */
    private fun middleRms(samples: FloatArray): Double {
        val from = samples.size / 4
        val to = samples.size * 3 / 4
        var sum = 0.0
        for (i in from until to) sum += samples[i].toDouble() * samples[i]
        return sqrt(sum / (to - from))
    }

    @Test
    fun sameRateIsPassedThrough() {
        val input = sine(440.0, 16_000, 0.1)
        assertArrayEquals(input, resample(input, 16_000), 0f)
    }

    @Test
    fun outputLengthFollowsTheRateRatio() {
        for ((rate, inputLength) in listOf(48_000 to 48_000, 48_000 to 1001, 44_100 to 44_100, 22_050 to 12_345, 8_000 to 8_000, 11_025 to 777)) {
            val output = resample(FloatArray(inputLength), rate)
            val expected = (inputLength.toLong() * 16_000 + rate - 1) / rate
            assertEquals("length for $rate Hz", expected.toInt(), output.size)
        }
    }

    @Test
    fun speechBandToneKeepsItsLevelWhenDownsampling() {
        for (rate in listOf(48_000, 44_100)) {
            val output = resample(sine(1_000.0, rate, 1.0), rate)
            assertEquals("1 kHz from $rate Hz", 0.8 / sqrt(2.0), middleRms(output), 0.01)
        }
    }

    @Test
    fun toneAboveTheNewNyquistFrequencyIsRemoved() {
        // 12 kHz would fold back to 4 kHz in the speech band without the low-pass filter.
        val output = resample(sine(12_000.0, 48_000, 1.0), 48_000)
        assertTrue("residual ${middleRms(output)}", middleRms(output) < 0.005)
    }

    @Test
    fun toneKeepsItsFrequency() {
        val output = resample(sine(1_000.0, 48_000, 1.0), 48_000)
        // 1 kHz at 16 kHz: 2000 zero crossings per second.
        var crossings = 0
        for (i in 4_000 until 12_000) if ((output[i - 1] < 0f) != (output[i] < 0f)) crossings++
        assertEquals(1_000, crossings, 4)
    }

    @Test
    fun constantSignalStaysConstantWhenUpsampling() {
        val output = resample(FloatArray(8_000) { 0.5f }, 8_000)
        for (i in 200 until output.size - 200) assertEquals(0.5f, output[i], 1e-3f)
    }

    @Test
    fun chunkingDoesNotChangeTheOutput() {
        val input = sine(700.0, 44_100, 0.5)
        val whole = resample(input, 44_100)
        for (chunk in listOf(1, 7, 960, 4_096)) {
            assertArrayEquals("chunk $chunk", whole, resample(input, 44_100, chunk), 1e-6f)
        }
    }

    @Test
    fun outputStaysWithinRange() {
        val square = FloatArray(48_000) { if ((it / 24) % 2 == 0) 1f else -1f }
        val output = resample(square, 48_000)
        assertTrue(output.all { abs(it) < 1.2f })
    }

    @Test(expected = IllegalStateException::class)
    fun processAfterFlushFails() {
        val resampler = StreamingResampler(48_000)
        resampler.flush()
        resampler.process(FloatArray(10))
    }

    private fun assertEquals(expected: Int, actual: Int, tolerance: Int) =
        assertTrue("expected $expected ± $tolerance, was $actual", abs(expected - actual) <= tolerance)
}
