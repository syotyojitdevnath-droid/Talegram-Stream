#!/usr/bin/env bash
# TDLib build helper for the Talegram Stream project. Works on GitLab CI and GitHub Actions.
#
#   td.sh params        choose ninja jobs / link threads for this machine
#   td.sh setup         resolve + adopt + patch + paths (everything needed before compiling)
#   td.sh complete      exit 0 when a verified, finished TDLib build is present
#   td.sh sdk           make the Android SDK available outside the cache and fetch it if missing
#   td.sh openssl       build OpenSSL unless it already exists
#   td.sh chunk <n>     run build-tdlib.sh for one time-boxed, resumable chunk
#   td.sh export        verify the result (arch, JNI symbols, dependencies) and copy it to ./tdlib-out
#   td.sh final-valid   exit 0 when ./tdlib-out (completed-output cache) matches the current identity
#   td.sh prune         after a finished build, delete intermediate build directories (keeps the cache small)
#   td.sh doctor        check the environment-variable flow (no build)
#   td.sh audit-env     print every variable the scripts use: state, value, who reads it
# Low level steps used by the GitHub workflow: resolve | adopt | patch | paths
#
# Variables are passed between steps and jobs through the env file .ci/td.env, so a missing
# variable can never silently break a later step. Every command loads that file first.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=diag.sh
source "$HERE/diag.sh"
# shellcheck source=native-check.sh
source "$HERE/native-check.sh"

TD_REPO_URL="${TD_REPO_URL:-https://github.com/tdlib/td.git}"
ABI="${TD_ABI:-arm64-v8a}"
TD_LTO="${TD_LTO:-off}"          # off | thin  (see README, "Linker memory")
CFG_VERSION="4"                  # bump when the patch logic below changes: it is part of the cache identity
ROOT="$(pwd)"
ENV_FILE="${TD_ENV_FILE:-$ROOT/.ci/td.env}"
if [ -w /opt ]; then SDK_DIR_DEFAULT=/opt/td-sdk; else SDK_DIR_DEFAULT="$HOME/td-sdk"; fi
SDK_OUTSIDE_DIR="${TD_SDK_DIR:-$SDK_DIR_DEFAULT}"

td_lib() { find "$ROOT/td/example/android/tdlib" -path "*/$ABI/libtdjni.so" -type f -size +0 2>/dev/null | head -1; }
fail()    { echo "::error::$*"; echo "ERROR: $*" >&2; exit 1; }
summary() { echo "$*" >> "${GITHUB_STEP_SUMMARY:-/dev/null}"; }

# ---- passing values between steps / jobs ----
ci_out() {   # step outputs: GitHub ($GITHUB_OUTPUT) and a plain file for GitLab ($GITLAB_OUTPUT_FILE, default .ci/gitlab-output)
  if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "$1=$2" >> "$GITHUB_OUTPUT"; fi
  local gl="${GITLAB_OUTPUT_FILE:-$ROOT/.ci/gitlab-output}"
  mkdir -p "$(dirname "$gl")"; echo "$1=$2" >> "$gl"
  return 0
}
ci_env() {   # ci_env KEY VALUE: persist for later commands, export now, mirror to GitHub env
  mkdir -p "$(dirname "$ENV_FILE")"
  { grep -v "^$1=" "$ENV_FILE" 2>/dev/null || true; printf '%s=%q\n' "$1" "$2"; } > "$ENV_FILE.tmp"
  mv "$ENV_FILE.tmp" "$ENV_FILE"
  export "$1=$2"
  if [ -n "${GITHUB_ENV:-}" ]; then echo "$1=$2" >> "$GITHUB_ENV"; fi
  return 0
}
load_env() { if [ -f "$ENV_FILE" ]; then set -a; source "$ENV_FILE"; set +a; fi; return 0; }
need_vars() {
  load_env
  local v missing=""
  for v in "$@"; do [ -n "${!v:-}" ] || missing="$missing $v"; done
  [ -z "$missing" ] || fail "Required variable(s) not set:${missing}. They are created by 'td.sh setup' (env file: $ENV_FILE). Run it first in this job."
}

# Runs the upstream check-environment.sh exactly like build-openssl.sh / build-tdlib.sh do
# (they start with `source ./check-environment.sh`), with no arguments, i.e. upstream defaults.
read_env() {   # $1 = directory with the scripts, rest = variable names
  local dir=$1; shift
  local names="$*" err; err=$(mktemp)
  local script='source ./check-environment.sh >/dev/null 2>&1 || exit 1; for v in '"$names"'; do printf "%s=%s\n" "$v" "${!v:-}"; done'
  ( cd "$dir" && bash -c "$script" ) 2>"$err" || { cat "$err"; (cd "$dir" && ./check-environment.sh) || true; fail "check-environment.sh failed (a required tool is missing)"; }
}

# ---------------------------------------------------------------- params
cmd_params() {
  local cores avail by_mem auto jobs link
  cores=$(nproc); avail=$(mem_avail_mb)
  by_mem=$(( avail / 2000 )); [ "$by_mem" -lt 1 ] && by_mem=1       # heuristic: ~2 GB per compile job
  auto=$(( cores < by_mem ? cores : by_mem ))
  jobs="${TD_NINJA_JOBS:-auto}"
  if ! { [[ "$jobs" =~ ^[0-9]+$ ]] && [ "$jobs" -ge 1 ]; }; then jobs=$auto; fi
  link="${TD_LINK_THREADS:-1}"
  [[ "$link" =~ ^[0-9]+$ ]] && [ "$link" -ge 1 ] || link=1
  ci_env TD_NINJA_JOBS "$jobs"
  ci_env TD_LINK_THREADS "$link"
  echo "cores=$cores memory available to the job=${avail}MB -> ninja jobs=$jobs (requested: ${TD_NINJA_JOBS:-auto}), link threads=$link, LTO=$TD_LTO"
}

