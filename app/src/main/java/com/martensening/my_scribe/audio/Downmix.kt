package com.martensening.my_scribe.audio

/** Interleaved decoder output to mono floats in -1..1, averaging all channels of a frame. */
object Downmix {
    private const val SHORT_SCALE = 1f / 32768f

    /** Interleaved 16-bit samples with [channels] channels; an incomplete last frame is dropped. */
    fun fromPcm16(samples: ShortArray, channels: Int): FloatArray {
        require(channels >= 1) { "channels must be positive" }
        val frames = samples.size / channels
        val mono = FloatArray(frames)
        val gain = SHORT_SCALE / channels
        var index = 0
        for (frame in 0 until frames) {
            var sum = 0
            repeat(channels) { sum += samples[index++] }
            mono[frame] = sum * gain
        }
        return mono
    }

    /** Interleaved float samples with [channels] channels, clamped to -1..1. */
    fun fromFloat(samples: FloatArray, channels: Int): FloatArray {
        require(channels >= 1) { "channels must be positive" }
        val frames = samples.size / channels
        val mono = FloatArray(frames)
        var index = 0
        for (frame in 0 until frames) {
            var sum = 0f
            repeat(channels) { sum += samples[index++] }
            mono[frame] = (sum / channels).coerceIn(-1f, 1f)
        }
        return mono
    }
}
