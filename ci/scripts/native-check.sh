#!/usr/bin/env bash
# Source this: checks of the native TDLib library.
# All steps use readelf (it understands every architecture).
# The binary can be replaced with READELF=... (used by the tests).

READELF="${READELF:-readelf}"

# Libraries every Android device provides.
# Anything else that libtdjni.so needs must be bundled in the APK.
SYSTEM_LIBS=" libc.so libm.so libdl.so liblog.so libz.so libandroid.so libstdc++.so libjnigraphics.so libEGL.so libGLESv2.so libOpenSLES.so libmediandk.so libnativewindow.so libvulkan.so "

native_check() {
  # native_check <lib> [directory-or-list-of-bundled-libs]
  # Prints PASS/FAIL lines, returns 1 on any failure.

  local lib=$1 bundled=${2:-} rc=0 n

  if "$READELF" -h "$lib" 2>/dev/null | grep -q 'AArch64'; then
    echo "  PASS  libtdjni.so is an AArch64 ELF library"
  else
    echo "  FAIL  libtdjni.so is not AArch64"
    rc=1
  fi

  # TDLib registers native methods through JNI_OnLoad and RegisterNatives.
  # Individual Java_org_drinkless_tdlib_Client_* exports are not required.
  if "$READELF" -Ws --dyn-syms "$lib" 2>/dev/null |
    awk '$4 == "FUNC" && ($5 == "GLOBAL" || $5 == "WEAK") && $6 == "DEFAULT" && $7 != "UND" && $8 == "JNI_OnLoad" { found=1 } END { exit !found }'; then
    echo "  PASS  JNI_OnLoad is exported"
  else
    echo "  FAIL  JNI_OnLoad is not exported: the JNI interface may not be available"
    rc=1
  fi

  for n in $("$READELF" -d "$lib" 2>/dev/null |
    sed -nE 's/.*\(NEEDED\).*\[(.+)\].*/\1/p'); do

    case "$SYSTEM_LIBS" in
      *" $n "*)
        echo "  PASS  needs $n (provided by Android)"
        continue
        ;;
    esac

    if [ -d "$bundled" ] && [ -e "$bundled/$n" ]; then
      echo "  PASS  needs $n (bundled)"
    elif [ -n "$bundled" ] && [ ! -d "$bundled" ] && echo " $bundled " | grep -q " $n "; then
      echo "  PASS  needs $n (bundled)"
    else
      echo "  FAIL  needs $n but it is neither an Android system library nor bundled: the app would crash with UnsatisfiedLinkError"
      rc=1
    fi
  done

  return "$rc"
}
