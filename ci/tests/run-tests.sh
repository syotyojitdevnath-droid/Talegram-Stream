#!/usr/bin/env bash
# Local tests for the Talegram Stream CI scripts. They run against a MOCK upstream TDLib repository and a fake
# ninja, so they test our logic (environment flow, cache identity, patching, resume, signals, APK
# checks). They do NOT compile TDLib and do NOT replace a real pipeline run.
set -uo pipefail
SRC="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
T="$(mktemp -d)"; PASS=0; FAIL=0
ok()   { PASS=$((PASS+1)); echo "  PASS  $1"; }
bad()  { FAIL=$((FAIL+1)); echo "  FAIL  $1"; last="$(ls -t "$T"/*.log 2>/dev/null | head -1)"; [ -n "$last" ] && { echo "        --- last log: $(basename "$last")"; tail -n 8 "$last" | sed 's/^/        | /'; }; }
check(){ if eval "$2"; then ok "$1"; else bad "$1  [$2]"; fi; }

# ---------------- mock upstream TDLib repo (layout and text modelled on the upstream scripts)
U="$T/upstream"; mkdir -p "$U/example/android" "$T/bin"
cat > "$U/example/android/check-environment.sh" <<'X'
ANDROID_SDK_ROOT=${1:-sdk}
ANDROID_NDK_VERSION=${2:-23.2.8568313}
OPENSSL_INSTALL_DIR=${3:-third_party/openssl}
ANDROID_STL=${4:-c++_static}
ANDROID_MIN_SDK=16
OPENSSL_VERSION=OpenSSL_1_1_1w
CMAKE_VERSION=3.22.1
X
cat > "$U/example/android/fetch-sdk.sh" <<'X'
#!/usr/bin/env bash
# Same default-argument line the real TDLib fetch-sdk.sh uses (ci/scripts/td.sh reads it).
ANDROID_NDK_VERSION=${2:-23.2.8568313}
source ./check-environment.sh || exit 1
mkdir -p "$ANDROID_SDK_ROOT/ndk/$ANDROID_NDK_VERSION" "$ANDROID_SDK_ROOT/cmake"
echo fetched-sdk
X
cat > "$U/example/android/build-openssl.sh" <<'X'
#!/usr/bin/env bash
OPENSSL_VERSION=${4:-OpenSSL_1_1_1w}
source ./check-environment.sh || exit 1
for ABI in arm64-v8a armeabi-v7a x86_64 x86 ; do
mkdir -p $OPENSSL_INSTALL_DIR/$ABI/lib; echo so > $OPENSSL_INSTALL_DIR/$ABI/lib/libcrypto.so; echo so > $OPENSSL_INSTALL_DIR/$ABI/lib/libssl.so
done
X
cat > "$U/example/android/build-tdlib.sh" <<'X'
#!/usr/bin/env bash
ANDROID_STL=${4:-c++_static}
ANDROID_API_LEVEL=${6:-16}
source ./check-environment.sh || exit 1
for ABI in arm64-v8a armeabi-v7a x86_64 x86 ; do
mkdir -p build-$ABI install-$ABI || exit 1
cd build-$ABI
OPT="-DTD_ENABLE_LTO=ON"
CXXF="-flto=thin -Oz"
LDF="-Wl,--gc-sections,--icf=safe"
echo "FLAGS: $OPT | $CXXF | $LDF"
ninja install || exit 1
cd ..
mkdir -p tdlib/libs/$ABI tdlib/java/org/drinkless/tdlib
printf '\x7fELF\x02\x01\x01\x00\x00\x00\x00\x00\x00\x00\x00\x00\x03\x00\xb7\x00\x01\x00\x00\x00' > tdlib/libs/$ABI/libtdjni.so
head -c 24 /dev/zero >> tdlib/libs/$ABI/libtdjni.so
printf '\x00\x00\x00\x00\x40\x00\x38\x00\x00\x00\x40\x00\x00\x00\x00\x00' >> tdlib/libs/$ABI/libtdjni.so
echo 'public class TdApi {}' > tdlib/java/org/drinkless/tdlib/TdApi.java; echo 'public final class Client {}' > tdlib/java/org/drinkless/tdlib/Client.java
done
X
chmod +x "$U"/example/android/*.sh
git -C "$U" init -q . && git -C "$U" add . && git -C "$U" -c user.email=t@t -c user.name=t commit -qm mock
SHA="$(git -C "$U" rev-parse HEAD)"

# fake ninja: resumable "build" of $MOCK_TOTAL steps, progress kept in ./progress
cat > "$T/bin/ninja" <<'X'
#!/usr/bin/env bash
echo "FAKE-NINJA args: $*"
n=$(cat progress 2>/dev/null || echo 0)
while [ "$n" -lt "${MOCK_TOTAL:-1}" ]; do sleep "${MOCK_STEP:-0}"; n=$((n+1)); echo "$n" > progress; done
[ -n "${MOCK_RC:-}" ] && exit "$MOCK_RC"
exit 0
X
# fake /usr/bin/time that behaves like `time -v -o FILE cmd`
cat > "$T/bin/faketime" <<'X'
#!/usr/bin/env bash
shift; out=$2; shift 2
"$@"; rc=$?
echo "	Maximum resident set size (kbytes): 3145728" > "$out"
exit $rc
X
cat > "$T/bin/fakereadelf" <<'X'
#!/usr/bin/env bash
case "$*" in
  -h*) exec readelf "$@" ;;
  *"--dyn-syms"*) [ "${FAKE_NO_JNI:-}" = 1 ] || echo "   123: 0000000000001000    50 FUNC    GLOBAL DEFAULT   12 JNI_OnLoad" ;;
  -d*) for n in ${FAKE_NEEDED:-libc.so libm.so libdl.so liblog.so libz.so}; do echo " 0x0000000000000001 (NEEDED)             Shared library: [$n]"; done ;;
esac
X
cp "$SRC/ci/tests/fakecmake.py" "$T/bin/cmake"
chmod +x "$T/bin/ninja" "$T/bin/faketime" "$T/bin/fakereadelf" "$T/bin/cmake"

newws() { rm -rf "$T/ws"; mkdir -p "$T/ws"; cp -r "$SRC/ci" "$T/ws/"; cd "$T/ws" || exit 1; }
base_env() {
  export PATH="$T/bin:$PATH" READELF="$T/bin/fakereadelf" TD_REPO_URL="$U" TD_TIME_BIN="$T/bin/faketime" TD_SDK_DIR="$T/sdk-outside"
  export JOB_START_EPOCH="$(date +%s)" JOB_TIMEOUT_MIN=60 DIAG_DIR="$T/ws/diag"
  unset FAKE_NO_JNI FAKE_NEEDED GITLAB_OUTPUT_FILE TD_COMMIT TD_COMMIT_INPUT TD_IDENTITY TD_NDK_EXPECTED TD_SDK TD_NDK TD_OPENSSL TD_NINJA_JOBS TD_LINK_THREADS TD_LTO TD_ENV_FILE GITHUB_ENV GITHUB_OUTPUT
}
td() { bash ci/scripts/td.sh "$@"; }

echo "== 1. script syntax"
for f in "$SRC"/ci/scripts/*.sh "$SRC"/ci/tests/run-tests.sh; do check "bash -n $(basename "$f")" "bash -n '$f'"; done

echo "== 2. environment flow (the 'TD_COMMIT is not set' class of problems)"
newws; base_env
td setup >"$T/setup.log" 2>&1; rc=$?; check "setup succeeds" "[ $rc -eq 0 ]"
check "env file written" "[ -s .ci/td.env ]"
( unset TD_COMMIT TD_IDENTITY; td doctor >"$T/doctor.log" 2>&1 ); check "doctor passes in a FRESH process (values come from the env file)" "grep -q 'OK      TD_COMMIT' '$T/doctor.log' && ! grep -q MISSING '$T/doctor.log'"
rm -f .ci/td.env; ( td adopt >"$T/adopt-noenv.log" 2>&1 ); check "missing variables give a clear error, not a cryptic one" "grep -q 'Required variable' '$T/adopt-noenv.log' && grep -q 'td.sh setup' '$T/adopt-noenv.log'"
(
  export CI_JOB_STARTED_AT="$(date -u -d '-5 minutes' +%FT%TZ)" CI_JOB_TIMEOUT=3600 TD_COMMIT="$SHA" TD_COMMIT_PIN=head
  source ci/scripts/gitlab-env.sh
  [ "$TD_COMMIT_INPUT" = "$SHA" ] && [ "$JOB_TIMEOUT_MIN" = 60 ]
); check "gitlab-env.sh maps CI variables (dotenv TD_COMMIT -> TD_COMMIT_INPUT, CI_JOB_TIMEOUT -> minutes)" "[ \$? -eq 0 ]"

echo "== 3. cache identity and corrupted cache handling"
newws; base_env; td setup >/dev/null 2>&1
check "identity file written" "[ -s td/.dream-identity ]"
td setup >"$T/s2.log" 2>&1; check "same identity: restored td/ is reused" "grep -q 'Using the restored td/' '$T/s2.log'"
TD_LTO=thin td setup >"$T/s3.log" 2>&1; check "different build config (LTO mode): cache is discarded" "grep -q 'identity mismatch' '$T/s3.log'"
rm -rf td/.git; td setup >"$T/s4.log" 2>&1; check "incomplete restore (no .git) is discarded" "grep -q 'no git metadata' '$T/s4.log'"
touch td/example/android/.td-build-complete; td setup >"$T/s5.log" 2>&1; check "stale completion marker is removed" "grep -q 'stale completion marker' '$T/s5.log' && [ ! -f td/example/android/.td-build-complete ]"

echo "== 4. patching of the upstream scripts"
newws; base_env; td setup >/dev/null 2>&1
B=td/example/android/build-tdlib.sh
check "legacy layout: ABI loop is controlled by TD_ABI in both scripts" "grep -q 'for ABI in \${TD_ABI:-arm64-v8a armeabi-v7a x86_64 x86} ;' $B && grep -q 'TD_ABI' td/example/android/build-openssl.sh"
check "ninja line has job count + time prefix" "grep -q 'TD_TIME_PREFIX' $B && grep -q 'TD_NINJA_JOBS' $B"
check "LTO and lld flags are runtime-controlled" "grep -q 'TD_ENABLE_LTO_VALUE' $B && grep -q 'TD_LTO_FLAG' $B && grep -q 'TD_LLD_EXTRA' $B"
td patch >"$T/p2.log" 2>&1; check "patching twice is harmless" "grep -q 'already' '$T/p2.log'"
sed -i 's/for ABI in ${TD_ABI:-arm64-v8a armeabi-v7a x86_64 x86} ;/for ABI in something else ;/' td/example/android/build-openssl.sh
td patch >"$T/p3.log" 2>&1; check "unexpected upstream layout is refused, not guessed" "grep -q 'refusing to guess' '$T/p3.log'"

echo "== 5. effective flags reach the build script"
newws; base_env; TD_LTO=off td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
check "SDK directory is a symlink to a location outside the project (so it is never cached)" "[ -L td/example/android/sdk ]"
check "OpenSSL built once, then skipped (completion marker verified)" "[[ \"\$(td openssl 2>&1)\" == *'marker verified'* ]]"
MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/c1.log" 2>&1
check "LTO off: no -flto, TD_ENABLE_LTO=OFF" "grep -q 'FLAGS: -DTD_ENABLE_LTO=OFF |  -Oz' '$T/c1.log'"
check "lld flags: one thread + strip-debug" "grep -q -- '--icf=safe,--threads=1,--strip-debug' '$T/c1.log'"
check "peak memory is measured and reported (3072 MB from the fake time)" "grep -q 'peak RSS.*3072 MB' diag/chunk-summary.md"
newws; base_env; TD_LTO=thin TD_LINK_THREADS=2 td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
TD_LTO=thin TD_LINK_THREADS=2 MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/c2.log" 2>&1
check "LTO thin: -flto=thin, TD_ENABLE_LTO=ON, --thinlto-jobs=2" "grep -q 'TD_ENABLE_LTO=ON | -flto=thin -Oz' '$T/c2.log' && grep -q -- '--thinlto-jobs=2' '$T/c2.log'"

echo "== 6. checkpoints and resume"
newws; base_env; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
export MOCK_TOTAL=6 MOCK_STEP=1 TD_CHUNK_UNIT=s
CHUNK_MINUTES=3 td chunk 1 >"$T/r1.log" 2>&1; rc1=$?
p1=$(cat td/example/android/build-arm64-v8a/progress 2>/dev/null || echo 0)
check "chunk 1 hits its time box without failing (exit 0)" "[ $rc1 -eq 0 ] && grep -q 'exit code: \*\*124' diag/chunk-summary.md"
check "progress survives the time box ($p1 of 6 steps done)" "[ $p1 -ge 1 ] && [ $p1 -lt 6 ]"
check "not marked complete yet" "! td complete"
CHUNK_MINUTES=30 td chunk 2 >"$T/r2.log" 2>&1; rc2=$?
check "chunk 2 resumes and finishes (exit 0)" "[ $rc2 -eq 0 ] && [ \$(cat td/example/android/build-arm64-v8a/progress) -eq 6 ]"
check "complete + export work" "td complete && td export >/dev/null 2>&1 && [ -s tdlib-out/libs/arm64-v8a/libtdjni.so ]"
rm -f diag/build-tdlib-chunk3.log; td chunk 3 >"$T/r3.log" 2>&1
check "finished TDLib is never compiled again" "grep -q 'already complete' '$T/r3.log' && [ ! -f diag/build-tdlib-chunk3.log ]"
unset MOCK_TOTAL MOCK_STEP TD_CHUNK_UNIT

echo "== 7. failure and signal classification"
newws; base_env; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
MOCK_TOTAL=1 MOCK_RC=7 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/f1.log" 2>&1; rcf=$?
check "a real build failure fails the job and says so" "[ $rcf -ne 0 ] && grep -q 'failed with its own error' '$T/f1.log'"
rm -rf td/example/android/build-arm64-v8a
( MOCK_TOTAL=1 MOCK_STEP=40 CHUNK_MINUTES=5 TD_CHUNK_UNIT=m bash ci/scripts/td.sh chunk 2 >"$T/f2.log" 2>&1 & wp=$!; sleep 3; kill -TERM $wp; wait $wp; echo "wrapper-exit=$?" >> "$T/f2.log" )
check "an external SIGTERM is detected as coming from outside (exit 143)" "grep -q 'received SIGTERM' '$T/f2.log' && grep -q 'wrapper-exit=143' '$T/f2.log'"
newws; base_env; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
JOB_START_EPOCH=$(( $(date +%s) - 3300 )) MOCK_TOTAL=1 CHUNK_MINUTES=40 td chunk 1 >"$T/f3.log" 2>&1
check "chunk never plans past the job timeout (55 of 60 min used, margin 8)" "grep -q 'Not enough time left' '$T/f3.log' || grep -q 'Job time left' '$T/f3.log'"

echo "== 8. APK verification"
mk_apk() {  # $1=name $2=abi-dir $3=lib mode
  python3 - "$1" "$2" "$3" <<'PY'
import sys, zipfile, struct
name, abi, mode = sys.argv[1:4]
elf = b"\x7fELF" + bytes([2,1,1,0]) + bytes(8) + struct.pack("<HHIQQQIHHHHHH", 3, 0xB7 if mode=="arm64" else 0x3E, 1, 0,0,0,0, 64,56,0,64,0,0)
z = zipfile.ZipFile(name, "w")
z.writestr("AndroidManifest.xml", b"\x03\x00\x08\x00" + "com.dream.app".encode("utf-16-le"))
z.writestr("classes.dex", b"dex")
if mode != "none": z.writestr(f"lib/{abi}/libtdjni.so", elf)
z.close()
PY
}
cd "$T"; mkdir -p app; printf 'minSdk = 26\ntargetSdk = 34\nversionCode = 2\nversionName = "0.2.0"\n' > app/build.gradle.kts
export REQUIRE_AAPT2=0 REQUIRE_APKSIGNER=0 READELF="$T/bin/fakereadelf"
mk_apk good.apk arm64-v8a arm64;  bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v1.log" 2>&1; check "good APK passes" "grep -q 'ALL CHECKS PASSED' '$T/v1.log'"
mk_apk nolib.apk arm64-v8a none;  bash "$SRC/ci/scripts/verify-apk.sh" nolib.apk >"$T/v2.log" 2>&1; check "APK without libtdjni.so fails" "grep -q 'libtdjni.so (arm64-v8a) is missing' '$T/v2.log'"
mk_apk x86.apk x86_64 x86;        bash "$SRC/ci/scripts/verify-apk.sh" x86.apk >"$T/v3.log" 2>&1;   check "APK with the wrong ABI fails" "grep -q 'FAIL' '$T/v3.log'"
mk_apk wrongarch.apk arm64-v8a x86; bash "$SRC/ci/scripts/verify-apk.sh" wrongarch.apk >"$T/v4.log" 2>&1; check "x86 library inside arm64-v8a folder fails the architecture check" "grep -q 'not AArch64' '$T/v4.log'"
: > empty.apk;                    bash "$SRC/ci/scripts/verify-apk.sh" empty.apk >"$T/v5.log" 2>&1;   check "empty APK fails" "grep -q 'FAIL' '$T/v5.log'"
REQUIRE_AAPT2=1 bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v6.log" 2>&1; check "without aapt2 the version check is reported as failed, not silently skipped" "grep -q 'aapt2 not found' '$T/v6.log'"
REQUIRE_APKSIGNER=1 bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v7.log" 2>&1; check "without apksigner the installability check is reported as failed, not skipped" "grep -q 'apksigner not found' '$T/v7.log'"
# fake Android build-tools: aapt2 prints a badging dump, apksigner succeeds or fails on demand
mkdir -p "$T/sdk/build-tools/34.0.0"
cat > "$T/sdk/build-tools/34.0.0/aapt2" <<'X'
#!/usr/bin/env bash
echo "package: name='${FAKE_PKG:-com.dream.app}' versionCode='2' versionName='0.2.0' platformBuildVersionName='14'"
echo "sdkVersion:'26'"
echo "targetSdkVersion:'34'"
echo "native-code: '${FAKE_NATIVE:-arm64-v8a}'"
X
cat > "$T/sdk/build-tools/34.0.0/apksigner" <<'X'
#!/usr/bin/env bash
[ "${FAKE_SIG_BAD:-}" = 1 ] && { echo "DOES NOT VERIFY"; exit 1; }; echo Verifies
X
chmod +x "$T/sdk/build-tools/34.0.0/"*
export ANDROID_HOME="$T/sdk" REQUIRE_AAPT2=1 REQUIRE_APKSIGNER=1
bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v8.log" 2>&1; check "full verification (package, versions, SDK levels, native-code, signature) passes" "grep -q 'ALL CHECKS PASSED' '$T/v8.log' && grep -q 'minSdkVersion is 26' '$T/v8.log' && grep -q 'signature is valid' '$T/v8.log'"
FAKE_PKG=com.evil.app bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v9.log" 2>&1; check "wrong package name fails" "grep -q 'package name is not com.dream.app' '$T/v9.log'"
FAKE_SIG_BAD=1 bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v10.log" 2>&1; check "invalid signature (not installable) fails" "grep -q 'apksigner verify failed' '$T/v10.log'"
FAKE_NATIVE="arm64-v8a x86" bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v11.log" 2>&1; check "extra declared native ABI fails" "grep -q 'native-code is not exactly arm64-v8a' '$T/v11.log'"
FAKE_NEEDED="libc.so libcrypto.so" bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v12.log" 2>&1; check "missing native dependency (libcrypto.so not bundled) fails" "grep -q 'needs libcrypto.so but it is neither' '$T/v12.log'"
FAKE_NO_JNI=1 bash "$SRC/ci/scripts/verify-apk.sh" good.apk >"$T/v13.log" 2>&1; check "stripped/missing JNI symbols fail" "grep -q 'JNI_OnLoad is not exported' '$T/v13.log'"
unset ANDROID_HOME


echo "== 9. completed-output cache, prune, commit pin file, GitLab outputs"
newws; base_env; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >/dev/null 2>&1; td export >"$T/e.log" 2>&1
check "export verifies bindings, AArch64, JNI symbols and dependencies" "grep -q 'Java bindings' '$T/e.log' && grep -q 'JNI_OnLoad is exported' '$T/e.log' && grep -q 'needs libc.so' '$T/e.log'"
check "export writes the identity file" "[ -s tdlib-out/.dream-identity ]"
mkdir -p td/example/android/build-arm64-v8a/obj td/example/android/install-arm64-v8a; head -c 200000 /dev/zero > td/example/android/build-arm64-v8a/obj/big.o
td prune >"$T/pr.log" 2>&1
check "prune removes intermediate build directories but keeps the finished library" "[ ! -d td/example/android/build-arm64-v8a ] && td complete"
rm -rf td td-probe .ci; td setup >/dev/null 2>&1
check "completed-output cache is accepted even when the work cache is gone" "td final-valid >/dev/null 2>&1"
TD_LTO=thin td setup >/dev/null 2>&1; td final-valid >"$T/fv.log" 2>&1; check "completed-output cache with another identity is rejected" "grep -q 'identity mismatch' '$T/fv.log'"
newws; base_env; td setup >/dev/null 2>&1; export GITLAB_OUTPUT_FILE="$T/gl-out.txt"; : > "$GITLAB_OUTPUT_FILE"
td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1; MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >/dev/null 2>&1
check "GITLAB_OUTPUT_FILE receives the step outputs" "grep -q 'done=true' '$GITLAB_OUTPUT_FILE' && grep -q 'built=' '$GITLAB_OUTPUT_FILE'"
unset GITLAB_OUTPUT_FILE
# commit pin file: upstream gets a second commit, the file pins the first one
U2="$T/upstream2"; cp -r "$U" "$U2"; echo more > "$U2/example/android/note.txt"; git -C "$U2" add . && git -C "$U2" -c user.email=t@t -c user.name=t commit -qm second
newws; base_env; export TD_REPO_URL="$U2"; HEAD2="$(git -C "$U2" rev-parse HEAD)"
printf '# comment\n%s\n' "$SHA" > ci/tdlib-commit.txt
td setup >"$T/pin.log" 2>&1
check "ci/tdlib-commit.txt pins the commit (not upstream HEAD)" "grep -q 'pinned by ci/tdlib-commit.txt' '$T/pin.log' && grep -q \"TD_COMMIT=$SHA\" .ci/td.env && [ '$SHA' != '$HEAD2' ]"
newws; base_env; export TD_REPO_URL="$U2"; td setup >"$T/nopin.log" 2>&1
check "without a pin the current upstream HEAD is used" "grep -q \"TD_COMMIT=$HEAD2\" .ci/td.env"
export TD_REPO_URL="$U"

echo "== 10. report, environment audit, LTO control availability"
newws; base_env; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
MOCK_TOTAL=1 MOCK_RC=7 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >/dev/null 2>&1
CI_JOB_STATUS=failed CI_JOB_NAME=tdlib-chunk-1 bash ci/scripts/report.sh >"$T/rep.log" 2>&1; repc=$?
check "report.sh never fails and writes diag/report.md" "[ $repc -eq 0 ] && [ -s diag/report.md ]"
check "report contains verdict, peak memory, OOM count, chunk summary and log tail" "grep -q 'verdict' diag/report.md && grep -q 'largest single process' diag/report.md && grep -q 'OOM events' diag/report.md && grep -q 'Chunk summaries' diag/report.md && grep -q 'Last 40 lines' diag/report.md"
check "report reflects the failed job" "grep -q 'job failed' diag/report.md"
td audit-env >"$T/audit.log" 2>&1
miss=""; for v in TD_COMMIT TD_COMMIT_INPUT TD_ABI ABI TD_NDK TD_SDK TD_OPENSSL TD_NINJA_JOBS TD_LINK_THREADS CHUNK_MINUTES DIAG_DIR GITLAB_OUTPUT_FILE; do grep -q "^$v " "$T/audit.log" || miss="$miss $v"; done
check "audit-env lists every audited variable (missing:${miss:- none})" "[ -z '$miss' ]"
check "audit-env shows resolved values after setup" "grep -qE '^TD_NDK +set' '$T/audit.log' && grep -qE '^TD_SDK +set' '$T/audit.log' && grep -qE '^ABI +set +td.sh .internal. +arm64-v8a' '$T/audit.log'"
newws; base_env; td resolve >/dev/null 2>&1; td adopt >/dev/null 2>&1
sed -i -e 's/^OPT=.*/OPT="-DX=1"/' -e 's/^CXXF=.*/CXXF="-Oz"/' td/example/android/build-tdlib.sh
td patch >"$T/nolto.log" 2>&1
check "if upstream has no LTO option, this is reported loudly (no silent success)" "grep -q 'No LTO option found' '$T/nolto.log'"

