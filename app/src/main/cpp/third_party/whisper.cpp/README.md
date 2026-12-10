# whisper.cpp (vendored)

Source: https://github.com/ggml-org/whisper.cpp, release `v1.9.6`, commit `96ec4d9823e9d0211944172da35f9f29134af990` (MIT, see LICENSE; Georgi Gerganov and the ggml authors, see AUTHORS).

Unmodified files, a subset of the release needed for the Android CPU build:

- `CMakeLists.txt`, `cmake/`, `include/`, `LICENSE`, `AUTHORS`
- `src/`: `CMakeLists.txt`, `whisper.cpp`, `whisper-arch.h`, `whisper-logging.h`, `parakeet.cpp`, `parakeet-arch.h`, `aneforge/`
- `ggml/`: `CMakeLists.txt`, `cmake/`, `include/`, the files directly in `src/` and `src/ggml-cpu/` without `kleidiai/`, `spacemit/` and the non-ARM `arch/` folders

Left out: examples, bindings, tests, models, samples, scripts and every GPU/NPU backend. To update, copy the same paths from a newer release, adjust the version in this file and in `licenses/THIRD_PARTY_NOTICES.md`, and run the build and tests described in `.wiki/development.md`.
