---
type: Reference
title: Transcription
description: "How a voice message becomes text: audio pipeline, whisper.cpp integration, parameters and models."
---

# Transcription

How a shared voice message becomes text. Agreed behavior is in [requirements](app-requirements.md), reasons in [decisions](decisions.md).

## Pipeline

1. **Share.** `ShareActivity` extracts `EXTRA_STREAM`/clip data and `ShareIntentParser` validates audio shares; `ScribeViewModel` runs immediately and survives rotation.
2. **Copy.** `SharedAudioSource` copies the content URI into `cache/shared/` via `ContentResolver` and deletes it in `finally`.
3. **Decode & resample.** `AudioDecoder` decodes via `MediaExtractor`/`MediaCodec`, averages channels to mono and streams through a polyphase windowed-sinc resampler (Blackman window, 8 zero crossings, cutoff at 95 % of the lower Nyquist frequency, unity phase gain) into a direct native buffer (`PcmAccumulator`). A 20-minute recording uses about 77 MB as 16 kHz floats.
4. **Model.** `ModelManager` returns the selected model from `files/models/` or downloads it from `https://huggingface.co/ggerganov/whisper.cpp/resolve/main/<file>` using a resumable `.part` file with SHA-256 verification.
5. **Transcribe.** `WhisperEngine` exposes a `Flow<TranscriptionEvent>` (`Progress`, `Segment`, `Completed`, `Error`), loads the model on a dedicated thread and invokes `whisper_full` via `whisper_jni.cpp`.

## Native layer

- `app/src/main/cpp/CMakeLists.txt` builds whisper.cpp with `BUILD_SHARED_LIBS`, `GGML_BACKEND_DL` and `GGML_CPU_ALL_VARIANTS` (optimized even in debug builds): `libwhisper.so`, `libggml.so`, `libggml-base.so`, seven `libggml-cpu-android_armv*.so` backends and `libmyscribe.so`.
- `WhisperNative.load` loads `libmyscribe.so` and calls `ggml_backend_load_all_from_path(nativeLibraryDir)` so ggml registers the best supported ARM backend.
- Native callbacks map `progress_callback` to `Progress`, `new_segment_callback` to leniently decoded UTF-8 `Segment`s, and `abort_callback` to an atomic flag guarded by a per-run token so cancellations stop within one compute step and cannot leak across runs.
- All calls on a whisper context serialize on one thread; `release()` queues behind active inference.

## Parameters

| Parameter | Value | Why |
|---|---|---|
| Sampling | greedy | Fastest; beam search is several times slower on phones |
| Threads | performance cores, 2–4 | Efficiency cores slow down each compute step |
| `language` | `de`, `en`, or likelier of both on first 30 s | Keeps Auto within German and English |
| `single_segment` | `false` | Streams long messages segment by segment |
| `no_context` | `true` | Prevents repetition loops from carrying across windows |
| `suppress_blank`, `suppress_nst` | `true` | Suppresses empty and non-speech tokens in pauses |
| `no_speech_thold` | `0.6` | Skips non-speech windows |
| `entropy_thold`, `logprob_thold` | `2.4`, `−1.0` | Falls back to higher temperature on repetitive or low-confidence output |

## Models

| Choice | File | Size | SHA-256 |
|---|---|---|---|
| Fast | `ggml-base-q5_1.bin` | 59 707 625 B | `422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898` |
| Balanced (default) | `ggml-small-q5_1.bin` | 190 085 487 B | `ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb` |
| Accurate | `ggml-large-v3-turbo-q5_0.bin` | 574 041 195 B | `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2` |

Sizes and hashes from Hugging Face (2026-12-10), mirrored in `WhisperModel.kt`.
