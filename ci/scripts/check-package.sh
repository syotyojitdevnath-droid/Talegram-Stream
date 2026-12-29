#!/usr/bin/env bash
# Checks a Talegram Stream project ZIP: integrity, required files present, nothing generated or temporary inside.
set -uo pipefail
zip="${1:?usage: check-package.sh <zip>}"
fails=0
ok(){ echo "  PASS  $*"; }; bad(){ echo "  FAIL  $*"; fails=$((fails+1)); }
unzip -tq "$zip" >/dev/null 2>&1 && ok "ZIP integrity (CRC) is fine" || bad "ZIP is corrupted"
list="$(unzip -Z1 "$zip")"
for f in .gitlab-ci.yml .github/workflows/build.yml README.md build.gradle.kts settings.gradle.kts gradle.properties app/build.gradle.kts \
         app/src/main/AndroidManifest.xml app/src/main/java/com/dream/app/MainActivity.kt app/src/main/java/com/dream/app/Td.kt \
         ci/scripts/td.sh ci/scripts/diag.sh ci/scripts/deps.sh ci/scripts/verify-apk.sh ci/scripts/report.sh ci/scripts/native-check.sh \
         ci/scripts/validate-project.sh ci/scripts/check-effective-flags.sh ci/scripts/gitlab-upstream-check.sh ci/tests/fakecmake.py ci/tests/fixtures/official-layout/example/android/build-tdlib.sh ci/tests/fixtures/official-layout/example/android/CMakeLists.txt ci/scripts/gitlab-tdlib-job.sh ci/scripts/gitlab-apk-job.sh ci/tests/run-tests.sh docs/DEPENDENCIES.md; do
  echo "$list" | grep -qx "$f" && ok "contains $f" || bad "missing $f"
done
for kt in Channels MainActivity Screens Secure Store Td TdDataSource Thumbs Viewers; do echo "$list" | grep -qx "app/src/main/java/com/dream/app/$kt.kt" || bad "missing source $kt.kt"; done
junk="$(echo "$list" | grep -E '^(td|td-probe|diag|\.ci|\.gradle|tdlib-out|build)/|\.apk$|/jniLibs/|^app/src/main/java/org/|\.git/' || true)"
[ -z "$junk" ] && ok "no caches, build outputs, generated TDLib files or .git inside" || bad "unwanted files: $(echo "$junk" | head -3 | tr '\n' ' ')"
[ "$fails" -eq 0 ] && echo "RESULT: package OK ($(echo "$list" | grep -vc '/$') files)" || { echo "RESULT: $fails problem(s)"; exit 1; }