echo "== 11. project configuration and package"
bash "$SRC/ci/scripts/validate-project.sh" >"$T/vp.log" 2>&1; check "real project configuration passes validation" "grep -q 'project configuration OK' '$T/vp.log'"
rm -rf "$T/proj"; mkdir -p "$T/proj"; (cd "$SRC" && tar cf - --exclude=.git .) | tar xf - -C "$T/proj"
sed -i 's/minSdk = 26/minSdk = 21/' "$T/proj/app/build.gradle.kts"
bash "$T/proj/ci/scripts/validate-project.sh" >"$T/vp2.log" 2>&1; check "a changed minSdk is detected" "grep -q 'FAIL  minSdk 26' '$T/vp2.log'"
rm -f "$T/p.zip"; (cd "$SRC" && zip -qr "$T/p.zip" . -x ".git/*" "td/*" "diag/*" ".ci/*" ".gradle/*" "tdlib-out/*")
bash "$SRC/ci/scripts/check-package.sh" "$T/p.zip" >"$T/cp.log" 2>&1; check "package check passes for a clean ZIP" "grep -q 'package OK' '$T/cp.log'"
mkdir -p "$T/junk/td" && echo x > "$T/junk/td/x" && (cd "$T/junk" && zip -qr "$T/p2.zip" td) && cp "$T/p.zip" "$T/p3.zip" && (cd "$T" && zip -qr p3.zip junk/td 2>/dev/null; cd "$T/junk" && zip -qr "$T/p3.zip" td)
bash "$SRC/ci/scripts/check-package.sh" "$T/p3.zip" >"$T/cp2.log" 2>&1; check "package check rejects generated caches inside the ZIP" "grep -q 'unwanted files' '$T/cp2.log'"

