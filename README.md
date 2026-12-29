<p align="center">
  <img src="docs/logo.png" alt="Talegram Stream logo" width="132">
</p>

<h1 align="center">Talegram Stream</h1>

<p align="center">
  Telegram channel video and photos, on your phone.<br>
  টেলিগ্রাম চ্যানেলের ভিডিও আর ছবি, একটা অ্যাপে।
</p>

<p align="center">
  <img alt="version 1.0.5" src="https://img.shields.io/badge/version-1.0.5-14b8a6">
  <img alt="Android 8 or newer" src="https://img.shields.io/badge/Android-8%2B-3DDC84">
  <img alt="arm64" src="https://img.shields.io/badge/ABI-arm64--v8a-111111">
  <a href="LICENSE"><img alt="all rights reserved" src="https://img.shields.io/badge/license-all%20rights%20reserved-555555"></a>
</p>

<p align="center">
  <a href="https://mega.nz/folder/gA12HYrT#YOZUN69PzpwVVuLrjXxARg">
    <img src="docs/download.jpg" alt="Download Talegram Stream" width="280">
  </a>
</p>

<p align="center">
  <a href="https://mega.nz/folder/gA12HYrT#YOZUN69PzpwVVuLrjXxARg"><b>Download the app</b></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/syotyojitdevnath-droid/Talegram-Stream/releases/latest">GitHub release 1.0.5</a>
</p>

Talegram Stream is an Android app for watching videos and photos that were posted in Telegram channels. You sign in with your own Telegram account. The app then shows the channels you already belong to, plays the video straight from Telegram, and saves a file only when you tap download.

