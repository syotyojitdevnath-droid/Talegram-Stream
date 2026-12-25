#!/usr/bin/env bash
# Source this after 'td.sh sdk': uses the SDK that TDLib's fetch-sdk.sh downloaded for the app build too.
# Accepts the licences and makes sure android-34 and build-tools are installed.
_env="${TD_ENV_FILE:-${CI_PROJECT_DIR:-$PWD}/.ci/td.env}"
[ -f "$_env" ] && { set -a; . "$_env"; set +a; }
[ -n "${TD_SDK:-}" ] && [ -d "$TD_SDK" ] || { echo "ERROR: TD_SDK is not set or missing. Run 'td.sh setup' and 'td.sh sdk' first."; return 1; }
_sm="$(find "$TD_SDK" -path '*cmdline-tools*' -name sdkmanager -type f 2>/dev/null | head -1)"
[ -n "$_sm" ] || { echo "ERROR: sdkmanager not found in $TD_SDK"; ls "$TD_SDK"; return 1; }
( set +o pipefail; yes | "$_sm" --sdk_root="$TD_SDK" --licenses >/dev/null 2>&1 ) || true
[ -d "$TD_SDK/platforms/android-34" ] || "$_sm" --sdk_root="$TD_SDK" "platforms;android-34" || return 1
ls "$TD_SDK/build-tools" >/dev/null 2>&1 || "$_sm" --sdk_root="$TD_SDK" "build-tools;34.0.0" || return 1
export ANDROID_HOME="$TD_SDK" ANDROID_SDK_ROOT="$TD_SDK"
echo "ANDROID_HOME=$ANDROID_HOME"; ls "$ANDROID_HOME/platforms" "$ANDROID_HOME/build-tools"
