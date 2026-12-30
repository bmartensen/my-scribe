---
type: Decisions
title: Durable decisions
description: Choices that currently govern the project and their reasons, newest first.
---

# Durable decisions

Newest dated group first. Entries describe choices that currently govern the project, each with its reason; detailed behavior belongs in requirements and topic pages. A superseded decision is folded into its replacement.

## 2026-12-30

- **Sharing is the only way in:** My Scribe does not read messenger folders, for example to open the latest voice message from a Quick Settings tile. Each messenger decides where it stores voice messages and can change that at any time, while Android sharing works the same for all of them and hands over only the chosen message.

## 2026-12-10

- **whisper.cpp on the CPU, vendored:** whisper.cpp v1.9.6 delivers solid German and English accuracy on-device under MIT. Vendoring the unmodified CPU subset instead of a submodule or build-time fetch keeps builds offline and every release self-contained. GPU/NPU backends are omitted because vendor drivers add size and fragility for uncertain gains on phones.
- **Runtime-selected ggml CPU variants:** ggml builds per-feature-level ARM backends and loads the best one at runtime, avoiding both a slow baseline-only binary on newer phones and crashes on older ones. Libraries are extracted at install (`useLegacyPackaging`) because ggml scans the native library directory.
- **Platform decoding without FFmpeg:** `MediaExtractor` and `MediaCodec` decode Ogg/Opus from Android 10 onward (matching `minSdk`), avoiding a bundled codec library. Streaming downmix and anti-aliased 16 kHz resampling write straight into native memory so long messages stay off the Java heap and pass to whisper.cpp without copying.
- **Auto means German or English:** Whisper's unrestricted language detection can misclassify accented or short clips as a third language, so Auto compares only German and English probabilities on the first 30 seconds.
- **Hallucination guards in pauses:** speech-threshold gating, blank/non-speech suppression, temperature fallbacks and `no_context` keep silence and repetition loops from cascading across windows (values in [transcription](transcription.md#parameters)).
- **Decode first, then download:** shared audio is decoded before downloading a missing model, so unsupported files fail immediately instead of after a large download.
- **Application-scoped downloads:** downloads live in the application scope so closing the sheet or settings does not cancel them and a later sheet attaches to the running transfer. A foreground service is avoided for now; interrupted downloads resume.
- **My Audio design and conventions:** Material 3 with dynamic colors, plain list settings, graphite launcher backdrop, `com.martensening.*` package with a separate debug ID, version in `gradle.properties`, `licenses/` inventory shown in About, and MIT license.
