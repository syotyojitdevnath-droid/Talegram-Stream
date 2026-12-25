#!/usr/bin/env bash
# Builds the Debug APK from the finished TDLib (artifact tdlib-out/) and verifies it.
set -euo pipefail
cd "${CI_PROJECT_DIR:-.}"
# shellcheck source=gitlab-env.sh
source ci/scripts/gitlab-env.sh
TD=ci/scripts/td.sh

[ -s tdlib-out/libs/arm64-v8a/libtdjni.so ] || { echo "ERROR: tdlib-out/ is missing. The TDLib job did not deliver its artifact."; exit 1; }
[ -s tdlib-out/java/org/drinkless/tdlib/TdApi.java ] || { echo "ERROR: TdApi.java missing in tdlib-out/"; exit 1; }

bash ci/scripts/validate-project.sh        # project identity (package, SDK levels, ABI, plugin versions)
bash ci/scripts/deps.sh full
bash ci/scripts/diag.sh snapshot before-apk
bash $TD setup          # same commit as the TDLib jobs (dotenv), gives us the upstream SDK downloader
bash $TD sdk
# shellcheck source=android-sdk.sh
source ci/scripts/android-sdk.sh
# shellcheck source=gradle.sh
source ci/scripts/gradle.sh

mkdir -p app/src/main/java app/src/main/jniLibs
cp -r tdlib-out/java/. app/src/main/java/
cp -r tdlib-out/libs/. app/src/main/jniLibs/
find app/src/main/jniLibs -type f -exec ls -la {} \;

gradle assembleDebug --no-daemon --stacktrace
bash ci/scripts/verify-apk.sh
