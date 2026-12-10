package com.martensening.my_scribe.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.martensening.my_scribe.audio.AudioSource
import com.martensening.my_scribe.audio.PcmAudio
import com.martensening.my_scribe.audio.UnsupportedAudioException
import com.martensening.my_scribe.engine.Language
import com.martensening.my_scribe.engine.TranscriptionEngine
import com.martensening.my_scribe.engine.TranscriptionEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.FloatBuffer

@OptIn(ExperimentalCoroutinesApi::class)
class ScribeViewModelTest {
    /** Plays back the events the test sends, one run at a time. */
    private class FakeEngine : TranscriptionEngine {
        val events = Channel<TranscriptionEvent>(Channel.UNLIMITED)
        val runs = mutableListOf<Language>()
        var cancelledRuns = 0
        var released = false

        override fun transcribe(audio: PcmAudio, language: Language): Flow<TranscriptionEvent> = flow {
            runs += language
            try {
                for (event in events) {
                    emit(event)
                    if (event is TranscriptionEvent.Completed || event is TranscriptionEvent.Error) break
                }
            } catch (cancelled: CancellationException) {
                cancelledRuns++
                throw cancelled
            }
        }

        override suspend fun release() {
            released = true
        }
    }

    private val audio = PcmAudio(FloatBuffer.allocate(16_000), 16_000)
    private val model = File("ggml-small-q5_1.bin")
    private val engine = FakeEngine()
    private var audioLoads = 0
    private var modelRequests = 0
    private var enginesCreated = 0

    private var audioSource = AudioSource { audioLoads++; audio }
    private var modelSource = ModelSource { modelRequests++; model }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(language: Language = Language.AUTO, releaseScope: CoroutineScope = this) =
        ScribeViewModel(
            audioSource = audioSource,
            models = modelSource,
            engineFactory = { enginesCreated++; engine },
            initialLanguage = language,
            releaseScope = releaseScope,
        )

    @Test
    fun startsWithoutATapAndStreamsSegments() = runTest {
        val vm = viewModel()
        assertEquals(Phase.Preparing, vm.state.value.phase)
        advanceUntilIdle()
        assertEquals(Phase.Transcribing(0), vm.state.value.phase)
        assertEquals(listOf(Language.AUTO), engine.runs)

        engine.events.send(TranscriptionEvent.Progress(30))
        engine.events.send(TranscriptionEvent.Segment("Hallo,"))
        advanceUntilIdle()
        assertEquals(Phase.Transcribing(30), vm.state.value.phase)
        assertEquals("Hallo,", vm.state.value.text)
        assertEquals(0.37f, vm.state.value.progress!!, 1e-4f)
        assertTrue(vm.state.value.isWorking)

        engine.events.send(TranscriptionEvent.Segment("wie geht's?"))
        advanceUntilIdle()
        assertEquals("Hallo, wie geht's?", vm.state.value.text)

        engine.events.send(TranscriptionEvent.Completed("Hallo, wie geht's?", "de", 1_200))
        advanceUntilIdle()
        val done = vm.state.value
        assertEquals(Phase.Done, done.phase)
        assertEquals(Language.DE, done.detectedLanguage)
        assertEquals(1f, done.progress!!, 0f)
        assertFalse(done.isWorking)
    }