# ---------------------------------------------------------------- resolve / adopt
cmd_resolve() {
  load_env
  local sha="${TD_COMMIT_INPUT:-}"
  if [ -z "$sha" ] && [ -f "$ROOT/ci/tdlib-commit.txt" ]; then
    sha=$(grep -Eo '^[0-9a-f]{40}$' "$ROOT/ci/tdlib-commit.txt" | head -1 || true)
    [ -z "$sha" ] || echo "Commit pinned by ci/tdlib-commit.txt: $sha"
  fi
  if [ -z "$sha" ]; then
    sha=$(git ls-remote "$TD_REPO_URL" HEAD | cut -f1)
    echo "No commit pinned, using upstream HEAD: $sha"
  else
    echo "Using pinned commit: $sha"
  fi
  [[ "$sha" =~ ^[0-9a-f]{40}$ ]] || fail "Not a full 40-character commit SHA: '$sha'"
  case "$TD_LTO" in off|thin) ;; *) fail "TD_LTO must be 'off' or 'thin', got '$TD_LTO'" ;; esac

  rm -rf td-probe; git init -q td-probe
  git -C td-probe remote add origin "$TD_REPO_URL"
  git -C td-probe fetch -q --depth 1 origin "$sha"
  git -C td-probe checkout -q FETCH_HEAD
  [ "$(git -C td-probe rev-parse HEAD)" = "$sha" ] || fail "Fetched commit does not match $sha"

  local ndk="" api="" stl="" ossl="" cmakev="3.22.1"
  local sdk_script="td-probe/example/android/fetch-sdk.sh"
  local td_script="td-probe/example/android/build-tdlib.sh"
  local ssl_script="td-probe/example/android/build-openssl.sh"

  [ -f "$sdk_script" ] || fail "Upstream fetch-sdk.sh is missing at $sha"
  [ -f "$td_script" ] || fail "Upstream build-tdlib.sh is missing at $sha"
  [ -f "$ssl_script" ] || fail "Upstream build-openssl.sh is missing at $sha"

  ndk=$(sed -nE 's/^ANDROID_NDK_VERSION=\$\{2:-([^}]+)\}$/\1/p' "$sdk_script" | head -1)
  stl=$(sed -nE 's/^ANDROID_STL=\$\{4:-([^}]+)\}$/\1/p' "$td_script" | head -1)
  api=$(sed -nE 's/^ANDROID_API_LEVEL=\$\{6:-([^}]+)\}$/\1/p' "$td_script" | head -1)
  ossl=$(sed -nE 's/^OPENSSL_VERSION=\$\{4:-([^}]+)\}.*/\1/p' "$ssl_script" | head -1)

  [ -n "$ndk" ] || fail "Could not resolve upstream NDK default"
  [ -n "$stl" ] || fail "Could not resolve upstream Android STL default"
  [ -n "$api" ] || fail "Could not resolve upstream Android API default"
  [ -n "$ossl" ] || fail "Could not resolve upstream OpenSSL version default"

  local cfg base
  cfg=$(printf 'abi=%s;stl=%s;ndk=%s;api=%s;openssl=%s;cmake=%s;lto=%s;iface=default;cfgv=%s' \
        "$ABI" "$stl" "$ndk" "$api" "$ossl" "$cmakev" "$TD_LTO" "$CFG_VERSION" | sha256sum | cut -c1-12)
  base="${ABI}-${sha:0:12}-ndk${ndk}-${cfg}"

  ci_env TD_COMMIT "$sha"
  ci_env TD_NDK_EXPECTED "$ndk"
  ci_env TD_IDENTITY "commit=$sha;abi=$ABI;ndk=$ndk;cfg=$cfg"
  ci_env TD_FINAL_KEY "tdlib-final-${base}"
  ci_env TD_WORK_PREFIX "tdlib-work-${base}-"
  ci_out commit "$sha"; ci_out ndk "$ndk"
  ci_out final_key "tdlib-final-${base}"; ci_out work_prefix "tdlib-work-${base}-"
  mkdir -p "$DIAG_DIR"
  {
    echo "TDLib commit : $sha"
    echo "ABI          : $ABI"
    echo "NDK          : $ndk"
    echo "Android STL  : $stl   API level: $api   CMake: $cmakev   OpenSSL: $ossl"
    echo "LTO mode     : $TD_LTO"
    echo "Config hash  : $cfg (config version $CFG_VERSION)"
    echo "Final key    : tdlib-final-${base}"
  } | tee "$DIAG_DIR/td-keys.txt"
  summary "### TDLib cache identity"
  summary '```'; summary "$(cat "$DIAG_DIR/td-keys.txt")"; summary '```'
}

# Why the restored td/ directory cannot be trusted (empty = it can).
cache_problem() {
  [ -d td ] || return 0
  [ -d td/.git ] || { echo "td/ has no git metadata (incomplete restore)"; return 0; }
  [ -f td/example/android/build-tdlib.sh ] || { echo "td/ is missing the TDLib scripts (incomplete restore)"; return 0; }
  local have; have=$(git -C td rev-parse HEAD 2>/dev/null || true)
  [ "$have" = "$TD_COMMIT" ] || { echo "commit mismatch (cache: ${have:-unreadable}, wanted: $TD_COMMIT)"; return 0; }
  [ -f td/.dream-identity ] || { echo "no identity file (cache from an older build layout)"; return 0; }
  [ "$(cat td/.dream-identity)" = "$TD_IDENTITY" ] || { echo "identity mismatch (cache: $(cat td/.dream-identity))"; return 0; }
}

cmd_adopt() {
  need_vars TD_COMMIT TD_IDENTITY
  local why; why=$(cache_problem)
  if [ -n "$why" ]; then
    echo "::warning::Discarding the restored td/ directory: $why"
    echo "WARNING: discarding the restored td/ directory: $why"
    rm -rf td
  fi
  if [ -d td/.git ]; then
    echo "Using the restored td/ directory (source and build directories are reused)"
    rm -rf td-probe
  else
    [ -d td-probe/.git ] || fail "No td-probe to adopt. Run 'td.sh resolve' first."
    echo "No usable cache: using the freshly fetched source"
    mv td-probe td
  fi
  echo "$TD_IDENTITY" > td/.dream-identity
  # a completion marker without the library is stale
  if [ -f td/example/android/.td-build-complete ] && [ -z "$(td_lib)" ]; then
    echo "WARNING: stale completion marker removed"; rm -f td/example/android/.td-build-complete
  fi
  git -C td log -1 --format='TDLib at %H (%cd)'
}