echo "== 12. OFFICIAL upstream layout (hand-written fixture from the audit description + CMake model; NOT the official files)"
mk_official() {  # mk_official <name> [variant]
  local d="$T/off-$1"; rm -rf "$d"; mkdir -p "$d"; cp -r "$SRC/ci/tests/fixtures/official-layout/." "$d/"
  local c="$d/example/android/CMakeLists.txt" b="$d/example/android/build-tdlib.sh"
  case "${2:-}" in
    hidden_lto) sed -i 's|^add_subdirectory|set(_DREAM_L "-fl")\nadd_compile_options("${_DREAM_L}to")\nadd_subdirectory|' "$c" ;;
    multiline)  python3 - "$c" <<'PY'
import sys
p = sys.argv[1]; s = open(p).read()
s = s.replace('set(CMAKE_CXX_FLAGS_RELWITHDEBINFO "${CMAKE_CXX_FLAGS_RELWITHDEBINFO} -flto -Oz")', 'set(CMAKE_CXX_FLAGS_RELWITHDEBINFO\n      "${CMAKE_CXX_FLAGS_RELWITHDEBINFO} -flto -Oz")')
open(p, "w").write(s)
PY
    ;;
    noloop)  sed -i 's/for ABI in \$ABIS ;/for ABI in $(echo $ABIS) ;/' "$b" ;;
    dupbuild) sed -i 's|^  cmake --build \. --target tdjni.*|&\n  cmake --build . --target tdjni \|\| exit 1|' "$b" ;;
    noflto)  sed -i 's/ -flto -Oz/ -Oz/' "$c" ;;
  esac
  git -C "$d" init -q . && git -C "$d" add . && git -C "$d" -c user.email=t@t -c user.name=t commit -qm m
}
off_ws() { newws; base_env; export TD_REPO_URL="$T/off-$1"; }
loop_ok()  { grep -q 'for ABI in ${TD_ABI:-$ABIS} ;' "$1"; }
mk_official ok
off_ws ok; td setup >"$T/o1.log" 2>&1; rc=$?
B=td/example/android/build-tdlib.sh; C=td/example/android/CMakeLists.txt; O=td/example/android/build-openssl.sh
check "setup (resolve, adopt, patch, paths) succeeds on the official layout" "[ $rc -eq 0 ]"
check "layout is detected as official" "grep -q 'detected layout: official' diag/patch-status.md"
check "for ABI in \$ABIS loops of BOTH scripts now read \${TD_ABI:-\$ABIS}" "loop_ok $B && loop_ok $O"
check "build command carries time -v, --parallel and the effective-flags guard" "grep -q 'TD_TIME_PREFIX:-} cmake --build . --target tdjni \${TD_NINJA_JOBS:+--parallel' $B && grep -q 'check-effective-flags.sh' $B"
check "the guard sits BEFORE the build command" "[ \$(grep -n check-effective-flags $B | head -1 | cut -d: -f1) -lt \$(grep -n 'cmake --build' $B | head -1 | cut -d: -f1) ]"
check "the CMake LTO block follows the -flto line and precedes add_subdirectory" "awk '/-flto -Oz/{a=NR} /Dream CI: TD_LTO/{b=NR} /^add_subdirectory/{c=NR} END{exit !(a<b && b<c)}' $C"
check "no 'ninja install' style edit is made on the official layout" "! grep -q 'ninja' $B"
td patch >"$T/o2.log" 2>&1; check "patching twice changes nothing" "grep -q 'already patched' '$T/o2.log' && [ \$(grep -c '^# Dream CI: TD_LTO' $C) -eq 1 ]"
td verify-upstream >"$T/o3.log" 2>&1; vr=$?
check "verify-upstream passes and documents the upstream lines" "[ $vr -eq 0 ] && grep -q 'lines the patches depend on' diag/upstream-verification.md && grep -q 'flag lines' diag/upstream-verification.md && grep -q 'destination handling' diag/upstream-verification.md"

