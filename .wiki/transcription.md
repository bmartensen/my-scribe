# Transcription

How a shared voice message becomes text. Agreed behavior is in [requirements](app-requirements.md), the reasons in [decisions](decisions.md).

## Pipeline

1. **Share.** `ShareActivity` reads `EXTRA_STREAM` and the clip data; `ShareIntentParser` (plain Kotlin) decides whether it is audio. `ScribeViewModel` starts at once and survives rotation.
2. **Copy.** `SharedAudioSource` copies the content URI into `cache/shared/` through the `ContentResolver` and deletes the copy in `finally`.
3. **Decode.** `AudioDecoder` uses `MediaExtractor` and `MediaCodec`. Each output buffer (16-bit or float PCM) goes through `Downmix` (average of all channels) and `StreamingResampler` (polyphase windowed-sinc, Blackman window, 8 zero crossings, cutoff at 95 % of the lower Nyquist frequency, unity gain per phase) into `PcmAccumulator`, a direct buffer sized from the track duration. A 20-minute message needs about 77 MB of native memory as 16 kHz floats.
4. **Model.** `ModelManager` returns the selected model from `files/models/`, or downloads it from `https://huggingface.co/ggerganov/whisper.cpp/resolve/main/<file>` (resumable `.part` file, SHA-256 check).
5. **Transcribe.** `WhisperEngine` implements `TranscriptionEngine` (`Flow<TranscriptionEvent>`: `Progress`, `Segment`, `Completed`, `Error`). It loads the model on its own thread and calls `whisper_full` through `whisper_jni.cpp`.

## Native layer

- `app/src/main/cpp/CMakeLists.txt` builds whisper.cpp with `BUILD_SHARED_LIBS`, `GGML_BACKEND_DL` and `GGML_CPU_ALL_VARIANTS`: `libwhisper.so`, `libggml.so`, `libggml-base.so` and seven `libggml-cpu-android_armv*.so` backends, plus the JNI library `libmyscribe.so`. All are optimized also in debug builds.
- `WhisperNative.load` loads `libmyscribe.so` and calls `ggml_backend_load_all_from_path(nativeLibraryDir)`, which scores the CPU backends and registers the best one.
- Callbacks: `progress_callback` → `Progress`, `new_segment_callback` → `Segment` (as UTF-8 bytes, decoded leniently in Kotlin), `abort_callback` reads an atomic flag. Cancelling the flow sets the flag; the inference stops within one compute step. A per-run token under a lock makes sure an abort cannot be lost between two runs.
- All native calls of a context run on one thread; `release()` is queued behind a running inference and frees the context.

## Parameters

| Parameter | Value | Why |
|---|---|---|
| Sampling | greedy | Fastest; beam search costs several times as much on a phone |
| Threads | performance cores, 2–4 | Efficiency cores would slow every step (`CpuThreads`) |
| `language` | `de`, `en`, or the likelier of both on the first 30 s | Auto never picks a third language |
| `single_segment` | false | Long messages stream segment by segment |
| `no_context` | true | Keeps repetition loops from carrying over |
| `suppress_blank`, `suppress_nst` | true | No empty or non-speech tokens in pauses |
| `no_speech_thold` | 0.6 | Skips windows without speech |
| `entropy_thold`, `logprob_thold` | 2.4, −1.0 | Fall back to higher temperature on repetitive or unlikely output |

## Models

| Choice | File | Size | SHA-256 |
|---|---|---|---|
| Schnell / Fast | `ggml-base-q5_1.bin` | 59 707 625 B | `422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898` |
| Ausgewogen / Balanced (default) | `ggml-small-q5_1.bin` | 190 085 487 B | `ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb` |
| Genau / Accurate | `ggml-large-v3-turbo-q5_0.bin` | 574 041 195 B | `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2` |

Sizes and hashes were taken from the Hugging Face repository on 2026-12-10; `WhisperModel.kt` holds them.
