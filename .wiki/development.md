---
type: Runbook
title: Development
description: Setup, checks, phone installation, release, publish and signing runbooks.
---

# Development

Project runbooks for setup, checks, releases, publishing and signing of My Scribe. Rules for branches, releases and verification are in [repository rules](repository-rules.md).

## Setup

| Tool | Requirement |
|---|---|
| Java | JDK 21 (e.g. Eclipse Temurin), via `JAVA_HOME` |
| Android SDK | Platform 37.0, build-tools 37.0.0 |
| Android NDK | 30.0.16248370 |
| CMake | 4.1.2 (SDK package) |
| Device | 64-bit ARM phone with Android 10+ for manual checks |

Versions are pinned in `app/build.gradle.kts`. Point Gradle to the SDK via ignored `local.properties` (`sdk.dir=…`) or `ANDROID_HOME`. Install missing SDK packages explicitly with Android Studio's SDK Manager or `sdkmanager "platforms;android-37.0" "build-tools;37.0.0" "ndk;30.0.16248370" "cmake;4.1.2"`; accepting licenses is a separate step.

A fresh checkout or Git worktree has no `local.properties`: create it there or set `ANDROID_HOME`.

## Checks

Run before committing (`wrap`) and before cutting a release (`release`):

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

- `:app:assembleDebug` builds `app/build/outputs/apk/debug/app-debug.apk` and copies it to `.work/MyScribe-<version>-debug.apk` (the first native build takes a few minutes).
- `:app:assembleRelease` builds `app/build/outputs/apk/release/app-release.apk` and copies it to `.work/MyScribe-<version>.apk` (or `.work/MyScribe-<version>-unsigned.apk` when signing is not configured).
- `:app:testDebugUnitTest` runs the JVM unit tests ([current work](current-work.md#verification)).
- `:app:lintDebug` writes `app/build/reports/lint-results-debug.html`.

Exported APKs, logs and test audio/transcripts stay in the ignored `.work/`.

### Install on a phone

Only on an authorized device with USB debugging enabled (`adb` is in SDK `platform-tools`):

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s MyScribeWhisper
```

The debug app installs next to a release build. Never uninstall a user's release app to make an installation pass.

## Release

Steps run on `develop` by `release` before opening `Release <version>` (no external uploads):

1. Raise `myScribe.versionName` and `myScribe.versionCode` in `gradle.properties`, and update `CHANGELOG.md` and [current work](current-work.md).
2. Run [Checks](#checks) and [publication checks](publication-checks.md) (`gitleaks git --redact .` and `gitleaks dir --redact .`).
3. Cut `Release <version>` (`develop` → `main`), tag `v<version>` on the merge commit, and sync back into `develop`.

## Publish

Targets that `release` offers after tagging `v<version>` (each needs explicit confirmation):

### `github` (automated)
- **Artifacts:** `.work/MyScribe-<version>.apk` (signed) and `.work/MyScribe-<version>.apk.sha256`
- **Command:**
  ```sh
  ./gradlew :app:assembleRelease
  # compute SHA-256 and upload APK + checksum to GitHub release v<version> with the changelog entry
  ```
- **Post-publish check:** verify the GitHub release page lists `v<version>`, the changelog notes, the signed APK and its matching SHA-256 file.

## Signing

Debug builds use Android's local debug key. Release signing reads developer-owned credentials outside the checkout from `MY_SCRIBE_STORE_FILE`, `MY_SCRIBE_STORE_PASSWORD`, `MY_SCRIBE_KEY_ALIAS` and `MY_SCRIBE_KEY_PASSWORD`, or user Gradle properties `myScribe.signing.*`, or the shared `martensening*` properties. An incomplete profile leaves the release APK unsigned.
