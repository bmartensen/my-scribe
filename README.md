<p align="center">
  <img src="assets/logo.svg" alt="My Scribe logo" width="120">
</p>

<h1 align="center">My Scribe</h1>

<p align="center">
  <b>Share a voice message. Read it.</b><br>
  Offline transcription of WhatsApp voice messages on Android – German and English, no cloud.
</p>

<p align="center">
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href=".wiki/README.md">Wiki</a> ·
  <a href="LICENSE">MIT License</a>
</p>

In WhatsApp (or any other app), tap **Share → My Scribe** on a voice message. A sheet opens over the chat and the text appears as it is recognized; there is nothing else to tap. Copy it, switch the language between **Auto**, **DE** and **EN** if it was misheard, or close.

## Features

- **Zero clicks after sharing** – decoding and transcription start immediately, with a progress bar and text streaming in segment by segment.
- **100 % on the phone** – [whisper.cpp](https://github.com/ggml-org/whisper.cpp) runs on the CPU; audio and text never leave the device. The internet is only used once to download a model.
- **German and English** – Auto picks the likelier of the two; DE and EN force one.
- **Long messages** – 10–20 minutes, with the screen kept on while the sheet works.
- **Three models** – fast, balanced or accurate, downloaded and verified on demand.

## Install (sideload with ADB)

My Scribe is not in a store. On a 64-bit Android phone with Android 10 or newer:

1. Enable **Developer options → USB debugging** and connect the phone.
2. Build the APK (below) or take it from a release, then:

   ```sh
   adb devices
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

3. Open **My Scribe (Debug)** once: it downloads the default model (about 190 MB, Wi-Fi recommended). Then share a voice message to it.

The debug build is a separate app (`com.martensening.my_scribe_debug`) and can be installed next to a release build.

## Models

Choose the model in the app (launcher icon → **Modell / Model**). Selecting a model downloads it; the trash icon deletes it again.

| Choice | File | Size | When |
|---|---|---|---|
| Ausgewogen / Balanced (default) | `ggml-small-q5_1.bin` | ~190 MB | Good balance of speed and accuracy |
| Schnell / Fast | `ggml-base-q5_1.bin` | ~60 MB | Maximum speed, older phones |
| Genau / Accurate | `ggml-large-v3-turbo-q5_0.bin` | ~570 MB | Maximum accuracy, needs a recent phone |

Models come from the whisper.cpp model repository on Hugging Face and are checked by SHA-256. A voice message shared before a model is installed waits in the sheet and is transcribed right after the download.

## Build from source

Prerequisites: JDK 21, Android SDK platform 37.0 and build-tools 37.0.0, NDK 30.0.16248370 and CMake 4.1.2 (SDK packages). Point Gradle to the SDK with `local.properties` (`sdk.dir=…`) or `ANDROID_HOME`, then:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The first native build compiles whisper.cpp with seven ARM CPU variants and takes a few minutes. Details, release signing and device checks: [development](.wiki/development.md).

## Architecture

| Path | Contents |
|---|---|
| [`app/src/main/java/.../share`](app/src/main/java/com/martensening/my_scribe/share/) | Share intent parsing |
| [`app/src/main/java/.../audio`](app/src/main/java/com/martensening/my_scribe/audio/) | MediaCodec decoding, mono downmix, 16 kHz resampling |
| [`app/src/main/java/.../engine`](app/src/main/java/com/martensening/my_scribe/engine/) | `TranscriptionEngine` and the whisper.cpp implementation |
| [`app/src/main/java/.../model`](app/src/main/java/com/martensening/my_scribe/model/) | Model download, verification and deletion |
| [`app/src/main/java/.../ui`](app/src/main/java/com/martensening/my_scribe/ui/) | Sheet, settings and the state machine |
| [`app/src/main/cpp`](app/src/main/cpp/) | JNI bridge and vendored whisper.cpp |
| [`.wiki/`](.wiki/README.md) | Requirements, decisions and the [transcription pipeline](.wiki/transcription.md) |

## Contributing

Report bugs and request features as [issues](https://github.com/bmartensen/my-scribe/issues/new/choose); open work is tracked there too. A larger change starts from an issue that explains why it is made. Development happens on `develop`; `main` holds the latest release. Project knowledge lives in the [wiki](.wiki/README.md); please read the [collaboration principles](.wiki/collaboration.md) first.

[`AGENTS_GUIDE.md`](AGENTS_GUIDE.md) is the shared policy for contributors and coding assistants and [`PROJECT_GUIDE.md`](PROJECT_GUIDE.md) what is specific to My Scribe (`AGENTS.md`, `CLAUDE.md` and `GEMINI.md` point to both); three shared workflows (`start`, `grill-me`, `wrap`) live in [`.agents/`](.agents/README.md). They come from the [harness](https://github.com/bmartensen/harness) at the version recorded in [`.agents/harness.md`](.agents/harness.md).

## License and credits

Original My Scribe code and documentation are licensed under the [MIT License](LICENSE). Third-party components keep their own licenses; see the [third-party notices](licenses/THIRD_PARTY_NOTICES.md), also shown in the app under **About → Open-source licenses**.

Thank you to Georgi Gerganov and the ggml and whisper.cpp contributors, to OpenAI for the Whisper models, and to the communities behind Kotlin, Jetpack Compose, AndroidX and Google's Material Icons.