# ---------------------------------------------------------------- patch
# Every edit is verified against the real upstream script text first. If the text is not what
# we expect, the edit is refused (never guessed) and the reason is printed. diag/patch-status.md
# records for each edit whether it was APPLIED, SKIPPED or is UNAVAILABLE.
pstat() { echo "- $1: $2" | tee -a "$DIAG_DIR/patch-status.md"; }

# 1) ABI loop. Official layout: `for ABI in $ABIS ;`. Older/fork layout: a hard-coded list.
#    The loop variable list becomes ${TD_ABI:-<original>}: TD_ABI=arm64-v8a restricts the build,
#    an unset TD_ABI keeps the upstream behaviour.
patch_abi_loop() {   # patch_abi_loop <file>
  local f=$1
  if grep -q 'TD_ABI' "$f"; then pstat "$f ABI loop" "already restricted"; return 0; fi
  if grep -qE 'for ABI in \$ABIS *;' "$f"; then
    sed -i -E 's/for ABI in \$ABIS( *);/for ABI in ${TD_ABI:-$ABIS}\1;/' "$f"
    pstat "$f ABI loop" "APPLIED (for ABI in \${TD_ABI:-\$ABIS})"
  elif grep -qE 'for ABI in arm64-v8a armeabi-v7a x86_64 x86 *;' "$f"; then
    sed -i -E 's/for ABI in (arm64-v8a armeabi-v7a x86_64 x86)( *);/for ABI in ${TD_ABI:-\1}\2;/' "$f"
    pstat "$f ABI loop" "APPLIED (hard-coded list, legacy layout)"
  else
    pstat "$f ABI loop" "FAILED"
    grep -n 'ABI' "$f" | head -20 || true
    fail "$f: no 'for ABI in \$ABIS ;' loop (and no known hard-coded list). Upstream layout changed, refusing to guess (see log)."
  fi
  grep -q 'for ABI in ' "$f" || fail "$f: ABI loop vanished after patching"
}

# 2) Official layout: the build command is `cmake --build . --target tdjni`.
#    It gets (a) time -v for the peak memory of the largest process, (b) an explicit --parallel,
#    and (c) the effective-flags guard in front of it (fails before hours of compiling if LTO is
#    still active although TD_LTO=off).
patch_official_build_command() {
  local f=build-tdlib.sh n
  if grep -q 'TD_TIME_PREFIX' "$f"; then pstat "build command" "already patched"; return 0; fi
  n=$(grep -cE 'cmake --build \. --target tdjni' "$f" || true)
  if [ "$n" != "1" ]; then
    pstat "build command" "FAILED"; grep -n 'cmake --build' "$f" || true
    fail "Expected exactly one 'cmake --build . --target tdjni' in build-tdlib.sh, found $n. Refusing to guess."
  fi
  sed -i 's|cmake --build \. --target tdjni|${TD_TIME_PREFIX:-} cmake --build . --target tdjni ${TD_NINJA_JOBS:+--parallel $TD_NINJA_JOBS}|' "$f"
  # guard line in front of the build command (the CMake configure step has already run at this point)
  awk '/cmake --build \. --target tdjni/ && !d { print "bash \"${TD_CI_DIR:?TD_CI_DIR is not set}/check-effective-flags.sh\" \"$PWD\" || exit 1"; d=1 } { print }' "$f" > "$f.new"
  cat "$f.new" > "$f"; rm -f "$f.new"
  grep -q 'check-effective-flags.sh' "$f" || fail "could not insert the effective-flags guard"
  pstat "build command" "APPLIED (time -v + --parallel + effective-flags guard)"
}

# 3) LTO and linker flags are set in example/android/CMakeLists.txt (RelWithDebInfo gets "-flto -Oz").
#    A runtime-controlled block is inserted right after every line that adds -flto, i.e. before the
#    TDLib sources are added, so that it applies to them. TD_LTO=off removes -flto everywhere in the
#    relevant flag variables and keeps everything else (-Oz ...).
write_cmake_snippet() {
  cat > "$1" <<'CM'
# Dream CI: TD_LTO (inserted by ci/scripts/td.sh, do not edit)
if ("$ENV{TD_LTO}" STREQUAL "off")
  foreach(_dream_var CMAKE_C_FLAGS CMAKE_CXX_FLAGS CMAKE_C_FLAGS_RELWITHDEBINFO CMAKE_CXX_FLAGS_RELWITHDEBINFO CMAKE_C_FLAGS_RELEASE CMAKE_CXX_FLAGS_RELEASE CMAKE_SHARED_LINKER_FLAGS CMAKE_EXE_LINKER_FLAGS CMAKE_MODULE_LINKER_FLAGS)
    string(REGEX REPLACE "(^| )-flto(=[A-Za-z0-9]+)?( |$)" " " ${_dream_var} "${${_dream_var}}")
    string(REGEX REPLACE "(^| )-flto(=[A-Za-z0-9]+)?( |$)" " " ${_dream_var} "${${_dream_var}}")
  endforeach()
  set(CMAKE_INTERPROCEDURAL_OPTIMIZATION OFF)
  set(CMAKE_INTERPROCEDURAL_OPTIMIZATION_RELWITHDEBINFO OFF)
  set(CMAKE_INTERPROCEDURAL_OPTIMIZATION_RELEASE OFF)
  message(STATUS "Dream CI: TD_LTO=off, -flto removed from the flag variables")
endif()
if (NOT "$ENV{TD_LLD_EXTRA}" STREQUAL "")
  string(APPEND CMAKE_SHARED_LINKER_FLAGS " -Wl$ENV{TD_LLD_EXTRA}")
endif()
CM
}

