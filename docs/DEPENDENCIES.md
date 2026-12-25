# Dependencies and versions

| Component | Version | Source / note |
|---|---|---|
| JDK | 17 (Temurin) | image `eclipse-temurin:17-jdk-jammy` (Ubuntu 22.04) |
| Gradle | 8.9 | downloaded by `ci/scripts/gradle.sh`, sha256 verified; AGP 8.5.2 needs Gradle 8.7 or newer |
| Android Gradle Plugin | 8.5.2 | `build.gradle.kts` (unchanged) |
| Kotlin / Compose compiler plugin | 2.0.0 | `build.gradle.kts` (unchanged) |
| Compose BOM | 2024.06.00 | `app/build.gradle.kts` (unchanged) |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 | `app/build.gradle.kts` (unchanged); `android-sdk.sh` installs `platforms;android-34` and `build-tools;34.0.0` if missing |
| Media3 / security-crypto / coroutines | 1.4.1 / 1.1.0-alpha06 / 1.8.1 | unchanged |
| TDLib | upstream `tdlib/td` at one commit per pipeline | `TD_COMMIT_PIN`; Java interface (`TdApi.java`, `Client.java`) + `libtdjni.so` |
| Android NDK | read at run time from upstream `check-environment.sh` | upstream README documents 23.2.8568313 as its default; the build uses whatever the pinned commit defines and records it in the cache identity |
| CMake / Ninja | CMake 3.22.1 + Ninja from the SDK that `fetch-sdk.sh` installs | used by upstream scripts, not by the host |
| OpenSSL | upstream default (README: 1.1.1w) | built for arm64-v8a only, skipped when already built |
| Android STL | upstream default (`c++_static` per README) | part of the cache identity |
| Linker | `ld.lld` from the NDK | flags: `--threads`, `--strip-debug`, `--thinlto-jobs` (thin mode) |
| Linker flags / checks | `readelf` (binutils) | AArch64, JNI symbols, NEEDED entries; `apksigner`/`aapt2` from build-tools 34.0.0 for the APK |
| Ubuntu packages | make cmake zip unzip php-cli perl gperf g++ wget libssl-dev zlib1g-dev binutils time file python3 xz-utils git curl procps | `ci/scripts/deps.sh` installs only the missing ones |

Values marked "upstream" come from the TDLib scripts and can change when the commit changes; the cache
identity (`td/.dream-identity`) includes them, so a change discards the old build directories.

Compatibility notes: AGP 8.5.2 requires JDK 17 and Gradle 8.7+ (8.9 satisfies both). Kotlin 2.0.0 uses the
`org.jetbrains.kotlin.plugin.compose` plugin, which the project already declares. `compileSdk 34` needs the
android-34 platform. TDLib's own scripts use the CMake and Ninja that come with the SDK they download, so the
host `cmake` package is only there because the upstream environment check may look for it.
