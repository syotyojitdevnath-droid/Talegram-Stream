#!/usr/bin/env bash
# One resumable TDLib build job. Usage: gitlab-tdlib-job.sh <chunk number>
set -euo pipefail
n="${1:?chunk number}"
cd "${CI_PROJECT_DIR:-.}"
# shellcheck source=gitlab-env.sh
source ci/scripts/gitlab-env.sh
TD=ci/scripts/td.sh

# The upstream check-environment.sh verifies the build tools, so install everything first
# (idempotent, fast when the packages are already present).
bash ci/scripts/deps.sh full
bash ci/scripts/diag.sh snapshot before-job
bash $TD setup
bash $TD audit-env

# 1. completed-output cache (small, separate from the big work cache)
if bash $TD final-valid; then
  echo "A verified, finished TDLib build was restored from the output cache. Nothing to do in chunk $n."
  exit 0
fi
# 2. finished build inside the work cache
if bash $TD complete; then
  echo "TDLib is already built and verified. Nothing to compile in chunk $n."
  bash $TD export
  bash $TD prune
  exit 0
fi

# 3. (continue to) compile
bash $TD sdk
bash $TD openssl
bash ci/scripts/diag.sh snapshot before-tdlib

rc=0
bash $TD chunk "$n" || rc=$?
bash ci/scripts/diag.sh snapshot after-tdlib || true
[ "$rc" -eq 0 ] || exit "$rc"

if bash $TD complete; then
  bash $TD export
  bash $TD prune
elif [ "$n" = "${TD_LAST_CHUNK:-6}" ]; then
  echo "ERROR: TDLib is still not finished after the last chunk. Progress is saved in the cache: start a new pipeline to continue."
  exit 1
fi