echo "   -- TD_LTO=off on the official layout"
off_ws ok; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/o4.log" 2>&1; rc=$?
BN=td/example/android/build-arm64-v8a/build.ninja
check "chunk succeeds" "[ $rc -eq 0 ] && td complete"
check "effective configuration: -flto is gone ($(grep -c -- '-flto' $BN 2>/dev/null) occurrences in build.ninja)" "! grep -q -- '-flto' $BN"
check "effective configuration: -Oz (and the other optimisation flags) are kept" "grep -q -- '-Oz' $BN && grep -q -- '-O2' $BN"
check "the guard reports LTO as disabled and verified" "grep -q 'LTO disabled and verified' diag/effective-flags.md"
check "lld memory flags reach the effective link flags" "grep -q 'LINK_FLAGS = .*-Wl,--threads=1,--strip-debug' $BN"
check "only arm64-v8a is compiled (no other build directory)" "[ -d td/example/android/build-arm64-v8a ] && [ \$(ls -d td/example/android/build-*/ | wc -l) -eq 1 ]"
check "cmake --build received --target tdjni and --parallel N" "grep -qE 'FAKE-CMAKE build args: --build \. --target tdjni --parallel [0-9]+' diag/build-tdlib-chunk1.log"
check "peak memory of the largest process is measured (3072 MB from the fake time)" "grep -q 'peak RSS.*3072 MB' diag/chunk-summary.md"
check "the chunk summary shows the effective LTO check and the patch status" "grep -q 'effective LTO check: LTO disabled and verified' diag/chunk-summary.md && grep -q 'upstream patch status' diag/chunk-summary.md"

