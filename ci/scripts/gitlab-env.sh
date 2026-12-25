#!/usr/bin/env bash
# Source this at the start of every GitLab job: maps GitLab's variables to the ones the scripts use.
export JOB_START_EPOCH="$(date -d "${CI_JOB_STARTED_AT:-}" +%s 2>/dev/null || date +%s)"
export JOB_TIMEOUT_MIN="$(( ${CI_JOB_TIMEOUT:-3600} / 60 ))"
# The resolved commit arrives from the td-resolve job as TD_COMMIT (dotenv). The scripts take
# the requested commit as TD_COMMIT_INPUT and publish the resolved one as TD_COMMIT.
export TD_COMMIT_INPUT="${TD_COMMIT:-}"
if [ "${TD_COMMIT_PIN:-head}" != "head" ] && [ -z "$TD_COMMIT_INPUT" ]; then export TD_COMMIT_INPUT="$TD_COMMIT_PIN"; fi
export DIAG_DIR="${DIAG_DIR:-diag}"
return 0 2>/dev/null || true
