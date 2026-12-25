#!/usr/bin/env bash
# Inspects the EFFECTIVE configuration of an Android CMake build directory (the one that is about to be compiled)
# for link-time-optimisation flags. Called by the patched upstream build-tdlib.sh right before
# `cmake --build . --target tdjni`. Usage: check-effective-flags.sh <build-dir>
# TD_LTO=off  : any LTO flag left in the effective configuration is a hard failure (never reported as "disabled").
# TD_LTO=thin : reports what is active.
set -uo pipefail
dir="${1:-.}"; mode="${TD_LTO:-off}"
DIAG_DIR="${DIAG_DIR:-diag}"; mkdir -p "$DIAG_DIR"; out="$DIAG_DIR/effective-flags.md"
[ -d "$dir" ] || { echo "ERROR: build directory $dir not found"; exit 1; }
mapfile -t files < <( { ls "$dir/CMakeCache.txt" "$dir/build.ninja" 2>/dev/null; find "$dir" -maxdepth 7 \( -name flags.make -o -name link.txt \) -type f 2>/dev/null; } )
if [ ${#files[@]} -eq 0 ]; then
  echo "ERROR: no CMakeCache.txt / build.ninja / flags.make in $dir: the effective configuration cannot be verified, refusing to continue"
  echo "CANNOT VERIFY: no generated build files in $dir" > "$out"; exit 1
fi
pat='-flto|-Wl,--lto|--thinlto|-fwhole-program-vtables'
hits=$(grep -nHE -- "$pat" "${files[@]}" 2>/dev/null | grep -vE ':[0-9]+:(//|#)' || true)
nhits=$(echo -n "$hits" | grep -c . || true)
noz=$(grep -hE -- '(^|[[:space:]])-Oz([[:space:]]|$)' "${files[@]}" 2>/dev/null | grep -c . || true)
if [ "$mode" = off ]; then
  if [ "$nhits" -gt 0 ]; then
    {
      echo "LTO IS STILL ACTIVE in the effective build configuration ($nhits lines) although TD_LTO=off"
      echo; echo '```'; echo "$hits" | head -25 | cut -c1-220; echo '```'
    } > "$out"
    echo "ERROR: LTO is still active although TD_LTO=off. Offending lines:"; echo "$hits" | head -25 | cut -c1-220
    echo "The CMake patch did not remove every LTO source. Refusing to spend hours compiling with LTO."
    exit 1
  fi
  echo "LTO disabled and verified: 0 LTO flags in ${#files[@]} generated build files (-Oz seen on $noz lines)" | tee "$out"
  [ "$noz" -gt 0 ] || echo "WARNING: no -Oz found in the effective flags (size optimisation not active)" | tee -a "$out"
else
  echo "LTO mode $mode: $nhits LTO flag lines present in ${#files[@]} generated build files" | tee "$out"
  [ "$nhits" -gt 0 ] || echo "WARNING: LTO was requested but no LTO flag is active" | tee -a "$out"
fi
exit 0
