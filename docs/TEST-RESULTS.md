# Recorded test results

Generated on 2026-12-18 by `bash ci/tests/run-tests.sh` and the validators below.

**What these are:** static and mock-based local tests. The official-layout tests use a fixture written by hand from the audit
description (not the official files) and a small CMake model (not CMake).
**What these are not:** a GitLab/GitHub run, a real TDLib compilation, a linker measurement, an APK build or a device installation.

Of the previous 76 tests, 3 assertions were adapted because the ABI-loop text and the OpenSSL skip message changed; none was weakened.

```
== 1. script syntax
  PASS  bash -n android-sdk.sh
  PASS  bash -n check-effective-flags.sh
  PASS  bash -n check-package.sh
  PASS  bash -n deps.sh
  PASS  bash -n diag.sh
  PASS  bash -n gitlab-apk-job.sh
  PASS  bash -n gitlab-env.sh
  PASS  bash -n gitlab-tdlib-job.sh
  PASS  bash -n gitlab-upstream-check.sh
  PASS  bash -n gradle.sh
  PASS  bash -n native-check.sh
  PASS  bash -n report.sh
  PASS  bash -n td.sh
  PASS  bash -n validate-project.sh
  PASS  bash -n verify-apk.sh
  PASS  bash -n run-tests.sh
== 2. environment flow (the 'TD_COMMIT is not set' class of problems)
  PASS  setup succeeds
  PASS  env file written
  PASS  doctor passes in a FRESH process (values come from the env file)
  PASS  missing variables give a clear error, not a cryptic one
  PASS  gitlab-env.sh maps CI variables (dotenv TD_COMMIT -> TD_COMMIT_INPUT, CI_JOB_TIMEOUT -> minutes)
== 3. cache identity and corrupted cache handling
  PASS  identity file written
  PASS  same identity: restored td/ is reused
  PASS  different build config (LTO mode): cache is discarded
  PASS  incomplete restore (no .git) is discarded
  PASS  stale completion marker is removed
== 4. patching of the upstream scripts
  PASS  legacy layout: ABI loop is controlled by TD_ABI in both scripts
  PASS  ninja line has job count + time prefix
  PASS  LTO and lld flags are runtime-controlled
  PASS  patching twice is harmless
  PASS  unexpected upstream layout is refused, not guessed
== 5. effective flags reach the build script
  PASS  SDK directory is a symlink to a location outside the project (so it is never cached)
  PASS  OpenSSL built once, then skipped (completion marker verified)
  PASS  LTO off: no -flto, TD_ENABLE_LTO=OFF
  PASS  lld flags: one thread + strip-debug
  PASS  peak memory is measured and reported (3072 MB from the fake time)
  PASS  LTO thin: -flto=thin, TD_ENABLE_LTO=ON, --thinlto-jobs=2
== 6. checkpoints and resume
  PASS  chunk 1 hits its time box without failing (exit 0)
  PASS  progress survives the time box (2 of 6 steps done)
  PASS  not marked complete yet
  PASS  chunk 2 resumes and finishes (exit 0)
  PASS  complete + export work
  PASS  finished TDLib is never compiled again
== 7. failure and signal classification
  PASS  a real build failure fails the job and says so
  PASS  an external SIGTERM is detected as coming from outside (exit 143)
  PASS  chunk never plans past the job timeout (55 of 60 min used, margin 8)
== 8. APK verification
  PASS  good APK passes
  PASS  APK without libtdjni.so fails
  PASS  APK with the wrong ABI fails
  PASS  x86 library inside arm64-v8a folder fails the architecture check
  PASS  empty APK fails
  PASS  without aapt2 the version check is reported as failed, not silently skipped
  PASS  without apksigner the installability check is reported as failed, not skipped
  PASS  full verification (package, versions, SDK levels, native-code, signature) passes
  PASS  wrong package name fails
  PASS  invalid signature (not installable) fails
  PASS  extra declared native ABI fails
  PASS  missing native dependency (libcrypto.so not bundled) fails
  PASS  stripped/missing JNI symbols fail
== 9. completed-output cache, prune, commit pin file, GitLab outputs
  PASS  export verifies bindings, AArch64, JNI symbols and dependencies
  PASS  export writes the identity file
  PASS  prune removes intermediate build directories but keeps the finished library
  PASS  completed-output cache is accepted even when the work cache is gone
  PASS  completed-output cache with another identity is rejected
  PASS  GITLAB_OUTPUT_FILE receives the step outputs
  PASS  ci/tdlib-commit.txt pins the commit (not upstream HEAD)
  PASS  without a pin the current upstream HEAD is used
== 10. report, environment audit, LTO control availability
  PASS  report.sh never fails and writes diag/report.md
  PASS  report contains verdict, peak memory, OOM count, chunk summary and log tail
  PASS  report reflects the failed job
  PASS  audit-env lists every audited variable (missing: none)
  PASS  audit-env shows resolved values after setup
  PASS  if upstream has no LTO option, this is reported loudly (no silent success)
== 11. project configuration and package
  PASS  real project configuration passes validation
  PASS  a changed minSdk is detected
  PASS  package check passes for a clean ZIP
  PASS  package check rejects generated caches inside the ZIP
== 12. OFFICIAL upstream layout (hand-written fixture from the audit description + CMake model; NOT the official files)
  PASS  setup (resolve, adopt, patch, paths) succeeds on the official layout
  PASS  layout is detected as official
  PASS  for ABI in $ABIS loops of BOTH scripts now read ${TD_ABI:-$ABIS}
  PASS  build command carries time -v, --parallel and the effective-flags guard
  PASS  the guard sits BEFORE the build command
  PASS  the CMake LTO block follows the -flto line and precedes add_subdirectory
  PASS  no 'ninja install' style edit is made on the official layout
  PASS  patching twice changes nothing
  PASS  verify-upstream passes and documents the upstream lines
   -- TD_LTO=off on the official layout
  PASS  chunk succeeds
  PASS  effective configuration: -flto is gone (0 occurrences in build.ninja)
  PASS  effective configuration: -Oz (and the other optimisation flags) are kept
  PASS  the guard reports LTO as disabled and verified
  PASS  lld memory flags reach the effective link flags
  PASS  only arm64-v8a is compiled (no other build directory)
  PASS  cmake --build received --target tdjni and --parallel N
  PASS  peak memory of the largest process is measured (3072 MB from the fake time)
  PASS  the chunk summary shows the effective LTO check and the patch status
   -- TD_LTO=thin keeps LTO and says so
  PASS  thin: -flto stays in the effective configuration and the lld thinlto flag is set
   -- LTO the patch cannot see must STOP the build, never be reported as disabled
  PASS  setup itself succeeds (nothing in CMakeLists.txt looks like LTO)
  PASS  the chunk FAILS because LTO is still active in the effective configuration
  PASS  the report says LTO is still active; it never says disabled
  PASS  no compile was started and nothing is marked complete
   -- unexpected upstream layouts are refused explicitly
  PASS  -flto inside a multi-line set() is refused
  PASS  a build script without 'for ABI in $ABIS ;' is refused
  PASS  two 'cmake --build . --target tdjni' lines are refused
  PASS  no -flto in CMakeLists.txt: reported as UNAVAILABLE, not as applied
  PASS  ...and the effective-flags guard still verifies the real configuration before the build
   -- resume and export on the official layout
  PASS  time box ends chunk 1 early, progress kept (2 of 6)
  PASS  chunk 2 resumes from the existing build directory and finishes
  PASS  export finds the bindings and the library where the build put them and verifies them
   -- interrupted OpenSSL build is discarded and rebuilt (upstream script refuses an existing destination)
  PASS  the interrupted run fails and leaves a partial destination plus source directory
  PASS  the next run removes the leftovers and the strict upstream script succeeds
  PASS  the old partial file is gone
  PASS  a verified completed OpenSSL is not rebuilt
  PASS  libraries without our completion marker are not trusted: they are discarded and rebuilt
== 13. YAML
  PASS  GitLab and GitHub YAML are valid, all stages/needs resolve

RESULT: 114 passed, 0 failed
```

## Project configuration validation (`validate-project.sh`)
```
  PASS  package name / namespace is com.dream.app
  PASS  applicationId is com.dream.app
  PASS  compileSdk 34
  PASS  minSdk 26
  PASS  targetSdk 34
  PASS  only the arm64-v8a ABI is packaged
  PASS  Java 17 source/target compatibility
  PASS  Kotlin jvmTarget 17
  PASS  Compose enabled
  PASS  native libraries are extracted (legacy packaging)
  PASS  Android Gradle Plugin 8.5.2
  PASS  Kotlin 2.0.0 (android + compose plugin)
  PASS  project name and :app module
  PASS  AndroidX enabled
  PASS  manifest declares MainActivity, INTERNET, USE_BIOMETRIC
  PASS  app label is Talegram Stream
  PASS  launcher icon resources exist
  PASS  GitLab CI uses Gradle 8.9 (AGP 8.5.2 needs >= 8.7)
  PASS  GitLab CI uses a JDK 17 image
  PASS  GitLab CI builds the arm64-v8a ABI only
  PASS  GitHub workflow uses Java 17 and Gradle 8.9
  PASS  no TDLib binaries or generated sources are committed
RESULT: project configuration OK
```
