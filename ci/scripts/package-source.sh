#!/usr/bin/env bash
# Builds a source ZIP suitable for GitHub upload. Excludes TDLib checkouts, caches, secrets and build output.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
out="${1:-dist}"
mkdir -p "$out"
out_abs="$(cd "$out" && pwd)"
stage="$(mktemp -d)"
cleanup() { rm -rf "$stage"; }
trap cleanup EXIT
tar -cf - \
  --exclude='./dist' \
  --exclude='./td' \
  --exclude='./td-probe' \
  --exclude='./diag' \
  --exclude='./.ci' \
  --exclude='./.gradle' \
  --exclude='./.git' \
  --exclude='./build' \
  --exclude='./app/build' \
  --exclude='./app/src/main/jniLibs' \
  --exclude='./app/src/main/java/org' \
  --exclude='./local.properties' \
  --exclude='*.apk' \
  . | tar -C "$stage" -xf -
zipname="$out_abs/Talegram-Stream-source.zip"
rm -f "$zipname" "$zipname.sha256"
(cd "$stage" && zip -qr "$zipname" .)
bash ci/scripts/check-package.sh "$zipname"
sha256sum "$zipname" | tee "$zipname.sha256"
echo "RESULT: source package ready"
