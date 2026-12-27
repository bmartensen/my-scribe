<p align="center">
  <img src="assets/logo.svg" alt="My Scribe logo" width="120">
</p>

<h1 align="center">My Scribe</h1>

<p align="center">
  <b>Share a voice message. Read it.</b><br>
  On-device transcription of voice messages on Android – German and English.
</p>

<p align="center">
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href=".wiki/README.md">Wiki</a> ·
  <a href="LICENSE">MIT License</a>
</p>

Share a voice message from WhatsApp or another app with **My Scribe**. A sheet opens over the chat and streams the recognized text right away. Copy it, switch between **Auto**, **DE** and **EN**, or close.

## Features

- **Instant start** – decoding and transcription begin as soon as a message is shared, with progress and streaming text.
- **On-device speech recognition** – [whisper.cpp](https://github.com/ggml-org/whisper.cpp) runs locally on 64-bit ARM phones (Android 10+).
- **German and English** – Auto picks the likelier of the two; DE and EN select one directly.
- **Long messages** – handles 10–20 minute recordings and keeps the screen awake while working.
- **Three models** – Fast (~60 MB), Balanced (~190 MB, default) and Accurate (~570 MB), downloaded on demand from the whisper.cpp repository on Hugging Face and verified by SHA-256.

## Install

Install an APK from a release or build it from source (below) and sideload it on a 64-bit ARM phone running Android 10 or newer:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open **My Scribe** once to download the default model (Wi-Fi recommended), then share a voice message to it. A message shared beforehand downloads the model and transcribes right after.

## Build from source

Requires JDK 21 and the pinned Android SDK, NDK and CMake packages in `app/build.gradle.kts` (see [development](.wiki/development.md)). Point Gradle to the SDK with `local.properties` or `ANDROID_HOME`, then:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Debug builds use Android's local debug key and install side by side with a release build. Details, release signing and device checks: [development](.wiki/development.md).

## Architecture

One Android module (`:app`) in Kotlin and Jetpack Compose decodes shared audio through Android's `MediaExtractor`/`MediaCodec`, resamples it to 16 kHz mono in native memory and transcribes via [whisper.cpp](app/src/main/cpp/) over JNI. Pipeline, parameters and model hashes live in [transcription](.wiki/transcription.md).

## Contributing

Report bugs and request features as [issues](https://github.com/bmartensen/my-scribe/issues/new/choose); open work is tracked there too. Development happens on `develop`; `main` holds the latest release. Project knowledge lives in the [wiki](.wiki/README.md); please read the [collaboration principles](.wiki/collaboration.md) first.

Contributor and assistant rules live in [`AGENTS.md`](AGENTS.md) and [`PROJECT_GUIDE.md`](PROJECT_GUIDE.md), using the shared [harness](https://github.com/bmartensen/harness) ([`.agents/harness.md`](.agents/harness.md)).

## License and credits

Original My Scribe code and documentation are licensed under the [MIT License](LICENSE). Third-party components keep their own licenses; see the [third-party notices](licenses/THIRD_PARTY_NOTICES.md), also shown in the app under **About → Open-source licenses**.

Thank you to Georgi Gerganov and the ggml and whisper.cpp contributors, to OpenAI for the Whisper models, and to the communities behind Kotlin, Jetpack Compose, AndroidX and Google's Material Icons.
