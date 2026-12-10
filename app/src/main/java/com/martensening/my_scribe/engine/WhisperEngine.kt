package com.martensening.my_scribe.engine

import com.martensening.my_scribe.audio.PcmAudio
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

class ModelLoadException(model: File) : Exception("Could not load ${model.name}")
class TranscriptionFailedException : Exception("Transcription failed")

/**
 * [TranscriptionEngine] on whisper.cpp. The model is loaded on the first run and kept for further runs
 * (another language), until [release]. All native calls run on one thread, because a whisper context
 * must not be used concurrently; only the abort flag is set from other threads.
 */
class WhisperEngine(
    private val modelFile: File,
    private val nativeLibraryDir: String,
    private val threads: Int = CpuThreads.preferred(),
) : TranscriptionEngine {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "whisper") }
    private val dispatcher = executor.asCoroutineDispatcher()

    /** Native session; written on the whisper thread, read by [abort] under [lock]. */
    @Volatile private var handle = 0L
    @Volatile private var released = false
    private val lock = Any()
    private var activeRun: Run? = null

    private class Run {
        var cancelled = false
    }

    override fun transcribe(audio: PcmAudio, language: Language): Flow<TranscriptionEvent> = callbackFlow {
        require(audio.samples.isDirect) { "whisper.cpp reads the samples from a direct buffer" }
        val run = Run()
        launch(dispatcher) {
            try {
                execute(run, audio, language) { trySend(it) }
            } catch (failure: Exception) {
                trySend(TranscriptionEvent.Error(failure))
            }
            channel.close()
        }
        // Closing the overlay or choosing another language cancels the collection: stop the inference.
        awaitClose { abort(run) }
    }.buffer(Channel.UNLIMITED)

    private fun execute(run: Run, audio: PcmAudio, language: Language, emit: (TranscriptionEvent) -> Unit) {
        if (released) return
        if (handle == 0L) {
            WhisperNative.load(nativeLibraryDir)
            handle = WhisperNative.nativeCreate(modelFile.absolutePath)
            if (handle == 0L) throw ModelLoadException(modelFile)
        }
        synchronized(lock) {
            if (run.cancelled) return
            WhisperNative.nativeResetAbort(handle)
            activeRun = run
        }
        try {
            val started = System.nanoTime()
            val segments = mutableListOf<String>()
            val listener = object : WhisperNative.Listener {
                override fun onProgress(percent: Int) = emit(TranscriptionEvent.Progress(percent.coerceIn(0, 100)))

                override fun onSegment(utf8: ByteArray, startMs: Long, endMs: Long) {
                    val text = TranscriptText.clean(String(utf8, Charsets.UTF_8))
                    if (text.isEmpty()) return
                    segments += text
                    emit(TranscriptionEvent.Segment(text))
                }
            }
            emit(TranscriptionEvent.Progress(0))
            val status = WhisperNative.nativeTranscribe(
                handle, audio.samples, audio.sampleCount, language.code, threads, listener
            )
            when (status) {
                WhisperNative.STATUS_OK -> {
                    emit(TranscriptionEvent.Progress(100))
                    emit(TranscriptionEvent.Completed(
                        fullText = TranscriptText.join(segments),
                        detectedLanguage = WhisperNative.nativeLanguage(handle),
                        durationMs = (System.nanoTime() - started) / 1_000_000,
                    ))
                }
                WhisperNative.STATUS_ABORTED -> Unit
                else -> throw TranscriptionFailedException()
            }
        } finally {
            synchronized(lock) { activeRun = null }
        }
    }

    private fun abort(run: Run) = synchronized(lock) {
        run.cancelled = true
        if (activeRun === run && handle != 0L) WhisperNative.nativeAbort(handle)
    }

    override suspend fun release() {
        synchronized(lock) {
            released = true
            activeRun?.let { abort(it) }
        }
        // Queued after a running inference, which the abort flag ends within moments.
        withContext(NonCancellable + dispatcher) {
            if (handle != 0L) {
                WhisperNative.nativeFree(handle)
                handle = 0L
            }
        }
        executor.shutdown()
    }
}