echo "   -- TD_LTO=thin keeps LTO and says so"
off_ws ok; TD_LTO=thin TD_LINK_THREADS=2 td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
TD_LTO=thin MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/o5.log" 2>&1
check "thin: -flto stays in the effective configuration and the lld thinlto flag is set" "grep -q -- '-flto' $BN && grep -q -- '--thinlto-jobs=2' $BN && grep -q 'LTO mode thin' diag/effective-flags.md"

echo "   -- LTO the patch cannot see must STOP the build, never be reported as disabled"
mk_official hidden hidden_lto
off_ws hidden; td setup >/dev/null 2>&1; rc=$?; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/o6.log" 2>&1; rc2=$?
check "setup itself succeeds (nothing in CMakeLists.txt looks like LTO)" "[ $rc -eq 0 ]"
check "the chunk FAILS because LTO is still active in the effective configuration" "[ $rc2 -ne 0 ] && grep -q 'LTO is still active although TD_LTO=off' '$T/o6.log'"
check "the report says LTO is still active; it never says disabled" "head -1 diag/effective-flags.md | grep -q 'STILL ACTIVE' && ! grep -q 'LTO disabled and verified' diag/effective-flags.md"
check "no compile was started and nothing is marked complete" "! grep -q 'FAKE-CMAKE build args' '$T/o6.log' && ! td complete"

