#!/usr/bin/env bash
# Runs the REAL patch logic against the REAL upstream TDLib commit of this pipeline, before any compile time is spent.
# Fails the pipeline early (with the relevant upstream lines in diag/upstream-verification.md) if the upstream layout
# is not what the patches expect.
set -euo pipefail
cd "${CI_PROJECT_DIR:-.}"
# shellcheck source=gitlab-env.sh
source ci/scripts/gitlab-env.sh
bash ci/scripts/deps.sh full
bash ci/scripts/td.sh setup
bash ci/scripts/td.sh verify-upstream
