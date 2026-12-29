#!/usr/bin/env bash
# Builds the release APK from the finished TDLib (artifact tdlib-out/) and verifies it.
# A debug APK is not produced. Without the signing variables this job does not emit an installable file.
set -euo pipefail
cd "${CI_PROJECT_DIR:-.}"
# shellcheck source=gitlab-env.sh
source ci/scripts/gitlab-env.sh
TD=ci/scripts/td.sh

[ -s tdlib-out/libs/arm64-v8a/libtdjni.so ] || { echo "ERROR: tdlib-out/ is missing. The TDLib job did not deliver its artifact."; exit 1; }
[ -s tdlib-out/java/org/drinkless/tdlib/TdApi.java ] || { echo "ERROR: TdApi.java missing in tdlib-out/"; exit 1; }

if [ -z "${KEYSTORE_BASE64:-}" ] || [ -z "${KEYSTORE_PASSWORD:-}" ] || [ -z "${KEY_ALIAS:-}" ] || [ -z "${KEY_PASSWORD:-}" ]; then
  echo "Release signing variables are not set. Skipping the APK so a debug build is not published."
  exit 0
fi

bash ci/scripts/validate-project.sh
bash ci/scripts/deps.sh full
bash ci/scripts/diag.sh snapshot before-apk
bash $TD setup
bash $TD sdk
# shellcheck source=android-sdk.sh
source ci/scripts/android-sdk.sh
# shellcheck source=gradle.sh
source ci/scripts/gradle.sh

mkdir -p app/src/main/java app/src/main/jniLibs
cp -r tdlib-out/java/. app/src/main/java/
cp -r tdlib-out/libs/. app/src/main/jniLibs/
find app/src/main/jniLibs -type f -exec ls -la {} \;

umask 077
printf '%s' "$KEYSTORE_BASE64" | base64 -d > "${TMPDIR:-/tmp}/talegram-release.keystore"
export KEYSTORE_FILE="${TMPDIR:-/tmp}/talegram-release.keystore"
gradle assembleRelease --no-daemon --stacktrace
bash ci/scripts/verify-apk.sh app/build/outputs/apk/release/app-release.apk
