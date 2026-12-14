# Build & Release Guide

## Prerequisites

- **JDK 21** (e.g., Temurin / OpenJDK 21)
- **Android SDK** with:
  - `compileSdk = 36`
  - `targetSdk = 35`
  - `minSdk = 23`
- Set `ANDROID_HOME` (e.g. `export ANDROID_HOME=$HOME/Library/Android/sdk` on macOS or `$HOME/Android/Sdk` on Linux).

All Gradle commands run from the [`Kuroba/`](../Kuroba) directory.

## Build Types & Application IDs

Nexoba uses the `-PbuildType=<N>` Gradle property (matching `NexobaBuildType` in `Kuroba/app/build.gradle.kts`):

| `-PbuildType` | Variant | Application ID | Output APK |
| --- | --- | --- | --- |
| `0` | Release (`Stable`) | `ovh.nixenos.nexoba` | `Nexoba.apk` |
| `1` | Beta | `ovh.nixenos.nexoba.beta` | `Nexoba-beta.apk` |
| `2` | Dev (default for debug) | `ovh.nixenos.nexoba.dev` | `Nexoba-dev.apk` |

## Common Gradle Commands

```bash
cd Kuroba

# Build Dev Debug APK
./gradlew :app:assembleDebug -PbuildType=2

# Build Release APK (unsigned unless keystore configured)
./gradlew :app:assembleRelease -PbuildType=0

# Run all JVM & Robolectric unit tests across all modules
./gradlew testDebugUnitTest

# Run Detekt static analysis
./gradlew detekt
```

## Configuration Properties (`Kuroba/gradle.properties`)

Centralized branding and update settings live in `Kuroba/gradle.properties`:
- `nexoba.repoSlug=nixenos/Nexoba` — GitHub repository slug used for update/changelog endpoints and crash reports.
- `nexoba.autoUpdateEnabled=false` — Controls whether automatic update checks run on startup.

## Release Signing & CI

Release signing is configured via `Kuroba/app/release.properties` (excluded from version control):
```properties
keystoreFile=/path/to/release.jks
keystorePass=...
keyAlias=...
keyPass=...
```
Without `Kuroba/app/release.properties`, `:app:assembleRelease` produces an **unsigned** APK (which Android will reject with `INSTALL_PARSE_FAILED_NO_CERTIFICATES` until signed with `apksigner` or rebuilt with `release.properties`). For local testing, install the automatically debug-signed APK from `Kuroba/app/build/outputs/apk/debug/`.

GitHub Actions workflows in [`.github/workflows/`](../.github/workflows) support building and publishing signed Stable and Beta APKs using repository secrets.
