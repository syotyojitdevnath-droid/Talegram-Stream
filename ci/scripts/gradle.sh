#!/usr/bin/env bash
# Source this: installs Gradle $GRADLE_VERSION (default 8.9) with checksum verification and puts it on PATH.
GRADLE_VERSION="${GRADLE_VERSION:-8.9}"
_dir="/opt/gradle-${GRADLE_VERSION}"
if [ ! -x "$_dir/bin/gradle" ]; then
  _base="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
  curl -fsSL -o /tmp/gradle.zip "$_base" || { echo "ERROR: cannot download Gradle"; return 1; }
  _sha="$(curl -fsSL "${_base}.sha256")" || { echo "ERROR: cannot download the Gradle checksum"; return 1; }
  echo "${_sha%% *}  /tmp/gradle.zip" | sha256sum -c - || { echo "ERROR: Gradle checksum mismatch"; return 1; }
  unzip -q /tmp/gradle.zip -d /opt && rm -f /tmp/gradle.zip
fi
export PATH="$_dir/bin:$PATH"
gradle --version | grep -E '^(Gradle|Launcher JVM)'
gradle --version | grep -q "^Gradle ${GRADLE_VERSION}" || { echo "ERROR: expected Gradle ${GRADLE_VERSION}"; return 1; }
