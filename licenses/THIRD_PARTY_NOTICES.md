# Credits and third-party notices

My Scribe is made possible by the work of many people and open-source communities. Thank you for sharing that work. Original My Scribe code and documentation are MIT-licensed under LICENSE; this does not replace the licenses of the components below. Copyright and license notices in vendored files remain authoritative.

This inventory lives in the repository's licenses/ directory beside the full texts; the app shows it under About → Open-source licenses.

## Speech recognition

- **whisper.cpp v1.9.6** with **ggml** (commit 96ec4d9823e9d0211944172da35f9f29134af990): Georgi Gerganov and the ggml authors, MIT (licenses/whisper.cpp-LICENSE.txt). Vendored unmodified, CPU backend only; provenance in app/src/main/cpp/third_party/whisper.cpp/README.md.
- **Whisper models** (ggml-base-q5_1, ggml-small-q5_1, ggml-large-v3-turbo-q5_0): OpenAI, MIT (https://github.com/openai/whisper), converted and quantized by the whisper.cpp project. They are not part of the app; it downloads the chosen model from https://huggingface.co/ggerganov/whisper.cpp and checks its SHA-256.

## Application libraries

- **Kotlin standard library** and **kotlinx.coroutines** (1.10.2): JetBrains s.r.o. and contributors, Apache-2.0 (licenses/Apache-2.0.txt).
- **Jetpack Compose** (BOM 2026.09.00, Material 3) and **AndroidX** activity, core and lifecycle libraries with their transitive AndroidX dependencies: The Android Open Source Project, Apache-2.0.
- **Material Icons** by Google: the interface icons (vector drawables under app/src/main/res/drawable/ic_*.xml, except the launcher icon and app logo) are taken from Google's Material icon set, Apache-2.0. The launcher artwork and app logo are original My Scribe designs.
- **Android LLVM/libc++ runtime** (libc++_shared.so): LLVM contributors and the additional authors named in licenses/android-llvm-NOTICE.txt, Apache-2.0 with LLVM exceptions and the included third-party notices. The notice is taken from NDK 30.0.16248370.
