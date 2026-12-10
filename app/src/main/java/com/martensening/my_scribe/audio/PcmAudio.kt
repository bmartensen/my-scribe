package com.martensening.my_scribe.audio

import java.nio.FloatBuffer

/** Sample rate Whisper expects. */
const val WHISPER_SAMPLE_RATE = 16_000

/**
 * Mono audio at [WHISPER_SAMPLE_RATE], samples in -1..1. The decoder keeps them in a direct buffer,
 * outside the Java heap, so 20-minute messages do not run into the app's heap limit and reach
 * whisper.cpp without a copy.
 */
class PcmAudio(val samples: FloatBuffer, val sampleCount: Int) {
    val durationMs: Long get() = sampleCount * 1000L / WHISPER_SAMPLE_RATE
}
