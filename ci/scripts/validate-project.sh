#!/usr/bin/env bash
# Static validation of the Android/Gradle configuration against the Talegram Stream project identity.
# (Does not run Gradle. A real Gradle run happens in the apk job.)
set -uo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
fails=0
t() { if eval "$2"; then echo "  PASS  $1"; else echo "  FAIL  $1"; fails=$((fails+1)); fi; }
A=app/build.gradle.kts; R=build.gradle.kts

t "package name / namespace is com.dream.app"       "grep -q 'namespace = \"com.dream.app\"' $A"
t "applicationId is com.dream.app"                  "grep -q 'applicationId = \"com.dream.app\"' $A"
t "compileSdk 34"                                   "grep -q 'compileSdk = 34' $A"
t "minSdk 26"                                       "grep -q 'minSdk = 26' $A"
t "targetSdk 34"                                    "grep -q 'targetSdk = 34' $A"
t "only the arm64-v8a ABI is packaged"              "grep -q 'abiFilters += listOf(\"arm64-v8a\")' $A"
t "Java 17 source/target compatibility"             "grep -q 'sourceCompatibility = JavaVersion.VERSION_17' $A && grep -q 'targetCompatibility = JavaVersion.VERSION_17' $A"
t "Kotlin jvmTarget 17"                             "grep -q 'jvmTarget = \"17\"' $A"
t "Compose enabled"                                 "grep -q 'compose = true' $A"
t "native libraries are extracted (legacy packaging)" "grep -q 'useLegacyPackaging = true' $A"
t "Android Gradle Plugin 8.5.2"                     "grep -q 'com.android.application\") version \"8.5.2\"' $R"
t "Kotlin 2.0.0 (android + compose plugin)"         "[ \$(grep -c 'version \"2.0.0\"' $R) -eq 2 ]"
t "project name and :app module"                    "grep -q 'rootProject.name = \"Dream\"' settings.gradle.kts && grep -q 'include(\":app\")' settings.gradle.kts"
t "AndroidX enabled"                                "grep -q 'android.useAndroidX=true' gradle.properties"
t "manifest declares MainActivity, INTERNET, USE_BIOMETRIC" "grep -q 'android:name=\".MainActivity\"' app/src/main/AndroidManifest.xml && grep -q 'permission.INTERNET' app/src/main/AndroidManifest.xml && grep -q 'USE_BIOMETRIC' app/src/main/AndroidManifest.xml"
t "app label is Talegram Stream"                    "grep -q 'android:label=\"Talegram Stream\"' app/src/main/AndroidManifest.xml"
t "launcher icon resources exist"                   "[ -f app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml ] && [ -f app/src/main/res/drawable/ic_launcher_foreground.xml ]"
t "GitLab CI uses Gradle 8.9 (AGP 8.5.2 needs >= 8.7)" "grep -q 'GRADLE_VERSION: \"8.9\"' .gitlab-ci.yml"
t "GitLab CI uses a JDK 17 image"                   "grep -q 'image: eclipse-temurin:17-jdk' .gitlab-ci.yml"
t "GitLab CI builds the arm64-v8a ABI only"         "grep -q 'TD_ABI: \"arm64-v8a\"' .gitlab-ci.yml"
t "GitHub workflow uses Java 17 and Gradle 8.9"     "grep -q 'java-version: 17' .github/workflows/build.yml && grep -q 'gradle-version: 8.9' .github/workflows/build.yml"
# The APK job copies these in before this script runs. Look at git, not the worktree.
t "no TDLib binaries or generated sources are committed" 'if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then [ -z "$(git ls-files -- app/src/main/jniLibs app/src/main/java/org)" ]; else [ ! -d app/src/main/jniLibs ] && [ ! -d app/src/main/java/org ]; fi'
[ "$fails" -eq 0 ] && echo "RESULT: project configuration OK" || { echo "RESULT: $fails configuration problem(s)"; exit 1; }