It is not a full Telegram messenger. There is no normal chat list and no official Telegram logo. The visible name is Talegram Stream. Under the hood the package is still `com.dream.app`, version **1.0.5** (versionCode 8). It talks to Telegram through [TDLib](https://github.com/tdlib/td), so login, channels, and media are the real Telegram service, not a copy stored on another server.

This is an independent app by Syotyojit Dev Nath Ovi. It is not made or endorsed by Telegram.

## Download

The picture above opens the download folder on Mega:

[https://mega.nz/folder/gA12HYrT#YOZUN69PzpwVVuLrjXxARg](https://mega.nz/folder/gA12HYrT#YOZUN69PzpwVVuLrjXxARg)

The same build is also attached to the [GitHub release](https://github.com/syotyojitdevnath-droid/Talegram-Stream/releases/latest). Use either one. The file is a debug APK for arm64 phones, Android 8 or newer.

Install it, open it, and sign in. If Android says the signatures do not match, that phone still has an older Talegram Stream that was signed with a different key. Uninstall that old copy once, then install this one. Login on that phone starts again. After this version is on the phone, later updates can install on top of it.

## How you get in

The first screen asks for the API ID and API hash from [my.telegram.org](https://my.telegram.org). Those two values tell Telegram which app is connecting. They stay on the phone.

The next screen asks for the mobile number. Telegram then sends the login code, and a cloud password if the account has one. The same path is the normal TDLib login: phone, code, password.

Both of those screens carry the line “Develop By Syotyojit Dev Nath Ovi” at the bottom.

## What you can do with it

**My Channels** is the home list. It can be a list or a grid, and you can filter it on the phone. Press and hold a channel for Open, channel info, Copy link when the channel is public, or Hide. Hide is stored only on this phone. The app does not leave the channel on Telegram.

**Open Link** is a single field. Paste `@name`, a `t.me` link, or an invite link and search. If you are not already a member, the app does not join that chat for you.

Inside a channel, video and photos are separate pages. You can search captions. Video plays through a player that asks Telegram only for the bytes it needs, with a small prefetch, so a long video is not downloaded in full just to start. Position is remembered. You can change speed, double-tap to jump 10 seconds, pause, and seek. Swipe up for the next item and down for the previous one. A sideways drag still seeks. Photos sit on a pager and can be zoomed. Turning the phone cycles landscape, portrait, then whatever the sensor wants.

**Settings** holds the rest.

- The account block comes from Telegram. Empty fields are left out. Nothing is invented.
- Cache has a cap, and clearing it does not log you out.
- Hidden channels are kept per account.
- PIN is optional, 4 to 8 digits, confirmed when you set it. It is stored as a salted hash, not as the digits themselves. Five wrong tries, then a short wait. The device password can reset it.
- Fingerprint is offered only if the phone has it set up. It falls back to the PIN. Turning fingerprint on does not turn the PIN on by itself.
- Background Security is off until you enable it. When the app is paused it covers the screen so the recent-apps snapshot is not your video. Playback and downloads keep going. Screenshots still work while the app is open.
- If a lock is on, the app asks for it again after it has been in the background for about 30 seconds.
- Theme follows dark, light, or the system. Colours, tag size, preview size, crop, and list or grid can be changed, then reset.
- Downloads use a folder you pick. If that is not available, they go to Movies or Pictures under TalegramStream, or into the app's own storage. You see progress, and you can cancel or retry. The app does not ask for broad storage permission.
- Logout signs out of Telegram and leaves the theme and customise choices alone.

## Updates

Settings can look for a newer version on its own. It asks this repository's GitHub releases first. If GitHub answers with a 403, it tries a second server, so one blocked check is not the end of it. A newer release can be installed from that screen.

The check only looks at Talegram Stream. It does not list releases from other repositories.

## Who made it

Developed by **Syotyojit Dev Nath Ovi**.

The unlock screen says “Develop By Syotyojit Dev Nath Ovi”. App info says “Developed By Syotyojit Dev Nath Ovi”, then “With help from Grok AI, ChatGPT & Claude”, then the GitHub profile.

Grok, ChatGPT, and Claude helped write the project. That is a thank-you, not shared ownership. Telegram and the people who maintain TDLib made the service and the library this app is built on. Thank you to them as well.

## What it does not do

- It is not an official Telegram client, and it does not use Telegram's logo.
- It does not replace the normal Telegram app. Chats, groups that are not channels, and calls are not the point of this one.
- It does not join a channel for you when you only paste a link.
- It does not upload your channel list anywhere else. Hidden channels stay on the device.
- It runs on arm64 phones only. Android 8 is the oldest version it supports.

## License

Copyright (c) 2026 Syotyojit Dev Nath Ovi. All rights reserved.

This repository is public so the source can be read. Reading it is not permission to copy the code, change it, ship it, or sell it. TDLib stays under the Boost Software License. AndroidX, Jetpack Compose, Media3, and Kotlin stay under the Apache License. Using the app also means following the [Telegram API terms](https://core.telegram.org/api/terms).

The full notice is in [LICENSE](LICENSE). A shorter feature list is in [FEATURES.md](FEATURES.md).


<details>
<summary>Build and CI notes</summary>

Copyright (c) 2026 Syotyojit Dev Nath Ovi. All rights reserved.
This public repository may be viewed. The code may not be copied, modified, redistributed, or sold.
Telegram's servers and TDLib belong to Telegram. Grok, ChatGPT, and Claude helped build the app. The full notice and thanks are in [LICENSE](LICENSE).

Android app (package `com.dream.app`, version **1.0.0** / versionCode **3**) that streams channel video and photos through TDLib. The visible name is Talegram Stream. The internal Gradle project name is left unchanged so the build identity check still matches.

The interactive preview in this workspace is a **layout review with sample channels**. It is not connected to Telegram. The installable app is the Android project in this tree. No APK was produced here: this machine has no Android SDK, NDK, or Gradle wrapper run.

Developer credit on the unlock screen only: “Develop By Syotyojit Dev Nath Ovi”. App info: “Developed By Syotyojit Dev Nath Ovi”, then “With help from Grok AI, ChatGPT & Claude”, then https://github.com/syotyojitdevnath-droid.

The launcher icon is an original mark (mint ring, gold play). The master ZIP did not contain an official logo, so none is claimed.

## What changed from the original baseline

Bottom navigation is My Channels, Open Link, and Settings. Open Link is only the title, a rounded field, and Search. Cache, hidden channels, and logout live in Settings. PIN and biometric are off until the user turns them on. Screenshots are allowed unless Background Security is on, and then `FLAG_SECURE` is set only while the app is paused. Video uses a TextureView and swipe up/down moves through the current list. Downloads are user-started and go to a chosen folder, MediaStore (`Movies`/`Pictures`/`TalegramStream`), or app storage. See `FEATURES.md` and `BUILD_REPORT.md`.

TDLib stays pinned to `ba53e6aefe05047ca11c476bfad519c5d580e7d5` by the GitHub workflow (`REQ_COMMIT`) and GitLab (`TD_COMMIT_PIN`). `ci/tdlib-commit.txt` is comments only, so the local mock tests can still use their own upstream. Do not commit `td/`, `jniLibs`, or generated `org.drinkless` sources.

## CI status (this tree)

`bash ci/tests/run-tests.sh` is the local mock suite. It does **not** compile TDLib and does **not** mean a phone install worked. The result of the last run is in `TEST_REPORT.md`.

The layout-review web preview lives in `preview/`. It is not the installable app.

GitHub Actions, once you push this tree yourself, uploads:

- `Talegram-Stream-release-apk` from the APK job
- `Talegram-Stream-source` (`dist/Talegram-Stream-source.zip` plus its `.sha256`)

Nothing has been pushed. GitLab backup was not deleted or disabled.

---

# Talegram Stream (original CI notes)

Android app (Kotlin, Jetpack Compose) that streams videos and photos from Telegram channels without
downloading them. Package `com.dream.app`, native library TDLib (`libtdjni.so`, arm64-v8a only).

The paragraphs below are the original CI notes. They still describe the pipeline. Where they say the app source was not changed, that is **no longer true**: the Talegram Stream UI and settings were added on top of the same TDLib login, streaming, and logout path.


> **Honest status.** Everything below was checked by 114 local tests (`docs/TEST-RESULTS.md`), YAML/shell/ZIP validation
> and a static project-configuration check. These are **static and mock-based tests**:
> * The "official layout" tests use a fixture written by hand from a compatibility audit
>   (`ci/tests/fixtures/README.md`). They are **not copies of the official TDLib files**. The build sandbox has no network
>   and GitHub blob pages are blocked for tools, so I could not read the official `build-tdlib.sh`, `build-openssl.sh` or
>   `CMakeLists.txt` myself.
> * CMake was not available either: `ci/tests/fakecmake.py` is a small model of the few CMake commands involved, not CMake.
> * **No real GitLab/GitHub run, no real TDLib compilation, no real linker measurement and no device installation has happened.**
>   **The OOM problem is NOT claimed to be solved.** It is solved only if the measured linker peak on GitLab says so.
>
> The real check of the patches happens in the pipeline: the `upstream-check` job runs the same patch logic against the real
> upstream files at the pinned commit within minutes, and fails the pipeline early (with the relevant upstream lines in
> `diag/upstream-verification.md`) if the layout differs.

## Run it (GitLab)
1. Upload everything (including `.gitlab-ci.yml` and `ci/`) to a GitLab project.
2. Settings → CI/CD → General pipelines → *Timeout*: at least 60 minutes. Check your CI minutes quota.
3. Run a pipeline. TDLib is built by `tdlib-chunk-1 … 6`; a chunk that reaches its time box counts as success and
   the next job resumes. When `apk` succeeds, download `app-debug.apk` from its artifacts.
4. If the last chunk still has not finished TDLib the pipeline turns red: **start a new pipeline**, the progress is cached.
5. After the first success copy the TDLib commit printed by `td-resolve` into `ci/tdlib-commit.txt` to freeze it.

বাংলায় সংক্ষেপে: ZIP-এর সব ফাইল GitLab-এ আপলোড করুন → Pipeline চালান → `apk` জব শেষ হলে Artifacts থেকে APK নামান।
শেষ chunk-এও TDLib শেষ না হলে নতুন pipeline চালান, অগ্রগতি ক্যাশে আছে।

## Pipeline

```
td-resolve -> upstream-check -> tdlib-chunk-1 -> ... -> tdlib-chunk-6 -> apk
```

| Job | What it does |
|---|---|
| `td-resolve` | Pins ONE upstream TDLib commit for the whole pipeline (`ci/tdlib-commit.txt`, else `TD_COMMIT_PIN`, else upstream HEAD) and passes it on (dotenv). |
| `upstream-check` | Runs the real patch logic on the real upstream files of the pinned commit (a few minutes). Writes `diag/patch-status.md` and `diag/upstream-verification.md`. Chunk 1 waits for it. |
| `tdlib-chunk-N` | Setup, then (a) use the completed-output cache, or (b) verify a finished build, or (c) compile one time-boxed chunk. |
| `apk` | Validates the project identity, installs Gradle 8.9 (sha256 verified), prepares the SDK, builds `assembleRelease`, verifies the APK. |

Every chunk job also runs `ci/scripts/report.sh` in `after_script`, so even a failed or OOM job leaves `diag/report.md`.

## Linker memory (the 7.6 GB `ld` problem)

**Probable cause** (inferred from the symptom, not measured by me): upstream builds `libtdjni.so` with link-time
optimisation; the final link then holds the whole library's intermediate code in one linker process.

| Measure | Setting | Effect / risk |
|---|---|---|
| LTO off | `TD_LTO=off` (default) | `-flto` is removed from the effective Android build configuration; other flags such as `-Oz` stay. Same API and behaviour; larger and slightly less optimised library. `thin` keeps upstream behaviour. |
| lld flags | `--threads=<TD_LINK_THREADS>` (1), `--strip-debug` (`--thinlto-jobs` in `thin` mode) | Appended to `CMAKE_SHARED_LINKER_FLAGS`. JNI symbols are untouched (checked, see below). |
| Compile jobs | `TD_NINJA_JOBS=auto` | min(cores, available memory / 2 GB); cgroup limit respected; passed as `cmake --build ... --parallel N`. |
| One ABI | arm64-v8a | `for ABI in $ABIS ;` becomes `for ABI in ${TD_ABI:-$ABIS} ;` in both scripts. |
| Intermediate files | pruned after a finished build | Cache shrinks; only the library and sources stay. |

**How the upstream files are patched (official layout).** Every edit is made only after the exact text is found; otherwise the job
stops with the reason. `diag/patch-status.md` lists every edit as APPLIED / already patched / UNAVAILABLE / FAILED.

1. `build-openssl.sh` and `build-tdlib.sh`: the ABI loop (`for ABI in $ABIS ;`, or an older hard-coded list) is made controllable.
2. `build-tdlib.sh`: the single line `cmake --build . --target tdjni` gets `time -v` (peak memory) and `--parallel N`, and the
   guard `check-effective-flags.sh` is inserted in front of it. Exactly one such line must exist.
3. `example/android/CMakeLists.txt`: a block is inserted after each line that adds `-flto` (so it takes effect before the TDLib
   sources are added). With `TD_LTO=off` it removes `-flto` from the C/C++/linker flag variables and turns IPO off; it also
   appends the lld flags. A `-flto` that is not a single-line `set()`/`string()` makes the patch fail.
4. **Effective-configuration guard.** Right before compiling, `check-effective-flags.sh` scans the generated `CMakeCache.txt`,
   `build.ninja`, `flags.make` and `link.txt`. With `TD_LTO=off`, any remaining LTO flag (from any source, including ones the patch
   cannot see) **stops the build** with the offending lines; LTO is never reported as disabled unless this check passed.
   If no generated build file exists, it also refuses ("cannot verify").
5. Older/fork layouts (`ninja install`, LTO options inside `build-tdlib.sh`) are still supported, but the effective LTO state is
   then **not verified** (reported as such in the summary).

**OpenSSL recovery.** I could not inspect the official `build-openssl.sh`, so recovery does not depend on its behaviour. A build is
trusted only if our completion marker (with the build identity) exists. Otherwise everything in `example/android` that was not there
before the first OpenSSL attempt, and the destination directory, is deleted and OpenSSL is rebuilt. The tests use a strict stand-in
script that refuses an existing destination.

Debug symbols: the upstream build type is `RelWithDebInfo`, so objects can carry debug info; `--strip-debug` is applied at link time
and `diag/` prints every debug-related setting found in the upstream script.

**Measurement.** `ninja` runs under `/usr/bin/time -v`: it reports the largest single process (the linker during
the final link). It appears in the job summary (`largest single process`), in `diag/ninja-peak-chunkN.txt` and in
`diag/report.md`. A sampler records memory and top processes every 10 s (`diag/monitor.log`); kernel OOM events are
counted before/after each chunk. Reducing threads alone is not claimed to be a fix: look at the measured peak.

**NDK linker.** The NDK's own `ld.lld` is used (the upstream toolchain file selects it). `td.sh sdk` prints its path and
version and warns if the NDK has no lld.

## Native library verification (export and APK)

`libtdjni.so` must be an **AArch64** ELF and export **`JNI_OnLoad`**
(TDLib registers the Java methods from there; individual `Java_org_drinkless_*` exports are not required).
(so stripping cannot silently remove them), and every library it needs (`readelf -d` NEEDED) must be an Android system
library or bundled next to it. `TdApi.java` / `Client.java` must define their classes. The APK check repeats this on the
packaged library and additionally verifies: file exists and is not empty, valid zip, only `lib/arm64-v8a`, package
`com.dream.app`, versionCode/versionName from `app/build.gradle.kts`, minSdk 26, targetSdk 34, declared native code,
and a valid signature (`apksigner verify`). **Installing on a device is not done in CI.**

## Caches and checkpoints

| Cache | Path | Key (GitLab) | Content |
|---|---|---|---|
| Source + native checkpoint | `td/` | `tdlib-work-<ABI>-cfg2-lto<mode>-<pin>` | TDLib source and Ninja build directories. One directory on purpose: Ninja uses timestamps, so sources and objects must come back together. The SDK is not inside (symlink to `/opt/td-sdk`). |
| Completed output | `tdlib-out/` | `tdlib-final-<ABI>-cfg2-lto<mode>-<pin>` | Java bindings + `libtdjni.so` + identity file (a few tens of MB). A later pipeline can skip TDLib completely. |
| Gradle | `.gradle/caches`, `.gradle/wrapper` | `gradle-8.9-<hash of the 3 Gradle files>` | Dependencies. |

* **Identity.** Each cache stores `commit + ABI + NDK + hash(config)` (config: STL, min SDK, OpenSSL/CMake versions, LTO mode,
  patch version). A mismatch, an incomplete restore, a missing `.git` or a stale "complete" marker makes the job **discard**
  the cache and say why. GitLab's `cache:key` cannot be computed inside a script, so the key contains ABI, config version,
  LTO mode and the pin, and the exact commit/NDK identity is verified at run time. GitHub uses fully dynamic keys.
* **Resume.** Ninja continues from existing objects. A finished build is never recompiled: later chunks go straight to export.
* **Time safety.** Chunk length = min(`TD_CHUNK_MINUTES`, job timeout − elapsed − `TD_SAVE_MARGIN_MIN`). With a 60-minute
  job, 8 minutes of margin remain for the cache upload. The real maximum job time on your plan was not verified.
* **Limits.** GitLab cache is best-effort; a hard-killed job cannot upload its cache; the final link cannot be resumed
  (it restarts). `td/` of an unfinished build can be large; the SDK and Gradle downloads are never part of it.

## Environment-variable flow

Values are written to `.ci/td.env` and reloaded by every `td.sh` command, so a step cannot fail with an unexplained
"variable is not set"; a missing one produces `Required variable(s) not set: … Run 'td.sh setup'`.
Step outputs go to `$GITHUB_OUTPUT` (GitHub) and `$GITLAB_OUTPUT_FILE` (default `.ci/gitlab-output`). Between GitLab jobs
only the resolved commit travels (dotenv `TD_COMMIT`, mapped to `TD_COMMIT_INPUT` by `gitlab-env.sh`).
`bash ci/scripts/td.sh audit-env` prints every variable with state, origin and value:

| Variable | Set by | Used by |
|---|---|---|
| `TD_COMMIT_PIN`, `TD_ABI`, `TD_LTO`, `TD_CHUNK_MINUTES`, `TD_SAVE_MARGIN_MIN`, `TD_LAST_CHUNK` | `.gitlab-ci.yml` variables / project settings | all |
| `TD_COMMIT` | `td-resolve` (dotenv), then `td.sh resolve` | cache identity, adopt |
| `TD_COMMIT_INPUT` | `gitlab-env.sh` | `td.sh resolve` |
| `ABI` | internal to `td.sh` (from `TD_ABI`; the upstream scripts use `ABI` as their own loop variable) | checks |
| `TD_NDK_EXPECTED`, `TD_IDENTITY` | `td.sh resolve` | paths, adopt, final-valid |
| `TD_SDK`, `TD_NDK`, `TD_OPENSSL` | `td.sh paths` (read from upstream `check-environment.sh`) | sdk, openssl, chunk, android-sdk.sh |
| `TD_NINJA_JOBS`, `TD_LINK_THREADS` | `td.sh params` | chunk (patched upstream script) |
| `CHUNK_MINUTES` | optional override of `TD_CHUNK_MINUTES` | chunk |
| `DIAG_DIR` | variables (default `diag`) | diag/report scripts |
| `GITLAB_OUTPUT_FILE` | optional (default `.ci/gitlab-output`) | step outputs |
| `JOB_START_EPOCH`, `JOB_TIMEOUT_MIN` | `gitlab-env.sh` (from `CI_JOB_STARTED_AT`, `CI_JOB_TIMEOUT`) | chunk time budget |

## Variables you may change

| Variable | Default | Meaning |
|---|---|---|
| `TD_COMMIT_PIN` / `ci/tdlib-commit.txt` | `head` / empty | Pin a full 40-char TDLib SHA. |
| `TD_LTO` | `off` | `off` or `thin`. |
| `TD_NINJA_JOBS` | `auto` | Compile jobs. |
| `TD_LINK_THREADS` | `1` | lld threads in the final link. |
| `TD_CHUNK_MINUTES` | `40` | Compile time per chunk (shortened to fit the job timeout). |

## Project settings to check
* Job timeout (chunk jobs request `timeout: 60m`; the effective limit is also bounded by project and runner settings, which I could not check).
* Monthly CI minutes quota: a cold TDLib build can take hours of runner time.
* Runner: designed for 2 vCPU / ~8 GB; disk use stays well below 23 GB (SDK and NDK are outside the cache).

## Files
| Path | Purpose |
|---|---|
| `.gitlab-ci.yml`, `.github/workflows/build.yml` | Pipelines (same scripts) |
| `ci/scripts/td.sh` | params, setup (resolve/adopt/patch/paths), sdk, openssl, chunk, export, final-valid, prune, doctor, audit-env |
| `ci/scripts/native-check.sh` | AArch64 / JNI symbols / NEEDED checks |
| `ci/scripts/diag.sh`, `report.sh` | Memory, disk, OOM diagnostics; `diag/report.md` |
| `ci/scripts/deps.sh`, `gradle.sh`, `android-sdk.sh` | Dependencies, Gradle 8.9 (checksum), SDK licences + android-34 |
| `ci/scripts/gitlab-*.sh` | GitLab job wrappers |
| `ci/scripts/validate-project.sh`, `verify-apk.sh`, `check-package.sh` | Project, APK and ZIP checks |
| `ci/scripts/check-effective-flags.sh` | LTO guard on the generated build files |
| `ci/tests/run-tests.sh`, `ci/tests/fixtures/`, `ci/tests/fakecmake.py` | 114 local tests (mock + hand-written official-layout fixture + CMake model) |
| `ci/tdlib-commit.txt` | Optional commit pin |
| `docs/DEPENDENCIES.md`, `docs/TEST-RESULTS.md` | Versions; recorded test results |

## Not verified yet (only a real pipeline can show)
* That the real upstream `build-tdlib.sh`, `build-openssl.sh` and `CMakeLists.txt` match the layout described in the audit. The `upstream-check` job answers this within minutes on the first pipeline.
* That CMake really removes `-flto` the way the model does (the guard checks the real generated files before compiling).
* How the real upstream `build-openssl.sh` reacts to an existing destination (recovery does not depend on it, but it was not observed).
* The real peak memory of the final link with `TD_LTO=off` and `thin`.
* That `fetch-sdk.sh` installs `cmdline-tools` (needed for `sdkmanager`), and what job timeout and CI minutes your plan allows.
* That the app's Kotlin code compiles against the TDLib built from upstream master.
* GitLab cache behaviour for a large `td/` directory on SaaS runners.
* Installing the APK on a real device or emulator.

</details>
