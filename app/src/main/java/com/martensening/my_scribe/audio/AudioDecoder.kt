package com.martensening.my_scribe.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder

/** The file has no audio track Android can decode. */
class UnsupportedAudioException(cause: Throwable? = null) : Exception("Unsupported audio", cause)

/** The audio track decoded to nothing. */
class EmptyAudioException : Exception("No audio")

/**
 * Decodes Ogg/Opus voice messages and the other formats Android supports (M4A/AAC, MP3, WAV, FLAC, …)
 * with the platform's MediaExtractor and MediaCodec, without bundled codecs. The output is streamed
 * buffer by buffer through [Downmix] and [StreamingResampler] into native memory, so only the final
 * 16 kHz mono audio is ever held completely.
 */
object AudioDecoder {
    private const val TIMEOUT_US = 10_000L

    suspend fun decode(file: File, onProgress: (Float) -> Unit = {}): PcmAudio = withContext(Dispatchers.Default) {
        val extractor = MediaExtractor()
        try {
            try {
                extractor.setDataSource(file.absolutePath)
            } catch (failure: Exception) {
                throw UnsupportedAudioException(failure)
            }
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw UnsupportedAudioException()
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val codec = try {
                MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).apply {
                    configure(format, null, null, 0)
                    start()
                }
            } catch (failure: Exception) {
                throw UnsupportedAudioException(failure)
            }
            try {
                var channels = format.getIntegerOr(MediaFormat.KEY_CHANNEL_COUNT, 1)
                var sampleRate = format.getIntegerOr(MediaFormat.KEY_SAMPLE_RATE, WHISPER_SAMPLE_RATE)
                var encoding = AudioFormat.ENCODING_PCM_16BIT
                var resampler: StreamingResampler? = null
                val output = PcmAccumulator((durationUs / 1_000_000L * WHISPER_SAMPLE_RATE + WHISPER_SAMPLE_RATE).toInt())
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                while (!outputDone) {
                    ensureActive()
                    if (!inputDone) {
                        val index = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (index >= 0) {
                            val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                    if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val changed = codec.outputFormat
                        channels = changed.getIntegerOr(MediaFormat.KEY_CHANNEL_COUNT, channels)
                        sampleRate = changed.getIntegerOr(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                        encoding = changed.getIntegerOr(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    } else if (index >= 0) {
                        if (info.size > 0) {
                            val bytes = codec.getOutputBuffer(index)!!.apply {
                                position(info.offset)
                                limit(info.offset + info.size)
                            }.slice().order(ByteOrder.nativeOrder())
                            val mono = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val samples = FloatArray(info.size / Float.SIZE_BYTES).also { bytes.asFloatBuffer().get(it) }
                                Downmix.fromFloat(samples, channels)
                            } else {
                                val samples = ShortArray(info.size / Short.SIZE_BYTES).also { bytes.asShortBuffer().get(it) }
                                Downmix.fromPcm16(samples, channels)
                            }
                            val current = resampler
                            if (current == null || current.inputRate != sampleRate) {
                                current?.let { output.append(it.flush()) }
                                resampler = StreamingResampler(sampleRate)
                            }
                            output.append(resampler!!.process(mono))
                            if (durationUs > 0) onProgress((info.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
                resampler?.let { output.append(it.flush()) }
                if (output.size == 0) throw EmptyAudioException()
                onProgress(1f)
                output.toPcmAudio()
            } finally {
                runCatching { codec.stop() }
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    private fun MediaFormat.getIntegerOr(key: String, fallback: Int): Int =
        if (containsKey(key)) getInteger(key) else fallback
}