patch_cmake_lto() {
  local cm=CMakeLists.txt lines bad snip
  [ -f "$cm" ] || { pstat "CMakeLists.txt LTO control" "FAILED"; fail "example/android/CMakeLists.txt not found"; }
  if grep -q 'Dream CI: TD_LTO' "$cm"; then pstat "CMakeLists.txt LTO control" "already patched"; return 0; fi
  lines=$(grep -nE -- '-flto' "$cm" || true)
  if [ -z "$lines" ]; then
    pstat "CMakeLists.txt LTO control" "UNAVAILABLE: no -flto in example/android/CMakeLists.txt (the effective-flags guard decides before compiling)"
    grep -nE -- '-flto|INTERPROCEDURAL|TD_ENABLE_LTO' "$ROOT/td/CMakeLists.txt" 2>/dev/null | head -5 | sed 's/^/    top-level CMakeLists.txt: /' || true
    return 0
  fi
  echo "-flto in $cm:"; echo "$lines"
  bad=$(echo "$lines" | grep -vE ':[[:space:]]*(set|string)\(.*\)[[:space:]]*$' || true)
  if [ -n "$bad" ]; then
    pstat "CMakeLists.txt LTO control" "FAILED"
    fail "-flto appears in a form the patch does not handle (not a single-line set()/string()):
$bad"
  fi
  snip=$(mktemp); write_cmake_snippet "$snip"
  awk -v snip="$snip" '{ print } /-flto/ && /^[[:space:]]*(set|string)\(.*\)[[:space:]]*$/ { while ((getline l < snip) > 0) print l; close(snip) }' "$cm" > "$cm.new"
  cat "$cm.new" > "$cm"; rm -f "$cm.new" "$snip"
  grep -q 'Dream CI: TD_LTO' "$cm" || { pstat "CMakeLists.txt LTO control" "FAILED"; fail "LTO block was not inserted into CMakeLists.txt"; }
  pstat "CMakeLists.txt LTO control" "APPLIED after $(echo "$lines" | wc -l) line(s); TD_LTO=off removes -flto, other flags stay"
}

