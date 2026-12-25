#!/usr/bin/env bash
# Defaults match current upstream build-tdlib.sh (td.sh resolve reads STL and API from these lines).
ANDROID_STL=${4:-c++_static}
ANDROID_API_LEVEL=${6:-16}
cd "$(dirname "$0")"
source ./check-environment.sh || exit 1
for ABI in $ABIS ; do
  mkdir -p build-$ABI install-$ABI || exit 1
  cd build-$ABI
  cmake -DCMAKE_BUILD_TYPE=RelWithDebInfo -DANDROID=1 -DCMAKE_CROSSCOMPILING=1 -DANDROID_ABI=$ABI -DTD_DIR=../../.. ../ || exit 1
  cmake --build . --target tdjni || exit 1
  cd ..
  mkdir -p tdlib/libs/$ABI tdlib/java/org/drinkless/tdlib
  cp build-$ABI/libtdjni.so tdlib/libs/$ABI/ || exit 1
  echo 'public class TdApi {}' > tdlib/java/org/drinkless/tdlib/TdApi.java
  echo 'public final class Client {}' > tdlib/java/org/drinkless/tdlib/Client.java
done
