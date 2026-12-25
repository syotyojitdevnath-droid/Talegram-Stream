#!/usr/bin/env bash
# Installs build dependencies on Debian/Ubuntu images. Only missing packages are installed.
#   deps.sh min    tools needed to resolve the TDLib commit and run diagnostics
#   deps.sh full   everything needed to build TDLib, OpenSSL and the APK
set -euo pipefail
mode="${1:-full}"
SUDO=""; [ "$(id -u)" = 0 ] || SUDO="sudo"
export DEBIAN_FRONTEND=noninteractive

min=(git ca-certificates curl procps)
full=(make cmake zip unzip php-cli perl gperf g++ wget libssl-dev zlib1g-dev binutils time file python3 xz-utils)
case "$mode" in min) want=("${min[@]}") ;; full) want=("${min[@]}" "${full[@]}") ;; *) echo "usage: deps.sh min|full"; exit 2 ;; esac

missing=()
for p in "${want[@]}"; do dpkg -s "$p" >/dev/null 2>&1 || missing+=("$p"); done
if [ ${#missing[@]} -gt 0 ]; then
  echo "Installing missing packages: ${missing[*]}"
  $SUDO apt-get update -qq
  $SUDO apt-get install -y -qq --no-install-recommends "${missing[@]}"
else
  echo "All $mode dependencies are already installed"
fi
if [ "$mode" = full ]; then
  java -version 2>&1 | head -1
  javac -version 2>&1
  for t in make git zip unzip php perl gperf g++ wget readelf; do command -v "$t" >/dev/null || { echo "ERROR: $t is still missing"; exit 1; }; done
  [ -x /usr/bin/time ] || { echo "ERROR: /usr/bin/time is missing"; exit 1; }
fi
