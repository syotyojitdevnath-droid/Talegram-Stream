#!/usr/bin/env bash
OPENSSL_VERSION=${4:-OpenSSL_1_1_1w}
cd "$(dirname "$0")"
source ./check-environment.sh || exit 1
# strict on purpose: refuses to continue when the destination already exists
if [ -e "$OPENSSL_INSTALL_DIR" ]; then echo "$OPENSSL_INSTALL_DIR already exists"; exit 1; fi
mkdir -p openssl-src-1.1.1w "$OPENSSL_INSTALL_DIR"
[ "${MOCK_OPENSSL_INTERRUPT:-}" = 1 ] && { mkdir -p "$OPENSSL_INSTALL_DIR/arm64-v8a"; echo partial > "$OPENSSL_INSTALL_DIR/arm64-v8a/half-built"; exit 143; }
for ABI in $ABIS ; do
  mkdir -p "$OPENSSL_INSTALL_DIR/$ABI/lib"
  echo so > "$OPENSSL_INSTALL_DIR/$ABI/lib/libcrypto.so"; echo so > "$OPENSSL_INSTALL_DIR/$ABI/lib/libssl.so"
done