echo "   -- unexpected upstream layouts are refused explicitly"
mk_official ml multiline;  off_ws ml;  td setup >"$T/o7.log" 2>&1;  rc=$?; check "-flto inside a multi-line set() is refused" "[ $rc -ne 0 ] && grep -q 'does not handle' '$T/o7.log' && grep -q 'CMakeLists.txt LTO control: FAILED' diag/patch-status.md"
mk_official nl noloop;     off_ws nl;  td setup >"$T/o8.log" 2>&1;  rc=$?; check "a build script without 'for ABI in \$ABIS ;' is refused" "[ $rc -ne 0 ] && grep -q 'refusing to guess' '$T/o8.log'"
mk_official db dupbuild;   off_ws db;  td setup >"$T/o9.log" 2>&1;  rc=$?; check "two 'cmake --build . --target tdjni' lines are refused" "[ $rc -ne 0 ] && grep -q 'found 2' '$T/o9.log'"
mk_official nf noflto;     off_ws nf;  td setup >"$T/o10.log" 2>&1; rc=$?
check "no -flto in CMakeLists.txt: reported as UNAVAILABLE, not as applied" "[ $rc -eq 0 ] && grep -q 'UNAVAILABLE: no -flto' diag/patch-status.md"
td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1; MOCK_TOTAL=1 CHUNK_MINUTES=20 TD_CHUNK_UNIT=s td chunk 1 >"$T/o11.log" 2>&1
check "...and the effective-flags guard still verifies the real configuration before the build" "grep -q 'LTO disabled and verified' diag/effective-flags.md && td complete"

