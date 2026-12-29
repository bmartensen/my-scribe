---
type: Status
title: Current work
description: Current version, implemented state, verification and known limits.
---

# Current work

The current state of the product and the repository. Open work is in [GitHub Issues](https://github.com/bmartensen/my-scribe/issues), version history in the [changelog](../CHANGELOG.md).

## Release

**My Scribe 0.2.0**, not yet released. Share target with immediate on-device transcription, model management and default language selection.

## Implemented state

One Android module `:app` (Kotlin, Jetpack Compose, Material 3). `ShareActivity` hosts the bottom sheet over the sharing app; `MainActivity` is the settings screen. Shared audio is decoded with Android platform codecs and resampled to 16 kHz mono in native memory, then transcribed on the CPU via vendored whisper.cpp v1.9.6 over JNI. Models download on demand from Hugging Face and are verified by SHA-256. Details: [transcription](transcription.md).

## Verification

JVM unit tests (`:app:testDebugUnitTest`) cover mono downmix, 16 kHz resampling, the native-memory sample buffer, share-intent parsing, CPU thread selection and the sheet state machine (with a fake `TranscriptionEngine`). Build and static checks run via `:app:assembleDebug` and `:app:lintDebug`; commands are in [development](development.md#checks).

## Known limits

- Native inference, MediaCodec decoding and the Android share flow are verified manually on a 64-bit ARM phone; only `arm64-v8a` is built, so x86_64 emulators cannot run the app.
- Transcription runs inside the sheet activity; if Android kills the backgrounded process, the message must be shared again.
- Model downloads run in the application process; if Android ends it, the download resumes when the model is next needed.
