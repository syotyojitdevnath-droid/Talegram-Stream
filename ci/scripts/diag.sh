#!/usr/bin/env bash
# Diagnostics helpers for the Talegram Stream build (GitLab CI and GitHub Actions).
#   diag.sh snapshot <label>   memory, swap, disk, cgroup, processes, OOM counters
#   diag.sh monitor            loop that samples memory + top processes (run in background)
# Can also be sourced to use the functions.
set -u
DIAG_DIR="$(realpath -m "${DIAG_DIR:-diag}")"
export DIAG_DIR
mkdir -p "$DIAG_DIR"

elapsed_min() {
  if [ -n "${JOB_START_EPOCH:-}" ]; then echo $(( ($(date +%s) - JOB_START_EPOCH) / 60 )); else echo "?"; fi
}

priv() {   # run a command with root rights if possible (root already, or passwordless sudo)
  if [ "$(id -u)" = 0 ]; then "$@"; else sudo -n "$@"; fi
}

cgroup_dir() {
  local p
  p=$(awk -F: '$1=="0"{print $3}' /proc/self/cgroup 2>/dev/null)
  echo "/sys/fs/cgroup${p}"
}

# Memory really available to this job in MB: the smaller of the host value and the cgroup headroom.
mem_avail_mb() {
  local host cg max cur best
  host=$(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo)
  best=$host
  cg=$(cgroup_dir)
  if [ -r "$cg/memory.max" ] && [ -r "$cg/memory.current" ]; then
    max=$(cat "$cg/memory.max"); cur=$(cat "$cg/memory.current")
    if [[ "$max" =~ ^[0-9]+$ ]]; then
      local room=$(( (max - cur) / 1048576 ))
      [ "$room" -lt "$best" ] && best=$room
    fi
  fi
  echo "$best"
}

oom_cgroup() {
  local total=0 f n seen=""
  for f in "$(cgroup_dir)/memory.events" /sys/fs/cgroup/memory.events; do
    [ -r "$f" ] || continue
    case " $seen " in *" $f "*) continue ;; esac
    seen="$seen $f"
    n=$(awk '$1=="oom_kill"{print $2}' "$f")
    total=$((total + ${n:-0}))
  done
  echo "$total"
}
oom_dmesg() {
  local n
  n=$(priv dmesg 2>/dev/null | grep -ciE 'out of memory|oom-kill|killed process')
  echo "${n:-0}"
}
oom_total() { echo $(( $(oom_cgroup) + $(oom_dmesg) )); }

min_mem_available_mb() {
  local f="$DIAG_DIR/monitor.log" kb
  [ -s "$f" ] || { echo "n/a"; return; }
  kb=$(grep -o 'MemAvailable: *[0-9]*' "$f" | awk '{print $2}' | sort -n | head -1)
  [ -n "$kb" ] && echo $((kb / 1024)) || echo "n/a"
}

# Largest resident size (MB) a process whose name matches the regex had in any monitor sample.
max_rss_mb_of() {
  local re=$1 f="$DIAG_DIR/monitor.log" kb
  [ -s "$f" ] || { echo "n/a"; return; }
  kb=$(awk -v re="$re" '$4 ~ re && $2 ~ /^[0-9]+$/ {if ($2>m) m=$2} END{print m+0}' "$f")
  [ "${kb:-0}" -gt 0 ] && echo $((kb / 1024)) || echo "not seen"
}

snapshot() {
  local label=$1 f="$DIAG_DIR/snapshot-$1.txt"
  {
    echo "===== $label @ $(date -u +%FT%TZ)  (job elapsed: $(elapsed_min) min)"
    echo "-- kernel";  uname -a
    echo "-- cpu";     echo "cores: $(nproc)"; grep -m1 'model name' /proc/cpuinfo || true
    echo "-- memory";  free -m 2>/dev/null || cat /proc/meminfo | head -8
    grep -E 'MemTotal|MemAvailable|SwapTotal|SwapFree' /proc/meminfo
    echo "memory available to this job (host/cgroup minimum): $(mem_avail_mb) MB"
    echo "-- cgroup limits"
    for k in memory.max memory.high memory.peak memory.events cpu.max; do
      [ -r "$(cgroup_dir)/$k" ] && { echo "$k: $(tr '\n' ' ' < "$(cgroup_dir)/$k")"; }
    done
    echo "-- OOM kills so far: cgroup=$(oom_cgroup) kernel-log=$(oom_dmesg)"
    echo "-- disk";    df -h / "${CI_PROJECT_DIR:-${GITHUB_WORKSPACE:-.}}" 2>/dev/null
    echo "-- load";    cat /proc/loadavg
    echo "-- top processes by memory"
    ps -eo pid,ppid,rss,vsz,etime,stat,comm --sort=-rss 2>/dev/null | head -12
    echo "-- build processes"
    pgrep -a -f 'ninja|clang|ld.lld|cmake|build-tdlib|build-openssl' 2>/dev/null | cut -c1-160 | head -20 || true
    echo "-- ulimits"; ulimit -a | head -20
  } 2>&1 | tee "$f"
}

monitor() {
  local f="$DIAG_DIR/monitor.log"
  while :; do
    {
      echo "--- $(date -u +%T) job-elapsed=$(elapsed_min)m"
      grep -E 'MemAvailable|SwapFree' /proc/meminfo | tr -s ' ' | tr '\n' ' '; echo
      echo "load: $(cat /proc/loadavg)"
      ps -eo pid,rss,etime,comm --sort=-rss 2>/dev/null | head -6
    } >> "$f"
    sleep "${MONITOR_INTERVAL:-10}"
  done
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  case "${1:-}" in
    snapshot) snapshot "${2:-snapshot}" ;;
    monitor)  monitor ;;
    *) echo "usage: diag.sh snapshot <label> | monitor"; exit 2 ;;
  esac
fi
