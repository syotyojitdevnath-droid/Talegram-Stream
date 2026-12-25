#!/usr/bin/env bash
# Default matches current upstream fetch-sdk.sh so td.sh resolve can read the NDK pin.
ANDROID_NDK_VERSION=${2:-23.2.8568313}
cd "$(dirname "$0")"
source ./check-environment.sh || exit 1
mkdir -p "$ANDROID_SDK_ROOT/ndk/$ANDROID_NDK_VERSION" "$ANDROID_SDK_ROOT/cmake"
echo fetched-sdk
