# Project Guide

What is specific to My Scribe. The shared policy is `AGENTS_GUIDE.md`, which comes from the [harness](.agents/harness.md) at the version recorded there; this guide adds to it and states deliberate deviations with their reason. Keep it short: knowledge belongs in `.wiki/`, open work in GitHub Issues.

## Product Direction
- **My Scribe** transcribes voice messages shared from WhatsApp or any other app, offline on the phone. Share → My Scribe, and the text appears in a bottom sheet over the sharing app without a further tap. It deliberately stays a single step: no history, no accounts, no cloud services or API tokens; the network is used only to download a Whisper model once.
- Priorities: privacy (audio and text never leave the device) first, then zero clicks and fast readable text, then accuracy, then appearance.
- Android only (Kotlin, Jetpack Compose, Material 3, minimum Android 10 / API 29, arm64-v8a). Speech recognition is whisper.cpp through a small JNI layer; audio decoding uses Android's MediaExtractor/MediaCodec, no FFmpeg.
- Design follows My Audio: Material 3 with dynamic colors, light and dark, plain list settings with section labels, Material icons and the graphite launcher backdrop. Interface languages are German and English ([interface text](.wiki/interface-text.md)).

## Issue Labels
The harness labels are in `.wiki/repository-rules.md#issues`. Project labels, synced the same way (`.wiki/repository-rules.md#label-sync`):

| Label | Color | Description |
|---|---|---|
| `transcription` | `5319e7` | Whisper engine, models and recognition quality |
| `audio` | `d93f0b` | Decoding, resampling and shared formats |

## Repository
- Visibility: private. Branch protection: by convention, because GitHub's free plan offers none for private repositories; `main` changes only through release pull requests from `develop`, and `develop` is never force-pushed or deleted.
- Push owners: `https://github.com/bmartensen/`.

## Builds and Releases
- Build, test, device and publishing commands: `.wiki/development.md`.
- `gradle.properties` holds `myScribe.versionName` and `myScribe.versionCode`; raise both before every distributed build.
- Ordinary development needs no publisher credentials: `:app:assembleDebug` uses Android's local debug key. Release signing reads `MY_SCRIBE_*` environment variables, `myScribe.signing.*` or the `martensening*` user Gradle properties; never copy them into the checkout.
- Release builds use the application ID `com.martensening.my_scribe`; debug builds are the separate app `com.martensening.my_scribe_debug` ("My Scribe (Debug)") with their own models and settings, so both can be installed side by side.

## Additional Rules
- whisper.cpp is vendored unmodified under `app/src/main/cpp/third_party/whisper.cpp`; its README records the release and the copied paths. Update it only as a whole release.
- The license inventory is `licenses/THIRD_PARTY_NOTICES.md` with the full texts in `licenses/`; the app shows them under About. Update them in the same change as a dependency, vendored code or media.
- Never version voice messages, transcripts or downloaded models; test material stays in the ignored `.work/`.

## Deviations from AGENTS_GUIDE.md
- None.
