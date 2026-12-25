# Test fixtures

`official-layout/` reproduces the layout of the CURRENT official TDLib `example/android` as it was described
in the compatibility audit that led to this version (ABI loop `for ABI in $ABIS ;`, build command
`cmake --build . --target tdjni`, `CMAKE_BUILD_TYPE=RelWithDebInfo`, `-flto -Oz` added to
`CMAKE_CXX_FLAGS_RELWITHDEBINFO` in `example/android/CMakeLists.txt`).

The fixture scripts also carry the same default-argument lines the pinned upstream uses
(`ANDROID_NDK_VERSION=${2:-…}` in `fetch-sdk.sh`, STL/API in `build-tdlib.sh`, OpenSSL version in
`build-openssl.sh`). `ci/scripts/td.sh` refuses to continue if those lines are missing. The rest of
each file is still a hand-written model, not a copy of upstream.
I could not download the official files (no network in the build sandbox, GitHub blob pages blocked for tools).
They prove that the patch logic works on that layout; they do not prove the layout is exactly what upstream has.
The real proof is the `upstream-check` job, which runs the same patch logic on the real files of the pinned commit.

`../fakecmake.py` is a tiny model of the CMake commands used by the fixture (`set`, `string(APPEND|REGEX REPLACE)`,
`foreach`, `if`, `add_compile_options`, `add_subdirectory` snapshot semantics). It is not CMake.
