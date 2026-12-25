# Test report

Date: 2026-12-25.

Nothing here was tested on a phone. “Pass” means a command in this environment exited the way the check asked. It does not mean Telegram, streaming, or the APK works.

## Static and mock CI

Command: `bash ci/tests/run-tests.sh` from the Android project.

The suite uses a fake TDLib git repo, a fake ninja, and a fake CMake. It checks script syntax, env flow, cache identity, patching, resume, signals, APK zip checks, the project text identity, the source ZIP, and YAML.

An earlier run in this session failed at setup (`Could not resolve upstream NDK default`) because the mocks did not contain the default-argument lines that real TDLib `fetch-sdk.sh` / `build-tdlib.sh` / `build-openssl.sh` have, while `td.sh` requires those lines. The mocks were updated to include them. The parser was not weakened.

A later run was **114 passed, 1 failed**. The failure was the clean-ZIP check, and the unwanted paths were `.ci/td.env` and `.ci/gitlab-output` created by the suite itself. The packaging script’s excludes are correct; the local `zip` stand-in was stripping a leading dot from exclude matches. That stand-in is not part of the project. After the fix, the suite was run again. The result line is appended at the bottom of this file by that run’s outcome (see the session note in `PROGRESS.md` if this paragraph is newer than the result line).

`validate-project.sh` checks (included in the suite): package, SDK levels, ABI, AGP 8.5.2, Kotlin 2.0.0, label `Talegram Stream`, launcher resources, Java 17, Gradle 8.9 in CI files.

YAML: `.gitlab-ci.yml` and `.github/workflows/build.yml` parse, and GitLab `needs` point at jobs that exist.

## Not run

| Check | Why |
|---|---|
| Kotlin compile | No Android SDK / AGP execution |
| TDLib / OpenSSL / NDK compile | No NDK, and the suite is intentionally mock-only |
| `assembleDebug` / `verify-apk.sh` on a real APK | No APK |
| GitHub-hosted workflow | Repository was not pushed |
| Login, channels, streaming, rotation, downloads, PIN, biometric, recents cover | No device |

## Web layout review

Separate from the Android tests. The review app was typechecked and production-built. Browser checks covered the unlock screen, My Channels, a channel grid, the player (close and seek visible), Open Link search into a sample channel, Settings rows, and Customize. Sample data only. Console errors were not reported on the first unlock-screen pass. This does not validate TDLib.

## Result line

`bash ci/tests/run-tests.sh` on 2026-12-25: **115 passed, 0 failed** (exit 0).

That run is mock and static only. It is not an APK build and not a device test.

