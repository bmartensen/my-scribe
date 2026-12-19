# Development

How to set up, build, test and publish My Scribe. Rules for branches, releases and verification are in [repository rules](repository-rules.md).

## Setup

| Tool | Requirement |
|---|---|
| Java | JDK 21 (e.g. Eclipse Temurin), found through `JAVA_HOME` |
| Android SDK | Platform 37.0, build-tools 37.0.0 |
| Android NDK | 30.0.16248370 |
| CMake | 4.1.2 (SDK package) |
| Device | A 64-bit ARM phone with Android 10 or newer, for manual checks |

The versions are pinned in `app/build.gradle.kts`. Point Gradle to the SDK with the ignored `local.properties` (`sdk.dir=…`) or `ANDROID_HOME`. Missing packages are installed explicitly with the SDK Manager of Android Studio or `sdkmanager "platforms;android-37.0" "build-tools;37.0.0" "ndk;30.0.16248370" "cmake;4.1.2"`; accepting the licenses is a separate, deliberate step.

## Checks

From the repository root, in PowerShell or a POSIX shell:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

- `:app:assembleDebug` builds `app/build/outputs/apk/debug/app-debug.apk` and copies it to `.work/MyScribe-<version>-debug.apk`, including whisper.cpp and the seven ggml CPU backends (the first native build takes a few minutes).
- `:app:assembleRelease` builds `app/build/outputs/apk/release/app-release.apk` and copies it to `.work/MyScribe-<version>.apk` (or `.work/MyScribe-<version>-unsigned.apk` when signing is not configured).
- `:app:testDebugUnitTest` runs the JVM tests listed in [current work](current-work.md#verification).
- `:app:lintDebug` writes `app/build/reports/lint-results-debug.html`.

Exported APKs, logs and test material (voice messages, transcripts) stay in the ignored `.work/`.

## Install on a phone

Only on a device you are authorized to use. Enable USB debugging, then:

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s MyScribeWhisper
```

The debug app is installed next to a release build. `adb` is in the SDK's `platform-tools`. Never uninstall a user's release app to make an installation pass.

## Release

Steps run on `develop` by `release` before opening `Release <version>` (no external upload):

1. Raise `myScribe.versionName` and `myScribe.versionCode` in `gradle.properties`, and update `CHANGELOG.md` and [current work](current-work.md).
2. Run [Checks](#checks) (`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`) and [publication checks](publication-checks.md).
3. Cut `Release <version>` (`develop` → `main`), tag `v<version>` on the merge commit, and sync back into `develop`.

## Publish

### `github` (automated)
1. Check out the tagged merge commit `v<version>` and build the signed APK: `./gradlew :app:assembleRelease` (writes `.work/MyScribe-<version>.apk`).
2. Compute the SHA-256 checksum and publish the GitHub release for `v<version>` with the changelog entry, APK and checksum attached.

## Signing

Debug builds use Android's local debug key. Release signing uses the developer's own keystore outside the checkout, from `MY_SCRIBE_STORE_FILE`, `MY_SCRIBE_STORE_PASSWORD`, `MY_SCRIBE_KEY_ALIAS` and `MY_SCRIBE_KEY_PASSWORD`, the user Gradle properties `myScribe.signing.*`, or the shared `martensening*` properties. An incomplete profile leaves the release APK unsigned.
