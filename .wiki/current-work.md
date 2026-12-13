# Current work

The current state of the product and the repository. Open work is in [GitHub Issues](https://github.com/bmartensen/my-scribe/issues), version history in the [changelog](../CHANGELOG.md).

## Release

**My Scribe 0.2.0**, not yet released. Share target with immediate on-device transcription, model management, default language and abstract chat-bubble logo.

## Implemented state

One Android module `:app` (Kotlin, Jetpack Compose, Material 3). `ShareActivity` shows the bottom sheet over the sharing app and drives `ScribeViewModel`; `MainActivity` is the settings screen. Audio is decoded with the platform codecs and resampled to 16 kHz mono in native memory; whisper.cpp v1.9.6 transcribes on the CPU through a JNI bridge, with ggml choosing the best of seven ARM CPU backends at runtime. Models are downloaded once from the whisper.cpp model repository and checked by SHA-256. Details: [transcription](transcription.md).

## Verification

JVM unit tests (`:app:testDebugUnitTest`) cover the mono downmix, the 16 kHz resampler (output length per rate, level of a speech-band tone, removal of a tone above the new Nyquist frequency, independence from chunk size), the native-memory sample buffer, the share intent parser, the thread choice, and the sheet's state machine with a fake `TranscriptionEngine`: zero-click start, streaming segments, decoding progress, waiting for a model download, restarting with another language, errors with retry, and stopping and freeing the engine when the sheet closes. Build and lint: `:app:assembleDebug`, `:app:lintDebug`. Commands are in [development](development.md).

## Known limits

- whisper.cpp, MediaCodec decoding and the share flow are not covered by automated tests; they need a 64-bit ARM phone. The x86_64 emulator cannot run the app, because only arm64-v8a is built.
- Transcription runs in the sheet's activity: if Android ends the process while the sheet is in the background for long, the work is lost and the message has to be shared again.
- A model download runs as long as the app process lives; when Android ends the process, the download resumes the next time the model is needed.
