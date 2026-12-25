# Build report

Date: 2026-12-25.

## Android APK

**Not built.**

This environment has no Android SDK, no NDK, and the project has no Gradle wrapper JAR (CI installs Gradle 8.9 itself). `./gradlew assembleDebug` was not run. There is no APK checksum because there is no APK.

Configured identity, checked by `ci/scripts/validate-project.sh` (static text checks only):

| Field | Value |
|---|---|
| applicationId / namespace | `com.dream.app` |
| versionName | 1.0.0 |
| versionCode | 3 |
| compileSdk / targetSdk | 34 |
| minSdk | 26 |
| ABI | arm64-v8a |
| AGP | 8.5.2 |
| Kotlin | 2.0.0 |
| JDK expected by CI | 17 |
| Gradle expected by CI | 8.9 |
| TDLib commit pin | `ba53e6aefe05047ca11c476bfad519c5d580e7d5` |

## What CI will do after you push

Workflow: `.github/workflows/build.yml` (`Build Talegram Stream APK`).

- Job `build`: checkout, pin TDLib, resumable native chunks, `assembleDebug`, `verify-apk.sh`. Artifact `Talegram-Stream-debug-apk`. Diagnostics artifact `Talegram-Stream-build-diagnostics`.
- Job `source-package`: `ci/scripts/package-source.sh`. Artifact `Talegram-Stream-source` containing `dist/Talegram-Stream-source.zip` and `dist/Talegram-Stream-source.zip.sha256`.

GitHub-hosted job timeout in the workflow is 355 minutes. That limit was not executed.

GitLab `.gitlab-ci.yml` still points at the same scripts and the same pin. It was not triggered.

## Source package

Built locally with `ci/scripts/package-source.sh` and checked with `ci/scripts/check-package.sh`. The ZIP excludes `td/`, `.git`, `diag/`, `.ci/`, `.gradle/`, build outputs, `jniLibs`, generated `org.drinkless` sources, and APKs. The checksum file is written next to the ZIP. Copy that pair; do not trust a checksum from memory.

## Web review build

Separate from the APK. The layout-review site typechecked (`tsc --noEmit`) and `npm run build` completed. That build does not contain the Android app.
