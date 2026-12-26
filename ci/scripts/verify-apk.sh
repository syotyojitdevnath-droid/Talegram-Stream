#!/usr/bin/env bash
# Verifies the Debug APK. Usage: verify-apk.sh [path-to-apk]
# Env: EXPECT_PACKAGE (default com.dream.app), REQUIRE_AAPT2 (default 1), REQUIRE_APKSIGNER (default 1)
#
# "Installable" is checked with what a build machine can do without a device: a valid signature
# (apksigner), a parsable manifest (aapt2), minSdk/targetSdk, and native code for arm64-v8a with all
# native dependencies present. Installing on a real phone/emulator is NOT done here.
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=native-check.sh
source "$HERE/native-check.sh"
apk="${1:-$(ls app/build/outputs/apk/debug/*.apk 2>/dev/null | head -n1)}"
pkg="${EXPECT_PACKAGE:-com.dream.app}"
gradle_file="${GRADLE_APP_FILE:-app/build.gradle.kts}"
fails=0
ok()   { echo "  PASS  $*"; }
bad()  { echo "  FAIL  $*"; fails=$((fails+1)); }

echo "APK verification: ${apk:-<none>}"
[ -n "$apk" ] && [ -f "$apk" ] && ok "APK exists" || { bad "APK not found"; echo "RESULT: FAILED"; exit 1; }
[ -s "$apk" ] && ok "APK is not empty ($(stat -c %s "$apk") bytes)" || bad "APK is empty"
unzip -tq "$apk" >/dev/null 2>&1 && ok "APK is a valid zip" || bad "APK zip is corrupted"

entries="$(unzip -Z1 "$apk" 2>/dev/null)"
echo "$entries" | grep -qx 'AndroidManifest.xml' && ok "AndroidManifest.xml present" || bad "AndroidManifest.xml missing"
echo "$entries" | grep -qE '^classes[0-9]*\.dex$' && ok "classes.dex present" || bad "no classes.dex"
echo "$entries" | grep -qx 'lib/arm64-v8a/libtdjni.so' && ok "lib/arm64-v8a/libtdjni.so is inside the APK" || bad "libtdjni.so (arm64-v8a) is missing"
other="$(echo "$entries" | grep -E '^lib/[^/]+/' | grep -v '^lib/arm64-v8a/' || true)"
[ -z "$other" ] && ok "only the arm64-v8a ABI is packaged" || bad "other ABIs found: $(echo "$other" | head -3 | tr '\n' ' ')"

tmp="$(mktemp -d)"; unzip -q -o "$apk" 'lib/arm64-v8a/*' -d "$tmp" 2>/dev/null
if [ -s "$tmp/lib/arm64-v8a/libtdjni.so" ]; then
  if out="$(native_check "$tmp/lib/arm64-v8a/libtdjni.so" "$tmp/lib/arm64-v8a")"; then echo "$out"; else echo "$out"; fails=$((fails+1)); fi
fi

exp_code="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$gradle_file" | head -1)"
exp_name="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' "$gradle_file" | head -1)"
exp_min="$(sed -nE 's/^[[:space:]]*minSdk[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$gradle_file" | head -1)"
exp_tgt="$(sed -nE 's/^[[:space:]]*targetSdk[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$gradle_file" | head -1)"
bt="${ANDROID_HOME:-/nonexistent}/build-tools"
aapt2="$(find "$bt" -name aapt2 -type f 2>/dev/null | sort | tail -1)"
apksigner="$(find "$bt" -name apksigner -type f 2>/dev/null | sort | tail -1)"
if [ -n "$aapt2" ]; then
  full="$("$aapt2" dump badging "$apk" 2>/dev/null)"; badge="$(echo "$full" | head -1)"
  echo "  info  $badge"
  echo "$badge" | grep -q "name='$pkg'" && ok "package name is $pkg" || bad "package name is not $pkg"
  [ -n "$exp_code" ] && { echo "$badge" | grep -q "versionCode='$exp_code'" && ok "versionCode is $exp_code" || bad "versionCode differs from $exp_code"; }
  [ -n "$exp_name" ] && { echo "$badge" | grep -q "versionName='$exp_name'" && ok "versionName is $exp_name" || bad "versionName differs from $exp_name"; }
  [ -n "$exp_min" ] && { echo "$full" | grep -qE "^(sdkVersion|minSdkVersion):'$exp_min'" && ok "minSdkVersion is $exp_min" || bad "minSdkVersion differs from $exp_min (badging: $(echo "$full" | grep -E 'SdkVersion:' | tr '\n' ' '))"; }
  [ -n "$exp_tgt" ] && { echo "$full" | grep -q "^targetSdkVersion:'$exp_tgt'" && ok "targetSdkVersion is $exp_tgt" || bad "targetSdkVersion differs from $exp_tgt"; }
  echo "$full" | grep -q "^native-code: 'arm64-v8a'$" && ok "declared native code: arm64-v8a only" || bad "native-code is not exactly arm64-v8a"
else
  # fallback for the package name only: the binary manifest stores it as UTF-16 text
  python3 - "$apk" "$pkg" <<'PY' && ok "package name $pkg found in AndroidManifest.xml" || bad "package name $pkg not found in AndroidManifest.xml"
import sys, zipfile
data = zipfile.ZipFile(sys.argv[1]).read("AndroidManifest.xml")
sys.exit(0 if sys.argv[2].encode("utf-16-le") in data else 1)
PY
  if [ "${REQUIRE_AAPT2:-1}" = 1 ]; then bad "aapt2 not found: version, SDK levels and native-code cannot be verified"; else echo "  skip  version/SDK checks (aapt2 not available)"; fi
fi
if [ -n "$apksigner" ]; then
  if "$apksigner" verify "$apk" >/dev/null 2>&1; then ok "APK signature is valid (installable on a device that allows debug apps)"; else bad "apksigner verify failed: the APK would be rejected by Android"; fi
else
  if [ "${REQUIRE_APKSIGNER:-1}" = 1 ]; then bad "apksigner not found: installability cannot be checked"; else echo "  skip  signature check (apksigner not available)"; fi
fi
rm -rf "$tmp"
if [ "$fails" -eq 0 ]; then echo "RESULT: ALL CHECKS PASSED"; else echo "RESULT: $fails CHECK(S) FAILED"; exit 1; fi
