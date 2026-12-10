package com.martensening.my_scribe.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.martensening.my_scribe.audio.AudioSource
import com.martensening.my_scribe.audio.AudioUnreadableException
import com.martensening.my_scribe.audio.EmptyAudioException
import com.martensening.my_scribe.audio.PcmAudio
import com.martensening.my_scribe.audio.UnsupportedAudioException
import com.martensening.my_scribe.engine.Language
import com.martensening.my_scribe.engine.ModelLoadException
import com.martensening.my_scribe.engine.TranscriptionEngine
import com.martensening.my_scribe.engine.TranscriptionEvent
import com.martensening.my_scribe.model.ModelChecksumException
import com.martensening.my_scribe.model.NotEnoughSpaceException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/** Provides the model file, downloading it first when missing; progress 0..1. */
fun interface ModelSource {
    suspend fun ensureModel(onProgress: (Float) -> Unit): File
}

/** Nothing transcribable was shared. */
class NoSharedAudioException : Exception("No audio shared")

enum class ScribeError {
    NO_AUDIO, UNREADABLE, UNSUPPORTED, EMPTY_AUDIO,
    DOWNLOAD_FAILED, NOT_ENOUGH_SPACE, MODEL_DAMAGED,
    TRANSCRIPTION_FAILED,
}

sealed interface Phase {
    data object Preparing : Phase
    data class Decoding(val progress: Float) : Phase
    data class DownloadingModel(val progress: Float) : Phase
    data class Transcribing(val percent: Int) : Phase
    data object Done : Phase
    data class Failed(val error: ScribeError) : Phase
}

data class ScribeUiState(
    val phase: Phase = Phase.Preparing,
    val text: String = "",
    val language: Language = Language.AUTO,
    /** Language the finished text was transcribed in. */
    val detectedLanguage: Language? = null,
) {
    /** Busy phases keep the screen on. */
    val isWorking: Boolean get() = phase !is Phase.Done && phase !is Phase.Failed

    /**
     * Position of the progress bar, 0..1: decoding fills the first tenth, transcription the rest. A
     * model download has a bar of its own. Null hides the bar.
     */
    val progress: Float?
        get() = when (val current = phase) {
            Phase.Preparing -> 0f
            is Phase.Decoding -> current.progress * DECODE_SHARE
            is Phase.DownloadingModel -> current.progress
            is Phase.Transcribing -> DECODE_SHARE + (1f - DECODE_SHARE) * current.percent / 100f
            Phase.Done -> 1f
            is Phase.Failed -> null
        }

    private companion object {
        const val DECODE_SHARE = 0.1f
    }
}

/**
 * One shared voice message from share to text: decode, get the model (downloading it if needed),
 * transcribe, with segments shown as they arrive. Starts on creation, without any tap. Choosing
 * another language stops the running transcription and starts over with the decoded audio and the
 * loaded model. Clearing the view model (closing the overlay) stops everything and frees the model.
 */
class ScribeViewModel(
    private val audioSource: AudioSource,
    private val models: ModelSource,
    private val engineFactory: (File) -> TranscriptionEngine,
    initialLanguage: Language,
    /** Outlives the view model, to free the model after the overlay closed. */
    private val releaseScope: CoroutineScope,
) : ViewModel() {
    private val _state = MutableStateFlow(ScribeUiState(language = initialLanguage))
    val state: StateFlow<ScribeUiState> = _state.asStateFlow()

    private var audio: PcmAudio? = null
    private var engine: TranscriptionEngine? = null
    private var job: Job? = null

    init {
        start()
    }

    fun selectLanguage(language: Language) {
        val current = _state.value
        if (language == current.language && current.phase !is Phase.Failed) return
        _state.update { it.copy(language = language) }
        start()
    }

    fun retry() {
        if (_state.value.phase is Phase.Failed) start()
    }

    private fun start() {
        val previous = job
        job = viewModelScope.launch {
            previous?.cancelAndJoin()
            _state.update { it.copy(phase = Phase.Preparing, text = "", detectedLanguage = null) }
            try {
                val pcm = audio ?: audioSource.load { progress ->
                    _state.update { it.copy(phase = Phase.Decoding(progress)) }
                }.also { audio = it }
                val transcriber = engine ?: engineFactory(models.ensureModel { progress ->
                    _state.update { it.copy(phase = Phase.DownloadingModel(progress)) }
                }).also { engine = it }
                _state.update { it.copy(phase = Phase.Transcribing(0)) }
                transcriber.transcribe(pcm, _state.value.language).collect(::onEvent)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (failure is ModelLoadException) dropEngine()
                _state.update { it.copy(phase = Phase.Failed(errorOf(failure))) }
            }
        }
    }

    private fun onEvent(event: TranscriptionEvent) {
        when (event) {
            is TranscriptionEvent.Progress -> _state.update { it.copy(phase = Phase.Transcribing(event.percent)) }
            is TranscriptionEvent.Segment -> _state.update {
                it.copy(text = if (it.text.isEmpty()) event.text else it.text + " " + event.text)
            }
            is TranscriptionEvent.Completed -> _state.update {
                it.copy(
                    phase = Phase.Done,
                    text = event.fullText,
                    detectedLanguage = Language.entries.firstOrNull { language -> language.code == event.detectedLanguage },
                )
            }
            is TranscriptionEvent.Error -> throw event.cause
        }
    }

    private fun dropEngine() {
        val dropped = engine ?: return
        engine = null
        releaseScope.launch { dropped.release() }
    }

    override fun onCleared() {
        job?.cancel()
        dropEngine()
        audio = null
    }

    companion object {
        fun errorOf(failure: Throwable): ScribeError = when (failure) {
            is NoSharedAudioException -> ScribeError.NO_AUDIO
            is AudioUnreadableException -> ScribeError.UNREADABLE
            is UnsupportedAudioException -> ScribeError.UNSUPPORTED
            is EmptyAudioException -> ScribeError.EMPTY_AUDIO
            is NotEnoughSpaceException -> ScribeError.NOT_ENOUGH_SPACE
            is ModelChecksumException, is ModelLoadException -> ScribeError.MODEL_DAMAGED
            is IOException -> ScribeError.DOWNLOAD_FAILED
            else -> ScribeError.TRANSCRIPTION_FAILED
        }
    }
}
