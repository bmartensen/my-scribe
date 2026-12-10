# Product requirements

Agreed behavior of My Scribe; open work is tracked in [issues](https://github.com/bmartensen/my-scribe/issues). Proposals are marked as such and are not commitments.

## Purpose, identity and platforms

My Scribe transcribes voice messages shared from WhatsApp or any other app, offline on the phone, in German and English. Name: **My Scribe** in every language, also in the share menu. Application ID `com.martensening.my_scribe`; the debug build is the separate app `com.martensening.my_scribe_debug`, "My Scribe (Debug)". Android 10 (API 29) or newer on 64-bit ARM (arm64-v8a). Interface in German and English, light and dark themes with dynamic colors, portrait and landscape. No account, no cloud service, no API token; the only network access is the model download.

## Sharing and transcription

- A share target accepts `ACTION_SEND` with `audio/*`, `audio/ogg`, `audio/opus` and `application/ogg`. A share with a generic type (`*/*`, `application/octet-stream` or none) is accepted when the file name has an audio extension.
- The share opens a bottom sheet over the sharing app. Decoding and transcription start immediately; there is no start button.
- At the top, a status line ("Dekodiere Audio…", "Lade Modell… 34 %", "Transkribiere… 42 %", "Fertig · Deutsch") and a determinate progress bar: decoding fills the first tenth, transcription the rest; a model download shows its own 0–100 % bar.
- Recognized text appears segment by segment in a scrollable, selectable text area while the rest is still transcribed. The area follows new text while the reader is at its end.
- Bottom bar: **Copy** (label and icon change to **Copied** for 1.5 s), language pills **Auto / DE / EN** and **Close**. Choosing another language stops the running transcription and starts over with the already decoded audio and the loaded model. After a failed download or transcription, **Try again** replaces Copy.
- **Auto** detects the language on the first 30 seconds and chooses German or English, never a third language.
- The screen stays on while the sheet works. Rotation keeps the running work. Closing the sheet (Close, Back or swiping it down) stops the inference and frees the model.
- The shared file is copied to the app cache for decoding and deleted when decoding ends, also on failure or cancellation; copies left by a killed process are deleted at the next start.
- Supported formats are what Android decodes: Ogg/Opus voice messages, M4A/AAC, MP3, WAV, FLAC, AMR and others. Messages of 10–20 minutes are supported.

## Models

- Three multilingual Whisper models: **Ausgewogen / Balanced** (Small, `ggml-small-q5_1.bin`, about 190 MB, default), **Schnell / Fast** (Base, `ggml-base-q5_1.bin`, about 60 MB) and **Genau / Accurate** (Large v3 Turbo, `ggml-large-v3-turbo-q5_0.bin`, about 570 MB).
- The first start of the launcher screen downloads the selected model once. A message shared before any model is installed waits in the sheet, the model is downloaded with progress, and the message is transcribed right after.
- Downloads continue when the screen that started them closes, resume after an interruption, and are verified by size and SHA-256. At least 200 MB must stay free besides the model.

## Settings (launcher screen)

- A one-line hint how to use the app, then the sections **Modell / Model**, **Sprache / Language** and **Info**.
- Each model is a list entry with radio button, name and size with its state (installed, downloading with progress, download failed). Selecting a model that is not installed starts its download. Trailing actions: download, cancel download, or delete (with confirmation "Modell löschen?" / "Delete model?").
- **Standardsprache / Default language** with the pills Auto / DE / EN; the sheet starts with it.
- **Über My Scribe / About My Scribe**: version, the privacy statement and the open-source licenses.

## Exclusions

- No history or storage of transcripts: the text lives in the sheet until it is copied or closed.
- No other languages than German and English, no translation, no speaker separation.
- No cloud transcription and no API keys, also not as an option.
- No 32-bit ARM or x86 builds.
