---
type: Requirements
title: Product requirements
description: Agreed sharing, transcription, model and settings behavior, with scope boundaries.
---

# Product requirements

Agreed behavior of My Scribe; open work is tracked in [issues](https://github.com/bmartensen/my-scribe/issues).

## Purpose, identity and platforms

My Scribe transcribes voice messages shared from WhatsApp or another app directly on the phone, in German and English. Name: **My Scribe** in every language, including the share menu. Application ID `com.martensening.my_scribe`; debug builds use `com.martensening.my_scribe_debug` ("My Scribe (Debug)"). Target: Android 10 (API 29) or newer on 64-bit ARM (`arm64-v8a`). Interface in German and English, light and dark themes with dynamic colors, portrait and landscape.

## Sharing and transcription

- Accepts `ACTION_SEND` for `audio/*`, `audio/ogg`, `audio/opus` and `application/ogg`, as well as generic types (`*/*`, `application/octet-stream` or unset) when the filename has an audio extension.
- Sharing opens a bottom sheet over the sharing app and starts decoding and transcription immediately.
- Top status line reports the active stage (decoding, downloading model with percent, transcribing with percent, or done with the detected/selected language) alongside a determinate progress bar.
- Recognized text streams segment by segment into a scrollable, selectable area that follows new text while the reader stays at the bottom.
- Bottom bar provides **Copy** (briefly switches to **Copied**), language pills **Auto / DE / EN**, and **Close**. Switching language restarts transcription using the decoded audio and loaded model; on failure, **Try again** replaces Copy.
- **Auto** detects German or English from the first 30 seconds.
- The screen stays awake while working; rotation preserves active work. Closing the sheet stops inference and frees the model.
- The shared file is copied to app cache for decoding and deleted right after (including on failure or cancellation); leftover copies are removed on the next start.
- Supports Android-decoded formats (Ogg/Opus, M4A/AAC, MP3, WAV, FLAC, AMR) and recordings up to 10–20 minutes.

## Models

- Three multilingual Whisper models: **Fast** (~60 MB), **Balanced** (~190 MB, default) and **Accurate** (~570 MB); exact files and SHA-256 hashes live in [transcription](transcription.md#models).
- First launch of Settings downloads the selected model once. Sharing a message before any model is installed downloads it inside the sheet and transcribes right after.
- Downloads continue if the screen closes, resume after interruptions, verify size and SHA-256, and require at least 200 MB of free space beyond the model.

## Settings (launcher screen)

- Top bar with logo and name, followed by a brief usage hint and the sections **Model**, **Language** and **Info**.
- Each model shows a radio button, name, size and state (installed, downloading with progress, or failed). Selecting an uninstalled model starts its download; trailing actions download, cancel or delete (with confirmation).
- **Default language** sets the sheet's initial pill (**Auto / DE / EN**).
- **About My Scribe** shows logo, version, author credit, short description and open-source licenses.

## Scope boundaries

Local on-device transcription only: German and English, Android `arm64-v8a`, single-step sheet without transcript history, cloud services or in-app recording.