    @Test
    fun decodingProgressFillsTheFirstTenth() = runTest {
        val decoded = CompletableDeferred<PcmAudio>()
        audioSource = AudioSource { onProgress -> onProgress(0.5f); decoded.await() }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Phase.Decoding(0.5f), vm.state.value.phase)
        assertEquals(0.05f, vm.state.value.progress!!, 1e-6f)
        decoded.complete(audio)
        advanceUntilIdle()
        assertEquals(Phase.Transcribing(0), vm.state.value.phase)
    }

    @Test
    fun sharedMessageWaitsForTheModelDownloadThenTranscribes() = runTest {
        val downloaded = CompletableDeferred<File>()
        modelSource = ModelSource { onProgress -> onProgress(0.25f); downloaded.await() }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Phase.DownloadingModel(0.25f), vm.state.value.phase)
        assertEquals(0, enginesCreated)

        downloaded.complete(model)
        advanceUntilIdle()
        assertEquals(1, enginesCreated)
        assertEquals(Phase.Transcribing(0), vm.state.value.phase)
        assertEquals(listOf(Language.AUTO), engine.runs)
    }

    @Test
    fun anotherLanguageStopsTheRunAndStartsOverWithTheSameAudioAndModel() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        engine.events.send(TranscriptionEvent.Segment("Hello"))
        advanceUntilIdle()

        vm.selectLanguage(Language.EN)
        advanceUntilIdle()
        assertEquals(1, engine.cancelledRuns)
        assertEquals(listOf(Language.AUTO, Language.EN), engine.runs)
        assertEquals(Language.EN, vm.state.value.language)
        assertEquals("", vm.state.value.text)
        assertEquals(Phase.Transcribing(0), vm.state.value.phase)
        assertEquals(1, audioLoads)
        assertEquals(1, enginesCreated)
    }

    @Test
    fun choosingTheCurrentLanguageChangesNothing() = runTest {
        val vm = viewModel(Language.DE)
        advanceUntilIdle()
        vm.selectLanguage(Language.DE)
        advanceUntilIdle()
        assertEquals(listOf(Language.DE), engine.runs)
        assertEquals(0, engine.cancelledRuns)
    }

    @Test
    fun unsupportedAudioFailsBeforeAnyModelWork() = runTest {
        audioSource = AudioSource { throw UnsupportedAudioException() }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Phase.Failed(ScribeError.UNSUPPORTED), vm.state.value.phase)
        assertNull(vm.state.value.progress)
        assertFalse(vm.state.value.isWorking)
        assertEquals(0, modelRequests)
    }

    @Test
    fun missingShareIsReported() = runTest {
        audioSource = AudioSource { throw NoSharedAudioException() }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Phase.Failed(ScribeError.NO_AUDIO), vm.state.value.phase)
    }

    @Test
    fun failedDownloadCanBeRetried() = runTest {
        var attempts = 0
        modelSource = ModelSource { attempts++; if (attempts == 1) throw IOException("offline") else model }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(Phase.Failed(ScribeError.DOWNLOAD_FAILED), vm.state.value.phase)

        vm.retry()
        advanceUntilIdle()
        assertEquals(2, attempts)
        assertEquals(1, audioLoads)
        assertEquals(Phase.Transcribing(0), vm.state.value.phase)
    }

    @Test
    fun engineErrorEndsTheRunAndKeepsTheText() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        engine.events.send(TranscriptionEvent.Segment("Bis"))
        engine.events.send(TranscriptionEvent.Error(IllegalStateException("native failure")))
        advanceUntilIdle()
        assertEquals(Phase.Failed(ScribeError.TRANSCRIPTION_FAILED), vm.state.value.phase)
        assertEquals("Bis", vm.state.value.text)
    }

    @Test
    fun closingTheOverlayStopsTheRunAndFreesTheModel() = runTest {
        val store = ViewModelStore()
        val vm = ViewModelProvider.create(store, viewModelFactory { initializer { viewModel() } })[ScribeViewModel::class]
        advanceUntilIdle()
        assertEquals(listOf(Language.AUTO), engine.runs)

        store.clear()
        advanceUntilIdle()
        assertEquals(1, engine.cancelledRuns)
        assertTrue(engine.released)
        assertTrue(vm.state.value.isWorking)
    }

    @Test
    fun errorsMapToMessages() {
        assertEquals(ScribeError.MODEL_DAMAGED, ScribeViewModel.errorOf(com.martensening.my_scribe.model.ModelChecksumException()))
        assertEquals(ScribeError.NOT_ENOUGH_SPACE, ScribeViewModel.errorOf(com.martensening.my_scribe.model.NotEnoughSpaceException()))
        assertEquals(ScribeError.UNREADABLE, ScribeViewModel.errorOf(com.martensening.my_scribe.audio.AudioUnreadableException()))
        assertEquals(ScribeError.EMPTY_AUDIO, ScribeViewModel.errorOf(com.martensening.my_scribe.audio.EmptyAudioException()))
        assertEquals(ScribeError.TRANSCRIPTION_FAILED, ScribeViewModel.errorOf(RuntimeException()))
    }
}
