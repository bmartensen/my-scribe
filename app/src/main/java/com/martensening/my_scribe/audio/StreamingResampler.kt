package com.martensening.my_scribe.audio

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Sample rate conversion of a mono stream with a polyphase windowed-sinc filter, for any pair of
 * integer rates (48 kHz Opus and 44.1 kHz MP3 to 16 kHz in practice). The cutoff sits just below the
 * lower Nyquist frequency, so downsampling does not fold high frequencies into the speech band.
 *
 * Feed chunks of any size to [process] and call [flush] once at the end; the concatenated output does
 * not depend on how the input was chunked. Only a few dozen input samples are kept between calls.
 */
class StreamingResampler(
    val inputRate: Int,
    val outputRate: Int = WHISPER_SAMPLE_RATE,
    zeroCrossings: Int = 8,
) {
    private val up: Int
    private val down: Int
    private val half: Int
    private val taps: Int
    private val table: FloatArray
    private val passthrough = inputRate == outputRate

    /** Input samples with absolute indices bufferStart until bufferStart + bufferLength. */
    private var buffer: FloatArray
    private var bufferStart: Long
    private var bufferLength: Int
    private var inputCount = 0L
    private var outputIndex = 0L
    private var flushed = false

    init {
        require(inputRate > 0 && outputRate > 0) { "rates must be positive" }
        val divisor = gcd(inputRate, outputRate)
        up = outputRate / divisor
        down = inputRate / divisor
        // Normalized to the input rate; 0.95 leaves a transition band below the target Nyquist frequency.
        val cutoff = min(1.0, outputRate.toDouble() / inputRate) * 0.95
        half = ceil(zeroCrossings / cutoff).toInt().coerceAtLeast(1)
        taps = 2 * half
        table = if (passthrough) FloatArray(0) else buildTable(cutoff)
        // Samples before the stream start count as silence.
        buffer = FloatArray(maxOf(4096, taps * 2))
        bufferStart = -(half - 1).toLong()
        bufferLength = half - 1
    }

    /** Converts the next [length] input samples; returns the output samples that are complete so far. */
    fun process(input: FloatArray, length: Int = input.size): FloatArray {
        check(!flushed) { "resampler already flushed" }
        if (passthrough) return input.copyOf(length)
        append(input, length)
        inputCount += length
        return produce(Long.MAX_VALUE)
    }

    /** Returns the remaining output; the total output length is ceil(input length × outputRate / inputRate). */
    fun flush(): FloatArray {
        check(!flushed) { "resampler already flushed" }
        flushed = true
        if (passthrough) return FloatArray(0)
        append(FloatArray(half), half)
        val total = (inputCount * up + down - 1) / down
        return produce(total)
    }

    private fun produce(limit: Long): FloatArray {
        val available = bufferStart + bufferLength
        val estimate = ((available - half) * up / down - outputIndex + 2).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        var output = FloatArray(estimate)
        var count = 0
        while (outputIndex < limit) {
            val position = outputIndex * down
            val center = position / up
            if (center + half >= available) break
            val row = (position % up).toInt() * taps
            var sample = (center - half + 1 - bufferStart).toInt()
            var sum = 0f
            for (tap in 0 until taps) sum += buffer[sample++] * table[row + tap]
            if (count == output.size) output = output.copyOf(output.size * 2 + 16)
            output[count++] = sum
            outputIndex++
        }
        // Keep only what the next output still needs.
        val keepFrom = outputIndex * down / up - half + 1
        val drop = (keepFrom - bufferStart).coerceIn(0, bufferLength.toLong()).toInt()
        if (drop > 0) {
            System.arraycopy(buffer, drop, buffer, 0, bufferLength - drop)
            bufferLength -= drop
            bufferStart += drop
        }
        return if (count == output.size) output else output.copyOf(count)
    }

    private fun append(input: FloatArray, length: Int) {
        if (bufferLength + length > buffer.size) buffer = buffer.copyOf(maxOf(buffer.size * 2, bufferLength + length))
        System.arraycopy(input, 0, buffer, bufferLength, length)
        bufferLength += length
    }

    /** Filter weights per phase: row p weighs input offsets -half+1..half around the position center + p/up. */
    private fun buildTable(cutoff: Double): FloatArray {
        val weights = FloatArray(up * taps)
        for (phase in 0 until up) {
            val fraction = phase.toDouble() / up
            var sum = 0.0
            val row = DoubleArray(taps) { tap ->
                val distance = (tap - half + 1) - fraction
                (cutoff * sinc(cutoff * distance) * blackman(distance / half)).also { sum += it }
            }
            // Unity gain for constant signals in every phase.
            for (tap in 0 until taps) weights[phase * taps + tap] = (row[tap] / sum).toFloat()
        }
        return weights
    }

    private companion object {
        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

        fun sinc(x: Double): Double = if (x == 0.0) 1.0 else sin(PI * x) / (PI * x)

        fun blackman(x: Double): Double =
            if (x <= -1.0 || x >= 1.0) 0.0 else 0.42 + 0.5 * cos(PI * x) + 0.08 * cos(2 * PI * x)
    }
}
