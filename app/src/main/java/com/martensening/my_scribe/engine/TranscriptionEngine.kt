package com.martensening.my_scribe.engine

import com.martensening.my_scribe.audio.PcmAudio
import kotlinx.coroutines.flow.Flow

/** Spoken language of a transcription; [AUTO] chooses between German and English. */
enum class Language(val code: String) {
    AUTO("auto"),
    DE("de"),
    EN("en");

    companion object {
        fun fromCode(code: String?): Language = entries.firstOrNull { it.code == code } ?: AUTO
    }
}

/** What a running transcription reports, in order: progress and segments, then one final event. */
sealed interface TranscriptionEvent {
    /** Share of the audio transcribed so far, 0–100. */
    data class Progress(val percent: Int) : TranscriptionEvent

    /** A newly recognized piece of text, in spoken order. */
    data class Segment(val text: String) : TranscriptionEvent

    /**
     * The finished transcription.
     * @param detectedLanguage language code the text was transcribed in, e.g. `de`
     * @param durationMs time the transcription took
     */
    data class Completed(val fullText: String, val detectedLanguage: String, val durationMs: Long) : TranscriptionEvent

    data class Error(val cause: Throwable) : TranscriptionEvent
}

/**
 * Turns 16 kHz mono audio into text. Collecting [transcribe] runs one transcription; cancelling the
 * collection stops it. Implementations serialize runs, so a new run waits for a cancelled one to end.
 */
interface TranscriptionEngine {
    fun transcribe(audio: PcmAudio, language: Language): Flow<TranscriptionEvent>

    /** Stops any run and frees the model; the engine cannot be used afterwards. */
    suspend fun release()
}