# Legacy / fork layout (hard-coded ABI list, `ninja install`, LTO in build-tdlib.sh itself). Kept for older
# commits; the effective LTO state is NOT verified in this layout.
patch_legacy_layout() {
  if grep -q 'TD_NINJA_JOBS' build-tdlib.sh; then pstat "legacy ninja control" "already present"
  else
    [ "$(grep -c 'ninja install' build-tdlib.sh)" = "1" ] || fail "Expected exactly one 'ninja install' in build-tdlib.sh. Refusing to guess."
    sed -i 's|ninja install|${TD_TIME_PREFIX:-} ninja ${TD_NINJA_JOBS:+-j $TD_NINJA_JOBS} install|' build-tdlib.sh
    pstat "legacy ninja control" "APPLIED"
  fi
  if grep -q 'TD_ENABLE_LTO_VALUE\|TD_LTO_FLAG' build-tdlib.sh; then pstat "legacy LTO control" "already present"
  else
    local n1 n2
    n1=$(grep -c -- '-DTD_ENABLE_LTO=ON' build-tdlib.sh || true)
    n2=$(grep -cE -- '-flto(=thin|=full)?' build-tdlib.sh || true)
    if [ "$n1" -gt 0 ]; then sed -i 's|-DTD_ENABLE_LTO=ON|-DTD_ENABLE_LTO=${TD_ENABLE_LTO_VALUE:-ON}|g' build-tdlib.sh; fi
    if [ "$n2" -gt 0 ]; then sed -i -E 's#-flto(=thin|=full)?#${TD_LTO_FLAG--flto\1}#g' build-tdlib.sh; fi
    if [ "$n1" -eq 0 ] && [ "$n2" -eq 0 ]; then
      pstat "legacy LTO control" "UNAVAILABLE: no LTO option in build-tdlib.sh; TD_LTO=$TD_LTO is NOT applied"
      echo "::warning::No LTO option found in build-tdlib.sh at this commit. TD_LTO=$TD_LTO cannot be applied."
    else pstat "legacy LTO control" "APPLIED (TD_ENABLE_LTO lines=$n1, -flto occurrences=$n2); effective state not verified in this layout"; fi
  fi
  if grep -q 'TD_LLD_EXTRA' build-tdlib.sh; then pstat "legacy lld flags" "already present"
  elif [ "$(grep -c -- '-Wl,--gc-sections,--icf=safe"' build-tdlib.sh)" = "1" ]; then
    sed -i 's|-Wl,--gc-sections,--icf=safe"|-Wl,--gc-sections,--icf=safe${TD_LLD_EXTRA:-}"|' build-tdlib.sh
    pstat "legacy lld flags" "APPLIED"
  else pstat "legacy lld flags" "UNAVAILABLE (linker flag line not found)"; echo "::warning::Linker flag line not found; lld memory flags are unavailable"; fi
}

cmd_patch() {
  cd "$ROOT/td/example/android"
  mkdir -p "$DIAG_DIR"; : > "$DIAG_DIR/patch-status.md"
  local f layout
  for f in check-environment.sh fetch-sdk.sh build-openssl.sh build-tdlib.sh; do
    [ -f "$f" ] || fail "Upstream script $f not found at this commit"
    [ -x "$f" ] || { echo "$f is not executable, fixing"; chmod +x "$f"; }
  done
  echo "---- places where the upstream scripts delete files"
  grep -n 'rm -' build-openssl.sh build-tdlib.sh || true
  echo "---- build, ABI and flag lines in build-tdlib.sh"
  grep -nE 'ABIS|for ABI|cmake --build|ninja|RelWithDebInfo|CMAKE_BUILD_TYPE|LINKER_FLAGS|FLAGS|LTO|flto' build-tdlib.sh || true
  echo "---- CMakeLists.txt flag lines"
  grep -nE 'FLAGS|flto|INTERPROCEDURAL|RELWITHDEBINFO' CMakeLists.txt 2>/dev/null || echo "(no example/android/CMakeLists.txt)"

  if grep -qE 'cmake --build \. --target tdjni' build-tdlib.sh; then layout=official; else layout=legacy; fi
  pstat "detected layout" "$layout"
  patch_abi_loop build-openssl.sh
  patch_abi_loop build-tdlib.sh
  if [ "$layout" = official ]; then
    patch_official_build_command
    patch_cmake_lto
  else
    patch_legacy_layout
  fi

  for f in build-openssl.sh build-tdlib.sh; do bash -n "$f" || fail "$f has a syntax error after patching"; done
  echo "---- ABI loops after patching"
  grep -n 'for ABI in' build-openssl.sh build-tdlib.sh
  echo "---- full diff against upstream"
  git -C "$ROOT/td" --no-pager diff --stat
  git -C "$ROOT/td" --no-pager diff | head -160
  cd "$ROOT"      # setup runs patch and paths in one process: always come back to the project root
}

# ---------------------------------------------------------------- paths / sdk / openssl
cmd_paths() {
  need_vars TD_NDK_EXPECTED
  local sdk="$SDK_OUTSIDE_DIR"
  local ndk="$TD_NDK_EXPECTED"
  local ossl="$ROOT/td/example/android/third-party/openssl"

  sdk=$(realpath -m -s "$sdk")
  ossl=$(realpath -m -s "$ossl")

  echo "SDK=$sdk"; echo "NDK=$ndk"; echo "OpenSSL=$ossl"
  ci_env TD_SDK "$sdk"
  ci_env TD_NDK "$ndk"
  ci_env TD_OPENSSL "$ossl"
}

cmd_sdk() {
  need_vars TD_SDK TD_NDK
  local link="$ROOT/td/example/android/sdk"
  # The SDK is many gigabytes. Always keep it outside the project tree and expose it
  # as td/example/android/sdk -> that directory, so a work-cache upload never stores it.
  if [ "$TD_SDK" = "$link" ]; then
    mkdir -p "$SDK_OUTSIDE_DIR"
    if [ -d "$link" ] && [ ! -L "$link" ]; then rm -rf "$link"; fi
    [ -L "$link" ] || ln -s "$SDK_OUTSIDE_DIR" "$link"
    echo "SDK directory: $link -> $SDK_OUTSIDE_DIR (not cached)"
  else
    if [ -e "$link" ] && [ ! -L "$link" ]; then rm -rf "$link"; fi
    if [ ! -L "$link" ] || [ "$(readlink "$link")" != "$TD_SDK" ]; then
      rm -rf "$link"
      ln -s "$TD_SDK" "$link"
    fi
    echo "SDK directory: $link -> $TD_SDK (not cached)"
  fi
  if [ -d "$TD_SDK/ndk/$TD_NDK" ]; then
    echo "SDK and NDK $TD_NDK already present"
  else
    rm -rf "$TD_SDK"
    ( cd td/example/android && timeout --kill-after=60 30m ./fetch-sdk.sh "$TD_SDK" "$TD_NDK" )
  fi
  ls "$TD_SDK" "$TD_SDK/ndk" "$TD_SDK/cmake"
  # the memory flags we add are lld flags: make sure the NDK really ships lld
  local lld; lld=$(find "$TD_SDK/ndk/$TD_NDK/toolchains/llvm/prebuilt" -maxdepth 3 -name ld.lld -type f 2>/dev/null | head -1 || true)
  if [ -n "$lld" ]; then echo "NDK linker: $lld ($("$lld" --version 2>&1 | head -1))"
  else echo "::warning::ld.lld not found in NDK $TD_NDK; the lld memory flags may not apply to this NDK"; fi
}

# OpenSSL: a build is trusted only when OUR completion marker (with the build identity) exists.
# Anything else in the destination is the leftover of an interrupted or foreign build and is discarded.
cmd_openssl() {
  need_vars TD_OPENSSL TD_IDENTITY
  local d="$ROOT/td/example/android" marker="$ROOT/td/example/android/.dream-openssl-complete" base="$ROOT/td/.dream-openssl-baseline"
  export TD_ABI="$ABI"
  if [ -f "$marker" ] && [ "$(cat "$marker")" = "$TD_IDENTITY" ] && ls "$TD_OPENSSL/$ABI/lib/"libcrypto.* >/dev/null 2>&1; then
    echo "OpenSSL for $ABI was completed by an earlier job (marker verified), skipping"
    ci_out built false
    return 0
  fi
  if [ -f "$base" ]; then
    # everything in example/android that did not exist before the first OpenSSL attempt belongs to the interrupted build
    local n removed=0
    for n in $(ls -A "$d"); do
      grep -qxF -- "$n" "$base" && continue
      echo "Removing leftover of an incomplete OpenSSL build: $n"; rm -rf "${d:?}/$n"; removed=$((removed+1))
    done
    [ "$removed" -eq 0 ] || echo "Discarded $removed leftover item(s)"
  else
    ls -A "$d" > "$base"
  fi
  rm -rf "$TD_OPENSSL"
  ( cd "$d" && timeout --kill-after=60 60m ./build-openssl.sh "$TD_SDK" "$TD_NDK" "$TD_OPENSSL" ) || fail "build-openssl.sh failed; the partial result is discarded by the next run"
  ls "$TD_OPENSSL/$ABI/lib/"libcrypto.* >/dev/null 2>&1 && ls "$TD_OPENSSL/$ABI/lib/"libssl.* >/dev/null 2>&1 \
    || fail "build-openssl.sh finished but no libcrypto/libssl for $ABI in $TD_OPENSSL/$ABI/lib"
  echo "$TD_IDENTITY" > "$marker"
  ci_out built true
  ls -la "$TD_OPENSSL/$ABI/lib"
}

cmd_setup() { cmd_params; cmd_resolve; cmd_adopt; cmd_patch; cmd_paths; }

cmd_complete() {
  need_vars TD_COMMIT TD_IDENTITY
  [ -z "$(cache_problem)" ] || return 1
  [ -f td/example/android/.td-build-complete ] && [ -n "$(td_lib)" ]
}

# ---------------------------------------------------------------- chunk
kill_tree() {   # kill_tree <signal> <pid>: signal a process and all its descendants
  local sig=$1 p=$2 c
  for c in $(pgrep -P "$p" 2>/dev/null); do kill_tree "$sig" "$c"; done
  kill "-$sig" "$p" 2>/dev/null || true
}

cmd_chunk() {
  local n=${1:?chunk number}
  need_vars TD_SDK TD_NDK TD_OPENSSL
  local minutes=${CHUNK_MINUTES:-${TD_CHUNK_MINUTES:-40}} unit=${TD_CHUNK_UNIT:-m}
  local dir="$ROOT/td/example/android" log="$DIAG_DIR/build-tdlib-chunk$n.log"
  mkdir -p "$DIAG_DIR"
  cd "$dir"

  if [ -f .td-build-complete ] && [ -n "$(td_lib)" ]; then
    echo "TDLib is already complete"; ci_out done true; return 0
  fi

  # never plan past the end of the job: keep a margin for the cache upload that follows
  if [ "$unit" = m ] && [ -n "${JOB_TIMEOUT_MIN:-}" ] && [ -n "${JOB_START_EPOCH:-}" ]; then
    local left=$(( JOB_TIMEOUT_MIN - $(elapsed_min) - ${TD_SAVE_MARGIN_MIN:-8} ))
    if [ "$left" -lt "$minutes" ]; then
      echo "Job time left for compiling: ${left} min (job limit ${JOB_TIMEOUT_MIN} min, elapsed $(elapsed_min), margin ${TD_SAVE_MARGIN_MIN:-8})"
      minutes=$left
    fi
    if [ "$minutes" -lt 3 ]; then
      echo "::warning::Not enough time left in this job. The next job continues."; ci_out done false; return 0
    fi
  fi

  # ---- effective build settings, exported for the patched upstream script
  local lt="${TD_LINK_THREADS:-1}" lld_extra
  lld_extra=",--threads=${lt},--strip-debug"
  if [ "$TD_LTO" = thin ]; then
    export TD_ENABLE_LTO_VALUE=ON TD_LTO_FLAG="-flto=thin"
    lld_extra="${lld_extra},--thinlto-jobs=${lt}"
  else
    export TD_ENABLE_LTO_VALUE=OFF TD_LTO_FLAG=""
  fi
  export TD_LLD_EXTRA="$lld_extra"
  export TD_LTO TD_CI_DIR="$HERE" TD_ABI="$ABI"       # read by the patched upstream scripts and CMakeLists.txt
  rm -f "$DIAG_DIR/effective-flags.md"
  [[ "${TD_NINJA_JOBS:-}" =~ ^[0-9]+$ ]] && export CMAKE_BUILD_PARALLEL_LEVEL="$TD_NINJA_JOBS"
  local peakfile="$DIAG_DIR/ninja-peak-chunk$n.txt"; rm -f "$peakfile"
  local timebin="${TD_TIME_BIN:-/usr/bin/time}"
  if [ -x "$timebin" ]; then export TD_TIME_PREFIX="$timebin -v -o $peakfile"; else export TD_TIME_PREFIX=""; echo "WARNING: $timebin not installed, exact peak memory will not be measured"; fi

  echo "Chunk $n: time box ${minutes}${unit}; LTO=$TD_LTO; ninja jobs=${TD_NINJA_JOBS:-upstream default}; lld extra flags=$TD_LLD_EXTRA"
  echo "Existing build directories (reused so Ninja can resume):"; find . -maxdepth 1 -type d \( -name 'build-*' -o -name 'install-*' \) | sed 's|^\./|  |' | grep . || echo "  none yet"
  if [ -f "build-$ABI/.ninja_log" ]; then echo "Ninja log lines already recorded: $(wc -l < "build-$ABI/.ninja_log")"; fi

  local oom_before; oom_before=$(oom_total)
  local t0; t0=$(date +%s)
  bash "$HERE/diag.sh" monitor & local mon=$!
  local got_signal="" pid=""

  on_signal() {
    got_signal=$1
    echo "::warning::The build wrapper itself received SIG$1 at job minute $(elapsed_min), build minute $(( ($(date +%s) - t0) / 60 )). Something outside the build sent it (job cancel, job timeout or runner shutdown)."
    if [ -n "$pid" ]; then kill_tree INT "$pid"; fi
  }
  trap 'on_signal TERM' TERM
  trap 'on_signal INT' INT
  trap 'on_signal HUP' HUP

  set +e
  ( set -o pipefail
    timeout --signal=INT --kill-after=120 "${minutes}${unit}" ./build-tdlib.sh "$TD_SDK" "$TD_NDK" "$TD_OPENSSL" "c++_static" "Java" "16" "$ABI" 2>&1 | tee -a "$log" ) &
  pid=$!
  wait "$pid"; local rc=$?
  # a trapped signal interrupts `wait`; let the build stop, then report the signal as the exit code
  if [ -n "$got_signal" ]; then wait "$pid" 2>/dev/null || true; rc=143; fi
  set -e
  kill "$mon" 2>/dev/null || true
  trap - TERM INT HUP

  local mins=$(( ($(date +%s) - t0) / 60 )) oom_after; oom_after=$(oom_total)
  local reason
  case "$rc" in
    0)   reason="build-tdlib.sh finished successfully" ;;
    124) reason="our own time box of ${minutes}${unit} expired (not an error): progress is checkpointed, the next chunk or job resumes" ;;
    130) reason="SIGINT (130)" ;;
    137) reason="SIGKILL (137). Often the kernel OOM killer, but any hard kill gives this code: see the OOM counters below" ;;
    143) reason="SIGTERM (143). Delivered by something that asked the process to stop" ;;
    *)   reason="the build script failed with its own error (exit $rc): read the log evidence below" ;;
  esac
  if [ -n "$got_signal" ]; then
    reason="the wrapper itself was signalled (SIG$got_signal) from outside: job cancel, job timeout or runner shutdown. Job elapsed $(elapsed_min) min of ${JOB_TIMEOUT_MIN:-?} min"
  fi
  if [ "$oom_after" -gt "$oom_before" ]; then
    reason="$reason. KERNEL OOM KILL DETECTED during this chunk (counter ${oom_before} -> ${oom_after})"
  fi
  local peak="n/a"
  if [ -s "$peakfile" ]; then
    local kb; kb=$(awk -F: '/Maximum resident set size/{gsub(/ /,"",$2); print $2}' "$peakfile")
    [ -n "$kb" ] && peak="$((kb / 1024)) MB"
  fi

  {
    echo "### TDLib build chunk $n"
    echo "- exit code: **$rc**"
    echo "- meaning: $reason"
    echo "- chunk ran for $mins min; job elapsed $(elapsed_min) min of ${JOB_TIMEOUT_MIN:-?} min"
    echo "- OOM kill counter before/after: ${oom_before} / ${oom_after}"
    echo "- **largest single process (peak RSS, measured by time -v): ${peak}**"
    echo "- linker seen in samples: ld/lld peak $(max_rss_mb_of '^(ld|lld|ld\.lld)') MB; compiler peak $(max_rss_mb_of '^clang') MB"
    echo "- lowest MemAvailable seen: $(min_mem_available_mb) MB"
    echo "- LTO mode: $TD_LTO, ninja jobs: ${TD_NINJA_JOBS:-upstream}, lld extra flags: $TD_LLD_EXTRA"
    if [ -s "$DIAG_DIR/effective-flags.md" ]; then echo "- effective LTO check: $(head -1 "$DIAG_DIR/effective-flags.md")"; else echo "- effective LTO check: NOT RUN (the build did not reach the compile step, or this is the legacy layout): LTO state is unverified"; fi
    if [ -s "$DIAG_DIR/patch-status.md" ]; then echo "- upstream patch status:"; sed 's/^/    /' "$DIAG_DIR/patch-status.md"; fi
  } | tee -a "$DIAG_DIR/chunk-summary.md" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"

  # build-tdlib.sh turns every failed ninja run into exit 1, so the real cause has to be read from the log
  local evidence
  evidence=$(grep -nEi 'interrupted by user|signal 9|Killed|out of memory|cannot allocate|std::bad_alloc|No space left|internal compiler error|ld(\.lld)?: error|clang(\+\+)?: error|FAILED:' "$log" | tail -n 12 || true)
  if [ -n "$evidence" ]; then
    echo "---- lines in the build log that point to the cause"; echo "$evidence"
    { echo "- log evidence:"; echo '```'; echo "$evidence"; echo '```'; } >> "$DIAG_DIR/chunk-summary.md"
  fi
  echo "---- last 25 log lines"; tail -n 25 "$log" || true

  if [ "$rc" -eq 0 ] && [ -z "$(td_lib)" ]; then
    echo "::error::build-tdlib.sh exited 0 but no libtdjni.so for $ABI exists under tdlib/. Layout of the upstream output changed?"
    find "$dir/tdlib" -maxdepth 4 2>/dev/null | head -40
    rc=1
  fi
  case "$rc" in
    0)
      touch .td-build-complete
      ci_out done true ;;
    124)
      ci_out done false
      echo "::warning::Time box reached. Progress is saved to the cache and the next chunk continues." ;;
    *)
      ci_out done false
      ci_out failed true
      exit "$rc" ;;
  esac
}

