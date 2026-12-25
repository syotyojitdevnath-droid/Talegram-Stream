# Progress

## Done in source

1. Baseline read from the attached ZIP (hash recorded in `PROJECT_STATUS.md`). `td/.git` is not part of the deliverable.
2. UI and behaviour from the master prompt implemented in `app/src/main/java/com/dream/app/` without changing the package, AGP 8.5.2, Kotlin 2.0.0, Gradle 8.9, SDK 34, min 26, or arm64-v8a-only.
3. CI pin moved to GitHub `REQ_COMMIT` and GitLab `TD_COMMIT_PIN` so `ci/tdlib-commit.txt` stays comment-only for the mock suite.
4. Mock upstream scripts updated to carry the same default-argument lines `td.sh` reads from real TDLib (`fetch-sdk.sh`, `build-tdlib.sh`, `build-openssl.sh`).
5. `td.sh` always symlinks `td/example/android/sdk` to the SDK outside the project.
6. Mock `readelf` and the JNI assertion now expect `JNI_OnLoad`, matching `native-check.sh`.
7. OpenSSL recovery assertions use `third-party` (the path `td.sh` actually passes), not `third_party`.
8. Documentation set written: this file, `PROJECT_STATUS.md`, `CHANGELOG.md`, `BACKUP_LOG.md`, `NEXT_STEPS.md`, `TEST_REPORT.md`, `BUILD_REPORT.md`, `FEATURES.md`.

## Done as a review, not as the Android app

A web layout of the same screens (lock, channels, open link, player swipe, settings) runs for visual review. Sample data only.

## Not done

- Gradle `assembleDebug`.
- Real TDLib / OpenSSL / NDK build.
- Device screenshots of the APK.
- Push, tag, or release.