echo "   -- resume and export on the official layout"
off_ws ok; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1; td openssl >/dev/null 2>&1
export MOCK_TOTAL=6 MOCK_STEP=1 TD_CHUNK_UNIT=s
CHUNK_MINUTES=3 td chunk 1 >"$T/o12.log" 2>&1; p1=$(cat td/example/android/build-arm64-v8a/progress 2>/dev/null || echo 0)
check "time box ends chunk 1 early, progress kept ($p1 of 6)" "[ $p1 -ge 1 ] && [ $p1 -lt 6 ] && ! td complete"
CHUNK_MINUTES=30 td chunk 2 >"$T/o13.log" 2>&1
check "chunk 2 resumes from the existing build directory and finishes" "[ \$(cat td/example/android/build-arm64-v8a/progress) -eq 6 ] && td complete"
unset MOCK_TOTAL MOCK_STEP TD_CHUNK_UNIT
td export >"$T/o14.log" 2>&1
check "export finds the bindings and the library where the build put them and verifies them" "grep -q 'Java bindings' '$T/o14.log' && [ -s tdlib-out/libs/arm64-v8a/libtdjni.so ] && [ -s tdlib-out/java/org/drinkless/tdlib/Client.java ] && [ -s tdlib-out/.dream-identity ]"

echo "   -- interrupted OpenSSL build is discarded and rebuilt (upstream script refuses an existing destination)"
off_ws ok; td setup >/dev/null 2>&1; td sdk >/dev/null 2>&1
MOCK_OPENSSL_INTERRUPT=1 td openssl >"$T/s1.log" 2>&1; rc=$?
check "the interrupted run fails and leaves a partial destination plus source directory" "[ $rc -ne 0 ] && [ -d td/example/android/third-party/openssl/arm64-v8a ] && [ -d td/example/android/openssl-src-1.1.1w ] && [ ! -f td/example/android/.dream-openssl-complete ]"
td openssl >"$T/s2.log" 2>&1; rc=$?
check "the next run removes the leftovers and the strict upstream script succeeds" "[ $rc -eq 0 ] && grep -q 'Removing leftover of an incomplete OpenSSL build' '$T/s2.log' && [ -f td/example/android/.dream-openssl-complete ] && ls td/example/android/third-party/openssl/arm64-v8a/lib/libcrypto.* >/dev/null"
check "the old partial file is gone" "[ ! -e td/example/android/third_party/openssl/arm64-v8a/half-built ]"
td openssl >"$T/s3.log" 2>&1; check "a verified completed OpenSSL is not rebuilt" "grep -q 'marker verified' '$T/s3.log'"
rm -f td/example/android/.dream-openssl-complete; td openssl >"$T/s4.log" 2>&1; rc=$?
check "libraries without our completion marker are not trusted: they are discarded and rebuilt" "[ $rc -eq 0 ] && [ -f td/example/android/.dream-openssl-complete ] && ! grep -q 'marker verified' '$T/s4.log'"

echo "== 13. YAML"
python3 - "$SRC" <<'PY' && ok "GitLab and GitHub YAML are valid, all stages/needs resolve" || bad "YAML validation"
import sys, yaml
src = sys.argv[1]
g = yaml.safe_load(open(src + "/.gitlab-ci.yml"))
stages = g["stages"]
for name, j in g.items():
    if name in ("stages","workflow","default","variables") or name.startswith("."): continue
    assert "script" in j or "extends" in j, name
    if "stage" in j: assert j["stage"] in stages, name
    for n in j.get("needs", []): assert n["job"] in g, (name, n)
yaml.safe_load(open(src + "/.github/workflows/build.yml"))
PY

echo
echo "RESULT: $PASS passed, $FAIL failed"
rm -rf "$T"
[ "$FAIL" -eq 0 ]