# ---------------------------------------------------------------- export
cmd_export() {
  load_env
  local d="$ROOT/td/example/android"
  [ -f "$d/.td-build-complete" ] || fail "TDLib is not finished. Progress is checkpointed; run the pipeline again to continue."
  local lib tdapi client
  lib="$(td_lib)"
  tdapi="$(find "$d/tdlib" -name TdApi.java -type f -size +0 2>/dev/null | head -1)"
  client="$(find "$d/tdlib" -path '*org/drinkless/tdlib/Client.java' -type f -size +0 2>/dev/null | head -1)"
  [ -n "$client" ] || client="$(find "$ROOT/td/example/java/org/drinkless/tdlib" -name Client.java -type f -size +0 2>/dev/null | head -1)"
  if [ -z "$lib" ] || [ -z "$tdapi" ] || [ -z "$client" ]; then
    echo "libtdjni.so: ${lib:-NOT FOUND}"; echo "TdApi.java: ${tdapi:-NOT FOUND}"; echo "Client.java: ${client:-NOT FOUND}"
    find "$d/tdlib" -maxdepth 5 2>/dev/null | head -60
    fail "Could not find the built TDLib outputs (see the listing above)"
  fi
  grep -q 'class TdApi' "$tdapi" || fail "TdApi.java does not define class TdApi (Java binding generation failed?)"
  grep -q 'class Client' "$client" || fail "Client.java does not define class Client"
  echo "Java bindings: $(basename "$tdapi") and $(basename "$client") present and well-formed"
  native_check "$lib" "$(dirname "$lib")" || fail "libtdjni.so failed the native checks above"
  rm -rf "$ROOT/tdlib-out"; mkdir -p "$ROOT/tdlib-out/java/org/drinkless/tdlib" "$ROOT/tdlib-out/libs/$ABI"
  cp "$tdapi" "$client" "$ROOT/tdlib-out/java/org/drinkless/tdlib/"
  cp "$(dirname "$lib")"/*.so "$ROOT/tdlib-out/libs/$ABI/"
  [ -z "${TD_IDENTITY:-}" ] || echo "$TD_IDENTITY" > "$ROOT/tdlib-out/.dream-identity"
  ls -la "$ROOT/tdlib-out/libs/$ABI"
}

# Completed-output cache: tdlib-out/ is trusted only when its identity file matches the current build identity.
cmd_final_valid() {
  need_vars TD_IDENTITY
  local o="$ROOT/tdlib-out" why=""
  if   [ ! -f "$o/.dream-identity" ]; then why="no identity file in tdlib-out/"
  elif [ "$(cat "$o/.dream-identity")" != "$TD_IDENTITY" ]; then why="identity mismatch (cache: $(cat "$o/.dream-identity"))"
  elif [ ! -s "$o/libs/$ABI/libtdjni.so" ] || [ ! -s "$o/java/org/drinkless/tdlib/TdApi.java" ]; then why="files missing"
  elif ! native_check "$o/libs/$ABI/libtdjni.so" "$o/libs/$ABI" >/dev/null 2>&1; then why="native checks failed"
  fi
  if [ -n "$why" ]; then echo "Completed-output cache not usable: $why"; return 1; fi
  echo "Completed-output cache is valid for $TD_IDENTITY"
}

cmd_prune() {
  local d="$ROOT/td/example/android"
  [ -f "$d/.td-build-complete" ] && [ -n "$(td_lib)" ] || { echo "Not pruning: TDLib is not complete"; return 0; }
  local before after
  before=$(du -sm "$ROOT/td" 2>/dev/null | cut -f1)
  # directories only: the upstream scripts are called build-openssl.sh / build-tdlib.sh and must survive
  find "$d" -maxdepth 1 -type d \( -name 'build-*' -o -name 'install-*' \) -exec rm -rf {} +
  after=$(du -sm "$ROOT/td" 2>/dev/null | cut -f1)
  echo "Pruned intermediate build directories: td/ ${before} MB -> ${after} MB (the finished library and sources are kept)"
}

# ---------------------------------------------------------------- doctor
cmd_doctor() {
  echo "Environment flow check"
  echo "env file: $ENV_FILE ($( [ -f "$ENV_FILE" ] && echo present || echo missing ))"
  load_env
  local v ok=1
  for v in TD_COMMIT TD_IDENTITY TD_NDK_EXPECTED TD_SDK TD_NDK TD_OPENSSL TD_NINJA_JOBS TD_LINK_THREADS; do
    if [ -n "${!v:-}" ]; then echo "  OK      $v=${!v}"; else echo "  MISSING $v"; ok=0; fi
  done
  echo "  LTO=$TD_LTO ABI=$ABI sdk-outside-dir=$SDK_OUTSIDE_DIR"
  [ "$ok" = 1 ]
}

# Fast verification of the real upstream files at the resolved commit (used by the CI job `upstream-check`).
# Writes diag/upstream-verification.md including the upstream lines the patches depend on.
cmd_verify_upstream() {
  need_vars TD_COMMIT
  local d="$ROOT/td/example/android" r="$DIAG_DIR/upstream-verification.md"
  mkdir -p "$DIAG_DIR"
  {
    echo "# Upstream verification at $TD_COMMIT"
    echo
    echo "## patch status"; cat "$DIAG_DIR/patch-status.md" 2>/dev/null
    echo; echo "## build-tdlib.sh: lines the patches depend on"; echo '```'
    grep -nE 'ABIS|for ABI|cmake |RelWithDebInfo|CMAKE_BUILD_TYPE|FLAGS|LTO|flto|ninja' "$d/build-tdlib.sh" | cut -c1-200
    echo '```'; echo; echo "## example/android/CMakeLists.txt: flag lines"; echo '```'
    grep -nE 'FLAGS|flto|INTERPROCEDURAL|RELWITHDEBINFO|add_subdirectory|Dream CI' "$d/CMakeLists.txt" 2>/dev/null | cut -c1-200
    echo '```'; echo; echo "## build-openssl.sh: destination handling"; echo '```'
    grep -nE 'rm -|mkdir|OPENSSL_INSTALL_DIR|for ABI|tar |wget|curl' "$d/build-openssl.sh" | cut -c1-200
    echo '```'; echo; echo "## check-environment.sh"; echo '```'; cut -c1-200 "$d/check-environment.sh"; echo '```'
  } > "$r"
  # the LTO block must be present whenever -flto exists in the CMake file
  if [ -f "$d/CMakeLists.txt" ] && grep -qE -- '-flto' "$d/CMakeLists.txt" && ! grep -q 'Dream CI: TD_LTO' "$d/CMakeLists.txt"; then fail "-flto exists in CMakeLists.txt but the LTO block was not applied"; fi
  grep -q 'TD_ABI' "$d/build-tdlib.sh" && grep -q 'TD_ABI' "$d/build-openssl.sh" || fail "ABI restriction is not in place"
  echo "Upstream verification passed; details in $r"
  summary "### Upstream verification"; summary "$(head -12 "$DIAG_DIR/patch-status.md")"
}

cmd_audit_env() {
  load_env
  printf '%-20s %-7s %-12s %s\n' VARIABLE STATE "SET BY" VALUE
  local v by state val
  for v in TD_COMMIT_PIN TD_COMMIT TD_COMMIT_INPUT TD_IDENTITY TD_ABI ABI TD_LTO TD_NDK_EXPECTED TD_NDK TD_SDK TD_OPENSSL \
           TD_NINJA_JOBS TD_LINK_THREADS CHUNK_MINUTES TD_CHUNK_MINUTES TD_SAVE_MARGIN_MIN DIAG_DIR GITLAB_OUTPUT_FILE TD_ENV_FILE JOB_START_EPOCH JOB_TIMEOUT_MIN; do
    case "$v" in
      TD_COMMIT_PIN|TD_ABI|TD_LTO|TD_CHUNK_MINUTES|TD_SAVE_MARGIN_MIN|CHUNK_MINUTES) by="pipeline" ;;
      TD_COMMIT) by="td-resolve/td.sh" ;;
      TD_COMMIT_INPUT|JOB_START_EPOCH|JOB_TIMEOUT_MIN) by="gitlab-env.sh" ;;
      TD_NINJA_JOBS|TD_LINK_THREADS) by="td.sh params" ;;
      TD_NDK_EXPECTED|TD_IDENTITY) by="td.sh resolve" ;;
      TD_NDK|TD_SDK|TD_OPENSSL) by="td.sh paths" ;;
      ABI) by="td.sh (internal)" ;;
      *) by="default" ;;
    esac
    case "$v" in ABI) val="$ABI" ;; DIAG_DIR) val="$DIAG_DIR" ;; GITLAB_OUTPUT_FILE) val="${GITLAB_OUTPUT_FILE:-$ROOT/.ci/gitlab-output}" ;; TD_ENV_FILE) val="$ENV_FILE" ;; *) val="${!v:-}" ;; esac
    if [ -n "$val" ]; then state=set; else state=unset; fi
    printf '%-20s %-7s %-12s %s\n' "$v" "$state" "$by" "${val:0:70}"
  done
  # the build scripts use ABI as their own loop variable; an exported ABI must never leak a different value
  if env | grep -q '^ABI=' && [ "$(env | sed -n 's/^ABI=//p')" != "$ABI" ]; then echo "WARNING: exported ABI differs from TD_ABI ($ABI)"; fi
}

case "${1:-}" in
  params)   cmd_params ;;
  setup)    cmd_setup ;;
  resolve)  cmd_resolve ;;
  adopt)    cmd_adopt ;;
  patch)    cmd_patch ;;
  paths)    cmd_paths ;;
  complete) cmd_complete ;;
  sdk)      cmd_sdk ;;
  openssl)  cmd_openssl ;;
  chunk)    shift; cmd_chunk "$@" ;;
  export)   cmd_export ;;
  final-valid) cmd_final_valid ;;
  prune)    cmd_prune ;;
  audit-env) cmd_audit_env ;;
  verify-upstream) cmd_verify_upstream ;;
  doctor)   cmd_doctor ;;
  *) echo "usage: td.sh params|setup|complete|sdk|openssl|chunk <n>|export|final-valid|prune|doctor|audit-env|verify-upstream  (low level: resolve|adopt|patch|paths)"; exit 2 ;;
esac
