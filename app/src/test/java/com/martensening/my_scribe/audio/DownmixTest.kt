package com.martensening.my_scribe.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class DownmixTest {
    @Test
    fun monoPcm16IsScaledToUnitRange() {
        val mono = Downmix.fromPcm16(shortArrayOf(0, 16384, -32768, 32767), channels = 1)
        assertArrayEquals(floatArrayOf(0f, 0.5f, -1f, 32767f / 32768f), mono, 1e-6f)
    }

    @Test
    fun stereoPcm16AveragesBothChannels() {
        // Frames: (L=16384, R=0), (L=-32768, R=-32768), (L=32767, R=-32768)
        val mono = Downmix.fromPcm16(shortArrayOf(16384, 0, -32768, -32768, 32767, -32768), channels = 2)
        assertArrayEquals(floatArrayOf(0.25f, -1f, -0.5f / 32768f), mono, 1e-6f)
    }

    @Test
    fun sixChannelsGiveOneSamplePerFrame() {
        val frame = ShortArray(6) { 3276 }
        val mono = Downmix.fromPcm16(frame + frame, channels = 6)
        assertEquals(2, mono.size)
        assertEquals(3276f / 32768f, mono[0], 1e-6f)
    }

    @Test
    fun incompleteTrailingFrameIsIgnored() {
        val mono = Downmix.fromPcm16(shortArrayOf(100, 100, 100), channels = 2)
        assertEquals(1, mono.size)
    }

    @Test
    fun floatInputIsAveragedAndClamped() {
        val mono = Downmix.fromFloat(floatArrayOf(0.5f, -0.25f, 1.5f, 1.5f), channels = 2)
        assertArrayEquals(floatArrayOf(0.125f, 1f), mono, 1e-6f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroChannelsAreRejected() {
        Downmix.fromPcm16(shortArrayOf(1), channels = 0)
    }
}
