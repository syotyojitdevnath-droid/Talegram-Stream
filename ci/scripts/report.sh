#!/usr/bin/env bash
# Writes diag/report.md (and prints it). Safe in GitLab `after_script` (own shell) and in any failure state.
# Never fails the job.
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=diag.sh
source "$HERE/diag.sh"
ENV_FILE="${TD_ENV_FILE:-$PWD/.ci/td.env}"
[ -f "$ENV_FILE" ] && { set -a; . "$ENV_FILE"; set +a; }
R="$DIAG_DIR/report.md"; mkdir -p "$DIAG_DIR"
total_mb=$(awk '/MemTotal/{print int($2/1024)}' /proc/meminfo)
oom=$(oom_total)
peak_kb=0
for f in "$DIAG_DIR"/ninja-peak-chunk*.txt; do
  [ -s "$f" ] || continue
  k=$(awk -F: '/Maximum resident set size/{gsub(/ /,"",$2); print $2}' "$f"); [ "${k:-0}" -gt "$peak_kb" ] && peak_kb=$k
done
peak_mb=$((peak_kb / 1024))
verdict="no problem detected"
if [ "$oom" -gt 0 ]; then verdict="OUT OF MEMORY: the kernel killed a process ($oom OOM event(s))"
elif [ "$peak_mb" -gt 0 ] && [ "$total_mb" -gt 0 ] && [ $((peak_mb * 100 / total_mb)) -ge 85 ]; then verdict="MEMORY PRESSURE: the largest process used ${peak_mb} MB of ${total_mb} MB (>= 85%)"
elif [ "${CI_JOB_STATUS:-}" = "failed" ] || [ "${CI_JOB_STATUS:-}" = "canceled" ]; then verdict="job ${CI_JOB_STATUS}: see the chunk summary and the log evidence below"; fi
latest=$(ls -t "$DIAG_DIR"/build-tdlib-chunk*.log 2>/dev/null | head -1)
{
  echo "# Talegram Stream build report"
  echo
  echo "- job: ${CI_JOB_NAME:-${GITHUB_JOB:-local}}  status: ${CI_JOB_STATUS:-unknown}  elapsed: $(elapsed_min) min (limit ${JOB_TIMEOUT_MIN:-?} min)"
  echo "- **verdict: $verdict**"
  echo "- memory: total ${total_mb} MB, available now $(mem_avail_mb) MB, lowest seen $(min_mem_available_mb) MB"
  echo "- largest single process during the TDLib build: ${peak_mb} MB (linker seen in samples: $(max_rss_mb_of '^(ld|lld|ld\.lld)') MB)"
  echo "- OOM events (cgroup + kernel log): $oom"
  echo "- disk: $(df -h . 2>/dev/null | awk 'NR==2{print $4" free of "$2}')"
  echo "- TDLib identity: ${TD_IDENTITY:-unknown}"
  if [ -f td/example/android/.td-build-complete ]; then echo "- TDLib state: COMPLETE"; else echo "- TDLib state: not complete (progress is cached)"; fi
  [ -d td ] && echo "- td/ size: $(du -sm td 2>/dev/null | cut -f1) MB"
  echo
  if [ -s "$DIAG_DIR/patch-status.md" ]; then echo "## Upstream patch status"; cat "$DIAG_DIR/patch-status.md"; echo; fi
  if [ -s "$DIAG_DIR/effective-flags.md" ]; then echo "## Effective LTO check"; head -30 "$DIAG_DIR/effective-flags.md"; echo; fi
  if [ -s "$DIAG_DIR/chunk-summary.md" ]; then echo "## Chunk summaries"; cat "$DIAG_DIR/chunk-summary.md"; echo; fi
  if [ -n "$latest" ]; then echo "## Last 40 lines of $(basename "$latest")"; echo '```'; tail -n 40 "$latest"; echo '```'; fi
  if [ -s "$DIAG_DIR/monitor.log" ]; then echo "## Last memory samples"; echo '```'; tail -n 16 "$DIAG_DIR/monitor.log"; echo '```'; fi
} > "$R" 2>&1
cat "$R"
exit 0
